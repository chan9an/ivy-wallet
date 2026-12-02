package com.ivy.legacy.ui.component.transaction

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.model.TransactionType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.MoneyFlow
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoDateHeader
import com.ivy.ui.neo.components.NeoEmptyState
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoSectionToggle
import com.ivy.ui.neo.components.NeoTransactionRow
import com.ivy.ui.neo.components.NeoTransactionRowUi
import com.ivy.ui.neo.components.TransactionSelection
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Neo-Hardware version of [transactions]: overdue / upcoming planned payments (with Pay·Get / Skip) and the
 * history with day dividers, as tinted rows. Same inputs and callbacks as the legacy list, so screens can swap
 * one for the other without touching their ViewModels. Tapping a row opens the transaction.
 */
@Suppress("LongParameterList")
fun LazyListScope.neoTransactions(
    baseData: AppBaseData,
    upcoming: LegacyDueSection,
    setUpcomingExpanded: (Boolean) -> Unit,
    overdue: LegacyDueSection,
    setOverdueExpanded: (Boolean) -> Unit,
    history: List<TransactionHistoryItem>,
    onPayOrGet: (Transaction) -> Unit,
    onSkipTransaction: (Transaction) -> Unit,
    onSkipAllTransactions: (List<Transaction>) -> Unit,
    emptyStateTitle: String,
    emptyStateText: String,
    horizontalPadding: Dp = NeoSpace.Screen,
    selection: TransactionSelection? = null,
    filter: TransactionListFilter = TransactionListFilter(),
) {
    val shownHistory = filter.apply(history)
    val rowModifier = Modifier.padding(horizontal = horizontalPadding, vertical = NeoSpace.X1)
    if (overdue.trns.isNotEmpty()) {
        item(key = "neo_overdue_header") {
            NeoSectionToggle(
                title = stringResource(R.string.neo_overdue),
                count = overdue.trns.size,
                expanded = overdue.expanded,
                onToggle = { setOverdueExpanded(!overdue.expanded) },
                modifier = Modifier.padding(horizontal = horizontalPadding),
            ) {
                NeoChipButton(
                    text = stringResource(R.string.neo_skip_all),
                    onClick = { onSkipAllTransactions(overdue.trns) },
                    haptic = HapticKind.WARNING,
                )
            }
        }
        if (overdue.expanded) {
            dueItems("neo_overdue_", overdue.trns, baseData, rowModifier, onPayOrGet, onSkipTransaction)
        }
    }
    if (upcoming.trns.isNotEmpty()) {
        item(key = "neo_upcoming_header") {
            NeoSectionToggle(
                title = stringResource(R.string.neo_upcoming),
                count = upcoming.trns.size,
                expanded = upcoming.expanded,
                onToggle = { setUpcomingExpanded(!upcoming.expanded) },
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
        }
        if (upcoming.expanded) {
            dueItems("neo_upcoming_", upcoming.trns, baseData, rowModifier, onPayOrGet, onSkipTransaction)
        }
    }
    if (shownHistory.isEmpty() && upcoming.trns.isEmpty() && overdue.trns.isEmpty()) {
        item(key = "neo_empty") {
            NeoEmptyState(
                title = emptyStateTitle,
                text = emptyStateText,
                modifier = Modifier.padding(horizontal = horizontalPadding, vertical = NeoSpace.X4),
            )
        }
        return
    }
    items(
        items = shownHistory,
        key = {
            when (it) {
                is Transaction -> "neo_trn_${it.id}"
                is TransactionHistoryDateDivider -> "neo_day_${it.date}"
                else -> "neo_unknown_${it.hashCode()}"
            }
        },
    ) { item ->
        when (item) {
            is Transaction -> {
                val nav = navigation()
                val key = item.id.toString()
                NeoTransactionRow(
                    row = item.toRowUi(baseData),
                    onClick = {
                        if (selection?.active == true) {
                            selection.toggle(key)
                        } else {
                            nav.navigateTo(EditTransactionScreen(item.id, item.type))
                        }
                    },
                    modifier = rowModifier,
                    onLongClick = selection?.let { { it.begin(key) } },
                    selectionMode = selection?.active == true,
                    selected = selection?.isSelected(key) == true,
                )
            }

            is TransactionHistoryDateDivider -> NeoDateHeader(
                label = dayLabel(item.date),
                // a filtered list can't show the day's real net: hide it instead of showing a wrong one
                net = if (filter.isActive) null else (item.income - item.expenses).toBigDecimal(),
                currencyPrefix = NeoMath.currencySymbol(baseData.baseCurrency),
                modifier = Modifier.padding(horizontal = horizontalPadding),
            )
        }
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.dueItems(
    keyPrefix: String,
    transactions: List<Transaction>,
    baseData: AppBaseData,
    rowModifier: Modifier,
    onPayOrGet: (Transaction) -> Unit,
    onSkipTransaction: (Transaction) -> Unit,
) {
    items(transactions, key = { keyPrefix + it.id }) { trn ->
        val nav = navigation()
        NeoTransactionRow(
            row = trn.toRowUi(baseData),
            onClick = { nav.navigateTo(EditTransactionScreen(trn.id, trn.type)) },
            modifier = rowModifier,
            actions = {
                NeoChipButton(
                    text = stringResource(
                        if (trn.type == TransactionType.INCOME) R.string.neo_get else R.string.neo_pay
                    ),
                    onClick = { onPayOrGet(trn) },
                    haptic = HapticKind.SUCCESS,
                )
                NeoChipButton(text = stringResource(R.string.neo_skip), onClick = { onSkipTransaction(trn) })
            },
        )
    }
}

@Composable
private fun Transaction.toRowUi(baseData: AppBaseData): NeoTransactionRowUi {
    val account = baseData.accounts.firstOrNull { it.id == accountId }
    val category = baseData.categories.firstOrNull { it.id.value == categoryId }?.name?.value
    val currency = account?.currency?.takeIf { it.isNotBlank() } ?: baseData.baseCurrency
    val due = dueDate?.takeIf { dateTime == null }?.let {
        with(LocalTimeConverter.current) { it.toLocalDateTime().toLocalDate() }
    }
    val transferTitle = stringResource(R.string.neo_transfer_title)
    val title = title?.takeIf { it.isNotBlank() }
        ?: if (type == TransactionType.TRANSFER) transferTitle else category ?: account?.name.orEmpty()
    // The account is its own pill on the row (see accountLabel), so the subtitle only has the rest.
    val subtitle = if (type == TransactionType.TRANSFER) {
        val to = baseData.accounts.firstOrNull { it.id == toAccountId }?.name.orEmpty()
        "→ $to"
    } else {
        category?.takeIf { it != title }.orEmpty()
    }
    val dueLabel = due?.let { stringResource(R.string.neo_due_on, it.format(ShortDate)) }
    return NeoTransactionRowUi(
        key = id.toString(),
        title = title,
        subtitle = dueLabel?.let { "$it · $subtitle" } ?: subtitle,
        amount = amount.abs(),
        currencyPrefix = NeoMath.currencySymbol(currency),
        accountLabel = account?.name?.takeIf { it.isNotBlank() },
        flow = when (type) {
            TransactionType.INCOME -> MoneyFlow.IN
            TransactionType.EXPENSE -> MoneyFlow.OUT
            TransactionType.TRANSFER -> MoneyFlow.NEUTRAL
        },
    )
}

@Composable
private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.neo_today)
        today.minusDays(1) -> stringResource(R.string.neo_yesterday)
        else -> date.format(DayDate)
    }
}

private val ShortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
private val DayDate: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE · d MMM", Locale.getDefault())
