package com.ivy.reports

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.stringRes
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.api.LocalTimeConverter
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.transaction.TransactionSelectionBar
import com.ivy.legacy.ui.component.transaction.neoTransactions
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.ReportScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.openDockTab
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.NeoTheme
import com.ivy.ui.neo.components.DayMinorTicks
import com.ivy.ui.neo.components.DaySpacing
import com.ivy.ui.neo.components.DockTab
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.DotMatrixColumns
import com.ivy.ui.neo.components.HeroVeilSquares
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoEmptyState
import com.ivy.ui.neo.components.NeoIconButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.PillDock
import com.ivy.ui.neo.components.RockerSwitch
import com.ivy.ui.neo.components.SegmentedPill
import com.ivy.ui.neo.components.StepAmount
import com.ivy.ui.neo.components.VernierScrubber
import com.ivy.ui.neo.components.WeekMinorTicks
import com.ivy.ui.neo.components.WeekSpacing
import com.ivy.ui.neo.components.rememberTransactionSelection
import com.ivy.ui.neo.neoHeading
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.ui.theme.Green
import com.ivy.wallet.ui.theme.GreenDark
import com.ivy.wallet.ui.theme.GreenLight
import com.ivy.wallet.ui.theme.IvyDark
import com.ivy.wallet.ui.theme.Purple1Dark
import com.ivy.wallet.ui.theme.Red3Light
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.ReportScreen(
    screen: ReportScreen
) {
    val viewModel: ReportViewModel = viewModel()
    val state = viewModel.uiState()

    UI(
        state = state,
        onEventHandler = viewModel::onEvent
    )
}

/**
 * Neo-Hardware Reports: D/W switch, a dark readout for the selected day/week, dot-matrix spend columns and a
 * vernier scrubber that share one selected index, a 3-cell summary, category bars and the filtered
 * transactions. Everything comes from [ReportScreenState]; the ViewModel is unchanged.
 */
