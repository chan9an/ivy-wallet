package com.ivy.balance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.legacy.Theme
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.navigation.BalanceScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.HeroVeilSquares
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.ReceiptLine
import com.ivy.ui.neo.components.ReceiptStub
import com.ivy.ui.neo.components.StepAmount
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import com.ivy.wallet.ui.theme.wallet.PeriodSelector

@Composable
fun BoxWithConstraintsScope.BalanceScreen(screen: BalanceScreen) {
    val viewModel: BalanceViewModel = viewModel()
    val uiState = viewModel.uiState()

    UI(
        state = uiState,
        onEvent = viewModel::onEvent
    )
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: BalanceState,
    onEvent: (BalanceEvent) -> Unit = {}
) {
    var choosePeriodModal: ChoosePeriodModalData? by remember { mutableStateOf(null) }
    val nav = navigation()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
    ) {
        NeoTopBar(
            title = stringResource(R.string.current_balance),
            onBack = { nav.back() },
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
        )

        PeriodSelector(
            period = state.period,
            onPreviousMonth = { onEvent(BalanceEvent.OnPreviousMonth) },
            onNextMonth = { onEvent(BalanceEvent.OnNextMonth) },
            onShowChoosePeriodModal = {
                choosePeriodModal = ChoosePeriodModalData(
                    period = state.period
                )
            }
        )

        CurrentBalance(
            currency = state.baseCurrencyCode,
            currentBalance = state.currentBalance,
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
        )

        BalanceAfterPlannedPayments(
            currency = state.baseCurrencyCode,
            currentBalance = state.currentBalance,
            plannedPaymentsAmount = state.plannedPaymentsAmount,
            balanceAfterPlannedPayments = state.balanceAfterPlannedPayments,
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
        )
    }

    ChoosePeriodModal(
        modal = choosePeriodModal,
        dismiss = {
            choosePeriodModal = null
        }
    ) {
        onEvent(BalanceEvent.OnSetPeriod(it))
    }
}

@Composable
private fun CurrentBalance(
    currency: String,
    currentBalance: Double,
    modifier: Modifier = Modifier,
) {
    val colors = Neo.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(NeoShapes.Hero)
            .background(colors.hero, NeoShapes.Hero)
            .border(NeoStroke.Hairline, colors.onDarkHairline, NeoShapes.Hero)
            .padding(NeoSpace.X5),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        NeoLabel(stringResource(R.string.current_balance), color = colors.onDarkMuted)
        StepAmount(
            amount = currentBalance.toBigDecimal(),
            prefix = NeoMath.currencySymbol(currency),
            size = Neo.type.display.fontSize,
            color = colors.onDarkText,
            decimalsColor = colors.onDarkMuted,
            veilSquares = HeroVeilSquares,
        )
    }
}

/** The balance once every planned payment is paid, as a receipt: now, the planned total, and the result. */
@Composable
private fun BalanceAfterPlannedPayments(
    currency: String,
    currentBalance: Double,
    plannedPaymentsAmount: Double,
    balanceAfterPlannedPayments: Double,
    modifier: Modifier = Modifier,
) {
    val prefix = NeoMath.currencySymbol(currency)
    ReceiptStub(
        modifier = modifier,
        stub = {
            NeoLabel(stringResource(R.string.balance_after_payments), color = Neo.colors.signalInk)
            StepAmount(
                amount = balanceAfterPlannedPayments.toBigDecimal(),
                prefix = prefix,
                size = Neo.type.title.fontSize,
            )
        },
    ) {
        ReceiptLine(stringResource(R.string.current_balance)) {
            StepAmount(amount = currentBalance.toBigDecimal(), prefix = prefix)
        }
        ReceiptLine(stringResource(R.string.planned_payments_inline)) {
            StepAmount(amount = plannedPaymentsAmount.toBigDecimal(), prefix = prefix, signed = true)
        }
    }
}



@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            state = BalanceState(
                period = TimePeriod(month = Month.monthsList().first()),
                baseCurrencyCode = "BGN",
                currentBalance = 9326.55,
                balanceAfterPlannedPayments = 8426.0,
                plannedPaymentsAmount = -900.55,
            )
        )
    }
}

/** For screenshot testing */
@Composable
fun BalanceScreenUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme)
}