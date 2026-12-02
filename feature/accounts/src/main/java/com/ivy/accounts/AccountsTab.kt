package com.ivy.accounts

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.CreditCardId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.navigation.CreditCardsScreen
import com.ivy.navigation.EditCreditCardScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.CardPressedScale
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoIconButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.StepAmount
import com.ivy.ui.neo.components.TypeBadge
import com.ivy.ui.neo.components.pressScale
import com.ivy.ui.neo.components.rememberPressScale
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.Green
import com.ivy.wallet.ui.theme.GreenLight
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import com.ivy.wallet.ui.theme.toComposeColor
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal
import java.util.UUID

@Composable
fun BoxWithConstraintsScope.AccountsTab() {
    val viewModel: AccountsViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    UI(
        state = uiState,
        onEvent = viewModel::onEvent
    )
}

/**
 * Neo-Hardware accounts overview: every account (bank, cash, credit card) as a hairline card with its live
 * balance, currency and this month's money in and out. Tapping a card opens that account's transactions.
 */
@Composable
private fun BoxWithConstraintsScope.UI(
    state: AccountsState,
    onEvent: (AccountsEvent) -> Unit = {}
) {
    val nav = navigation()
    val ivyContext = com.ivy.legacy.ivyWalletCtx()
    var listState = rememberLazyListState()
    if (!state.accountsData.isEmpty()) {
        listState = rememberScrollPositionListState(
            key = "accounts_lazy_column",
            initialFirstVisibleItemIndex = ivyContext.accountsListState?.firstVisibleItemIndex ?: 0,
            initialFirstVisibleItemScrollOffset = ivyContext.accountsListState?.firstVisibleItemScrollOffset
                ?: 0
        )
    }
    val prefix = NeoMath.currencySymbol(state.baseCurrency)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .horizontalSwipeListener(
                    sensitivity = 200,
                    state = rememberSwipeListenerState(),
                    onSwipeLeft = {
                        ivyContext.selectMainTab(com.ivy.legacy.data.model.MainTab.HOME)
                    },
                    onSwipeRight = {
                        ivyContext.selectMainTab(com.ivy.legacy.data.model.MainTab.HOME)
                    }
                ),
            state = listState,
            contentPadding = PaddingValues(bottom = ListBottomClearance),
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X3),
        ) {
            item {
                NeoTopBar(
                    title = stringResource(R.string.accounts),
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                ) {
                    NeoIconButton(
                        contentDescription = stringResource(R.string.reorder),
                        icon = R.drawable.ic_reorder,
                        onClick = { onEvent(AccountsEvent.OnReorderModalVisible(reorderVisible = true)) },
                        modifier = Modifier.testTag("reorder_button"),
                    )
                    if (state.cards.size > 1) {
                        NeoIconButton(
                            contentDescription = stringResource(R.string.accounts_reorder_cards),
                            icon = R.drawable.ic_reorder,
                            onClick = { onEvent(AccountsEvent.OnCardsReorderVisible(visible = true)) },
                        )
                    }
                }
            }
            if (!state.hideTotalBalance) {
                item {
                    TotalsRow(
                        state = state,
                        prefix = prefix,
                        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                    )
                }
            }
            items(state.accountsData, key = { it.account.id.value }) { accountData ->
                val open = {
                    nav.navigateTo(
                        TransactionsScreen(
                            accountId = accountData.account.id.value,
                            categoryId = null
                        )
                    )
                }
                AccountCard(
                    baseCurrency = state.baseCurrency,
                    accountData = accountData,
                    compactModeEnabled = state.compactAccountsModeEnabled,
                    onClick = open,
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                )
            }
            item(key = "cards_header") {
                NeoLabel(
                    text = stringResource(R.string.accounts_cards_title),
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                )
            }
            items(state.cards, key = { "card_${it.id}" }) { card ->
                CreditCardRow(
                    card = card,
                    onOpen = { nav.navigateTo(CreditCardsScreen(focusCardId = CreditCardId(card.id))) },
                    onEdit = { nav.navigateTo(EditCreditCardScreen(cardId = CreditCardId(card.id))) },
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                )
            }
            item(key = "add_card") {
                NeoButton(
                    text = stringResource(R.string.accounts_add_card),
                    primary = false,
                    onClick = { nav.navigateTo(EditCreditCardScreen(cardId = null)) },
                    modifier = Modifier.padding(horizontal = NeoSpace.Screen).fillMaxWidth(),
                )
            }
        }
    }

    ReorderModalSingleType(
        visible = state.cardReorderVisible,
        initialItems = state.cards,
        dismiss = { onEvent(AccountsEvent.OnCardsReorderVisible(visible = false)) },
        onReordered = { onEvent(AccountsEvent.OnReorderCards(reordered = it)) }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp)
                .padding(vertical = 8.dp),
            text = item.name,
            style = UI.typo.b1.style(color = UI.colors.pureInverse, fontWeight = FontWeight.Bold)
        )
    }

    ReorderModalSingleType(
        visible = state.reorderVisible,
        initialItems = state.accountsData,
        dismiss = {
            onEvent(AccountsEvent.OnReorderModalVisible(reorderVisible = false))
        },
        onReordered = {
            onEvent(AccountsEvent.OnReorder(reorderedList = it))
        }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp)
                .padding(vertical = 8.dp),
            text = item.account.name.value,
            style = UI.typo.b1.style(
                color = item.account.color.value.toComposeColor(),
                fontWeight = FontWeight.Bold
            )
        )
    }
}

