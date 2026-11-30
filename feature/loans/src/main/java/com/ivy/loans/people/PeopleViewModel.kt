package com.ivy.loans.people

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.model.LoanRecordType
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.domain.usecase.aiimport.LoanWithRecords
import com.ivy.domain.usecase.loan.PeopleLedger
import com.ivy.domain.usecase.loan.PeopleSummary
import com.ivy.domain.usecase.loan.PersonLedger
import com.ivy.domain.usecase.loan.PersonLoan
import com.ivy.legacy.utils.format
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.neo.components.NeoMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject

/**
 * Loans grouped by person. All numbers come from [PeopleLedger]/[com.ivy.domain.usecase.loan.LoanBalance],
 * the same math the Loans screen uses. Opening a loan (to record a repayment or settle up) is done by
 * navigating to `LoanDetailsScreen`.
 */
@HiltViewModel
class PeopleViewModel @Inject constructor(
    private val loanDao: LoanDao,
    private val loanRecordDao: LoanRecordDao,
    private val settingsDao: SettingsDao,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
    private val settler: PersonSettler,
) : ComposeViewModel<PeopleState, PeopleEvent>() {

    private var loading by mutableStateOf(true)
    private var currency by mutableStateOf("")
    private var summary by mutableStateOf<PeopleSummary?>(null)
    private var showSettled by mutableStateOf(false)
    private var expanded by mutableStateOf<Set<String>>(emptySet())
    private var lastSettlement by mutableStateOf<Settlement?>(null)

    private class Settlement(val key: String, val name: String, val recordIds: List<UUID>)

    @Composable
    override fun uiState(): PeopleState {
        // Runs every time the screen is shown, so returning from a loan reloads the balances.
        LaunchedEffect(Unit) { load() }

        val current = summary
        val all = current?.people.orEmpty()
        val justSettledKey = lastSettlement?.key
        val visible = all.filter { showSettled || !it.isSettled || it.key == justSettledKey }
        return PeopleState(
            loading = loading,
            currency = currency,
            owedToYou = money(current?.totalOwedToYou ?: BigDecimal.ZERO),
            youOwe = money(current?.totalYouOwe ?: BigDecimal.ZERO),
            people = visible.map(::toPersonUi).toImmutableList(),
            showSettled = showSettled,
            settledCount = all.count { it.isSettled },
            totalPeople = all.size,
            currencyPrefix = NeoMath.currencySymbol(currency),
            owedToYouAmount = current?.totalOwedToYou ?: BigDecimal.ZERO,
            youOweAmount = current?.totalYouOwe ?: BigDecimal.ZERO,
            netAmount = (current?.totalOwedToYou ?: BigDecimal.ZERO) - (current?.totalYouOwe ?: BigDecimal.ZERO),
            justSettled = lastSettlement?.let { JustSettledUi(it.key, it.name) },
        )
    }

    override fun onEvent(event: PeopleEvent) {
        when (event) {
            PeopleEvent.ToggleShowSettled -> showSettled = !showSettled
            is PeopleEvent.TogglePerson -> expanded = if (event.key in expanded) {
                expanded - event.key
            } else {
                expanded + event.key
            }

            is PeopleEvent.SettlePerson -> settle(event.key)
            PeopleEvent.UndoSettle -> undoSettle()
        }
    }

    private fun settle(key: String) {
        val person = summary?.people?.firstOrNull { it.key == key } ?: return
        viewModelScope.launch {
            val ids = withContext(dispatchers.io) { settler.settle(person.loans, note = SETTLE_NOTE) }
            lastSettlement = Settlement(person.key, person.name, ids)
            load()
        }
    }

    private fun undoSettle() {
        val settlement = lastSettlement ?: return
        viewModelScope.launch {
            withContext(dispatchers.io) { settler.undo(settlement.recordIds) }
            lastSettlement = null
            load()
        }
    }

    private suspend fun load() {
        loading = true
        val (code, loaded) = withContext(dispatchers.io) {
            val recordsByLoan = loanRecordDao.findAll().groupBy { it.loanId }
            val loans = loanDao.findAll().map { LoanWithRecords(it, recordsByLoan[it.id].orEmpty()) }
            settingsDao.findFirst().currency to loans
        }
        currency = code
        summary = PeopleLedger.group(loaded)
        loading = false
    }

    private fun toPersonUi(person: PersonLedger): PersonUi = PersonUi(
        key = person.key,
        name = person.name,
        status = when {
            person.isSettled -> PersonStatus.SETTLED
            person.net.signum() > 0 -> PersonStatus.OWES_YOU
            else -> PersonStatus.YOU_OWE
        },
        amount = if (person.isSettled) "" else money(person.net.abs()),
        expanded = person.key in expanded,
        loans = person.loans.map(::toLoanUi).toImmutableList(),
        netAmount = person.net.abs(),
        total = person.loans.sumOf { it.balance.total },
        paid = person.loans.sumOf { it.balance.paid },
        remaining = person.loans.sumOf { it.balance.remaining },
        repaidFraction = person.loans.sumOf { it.balance.total }.let { total ->
            if (total.signum() == 0) 0f else (person.loans.sumOf { it.balance.paid }.toFloat() / total.toFloat())
        },
    )

    private fun toLoanUi(personLoan: PersonLoan): PersonLoanUi {
        val loan = personLoan.loan
        val zone = timeProvider.getZoneId()
        val initial = loan.dateTime to HistoryEntryUi(
            dateTime = loan.dateTime.formatted(),
            note = loan.note?.takeIf { it.isNotBlank() },
            amount = money(BigDecimal.valueOf(loan.amount)),
            isIncrease = true,
            isInterest = false,
        )
        val records = personLoan.records.map { record ->
            val time = LocalDateTime.ofInstant(record.dateTime, zone)
            time to record.toEntry(time)
        }
        return PersonLoanUi(
            loanId = loan.id,
            type = loan.type,
            note = loan.note?.takeIf { it.isNotBlank() },
            remaining = money(personLoan.balance.remaining),
            total = money(personLoan.balance.total),
            paid = money(personLoan.balance.paid),
            settled = personLoan.balance.isSettled,
            history = (records + initial)
                .sortedByDescending { (time, _) -> time ?: LocalDateTime.MIN }
                .map { (_, entry) -> entry }
                .toImmutableList(),
        )
    }

    private fun LoanRecordEntity.toEntry(time: LocalDateTime): HistoryEntryUi = HistoryEntryUi(
        dateTime = time.formatted(),
        note = note?.takeIf { it.isNotBlank() },
        amount = money(BigDecimal.valueOf(convertedAmount ?: amount)),
        isIncrease = loanRecordType == LoanRecordType.INCREASE,
        isInterest = interest,
    )

    private fun LocalDateTime?.formatted(): String = this?.format(DATE_TIME_FORMAT).orEmpty()

    private fun money(value: BigDecimal): String = "${value.toDouble().format(currency)} $currency".trim()

    private companion object {
        val DATE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
        const val SETTLE_NOTE = "Settled up"
    }
}