@Suppress("LongMethod")
@ExperimentalFoundationApi
@Composable
private fun BoxWithConstraintsScope.UI(
    state: ReportScreenState = ReportScreenState(),
    onEventHandler: (ReportScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val context = LocalContext.current
    val listState = rememberScrollPositionListState(key = "reports")
    val prefix = NeoMath.currencySymbol(state.baseCurrency)
    val selection = rememberTransactionSelection()
    var filterDrawerVisible by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            state = listState,
            contentPadding = PaddingValues(bottom = DockClearance),
        ) {
            item {
                NeoTopBar(
                    title = stringResource(R.string.reports),
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                ) {
                    NeoIconButton(
                        contentDescription = stringResource(R.string.export),
                        onClick = { onEventHandler(ReportScreenEvent.OnExport(context = context)) },
                        icon = R.drawable.ic_export_csv_no_padding,
                    )
                    NeoIconButton(
                        contentDescription = stringResource(R.string.reports_filter),
                        onClick = { filterDrawerVisible = true },
                        icon = R.drawable.ic_filter_xs,
                    )
                }
            }

            if (state.filter == null) {
                item {
                    NoFilterEmptyState(
                        setFilterOverlayVisible = {
                            onEventHandler(ReportScreenEvent.OnFilterOverlayVisible(filterOverlayVisible = it))
                        }
                    )
                }
            } else {
                item {
                    AccountChips(
                        allAccounts = state.allAccounts,
                        filter = state.filter,
                        onFilter = { onEventHandler(ReportScreenEvent.OnFilter(filter = it)) },
                        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                    )
                }
                item {
                    SpendExplorer(
                        transactions = state.transactions,
                        prefix = prefix,
                        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                    )
                }
                item {
                    Summary(
                        state = state,
                        prefix = prefix,
                        onIncomeClick = {
                            if (state.transactions.isNotEmpty()) {
                                nav.navigateTo(
                                    PieChartStatisticScreen(
                                        type = TransactionType.INCOME,
                                        transactions = state.transactions.toImmutableList(),
                                        accountList = state.accountIdFilters,
                                        treatTransfersAsIncomeExpense = state.treatTransfersAsIncExp
                                    )
                                )
                            }
                        },
                        onExpensesClick = {
                            if (state.transactions.isNotEmpty()) {
                                nav.navigateTo(
                                    PieChartStatisticScreen(
                                        type = TransactionType.EXPENSE,
                                        transactions = state.transactions.toImmutableList(),
                                        accountList = state.accountIdFilters,
                                        treatTransfersAsIncomeExpense = state.treatTransfersAsIncExp
                                    )
                                )
                            }
                        },
                        modifier = Modifier.padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X4),
                    )
                }
                if (state.showTransfersAsIncExpCheckbox) {
                    item {
                        Row(
                            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.transfers_as_income_expense),
                                style = Neo.type.bodyMedium.copy(color = Neo.colors.text),
                                modifier = Modifier.weight(1f),
                            )
                            RockerSwitch(
                                checked = state.treatTransfersAsIncExp,
                                onCheckedChange = {
                                    onEventHandler(
                                        ReportScreenEvent.OnTreatTransfersAsIncomeExpense(transfersAsIncomeExpense = it)
                                    )
                                },
                            )
                        }
                    }
                }
                item {
                    CategoryBars(
                        transactions = state.transactions,
                        categories = state.categories,
                        prefix = prefix,
                        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                    )
                }
                item {
                    AccountBreakdown(
                        transactions = state.transactions,
                        accounts = state.allAccounts,
                        prefix = prefix,
                        modifier = Modifier.padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X4),
                    )
                }
                neoTransactions(
                    baseData = AppBaseData(
                        baseCurrency = state.baseCurrency,
                        categories = state.categories,
                        accounts = state.allAccounts,
                    ),
                    upcoming = LegacyDueSection(
                        trns = state.upcomingTransactions,
                        stats = IncomeExpensePair(
                            income = state.upcomingIncome.toBigDecimal(),
                            expense = state.upcomingExpenses.toBigDecimal()
                        ),
                        expanded = state.upcomingExpanded
                    ),
                    setUpcomingExpanded = {
                        onEventHandler(ReportScreenEvent.OnUpcomingExpanded(upcomingExpanded = it))
                    },
                    overdue = LegacyDueSection(
                        trns = state.overdueTransactions,
                        stats = IncomeExpensePair(
                            income = state.overdueIncome.toBigDecimal(),
                            expense = state.overdueExpenses.toBigDecimal()
                        ),
                        expanded = state.overdueExpanded
                    ),
                    setOverdueExpanded = {
                        onEventHandler(ReportScreenEvent.OnOverdueExpanded(overdueExpanded = it))
                    },
                    history = state.history,
                    onPayOrGet = { onEventHandler(ReportScreenEvent.OnPayOrGetLegacy(transaction = it)) },
                    onSkipTransaction = { onEventHandler(ReportScreenEvent.SkipTransactionLegacy(transaction = it)) },
                    onSkipAllTransactions = {
                        onEventHandler(ReportScreenEvent.SkipTransactionsLegacy(transactions = it))
                    },
                    emptyStateTitle = stringRes(R.string.no_transactions),
                    emptyStateText = stringRes(R.string.no_transactions_for_your_filter),
                    selection = selection,
                )
            }
        }

        TransactionSelectionBar(selection = selection)

        NeoFilterDrawer(
            visible = filterDrawerVisible,
            filter = state.filter,
            allAccounts = state.allAccounts,
            categories = state.categories,
            onApply = {
                filterDrawerVisible = false
                onEventHandler(ReportScreenEvent.OnFilter(filter = it))
            },
            onAdvanced = {
                filterDrawerVisible = false
                onEventHandler(ReportScreenEvent.OnFilterOverlayVisible(filterOverlayVisible = true))
            },
            onClose = { filterDrawerVisible = false },
        )

        // The dock sits above everything else on this screen: a report that is still generating must never make
        // the tabs unreachable (the old full-screen overlay swallowed every tap, including the dock's).
        if (state.loading) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = NeoSpace.X2)
                    .zIndex(LoadingZ)
                    .background(Neo.colors.surface, NeoShapes.Pill)
                    .padding(horizontal = NeoSpace.X4, vertical = NeoSpace.X2),
            ) {
                NeoLabel(stringResource(R.string.generating_report), color = Neo.colors.text)
            }
        }

        PillDock(
            selected = DockTab.REPORTS,
            onSelect = { nav.openDockTab(it) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(DockZ),
        )
    }

    FilterOverlay(
        visible = state.filterOverlayVisible,
        baseCurrency = state.baseCurrency,
        accounts = state.allAccounts,
        categories = state.categories,
        filter = state.filter,
        allTags = state.allTags,
        onClose = {
            onEventHandler(ReportScreenEvent.OnFilterOverlayVisible(filterOverlayVisible = false))
        },
        onSetFilter = {
            onEventHandler(ReportScreenEvent.OnFilter(filter = it))
        },
        onTagSearch = {
            onEventHandler(ReportScreenEvent.OnTagSearch(data = it))
        }
    )
}

