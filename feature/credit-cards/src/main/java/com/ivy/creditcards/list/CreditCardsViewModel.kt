package com.ivy.creditcards.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.creditcards.edit.AccountOptionUi
import com.ivy.creditcards.edit.EditCreditCardViewModel
import com.ivy.creditcards.reminder.CreditCardReminderScheduler
import com.ivy.creditcards.short
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.entity.CreditCardEntity
import com.ivy.data.model.AccountId
import com.ivy.data.model.CreditCardId
import com.ivy.data.repository.CreditCardRepository
import com.ivy.domain.usecase.creditcard.BillPayment
import com.ivy.domain.usecase.creditcard.BillingCycle
import com.ivy.domain.usecase.creditcard.BillPaymentError
import com.ivy.domain.usecase.creditcard.CreditCardOverview
import com.ivy.domain.usecase.creditcard.CreditCardOverviewLoader
import com.ivy.domain.usecase.creditcard.CreditCardReminders
import com.ivy.domain.usecase.creditcard.PayCardBillUseCase
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.neo.NeoCardFace
import com.ivy.ui.neo.components.DeckCard
import com.ivy.ui.neo.components.NeoMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import javax.inject.Inject

/**
 * The Neo Cards screen: deck, statement, guardrail dial (safe cap / due day), reminder + nudge rockers and
 * slide-to-pay. Dial changes show immediately and are saved after a short pause; reminders are rescheduled
 * whenever a card changes.
 */
