package com.ivy.domain.usecase.creditcard

import com.ivy.base.model.TransactionType
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.db.entity.CreditCardEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.CreditCardRepository
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject

/** What a bill payment did, so it can be undone. */
sealed interface BillPayment {
    val amount: BigDecimal

    /** Linked card: a transfer from the paying account into the card account. */
    data class Transfer(override val amount: BigDecimal, val transaction: TransactionId) : BillPayment

    /** Standalone card: the entered statement balance was set to 0 (no transaction to book it on). */
    data class StatementCleared(override val amount: BigDecimal, val previous: CreditCardEntity) : BillPayment
}

enum class BillPaymentError { NOTHING_DUE, CARD_NOT_FOUND, NO_SOURCE_ACCOUNT, SAME_ACCOUNT, CURRENCY_MISMATCH }

/**
 * "Slide to pay ₹X bill": pays the card's billed dues ([CreditCardStatus.billedRemaining]).
 * - Linked card: a TRANSFER of that amount from [pay] `fromAccountId` to the card's account, so the card's
 *   status updates through its normal payment rules. Both accounts must have the same currency — no exchange
 *   rate is guessed.
 * - Standalone card: clears its entered statement balance.
 * Posts [DataWriteEvent.AllDataChange] so balances refresh. [undo] reverts exactly what was done.
 */
class PayCardBillUseCase @Inject constructor(
    private val overviewLoader: CreditCardOverviewLoader,
    private val creditCardRepository: CreditCardRepository,
    private val accountDao: AccountDao,
    private val settingsDao: SettingsDao,
    private val writeTransactionDao: WriteTransactionDao,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) {
    @Suppress("ReturnCount") // one early return per refusal reason
    suspend fun pay(cardId: UUID, fromAccountId: UUID?): Result {
        val overview = overviewLoader.load(cardId) ?: return Result.Failed(BillPaymentError.CARD_NOT_FOUND)
        val amount = overview.status.billedRemaining
        if (amount.signum() <= 0) return Result.Failed(BillPaymentError.NOTHING_DUE)
        val card = overview.card
        val cardAccountId = card.accountId?.takeIf { overview.accountName != null }
            ?: return clearStatement(card, amount)
        val from = fromAccountId?.let { withContext(dispatchers.io) { accountDao.findById(it) } }
            ?: return Result.Failed(BillPaymentError.NO_SOURCE_ACCOUNT)
        if (from.id == cardAccountId) return Result.Failed(BillPaymentError.SAME_ACCOUNT)
        val baseCurrency = withContext(dispatchers.io) { settingsDao.findFirstOrNull()?.currency.orEmpty() }
        val fromCurrency = from.currency?.takeIf { it.isNotBlank() } ?: baseCurrency
        if (!fromCurrency.equals(overview.currency, ignoreCase = true)) {
            return Result.Failed(BillPaymentError.CURRENCY_MISMATCH)
        }
        val transaction = TransactionEntity(
            accountId = from.id,
            type = TransactionType.TRANSFER,
            amount = amount.toDouble(),
            toAccountId = cardAccountId,
            toAmount = amount.toDouble(),
            title = "${card.name} bill",
            dateTime = timeProvider.utcNow(),
        )
        withContext(dispatchers.io) { writeTransactionDao.save(transaction) }
        dataObserver.post(DataWriteEvent.AllDataChange)
        return Result.Paid(BillPayment.Transfer(amount, TransactionId(transaction.id)))
    }

    suspend fun undo(payment: BillPayment) {
        when (payment) {
            is BillPayment.Transfer -> withContext(
                dispatchers.io
            ) { writeTransactionDao.deleteById(payment.transaction.value) }
            is BillPayment.StatementCleared -> creditCardRepository.save(payment.previous)
        }
        dataObserver.post(DataWriteEvent.AllDataChange)
    }

    private suspend fun clearStatement(card: CreditCardEntity, amount: BigDecimal): Result {
        creditCardRepository.save(card.copy(statementBalance = 0.0))
        dataObserver.post(DataWriteEvent.AllDataChange)
        return Result.Paid(BillPayment.StatementCleared(amount, previous = card))
    }

    sealed interface Result {
        data class Paid(val payment: BillPayment) : Result
        data class Failed(val error: BillPaymentError) : Result
    }
}