/** D/W switch, readout card, dot columns and vernier — all driven by one selected index. */
@Suppress("LongMethod")
@Composable
private fun SpendExplorer(
    transactions: ImmutableList<Transaction>,
    prefix: String,
    modifier: Modifier = Modifier,
) {
    val timeConverter = LocalTimeConverter.current
    var mode by rememberSaveable { mutableStateOf(BucketMode.DAY) }
    val buckets = remember(transactions, mode) {
        ReportBuckets.build(transactions, mode) { with(timeConverter) { it.toLocalDateTime().toLocalDate() } }
    }
    var position by rememberSaveable(mode, buckets.size) {
        mutableFloatStateOf((buckets.size - 1).coerceAtLeast(0).toFloat())
    }
    if (buckets.isEmpty()) return
    val selected = NeoMath.vernierSnap(position, buckets.size)
    val bucket = buckets[selected]
    val windowSize = if (mode == BucketMode.DAY) DayWindow else WeekWindow
    val windowStart = ReportBuckets.windowStart(selected, buckets.size, windowSize)
    val window = buckets.subList(windowStart, (windowStart + windowSize).coerceAtMost(buckets.size))
    val windowLabels = window.map { bucketLabel(it, mode) }
    val colors = Neo.colors

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
        SegmentedPill(
            options = persistentListOf(stringResource(R.string.reports_day), stringResource(R.string.reports_week)),
            selected = mode.ordinal,
            onSelect = { mode = BucketMode.entries[it] },
            modifier = Modifier.fillMaxWidth(),
        )

        // dark readout card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(NeoShapes.Hero)
                .background(colors.hero, NeoShapes.Hero)
                .border(NeoStroke.Hairline, colors.onDarkHairline, NeoShapes.Hero)
                .padding(NeoSpace.X5),
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X2),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeoLabel(bucketLabel(bucket, mode), color = colors.onDarkMuted, modifier = Modifier.weight(1f))
                ReadoutStep("‹", stringResource(R.string.reports_previous), enabled = selected > 0) {
                    position = (selected - 1).toFloat()
                }
                ReadoutStep("›", stringResource(R.string.reports_next), enabled = selected < buckets.size - 1) {
                    position = (selected + 1).toFloat()
                }
            }
            NeoLabel(stringResource(R.string.reports_spent), color = colors.onDarkMuted)
            StepAmount(
                amount = bucket.expense,
                size = Neo.type.title.fontSize,
                color = colors.onDarkText,
                decimalsColor = colors.onDarkMuted,
                prefix = prefix,
                veilSquares = HeroVeilSquares,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
                Column {
                    NeoLabel(stringResource(R.string.reports_balance_after), color = colors.onDarkMuted)
                    StepAmount(
                        amount = bucket.balanceAfter,
                        color = if (bucket.balanceAfter.signum() < 0) colors.onDarkOutflow else colors.onDarkInflow,
                        decimalsColor = colors.onDarkMuted,
                        prefix = prefix,
                        signed = true,
                    )
                }
                ReportBuckets.vsAverage(bucket, buckets)?.let { delta ->
                    Column {
                        NeoLabel(" ", color = colors.onDarkMuted)
                        Text(
                            text = stringResource(
                                R.string.reports_vs_average,
                                (if (delta > 0) "+" else "") + "${(delta * PercentFactor).roundToInt()}%",
                            ),
                            style = Neo.type.bodyMedium.copy(color = colors.onDarkText),
                        )
                    }
                }
            }
        }

        DotMatrixColumns(
            values = window.map { it.expense }.toImmutableList(),
            unit = if (mode == BucketMode.DAY) DayUnit else WeekUnit,
            selectedIndex = selected - windowStart,
            onSelect = { position = (windowStart + it).toFloat() },
            dotsPerRow = if (mode == BucketMode.DAY) 1 else WeekDotsPerRow,
            columnLabel = { windowLabels[it] },
        )
        VernierScrubber(
            position = position,
            count = buckets.size,
            onPositionChange = { position = it },
            spacing = if (mode == BucketMode.DAY) DaySpacing else WeekSpacing,
            minorTicks = if (mode == BucketMode.DAY) DayMinorTicks else WeekMinorTicks,
            fadeColor = colors.canvas,
            label = { buckets[it].start.format(if (mode == BucketMode.DAY) DayTick else WeekTick) },
        )
    }
}