/** Total balance, and the total including accounts excluded from the balance. */
@Composable
private fun TotalsRow(
    state: AccountsState,
    prefix: String,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
        TotalCell(
            label = stringResource(R.string.total_balance),
            amount = state.totalBalanceWithoutExcluded.toBigDecimalOrNull() ?: BigDecimal.ZERO,
            prefix = prefix,
            modifier = Modifier.weight(1f),
        )
        TotalCell(
            label = stringResource(R.string.total_balance_excluded),
            amount = state.totalBalanceWithExcluded.toBigDecimalOrNull() ?: BigDecimal.ZERO,
            prefix = prefix,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TotalCell(
    label: String,
    amount: BigDecimal,
    prefix: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(NeoShapes.Row)
            .background(Neo.colors.surface, NeoShapes.Row)
            .border(NeoStroke.Hairline, Neo.colors.hairline, NeoShapes.Row)
            .padding(NeoSpace.X3),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X1),
    ) {
        NeoLabel(label)
        StepAmount(amount = amount, prefix = prefix, size = Neo.type.section.fontSize)
    }
}

@Composable
private fun AccountCard(
    baseCurrency: String,
    accountData: AccountData,
    compactModeEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val press = rememberPressScale(CardPressedScale)
    val account = accountData.account
    val currency = account.asset.code
    val prefix = NeoMath.currencySymbol(currency)
    NeoCard(
        modifier = modifier
            .pressScale(press)
            .clip(NeoShapes.Card)
            .clickable(
                interactionSource = press.interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = hapticOnClick(HapticKind.CLICK, onClick),
            ),
        contentPadding = NeoSpace.X4,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
        ) {
            // the account's own color is user data: it only marks the account, it never tints the card
            Box(
                modifier = Modifier
                    .size(AccountDot)
                    .background(account.color.value.toComposeColor(), CircleShape)
            )
            Text(
                text = account.name.value,
                style = Neo.type.section.copy(color = Neo.colors.text),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (!account.includeInBalance) {
                TypeBadge(text = stringResource(R.string.excluded))
            }
            TypeBadge(text = currency)
        }

        StepAmount(amount = accountData.balance.toBigDecimal(), prefix = prefix, size = Neo.type.title.fontSize)

        val baseBalance = accountData.balanceBaseCurrency
        if (currency != baseCurrency && baseBalance != null) {
            Row(
                modifier = Modifier.testTag("baseCurrencyEquivalent"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
            ) {
                StepAmount(
                    amount = baseBalance.toBigDecimal(),
                    prefix = NeoMath.currencySymbol(baseCurrency),
                    size = Neo.type.caption.fontSize,
                    color = Neo.colors.muted,
                )
                NeoLabel(baseCurrency)
            }
        }

        if (!compactModeEnabled) {
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
                    NeoLabel(stringResource(R.string.month_income))
                    StepAmount(
                        amount = accountData.monthlyIncome.toBigDecimal(),
                        prefix = prefix,
                        color = Neo.colors.inflow,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
                    NeoLabel(stringResource(R.string.month_expenses))
                    StepAmount(
                        amount = accountData.monthlyExpenses.toBigDecimal(),
                        prefix = prefix,
                        color = Neo.colors.outflow,
                    )
                }
            }
        }
    }
}

/** A credit card in the hub: outstanding, a 24-dot limit gauge and the due date; tap for guardrails. */
@Composable
private fun CreditCardRow(
    card: AccountCardUi,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val press = rememberPressScale(CardPressedScale)
    NeoCard(
        modifier = modifier
            .pressScale(press)
            .clip(NeoShapes.Card)
            .clickable(
                interactionSource = press.interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = hapticOnClick(HapticKind.CLICK, onOpen),
            ),
        contentPadding = NeoSpace.X4,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
        ) {
            Text(
                text = card.name,
                style = Neo.type.section.copy(color = Neo.colors.text),
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (card.lastDigits.isNotEmpty()) TypeBadge(text = "•• ${card.lastDigits}")
            TypeBadge(
                text = if (card.isOverdue) {
                    stringResource(R.string.accounts_card_overdue)
                } else {
                    stringResource(R.string.accounts_card_due, card.daysUntilDue.toInt())
                }
            )
        }
        NeoLabel(stringResource(R.string.accounts_card_outstanding))
        StepAmount(amount = card.outstanding, prefix = card.currencyPrefix, size = Neo.type.title.fontSize)
        DotMatrixBar(fraction = card.utilization, columns = CardGaugeColumns, rows = 2)
        NeoButton(
            text = stringResource(R.string.accounts_card_edit),
            onClick = onEdit,
            primary = false,
        )
    }
}

private const val CardGaugeColumns = 24
private val ListBottomClearance = 150.dp
private val AccountDot = 10.dp

