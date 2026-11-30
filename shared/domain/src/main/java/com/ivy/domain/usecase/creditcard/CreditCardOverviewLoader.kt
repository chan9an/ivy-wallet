package com.ivy.domain.usecase.creditcard

import com.ivy.base.model.TransactionType
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.CreditCardDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.entity.CreditCardEntity
import com.ivy.data.db.entity.TransactionEntity
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

data class CreditCardOverview(
    val card: CreditCardEntity,
    val network: CreditCardNetwork,
    /** Card currency, else the linked account's, else the base currency. */
    val currency: String,
    /** `null` for standalone cards or when the linked account was deleted. */
    val accountName: String?,
    val status: CreditCardStatus,
)

/** Loads every card with its live status, computed by [CreditCardCalculator] from the linked account. */
class CreditCardOverviewLoader @Inject constructor(
    private val creditCardDao: CreditCardDao,
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao,
    private val settingsDao: SettingsDao,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) {
    suspend fun loadAll(): List<CreditCardOverview> = withContext(dispatchers.io) {
        val cards = creditCardDao.findAll()
        if (cards.isEmpty()) return@withContext emptyList()
        val baseCurrency = settingsDao.findFirstOrNull()?.currency.orEmpty()
        cards.map { overview(it, baseCurrency) }
    }

    suspend fun load(cardId: UUID): CreditCardOverview? = withContext(dispatchers.io) {
        creditCardDao.findById(cardId)?.let { overview(it, settingsDao.findFirstOrNull()?.currency.orEmpty()) }
    }

    private suspend fun overview(card: CreditCardEntity, baseCurrency: String): CreditCardOverview {
        val today = timeProvider.localDateNow()
        val account = card.accountId?.let { accountDao.findById(it) }
        val terms = card.toTerms(hasLinkedAccount = account != null)
        val movements = if (account != null) movements(account.id, terms, today) else emptyList()
        return CreditCardOverview(
            card = card,
            network = CreditCardNetwork.fromCode(card.network),
            currency = card.currency?.takeIf { it.isNotBlank() }
                ?: account?.currency?.takeIf { it.isNotBlank() }
                ?: baseCurrency,
            accountName = account?.name,
            status = CreditCardCalculator.status(terms, movements, today),
        )
    }

    private suspend fun movements(accountId: UUID, terms: CardTerms, today: LocalDate): List<CardMovement> {
        val cycle = BillingCycle.of(terms.statementDay, terms.dueDay, today)
        val from = minOf(terms.statementDate ?: cycle.lastStatementDate, cycle.lastStatementDate).plusDays(1)
        val zone = timeProvider.getZoneId()
        val start = from.atStartOfDay(zone).toInstant()
        val end = today.plusDays(1).atStartOfDay(zone).toInstant()
        val outgoing = transactionDao.findAllByAccountAndBetween(accountId, start, end)
        val incoming = transactionDao.findAllToAccountAndBetween(accountId, start, end)
        return CardMovements.from(accountId, outgoing + incoming) { it.atZone(zone).toLocalDate() }
    }
}

/** Maps transactions of the card's account to [CardMovement]s. Planned (undated) ones are ignored. */
object CardMovements {
    fun from(
        accountId: UUID,
        transactions: List<TransactionEntity>,
        toLocalDate: (Instant) -> LocalDate,
    ): List<CardMovement> = transactions.distinctBy { it.id }.mapNotNull { trn ->
        val date = trn.dateTime?.let(toLocalDate) ?: return@mapNotNull null
        val isFrom = trn.accountId == accountId
        val isTo = trn.toAccountId == accountId
        when {
            trn.type == TransactionType.EXPENSE && isFrom -> CardMovement.Kind.SPEND to trn.amount
            trn.type == TransactionType.INCOME && isFrom -> CardMovement.Kind.PAYMENT to trn.amount
            trn.type == TransactionType.TRANSFER && isFrom && isTo -> null
            trn.type == TransactionType.TRANSFER && isFrom -> CardMovement.Kind.SPEND to trn.amount
            trn.type == TransactionType.TRANSFER && isTo -> CardMovement.Kind.PAYMENT to (trn.toAmount ?: trn.amount)
            else -> null
        }?.let { (kind, amount) ->
            CardMovement(date = date, amount = BigDecimal.valueOf(amount).abs(), kind = kind)
        }
    }
}

fun CreditCardEntity.toTerms(hasLinkedAccount: Boolean = accountId != null): CardTerms = CardTerms(
    creditLimit = BigDecimal.valueOf(creditLimit),
    safeSpendCap = safeSpendCap?.let(BigDecimal::valueOf),
    statementBalance = BigDecimal.valueOf(statementBalance),
    statementDate = statementEpochDay?.let(LocalDate::ofEpochDay),
    statementDay = statementDay,
    dueDay = dueDay,
    hasLinkedAccount = hasLinkedAccount,
)