@Composable
private fun ReadoutStep(glyph: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(NeoStroke.MinTouch)
            .clip(CircleShape)
            .border(NeoStroke.Hairline, Neo.colors.onDarkHairline, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = hapticOnClick(HapticKind.TICK, onClick))
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            style = Neo.type.section.copy(color = if (enabled) Neo.colors.onDarkText else Neo.colors.onDarkMuted),
        )
    }
}

@Composable
private fun bucketLabel(bucket: ReportBucket, mode: BucketMode): String = when (mode) {
    BucketMode.DAY -> bucket.start.format(ReadoutDay)
    BucketMode.WEEK -> stringResource(R.string.reports_week_of, bucket.start.format(ReadoutWeek))
}

/** Income / Expenses / Net for the whole filter. */
@Composable
private fun Summary(
    state: ReportScreenState,
    prefix: String,
    onIncomeClick: () -> Unit,
    onExpensesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
        SummaryCell(
            stringResource(R.string.income),
            state.income.toBigDecimal(),
            prefix,
            Neo.colors.inflow,
            onIncomeClick,
            Modifier.weight(1f)
        )
        SummaryCell(
            stringResource(R.string.expenses),
            state.expenses.toBigDecimal(),
            prefix,
            Neo.colors.outflow,
            onExpensesClick,
            Modifier.weight(1f)
        )
        SummaryCell(
            label = stringResource(R.string.reports_net),
            amount = state.balance.toBigDecimal(),
            prefix = prefix,
            color = Neo.colors.text,
            onClick = null,
            modifier = Modifier.weight(1f),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun SummaryCell(
    label: String,
    amount: BigDecimal,
    prefix: String,
    color: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(NeoShapes.Row)
            .background(Neo.colors.surface, NeoShapes.Row)
            .border(NeoStroke.Hairline, Neo.colors.hairline, NeoShapes.Row)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick))
                } else {
                    Modifier
                }
            )
            .padding(NeoSpace.X3),
    ) {
        NeoLabel(label)
        StepAmount(amount = amount, color = color, prefix = prefix, size = Neo.type.caption.fontSize * CellAmountScale)
    }
}

/** Largest expense categories with 34-dot bars relative to the top one. */
@Composable
private fun CategoryBars(
    transactions: ImmutableList<Transaction>,
    categories: ImmutableList<Category>,
    prefix: String,
    modifier: Modifier = Modifier,
) {
    val spend = remember(transactions) { ReportBuckets.categorySpend(transactions) }
    if (spend.isEmpty()) return
    val max = spend.first().amount
    val uncategorized = stringResource(R.string.reports_uncategorized)
    NeoCard(modifier = modifier) {
        Text(
            text = neoHeading(stringResource(R.string.reports_top_categories)),
            style = Neo.type.section.copy(color = Neo.colors.text),
        )
        spend.forEach { item ->
            val name = categories.firstOrNull { it.id.value == item.category }?.name?.value ?: uncategorized
            Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        style = Neo.type.bodyMedium.copy(color = Neo.colors.text),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    StepAmount(amount = item.amount, prefix = prefix)
                }
                DotMatrixBar(
                    fraction = if (max.signum() == 0) 0f else item.amount.toFloat() / max.toFloat(),
                    columns = CategoryDots,
                    rows = 1,
                    dot = CategoryDot,
                    gap = CategoryGap,
                )
            }
        }
    }
}

/** One tap per account: toggles it in the report's filter (at least one stays selected). */
@Composable
private fun AccountChips(
    allAccounts: ImmutableList<Account>,
    filter: ReportFilter,
    onFilter: (ReportFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (allAccounts.size < 2) return
    val selected = filter.accounts.map { it.id }.toSet()
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        AccountChip(
            label = stringResource(R.string.reports_all_accounts),
            selected = selected.size == allAccounts.size,
            onClick = { onFilter(filter.copy(accounts = allAccounts.toList())) },
        )
        allAccounts.forEach { account ->
            AccountChip(
                label = account.name,
                selected = account.id in selected,
                onClick = {
                    val next = allAccounts.filter {
                        if (it.id == account.id) account.id !in selected else it.id in selected
                    }
                    if (next.isNotEmpty()) onFilter(filter.copy(accounts = next))
                },
            )
        }
    }
}