@Preview
@Composable
private fun PreviewAccountsTabCompactModeDisabled(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme = theme) {
        val acc1 = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Phyre"),
            color = ColorInt(Green.toArgb()),
            asset = AssetCode.unsafe("USD"),
            icon = null,
            includeInBalance = true,
            orderNum = 0.0,
        )

        val acc2 = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("DSK"),
            color = ColorInt(GreenLight.toArgb()),
            asset = AssetCode.unsafe("USD"),
            icon = null,
            includeInBalance = true,
            orderNum = 0.0,
        )

        val acc3 = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Revolut"),
            color = ColorInt(Green.toArgb()),
            asset = AssetCode.unsafe("USD"),
            icon = IconAsset.unsafe("revolut"),
            includeInBalance = true,
            orderNum = 0.0,
        )

        val acc4 = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Cash"),
            color = ColorInt(Green.toArgb()),
            asset = AssetCode.unsafe("USD"),
            icon = IconAsset.unsafe("cash"),
            includeInBalance = true,
            orderNum = 0.0,
        )
        val state = AccountsState(
            baseCurrency = "BGN",
            accountsData = persistentListOf(
                AccountData(
                    account = acc1,
                    balance = 2125.0,
                    balanceBaseCurrency = null,
                    monthlyExpenses = 920.0,
                    monthlyIncome = 3045.0
                ),
                AccountData(
                    account = acc2,
                    balance = 12125.21,
                    balanceBaseCurrency = null,
                    monthlyExpenses = 1350.50,
                    monthlyIncome = 8000.48
                ),
                AccountData(
                    account = acc3,
                    balance = 1200.0,
                    balanceBaseCurrency = 1979.64,
                    monthlyExpenses = 750.0,
                    monthlyIncome = 1000.30
                ),
                AccountData(
                    account = acc4,
                    balance = 820.0,
                    balanceBaseCurrency = null,
                    monthlyExpenses = 340.0,
                    monthlyIncome = 400.0
                ),
            ),
            totalBalanceWithExcluded = "25.54",
            totalBalanceWithExcludedText = "BGN 25.54",
            totalBalanceWithoutExcluded = "25.54",
            totalBalanceWithoutExcludedText = "BGN 25.54",
            reorderVisible = false,
            compactAccountsModeEnabled = false,
            hideTotalBalance = false
        )
        UI(state = state)
    }
}

@Preview
@Composable
private fun PreviewAccountsTabCompactModeEnabled(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme = theme) {
        val acc1 = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Phyre"),
            color = ColorInt(Green.toArgb()),
            asset = AssetCode.unsafe("USD"),
            icon = null,
            includeInBalance = true,
            orderNum = 0.0,
        )

        val acc2 = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("DSK"),
            color = ColorInt(GreenLight.toArgb()),
            asset = AssetCode.unsafe("USD"),
            icon = null,
            includeInBalance = true,
            orderNum = 0.0,
        )

        val acc3 = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Revolut"),
            color = ColorInt(Green.toArgb()),
            asset = AssetCode.unsafe("USD"),
            icon = IconAsset.unsafe("revolut"),
            includeInBalance = true,
            orderNum = 0.0,
        )

        val acc4 = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Cash"),
            color = ColorInt(Green.toArgb()),
            asset = AssetCode.unsafe("USD"),
            icon = IconAsset.unsafe("cash"),
            includeInBalance = true,
            orderNum = 0.0,
        )
        val state = AccountsState(
            baseCurrency = "BGN",
            accountsData = persistentListOf(
                AccountData(
                    account = acc1,
                    balance = 2125.0,
                    balanceBaseCurrency = null,
                    monthlyExpenses = 920.0,
                    monthlyIncome = 3045.0
                ),
                AccountData(
                    account = acc2,
                    balance = 12125.21,
                    balanceBaseCurrency = null,
                    monthlyExpenses = 1350.50,
                    monthlyIncome = 8000.48
                ),
                AccountData(
                    account = acc3,
                    balance = 1200.0,
                    balanceBaseCurrency = 1979.64,
                    monthlyExpenses = 750.0,
                    monthlyIncome = 1000.30
                ),
                AccountData(
                    account = acc4,
                    balance = 820.0,
                    balanceBaseCurrency = null,
                    monthlyExpenses = 340.0,
                    monthlyIncome = 400.0
                ),
            ),
            totalBalanceWithExcluded = "25.54",
            totalBalanceWithExcludedText = "BGN 25.54",
            totalBalanceWithoutExcluded = "25.54",
            totalBalanceWithoutExcludedText = "BGN 25.54",
            reorderVisible = false,
            compactAccountsModeEnabled = true,
            hideTotalBalance = false
        )
        UI(state = state)
    }
}

/** For screen shot testing **/
@Composable
fun AccountsTabNonCompactUITest(dark: Boolean) {
    val theme = when (dark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    PreviewAccountsTabCompactModeDisabled(theme)
}

/** For screen shot testing **/
@Composable
fun AccountsTabCompactUITest(dark: Boolean) {
    val theme = when (dark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    PreviewAccountsTabCompactModeEnabled(theme)
}