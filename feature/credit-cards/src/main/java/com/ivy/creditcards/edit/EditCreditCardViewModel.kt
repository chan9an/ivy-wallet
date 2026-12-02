package com.ivy.creditcards.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import arrow.core.raise.either
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.creditcards.reminder.CreditCardReminderScheduler
import com.ivy.creditcards.short
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.CreditCardDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.CreditCardEntity
import com.ivy.data.model.AccountId
import com.ivy.data.model.Account
import com.ivy.data.model.CreditCardId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CreditCardRepository
import com.ivy.domain.usecase.creditcard.BillingCycle
import com.ivy.domain.usecase.creditcard.CreditCardNetwork
import com.ivy.domain.usecase.creditcard.CreditCardReminders
import com.ivy.ui.neo.NeoCardFace
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
@Suppress("TooManyFunctions")
class EditCreditCardViewModel @Inject constructor(
    private val creditCardDao: CreditCardDao,
    private val repository: CreditCardRepository,
    private val accountRepository: AccountRepository,
    private val accountDao: AccountDao,
    private val settingsDao: SettingsDao,
    private val reminderScheduler: CreditCardReminderScheduler,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) : ComposeViewModel<EditCreditCardState, EditCreditCardEvent>() {

    private var startedFor: CreditCardId? = null
    private var started = false
    private var existing: CreditCardEntity? = null
    private var baseCurrency = ""

    private var loading by mutableStateOf(true)
    private var accounts by mutableStateOf<List<AccountOptionUi>>(emptyList())
    private var name by mutableStateOf("")
    private var network by mutableStateOf(CreditCardNetwork.VISA)
    private var accountId by mutableStateOf<AccountId?>(null)
    private var limitText by mutableStateOf("")
    private var capEnabled by mutableStateOf(false)
    private var cap by mutableIntStateOf(0)
    private var statementBalanceText by mutableStateOf("")
    private var statementDay by mutableIntStateOf(1)
    private var dueDay by mutableIntStateOf(DEFAULT_DUE_DAY)
    private var remindersEnabled by mutableStateOf(true)
    private var lastDigits by mutableStateOf("")
    private var face by mutableStateOf(NeoCardFace.OBSIDIAN)
    private var remindDaysBefore by mutableIntStateOf(CreditCardReminders.DEFAULT_DAYS_BEFORE)
    private var errors by mutableStateOf<List<EditCreditCardError>>(emptyList())
    private var showDeleteConfirm by mutableStateOf(false)
    private var done by mutableStateOf(false)

    @Composable
    override fun uiState(): EditCreditCardState {
        val capMax = limitWholeUnits()
        return EditCreditCardState(
            loading = loading,
            isNew = existing == null,
            name = name,
            network = network,
            accounts = accounts.toImmutableList(),
            accountId = accountId,
            currency = currency(),
            limitText = limitText,
            capEnabled = capEnabled,
            cap = cap.coerceIn(0, capMax),
            capMax = capMax,
            capStep = capStep(capMax),
            statementBalanceText = statementBalanceText,
            statementDateLabel = statementDate().short(),
            statementDay = statementDay,
            dueDay = dueDay,
            remindersEnabled = remindersEnabled,
            lastDigits = lastDigits,
            face = face,
            remindDaysBefore = remindDaysBefore,
            errors = errors.toImmutableList(),
            showDeleteConfirm = showDeleteConfirm,
            done = done,
        )
    }

    /** Loads the card once per [cardId] (null = new card). */
    fun start(cardId: CreditCardId?) {
        // `done` means the last editing session ended: a reused ViewModel must start from a clean slate, otherwise
        // the screen would close again right away (or show the previous card's fields).
        if (started && startedFor == cardId && !done) return
        started = true
        startedFor = cardId
        resetForm()
        viewModelScope.launch {
            loading = true
            val (card, accountOptions, base) = withContext(dispatchers.io) {
                Triple(
                    cardId?.let { creditCardDao.findById(it.value) },
                    accountDao.findAll().map { AccountOptionUi(AccountId(it.id), it.name, it.currency.orEmpty()) },
                    settingsDao.findFirstOrNull()?.currency.orEmpty(),
                )
            }
            accounts = accountOptions
            baseCurrency = base
            card?.let(::fill)
            loading = false
        }
    }

    private fun resetForm() {
        done = false
        existing = null
        name = ""
        network = CreditCardNetwork.VISA
        accountId = null
        limitText = ""
        capEnabled = false
        cap = 0
        statementBalanceText = ""
        statementDay = 1
        dueDay = DEFAULT_DUE_DAY
        remindersEnabled = true
        lastDigits = ""
        face = NeoCardFace.OBSIDIAN
        remindDaysBefore = CreditCardReminders.DEFAULT_DAYS_BEFORE
        errors = emptyList()
        showDeleteConfirm = false
    }

    private fun fill(card: CreditCardEntity) {
        existing = card
        name = card.name
        network = CreditCardNetwork.fromCode(card.network)
        accountId = card.accountId?.let(::AccountId)
        limitText = plain(card.creditLimit)
        capEnabled = card.safeSpendCap != null
        cap = card.safeSpendCap?.toInt() ?: 0
        statementBalanceText = plain(card.statementBalance)
        statementDay = card.statementDay
        dueDay = card.dueDay
        remindersEnabled = card.remindersEnabled
        lastDigits = card.lastDigits.orEmpty()
        face = NeoCardFace.entries.firstOrNull { it.name == card.face } ?: NeoCardFace.OBSIDIAN
        remindDaysBefore = card.remindDaysBefore
    }

    override fun onEvent(event: EditCreditCardEvent) {
        when (event) {
            is EditCreditCardEvent.NameChanged -> name = event.name
            is EditCreditCardEvent.NetworkChanged -> network = event.network
            is EditCreditCardEvent.AccountChanged -> accountId = event.accountId
            is EditCreditCardEvent.LimitChanged -> onLimitChanged(event.text)
            is EditCreditCardEvent.CapEnabledChanged -> onCapEnabled(event.enabled)
            is EditCreditCardEvent.CapChanged -> cap = event.cap.coerceIn(0, limitWholeUnits())
            is EditCreditCardEvent.StatementBalanceChanged -> statementBalanceText = event.text
            is EditCreditCardEvent.StatementDayChanged -> statementDay = event.day.coerceIn(DAY_RANGE)
            is EditCreditCardEvent.DueDayChanged -> dueDay = event.day.coerceIn(DAY_RANGE)
            is EditCreditCardEvent.RemindersChanged -> remindersEnabled = event.enabled
            is EditCreditCardEvent.LastDigitsChanged -> lastDigits = event.digits.filter { it.isDigit() }.take(DIGITS)
            is EditCreditCardEvent.FaceChanged -> face = event.face
            is EditCreditCardEvent.RemindDaysBeforeChanged ->
                remindDaysBefore = event.days.coerceIn(0, CreditCardReminders.MAX_DAYS_BEFORE)
            is EditCreditCardEvent.ShowDeleteConfirm -> showDeleteConfirm = event.show
            EditCreditCardEvent.Save -> save()
            EditCreditCardEvent.Delete -> delete()
        }
        if (errors.isNotEmpty() && event !is EditCreditCardEvent.Save) errors = validate().second
    }

    private fun onLimitChanged(text: String) {
        limitText = text
        cap = cap.coerceIn(0, limitWholeUnits())
    }

    private fun onCapEnabled(enabled: Boolean) {
        capEnabled = enabled
        // Start at a common rule of thumb: 30% utilization.
        if (enabled && cap == 0) {
            val max = limitWholeUnits()
            cap = (max * DEFAULT_CAP_PERCENT / PERCENT / capStep(max)) * capStep(max)
        }
    }

    private fun save() {
        val (parsed, problems) = validate()
        errors = problems
        if (parsed == null) return
        viewModelScope.launch {
            val card = withContext(dispatchers.io) {
                val order = existing?.orderNum ?: ((creditCardDao.findMaxOrderNum() ?: -1.0) + 1)
                // Every card is backed by an account, so it can be picked as "Paid by" when adding an expense.
                val linkedAccountId = accountId?.value ?: createBackingAccount()?.value
                val entity = CreditCardEntity(
                    name = name.trim(),
                    network = network.name,
                    accountId = linkedAccountId,
                    currency = existing?.currency,
                    creditLimit = parsed.limit.toDouble(),
                    safeSpendCap = if (capEnabled) cap.toDouble() else null,
                    statementBalance = parsed.statementBalance.toDouble(),
                    statementEpochDay = statementDate().toEpochDay(),
                    statementDay = statementDay,
                    dueDay = dueDay,
                    remindersEnabled = remindersEnabled,
                    color = existing?.color ?: 0,
                    orderNum = order,
                    lastDigits = lastDigits.takeIf { it.isNotEmpty() },
                    face = face.name,
                    remindDaysBefore = remindDaysBefore,
                    capNudgeAt = existing?.capNudgeAt,
                    id = existing?.id ?: UUID.randomUUID(),
                )
                repository.save(entity)
                entity
            }
            reminderScheduler.reschedule(card.id)
            done = true
        }
    }

    private fun delete() {
        val card = existing ?: return
        viewModelScope.launch {
            repository.delete(card.id)
            reminderScheduler.cancel(card.id)
            showDeleteConfirm = false
            done = true
        }
    }

    /**
     * A card without an account can't hold expenses, so a card saved with "no account" gets its own one (named
     * like the card, in the card's currency, counted in the balance as a negative while money is owed).
     */
    private suspend fun createBackingAccount(): AccountId? {
        val account = either {
            Account(
                id = AccountId(UUID.randomUUID()),
                name = NotBlankTrimmedString.from(name.trim()).bind(),
                asset = AssetCode.from(currency().ifBlank { baseCurrency }).bind(),
                color = ColorInt(CARD_ACCOUNT_COLOR),
                icon = null,
                includeInBalance = true,
                orderNum = accountRepository.findMaxOrderNum() + 1,
            )
        }.getOrNull() ?: return null
        accountRepository.save(account)
        return account.id
    }

    private data class Parsed(val limit: BigDecimal, val statementBalance: BigDecimal)

    private fun validate(): Pair<Parsed?, List<EditCreditCardError>> {
        val problems = mutableListOf<EditCreditCardError>()
        if (name.isBlank()) problems += EditCreditCardError.NAME
        val limit = parseAmount(limitText)?.takeIf { it.signum() > 0 }
        if (limit == null) problems += EditCreditCardError.LIMIT
        val balance = if (statementBalanceText.isBlank()) BigDecimal.ZERO else parseAmount(statementBalanceText)
        if (balance == null) problems += EditCreditCardError.STATEMENT_BALANCE
        val parsed = if (problems.isEmpty() && limit != null && balance != null) Parsed(limit, balance) else null
        return parsed to problems
    }

    /**
     * The statement the entered balance belongs to. Unchanged balance and statement day on a linked card keep
     * their original statement (the app rolls it forward from transactions); anything else means the user is
     * entering the latest closed statement.
     */
    private fun statementDate(): LocalDate {
        val lastStatement = BillingCycle.of(statementDay, dueDay, timeProvider.localDateNow()).lastStatementDate
        val card = existing ?: return lastStatement
        val unchanged = card.accountId != null &&
            accountId?.value == card.accountId &&
            card.statementDay == statementDay &&
            parseAmount(statementBalanceText)?.compareTo(BigDecimal.valueOf(card.statementBalance)) == 0
        val stored = card.statementEpochDay?.let(LocalDate::ofEpochDay)
        return if (unchanged && stored != null && stored <= lastStatement) stored else lastStatement
    }

    private fun currency(): String =
        existing?.currency?.takeIf { it.isNotBlank() }
            ?: accounts.firstOrNull { it.id == accountId }?.currency?.takeIf { it.isNotBlank() }
            ?: baseCurrency

    private fun limitWholeUnits(): Int =
        parseAmount(limitText)?.takeIf { it.signum() > 0 }?.toInt()?.coerceAtMost(MAX_CAP) ?: 0

    companion object {
        private val DAY_RANGE = 1..31
        private const val DEFAULT_DUE_DAY = 20
        private const val DIGITS = 4
        private const val DEFAULT_CAP_PERCENT = 30
        private const val PERCENT = 100
        private const val MAX_CAP = 1_000_000_000
        private const val CARD_ACCOUNT_COLOR = 0xFF8A8C94.toInt()

        /** About 100 dial steps across the limit, rounded to 1/2/5 × 10ⁿ (e.g. 1,000 for a 1,00,000 limit). */
        internal fun capStep(max: Int): Int {
            val raw = (max / STEPS_ACROSS_LIMIT).coerceAtLeast(1)
            var magnitude = 1
            while (magnitude * MAGNITUDE_BASE <= raw) magnitude *= MAGNITUDE_BASE
            return NICE_MULTIPLIERS.map { it * magnitude }.first { it >= raw }
        }

        internal fun parseAmount(text: String): BigDecimal? =
            text.trim().replace(",", "").replace(" ", "").takeIf { it.isNotEmpty() }?.toBigDecimalOrNull()
                ?.takeIf { it.signum() >= 0 }

        private fun plain(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

        private const val STEPS_ACROSS_LIMIT = 100
        private const val MAGNITUDE_BASE = 10
        private val NICE_MULTIPLIERS = listOf(1, 2, 5, MAGNITUDE_BASE)
    }
}