@Composable
private fun AccountChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = Neo.colors
    Box(
        modifier = Modifier
            .heightIn(min = NeoStroke.MinTouch)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.TICK, onClick))
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label.uppercase(),
            style = Neo.type.label.copy(color = if (selected) colors.text else colors.muted),
            maxLines = 1,
            modifier = Modifier
                .background(if (selected) colors.surface2 else Color.Transparent, CircleShape)
                .border(NeoStroke.Hairline, if (selected) colors.hairlineStrong else colors.hairline, CircleShape)
                .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X2),
        )
    }
}

/** Income and spending per account of the report, with a 34-dot bar relative to the biggest spender. */
@Composable
private fun AccountBreakdown(
    transactions: ImmutableList<Transaction>,
    accounts: ImmutableList<Account>,
    prefix: String,
    modifier: Modifier = Modifier,
) {
    val totals = remember(transactions) { ReportBuckets.accountTotals(transactions) }
    if (totals.isEmpty()) return
    val max = totals.maxOf { it.expense }
    NeoCard(modifier = modifier) {
        Text(
            text = neoHeading(stringResource(R.string.reports_by_account)),
            style = Neo.type.section.copy(color = Neo.colors.text),
        )
        totals.forEach { item ->
            val name = accounts.firstOrNull { it.id == item.accountId }?.name.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        style = Neo.type.bodyMedium.copy(color = Neo.colors.text),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    StepAmount(amount = item.expense, prefix = prefix)
                }
                DotMatrixBar(
                    fraction = if (max.signum() == 0) 0f else item.expense.toFloat() / max.toFloat(),
                    columns = CategoryDots,
                    rows = 1,
                    dot = CategoryDot,
                    gap = CategoryGap,
                )
                if (item.income.signum() > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeoLabel(stringResource(R.string.income), modifier = Modifier.weight(1f))
                        StepAmount(amount = item.income, color = Neo.colors.inflow, prefix = prefix)
                    }
                }
            }
        }
    }
}