@HiltViewModel
@Suppress("TooManyFunctions")
class CreditCardsViewModel @Inject constructor(
    private val loader: CreditCardOverviewLoader,
    private val repository: CreditCardRepository,
    private val accountDao: AccountDao,
    private val payCardBill: PayCardBillUseCase,
    private val reminderScheduler: CreditCardReminderScheduler,
    private val dispatchers: DispatchersProvider,
    private val timeProvider: TimeProvider,
) : ComposeViewModel<CreditCardsState, CreditCardsEvent>() {

    private var loading by mutableStateOf(true)
    private var overviews by mutableStateOf<List<CreditCardOverview>>(emptyList())
    private var accounts by mutableStateOf<List<AccountOptionUi>>(emptyList())
    private var selectedIndex by mutableIntStateOf(0)
    private var guardrailTab by mutableIntStateOf(0)
    private var payFrom by mutableStateOf<AccountId?>(null)
    private var lastPayment by mutableStateOf<BillPayment?>(null)
    private var payError by mutableStateOf<BillPaymentError?>(null)

    /** Dial values not saved yet, shown right away. */
    private var pendingCap by mutableStateOf<Int?>(null)
    private var pendingDueDay by mutableStateOf<Int?>(null)
    private var pendingStatementDay by mutableStateOf<Int?>(null)
    private var saveJob: Job? = null

    /** Edits not written yet, composed so quick successive changes (cap, then due day) are all kept. */
    private var pendingChange: ((CreditCardEntity) -> CreditCardEntity)? = null
    private var pendingCardId: UUID? = null

    /** Set by the screen from its navigation argument (e.g. a due reminder). */
    var focusCardId by mutableStateOf<CreditCardId?>(null)

    @Composable
    override fun uiState(): CreditCardsState {
        // Runs every time the screen is shown, so returning from the editor reloads.
        LaunchedEffect(Unit) { load() }
        val selected = overviews.getOrNull(selectedIndex)
        val options = accounts.filter { it.id.value != selected?.card?.accountId }
        return CreditCardsState(
            loading = loading,
            deck = overviews.map(::toDeckCard).toImmutableList(),
            selectedIndex = selectedIndex,
            selected = selected?.let(::toSelectedUi),
            payFromOptions = options.toImmutableList(),
            payFrom = payFrom?.takeIf { id -> options.any { it.id == id } }
                ?: selected?.let { s -> options.firstOrNull { it.currency.equals(s.currency, ignoreCase = true) }?.id },
            guardrailTab = guardrailTab,
            lastPayment = lastPayment?.amount,
            payError = payError,
        )
    }

    override fun onEvent(event: CreditCardsEvent) {
        when (event) {
            CreditCardsEvent.Reload -> viewModelScope.launch { load() }
            is CreditCardsEvent.SelectCard -> selectCard(event.index)
            is CreditCardsEvent.SelectGuardrailTab -> guardrailTab = event.tab
            is CreditCardsEvent.SetCap -> {
                pendingCap = event.cap
                saveSelected(debounce = true) { it.copy(safeSpendCap = event.cap.toDouble()) }
            }
            is CreditCardsEvent.SetDueDay -> {
                pendingDueDay = event.day
                saveSelected(debounce = true) { it.copy(dueDay = event.day) }
            }
            is CreditCardsEvent.SetStatementDay -> {
                pendingStatementDay = event.day
                // A new statement day moves the whole billing cycle, so the statement the balance belongs to is
                // re-derived from it (same rule as the editor).
                saveSelected(debounce = true) {
                    it.copy(
                        statementDay = event.day,
                        statementEpochDay = BillingCycle.of(event.day, it.dueDay, timeProvider.localDateNow())
                            .lastStatementDate.toEpochDay(),
                    )
                }
            }
            is CreditCardsEvent.SetReminders -> saveSelected { it.copy(remindersEnabled = event.enabled) }
            is CreditCardsEvent.SetCapNudge -> saveSelected {
                it.copy(capNudgeAt = if (event.enabled) CreditCardReminders.DEFAULT_NUDGE_PERCENT else null)
            }
            is CreditCardsEvent.SelectPayFrom -> payFrom = event.account
            CreditCardsEvent.PayBill -> payBill()
            CreditCardsEvent.UndoPayment -> undoPayment()
        }
    }

    private suspend fun load() {
        loading = true
        val loaded = loader.loadAll()
        accounts = withContext(dispatchers.io) {
            accountDao.findAll().map { AccountOptionUi(AccountId(it.id), it.name, it.currency.orEmpty()) }
        }
        overviews = loaded
        focusCardId?.let { focus ->
            loaded.indexOfFirst { it.card.id == focus.value }.takeIf { it >= 0 }?.let { selectedIndex = it }
            focusCardId = null
        }
        selectedIndex = selectedIndex.coerceIn(0, (loaded.size - 1).coerceAtLeast(0))
        loading = false
    }

    private fun selectCard(index: Int) {
        if (index == selectedIndex) return
        flushPending()
        selectedIndex = index
        pendingCap = null
        pendingDueDay = null
        pendingStatementDay = null
        lastPayment = null
        payError = null
    }

    private fun saveSelected(debounce: Boolean = false, change: (CreditCardEntity) -> CreditCardEntity) {
        val card = overviews.getOrNull(selectedIndex)?.card ?: return
        val previous = pendingChange
        pendingChange = if (previous == null) change else { entity -> change(previous(entity)) }
        pendingCardId = card.id
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            if (debounce) delay(SAVE_DEBOUNCE_MS)
            writePending()
        }
    }

    /** Writes pending edits now, e.g. before switching to another card. */
    private fun flushPending() {
        if (pendingChange == null) return
        saveJob?.cancel()
        saveJob = viewModelScope.launch { writePending() }
    }

    private suspend fun writePending() {
        val change = pendingChange ?: return
        val cardId = pendingCardId ?: return
        pendingChange = null
        pendingCardId = null
        repository.findById(cardId)?.let { repository.save(change(it)) }
        reminderScheduler.reschedule(cardId)
        load()
        pendingCap = null
        pendingDueDay = null
        pendingStatementDay = null
    }

    private fun payBill() {
        val card = overviews.getOrNull(selectedIndex)?.card ?: return
        viewModelScope.launch {
            payError = null
            when (val result = payCardBill.pay(card.id, uiPayFrom()?.value)) {
                is PayCardBillUseCase.Result.Paid -> lastPayment = result.payment
                is PayCardBillUseCase.Result.Failed -> payError = result.error
            }
            load()
        }
    }

    private fun undoPayment() {
        val payment = lastPayment ?: return
        viewModelScope.launch {
            payCardBill.undo(payment)
            lastPayment = null
            load()
        }
    }

    /** Same default as the UI shows: the chosen account, else the first one in the card's currency. */
    private fun uiPayFrom(): AccountId? {
        val selected = overviews.getOrNull(selectedIndex) ?: return null
        val options = accounts.filter { it.id.value != selected.card.accountId }
        return payFrom?.takeIf { id -> options.any { it.id == id } }
            ?: options.firstOrNull { it.currency.equals(selected.currency, ignoreCase = true) }?.id
    }

    private fun toDeckCard(overview: CreditCardOverview): DeckCard = DeckCard(
        name = overview.card.name,
        lastDigits = overview.card.lastDigits.orEmpty(),
        limit = NeoMath.currencySymbol(overview.currency) +
            NeoMath.splitAmount(BigDecimal.valueOf(overview.card.creditLimit), decimals = 0).whole,
        face = NeoCardFace.entries.firstOrNull { it.name == overview.card.face } ?: NeoCardFace.OBSIDIAN,
    )

    private fun toSelectedUi(overview: CreditCardOverview): SelectedCardUi {
        val status = overview.status
        val card = overview.card
        val limit = card.creditLimit.toInt()
        val (range, step) = capRange(limit)
        val cap = pendingCap ?: card.safeSpendCap?.toInt() ?: (limit * DEFAULT_CAP_PERCENT / PERCENT)
        val capValue = BigDecimal.valueOf(cap.toLong())
        val statementDay = pendingStatementDay ?: card.statementDay
        val statementCycle = if (pendingStatementDay != null || pendingDueDay != null) {
            BillingCycle.of(statementDay, pendingDueDay ?: card.dueDay, timeProvider.localDateNow())
        } else {
            status.cycle
        }
        val capLeft = capValue - status.currentCycleSpend
        val days = status.cycle.daysLeftInCycle + 1
        return SelectedCardUi(
            id = CreditCardId(card.id),
            name = card.name,
            currencyPrefix = NeoMath.currencySymbol(overview.currency),
            isLinked = overview.accountName != null,
            billed = status.billedRemaining,
            minDue = status.billedRemaining.multiply(MIN_DUE_RATE).setScale(0, RoundingMode.UP),
            daysUntilDue = status.cycle.daysUntilDue,
            isOverdue = status.isOverdue,
            dueDate = status.cycle.nextDueDate.short(),
            outstanding = status.totalOutstanding,
            unbilled = status.unbilled,
            available = status.availableCredit,
            limitFraction = status.limitUtilizationPercent?.let { it / PERCENT.toFloat() },
            cycleSpend = status.currentCycleSpend,
            cap = NeoMath.snap(cap, range, step),
            capRange = range,
            capStep = step,
            hasCap = card.safeSpendCap != null || pendingCap != null,
            capLeft = capLeft,
            perDay = if (capLeft.signum() > 0) {
                capLeft.divide(BigDecimal.valueOf(days), 0, RoundingMode.DOWN)
            } else {
                BigDecimal.ZERO
            },
            daysLeftInCycle = days,
            dueDay = pendingDueDay ?: card.dueDay,
            statementDay = statementDay,
            statementDateLabel = statementCycle.lastStatementDate.short(),
            remindersEnabled = card.remindersEnabled,
            remindDaysBefore = card.remindDaysBefore,
            nudgeEnabled = card.capNudgeAt != null,
            nudgePercent = card.capNudgeAt ?: CreditCardReminders.DEFAULT_NUDGE_PERCENT,
            statementToUpdate = status.cycle.lastStatementDate.short().takeIf { status.needsStatementUpdate },
        )
    }

    companion object {
        private const val SAVE_DEBOUNCE_MS = 400L
        private const val PERCENT = 100
        private const val DEFAULT_CAP_PERCENT = 30
        private val MIN_DUE_RATE = BigDecimal("0.05")
        private const val CAP_FLOOR = 10_000
        private const val CAP_STEP = 1_000

        /**
         * Safe-cap dial: 10,000 up to the limit in steps of 1,000 (DESIGN.md: 10,000–1,00,000). Small limits
         * fall back to ~100 steps of 1/2/5×10ⁿ from 0.
         */
        internal fun capRange(limit: Int): Pair<IntRange, Int> =
            if (limit >= CAP_FLOOR * 2) {
                val top = (limit + CAP_STEP - 1) / CAP_STEP * CAP_STEP
                CAP_FLOOR..top to CAP_STEP
            } else {
                val step = EditCreditCardViewModel.capStep(limit.coerceAtLeast(1))
                0..limit.coerceAtLeast(step) to step
            }
    }
}
