package com.ivy.home

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.frp.forward
import com.ivy.frp.then2
import com.ivy.home.Constants.SWIPE_HORIZONTAL_THRESHOLD
import com.ivy.home.customerjourney.CustomerJourney
import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.BufferInfo
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.transaction.TransactionSelectionBar
import com.ivy.legacy.ui.component.transaction.neoTransactions
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.legacy.utils.verticalSwipeListener
import com.ivy.navigation.IvyPreview
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.openDockTab
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoTheme
import com.ivy.ui.neo.components.DockTab
import com.ivy.ui.neo.components.PillDock
import com.ivy.ui.neo.components.TransactionSelection
import com.ivy.ui.neo.components.rememberTransactionSelection
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.ui.theme.modal.BufferModal
import com.ivy.wallet.ui.theme.modal.BufferModalData
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import com.ivy.wallet.ui.theme.modal.CurrencyModal
import com.ivy.wallet.ui.theme.modal.DeleteModal
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal

@ExperimentalAnimationApi
@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.HomeTab() {
    val viewModel: HomeViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    HomeUi(uiState, viewModel::onEvent)
}

@Suppress("LongMethod")
@ExperimentalAnimationApi
@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.HomeUi(
    uiState: HomeState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ivyContext = ivyWalletCtx()
    val nav = navigation()

    var bufferModalData: BufferModalData? by remember { mutableStateOf(null) }
    var currencyModalVisible by remember { mutableStateOf(false) }
    var choosePeriodModal: ChoosePeriodModalData? by remember { mutableStateOf(null) }
    var moreMenuExpanded by remember { mutableStateOf(ivyContext.moreMenuExpanded) }
    var skipAllModalVisible by remember { mutableStateOf(false) }
    val setMoreMenuExpanded = { expanded: Boolean ->
        moreMenuExpanded = expanded
        ivyContext.setMoreMenuExpanded(expanded)
    }

    val baseCurrency = uiState.baseData.baseCurrency
    val selection = rememberTransactionSelection()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .verticalSwipeListener(
                sensitivity = Constants.SWIPE_DOWN_THRESHOLD_OPEN_MORE_MENU,
                state = rememberSwipeListenerState(),
                onSwipeDown = { setMoreMenuExpanded(true) }
            )
            .horizontalSwipeListener(
                sensitivity = SWIPE_HORIZONTAL_THRESHOLD,
                state = rememberSwipeListenerState(),
                onSwipeLeft = { ivyContext.selectMainTab(MainTab.ACCOUNTS) },
                onSwipeRight = { ivyContext.selectMainTab(MainTab.ACCOUNTS) }
            )
    ) {
        HomeLazyColumn(
            uiState = uiState,
            onEvent = onEvent,
            onChoosePeriod = { choosePeriodModal = ChoosePeriodModalData(period = uiState.period) },
            onSkipAllTransactions = { skipAllModalVisible = true },
            selection = selection,
        )
        TransactionSelectionBar(selection = selection)
        PillDock(
            selected = DockTab.HOME,
            onSelect = { nav.openDockTab(it) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    MoreMenu(
        expanded = moreMenuExpanded,
        theme = uiState.theme,
        balance = uiState.balance.toDouble(),
        currency = baseCurrency,
        buffer = uiState.buffer.amount.toDouble(),
        onSwitchTheme = {
            onEvent(HomeEvent.SwitchTheme)
        },
        setExpanded = setMoreMenuExpanded,
        onBufferClick = {
            bufferModalData = BufferModalData(
                balance = uiState.balance.toDouble(),
                currency = baseCurrency,
                buffer = uiState.buffer.amount.toDouble()
            )
        },
        onCurrencyClick = {
            currencyModalVisible = true
        }
    )

    BufferModal(
        modal = bufferModalData,
        dismiss = {
            bufferModalData = null
        },
        onBufferChanged = forward<Double>() then2 {
            HomeEvent.SetBuffer(it)
        } then2 onEvent
    )

    CurrencyModal(
        title = stringResource(R.string.set_currency),
        initialCurrency = IvyCurrency.fromCode(baseCurrency),
        visible = currencyModalVisible,
        dismiss = {
            currencyModalVisible = false
        },
        onSetCurrency = forward<String>() then2 {
            HomeEvent.SetCurrency(it)
        } then2 onEvent
    )

    ChoosePeriodModal(
        modal = choosePeriodModal,
        dismiss = {
            choosePeriodModal = null
        },
        onPeriodSelected = forward<TimePeriod>() then2 {
            HomeEvent.SetPeriod(it)
        } then2 onEvent
    )

    DeleteModal(
        visible = skipAllModalVisible,
        title = stringResource(R.string.confirm_skip_all),
        description = stringResource(R.string.confirm_skip_all_description),
        dismiss = {
            skipAllModalVisible = false
        }
    ) {
        onEvent(HomeEvent.SkipAllPlanned(uiState.overdue.trns))
        skipAllModalVisible = false
    }
}

/**
 * Header, hero, quick actions, card guardrails and people summary, then planned payments and history as
 * Neo rows. Bottom padding leaves room for the floating dock.
 */
@Suppress("LongMethod")
@Composable
private fun HomeLazyColumn(
    uiState: HomeState,
    onEvent: (HomeEvent) -> Unit,
    onChoosePeriod: () -> Unit,
    onSkipAllTransactions: () -> Unit,
    selection: TransactionSelection,
    modifier: Modifier = Modifier,
) {
    val ivyContext = ivyWalletCtx()
    val nav = navigation()
    val timeProvider = LocalTimeProvider.current
    val timeConverter = LocalTimeConverter.current
    val timeFormatter = LocalTimeFormatter.current
    val listState = rememberScrollPositionListState(
        key = "home_lazy_column",
        initialFirstVisibleItemIndex = ivyContext.transactionsListState?.firstVisibleItemIndex ?: 0,
        initialFirstVisibleItemScrollOffset = ivyContext.transactionsListState?.firstVisibleItemScrollOffset ?: 0
    )
    val side = Modifier.padding(horizontal = NeoSpace.Screen)
    val emptyTitle = stringResource(R.string.no_transactions)
    val emptyText = stringResource(
        R.string.no_transactions_description,
        uiState.period.toDisplayLong(
            startDateOfMonth = ivyContext.startDayOfMonth,
            timeProvider = timeProvider,
            timeConverter = timeConverter,
            timeFormatter = timeFormatter,
        )
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("home_lazy_column"),
        state = listState,
        contentPadding = PaddingValues(bottom = DockClearance),
    ) {
        item(key = "header") {
            NeoHomeHeader(
                name = uiState.name,
                period = uiState.period,
                onChoosePeriod = onChoosePeriod,
                onNextPeriod = { onEvent(HomeEvent.SelectNextMonth) },
                onPreviousPeriod = { onEvent(HomeEvent.SelectPreviousMonth) },
                modifier = side,
            )
        }
        item(key = "hero") {
            NeoHeroCard(
                currency = uiState.baseData.baseCurrency,
                balance = uiState.balance,
                income = uiState.stats.income,
                expenses = uiState.stats.expense.abs(),
                veiled = uiState.privacyMode,
                hideIncome = uiState.hideIncome,
                onToggleVeil = { onEvent(HomeEvent.TogglePrivacyMode) },
                onBalanceClick = { onEvent(HomeEvent.BalanceClick) },
                onIncomeClick = { nav.navigateTo(PieChartStatisticScreen(type = TransactionType.INCOME)) },
                onExpensesClick = { nav.navigateTo(PieChartStatisticScreen(type = TransactionType.EXPENSE)) },
                modifier = side,
            )
        }
        item(key = "quick_actions") {
            HomeQuickActions(onEvent = onEvent, modifier = side.padding(top = NeoSpace.X5))
        }
        items(uiState.creditCards, key = { "card_${it.name}" }) { card ->
            HomeCardGuardrail(
                card = card,
                onClick = { onEvent(HomeEvent.OpenCreditCards) },
                modifier = side.padding(top = NeoSpace.X4),
            )
        }
        uiState.people?.let { people ->
            item(key = "people") {
                HomePeopleTiles(
                    people = people,
                    onClick = { onEvent(HomeEvent.OpenPeople) },
                    modifier = side.padding(top = NeoSpace.X4),
                )
            }
        }
        item(key = "journey") {
            CustomerJourney(
                customerJourneyCards = uiState.customerJourneyCards,
                onDismiss = forward<CustomerJourneyCardModel>() then2 {
                    HomeEvent.DismissCustomerJourneyCard(it)
                } then2 onEvent
            )
            Spacer(Modifier.height(NeoSpace.X3))
        }
        neoTransactions(
            baseData = uiState.baseData,
            upcoming = uiState.upcoming,
            setUpcomingExpanded = { onEvent(HomeEvent.SetUpcomingExpanded(it)) },
            overdue = uiState.overdue,
            setOverdueExpanded = { onEvent(HomeEvent.SetOverdueExpanded(it)) },
            history = uiState.history,
            onPayOrGet = { onEvent(HomeEvent.PayOrGetPlanned(it)) },
            onSkipTransaction = { onEvent(HomeEvent.SkipPlanned(it)) },
            onSkipAllTransactions = { onSkipAllTransactions() },
            emptyStateTitle = emptyTitle,
            emptyStateText = emptyText,
            selection = selection,
        )
    }
}

private val DockClearance = 140.dp

@ExperimentalAnimationApi
@ExperimentalFoundationApi
@Preview
@Composable
private fun BoxWithConstraintsScope.PreviewHomeTab(isDark: Boolean = false) {
    IvyPreview(isDark) {
        NeoTheme(darkTheme = isDark) {
            HomeUi(
                uiState = HomeState(
                    theme = Theme.AUTO,
                    name = "",
                    baseData = AppBaseData(
                        baseCurrency = "",
                        accounts = persistentListOf(),
                        categories = persistentListOf()
                    ),
                    balance = BigDecimal.ZERO,
                    buffer = BufferInfo(
                        amount = BigDecimal.ZERO,
                        bufferDiff = BigDecimal.ZERO,
                    ),
                    customerJourneyCards = persistentListOf(),
                    history = persistentListOf(),
                    stats = IncomeExpensePair.zero(),
                    upcoming = LegacyDueSection(
                        trns = persistentListOf(),
                        stats = IncomeExpensePair.zero(),
                        expanded = false,
                    ),
                    overdue = LegacyDueSection(
                        trns = persistentListOf(),
                        stats = IncomeExpensePair.zero(),
                        expanded = false,
                    ),
                    period = TimePeriod(month = Month.monthsList().first(), year = 2023),
                    hideBalance = false,
                    hideIncome = false,
                    expanded = false,
                    shouldShowAccountSpecificColorInTransactions = false,
                    privacyMode = false,
                    creditCards = persistentListOf(
                        HomeCreditCardUi(
                            name = "Millennia",
                            currencyPrefix = "₹",
                            outstanding = BigDecimal("18400"),
                            daysUntilDue = 6,
                            isOverdue = false,
                            usedFraction = 0.62f,
                            hasCap = true,
                            left = BigDecimal("15200"),
                            perDay = BigDecimal("1266"),
                            daysLeftInCycle = 12,
                        )
                    ),
                    people = HomePeopleUi("₹", BigDecimal("3200"), BigDecimal("850")),
                ),
                onEvent = {}
            )
        }
    }
}

/** For screenshot testing */
@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationApi::class)
@Composable
fun HomeUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    IvyWalletPreview(theme) {
        PreviewHomeTab(isDark)
    }
}