@Composable
private fun NoFilterEmptyState(
    setFilterOverlayVisible: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier.padding(NeoSpace.Screen),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
    ) {
        NeoEmptyState(
            title = stringResource(R.string.no_filter),
            text = stringResource(R.string.invalid_filter_warning),
        )
        NeoButton(
            text = stringResource(R.string.set_filter),
            onClick = { setFilterOverlayVisible(true) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val DockClearance = 140.dp
private const val LoadingZ = 1000f
private const val DockZ = 2000f
private const val DayWindow = 14
private const val WeekWindow = 8
private const val WeekDotsPerRow = 4
private const val PercentFactor = 100
private const val CategoryDots = 34
private const val CellAmountScale = 1.15f
private val CategoryDot = 5.dp
private val CategoryGap = 3.dp
private val DayUnit = BigDecimal(500)
private val WeekUnit = BigDecimal(1000)
private val ReadoutDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE · d MMM yyyy", Locale.getDefault())
private val ReadoutWeek: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
private val DayTick: DateTimeFormatter = DateTimeFormatter.ofPattern("d", Locale.getDefault())
private val WeekTick: DateTimeFormatter = DateTimeFormatter.ofPattern("d/M", Locale.getDefault())

@ExperimentalFoundationApi
@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        val acc1 = Account("Cash", color = Green.toArgb())
        val acc2 = Account("DSK", color = GreenDark.toArgb())
        val cat1 = Category(
            name = NotBlankTrimmedString.unsafe("Science"),
            color = ColorInt(Purple1Dark.toArgb()),
            icon = IconAsset.unsafe("atom"),
            id = CategoryId(UUID.randomUUID()),
            orderNum = 0.0,
        )
        val state = ReportScreenState(
            baseCurrency = "BGN",
            balance = -6405.66,
            income = 2000.0,
            expenses = 8405.66,
            upcomingIncome = 4800.23,
            upcomingExpenses = 0.0,
            overdueIncome = 2335.12,
            overdueExpenses = 0.0,
            history =
            persistentListOf(),
            upcomingTransactions = persistentListOf(),
            overdueTransactions = persistentListOf(),

            upcomingExpanded = true,
            overdueExpanded = true,
            filter = ReportFilter.emptyFilter("BGN"),
            loading = false,
            accounts = persistentListOf(
                acc1,
                acc2,
                Account("phyre", color = GreenLight.toArgb(), icon = "cash"),
                Account("Revolut", color = IvyDark.toArgb()),
            ),
            categories = persistentListOf(
                cat1,
                Category(
                    name = NotBlankTrimmedString.unsafe("Pet"),
                    color = ColorInt(Red3Light.toArgb()),
                    icon = IconAsset.unsafe("pet"),
                    id = CategoryId(UUID.randomUUID()),
                    orderNum = 0.0,
                ),
                Category(
                    name = NotBlankTrimmedString.unsafe("Home"),
                    color = ColorInt(Green.toArgb()),
                    icon = null,
                    id = CategoryId(UUID.randomUUID()),
                    orderNum = 0.0,
                ),
            ),
        )

        NeoTheme(
            darkTheme = theme == Theme.DARK
        ) { UI(state = state.copy(transactions = previewTransactions(acc1, cat1))) }
    }
}

@Suppress("MagicNumber")
private fun previewTransactions(account: Account, category: Category): ImmutableList<Transaction> {
    val start = java.time.LocalDate.of(2026, 11, 1)
    return (0 until 20).map { day ->
        Transaction(
            accountId = account.id,
            type = if (day % 9 == 0) TransactionType.INCOME else TransactionType.EXPENSE,
            amount = BigDecimal(if (day % 9 == 0) 25_000 else 300 + (day * 377) % 4_200),
            dateTime = start.plusDays(day.toLong()).atTime(12, 0).toInstant(java.time.ZoneOffset.UTC),
            categoryId = if (day % 3 == 0) null else category.id.value,
        )
    }.toImmutableList()
}

@ExperimentalFoundationApi
@Preview
@Composable
private fun Preview_NO_FILTER(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        val acc1 = Account("Cash", color = Green.toArgb())
        val acc2 = Account("DSK", color = GreenDark.toArgb())
        val cat1 = Category(
            name = NotBlankTrimmedString.unsafe("Science"),
            color = ColorInt(Purple1Dark.toArgb()),
            icon = IconAsset.unsafe("atom"),
            id = CategoryId(UUID.randomUUID()),
            orderNum = 0.0,
        )
        val state = ReportScreenState(
            baseCurrency = "BGN",
            balance = 0.0,
            income = 0.0,
            expenses = 0.0,
            upcomingIncome = 0.0,
            upcomingExpenses = 0.0,
            overdueIncome = 0.0,
            overdueExpenses = 0.0,

            history = persistentListOf(),
            upcomingTransactions = persistentListOf(),
            overdueTransactions = persistentListOf(),

            upcomingExpanded = true,
            overdueExpanded = true,

            filter = null,
            loading = false,

            accounts = persistentListOf(
                acc1,
                acc2,
                Account("phyre", color = GreenLight.toArgb(), icon = "cash"),
                Account("Revolut", color = IvyDark.toArgb()),
            ),
            categories = persistentListOf(
                cat1,
                Category(
                    name = NotBlankTrimmedString.unsafe("Pet"),
                    color = ColorInt(Red3Light.toArgb()),
                    icon = IconAsset.unsafe("pet"),
                    id = CategoryId(UUID.randomUUID()),
                    orderNum = 0.0,
                ),
                Category(
                    name = NotBlankTrimmedString.unsafe("Home"),
                    color = ColorInt(Green.toArgb()),
                    icon = null,
                    id = CategoryId(UUID.randomUUID()),
                    orderNum = 0.0,
                ),
            ),
        )

        NeoTheme(darkTheme = theme == Theme.DARK) { UI(state = state) }
    }
}

/** For screenshot testing */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReportUiTest(isDark: Boolean) {
    val theme = if (isDark) Theme.DARK else Theme.LIGHT
    Preview(theme)
}

/** For screenshot testing */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReportNoFilterUiTest(isDark: Boolean) {
    val theme = if (isDark) Theme.DARK else Theme.LIGHT
    Preview_NO_FILTER(theme)
}
