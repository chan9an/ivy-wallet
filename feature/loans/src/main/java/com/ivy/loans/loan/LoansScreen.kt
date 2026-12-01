package com.ivy.loans.loan

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.legacy.Theme
import com.ivy.data.model.LoanType
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.humanReadableType
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.getDefaultFIATCurrency
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.loans.loan.Constants.SWIPE_HORIZONTAL_THRESHOLD
import com.ivy.loans.loan.data.DisplayLoan
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoEmptyState
import com.ivy.ui.neo.components.NeoIconButton
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.ReceiptStub
import com.ivy.ui.neo.components.SegmentedPill
import com.ivy.ui.neo.components.StepAmount
import com.ivy.ui.neo.components.TypeBadge
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.Blue
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import com.ivy.wallet.ui.theme.modal.LoanModal
import kotlinx.collections.immutable.persistentListOf
import java.time.Instant
import java.time.LocalDateTime
import kotlin.math.roundToInt

@Composable
fun BoxWithConstraintsScope.LoansScreen(screen: LoansScreen) {
    val viewModel: LoanViewModel = viewModel()
    val state = viewModel.uiState()
    UI(
        state = state,
        onEventHandler = viewModel::onEvent
    )
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: LoanScreenState,
    onEventHandler: (LoanScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .horizontalSwipeListener(
                    sensitivity = SWIPE_HORIZONTAL_THRESHOLD,
                    state = rememberSwipeListenerState(),
                    onSwipeLeft = {
                        onEventHandler.invoke(LoanScreenEvent.OnTabChanged(LoanTab.COMPLETED))
                    },
                    onSwipeRight = {
                        onEventHandler.invoke(LoanScreenEvent.OnTabChanged(LoanTab.PENDING))
                    }
                )
        ) {
            NeoTopBar(
                title = stringResource(R.string.loans),
                onBack = { nav.back() },
                modifier = Modifier.padding(horizontal = NeoSpace.Screen),
            ) {
                NeoIconButton(
                    contentDescription = stringResource(R.string.reorder),
                    icon = R.drawable.ic_reorder,
                    onClick = { onEventHandler.invoke(LoanScreenEvent.OnReOrderModalShow(show = true)) },
                    modifier = Modifier.testTag("reorder_button"),
                )
            }

            LoanTotals(
                totalOweAmount = state.totalOweAmount,
                totalOwedAmount = state.totalOwedAmount,
                modifier = Modifier.padding(horizontal = NeoSpace.Screen),
            )

            SegmentedPill(
                options = persistentListOf(
                    stringResource(R.string.loans_tab_pending),
                    stringResource(R.string.loans_tab_completed),
                ),
                selected = state.selectedTab.ordinal,
                onSelect = { onEventHandler.invoke(LoanScreenEvent.OnTabChanged(LoanTab.entries[it])) },
                modifier = Modifier
                    .padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X3)
                    .fillMaxWidth(),
            )

            val scrollState = rememberScrollPositionListState(
                key = "loans_lazy_column",
                initialFirstVisibleItemIndex = ivyWalletCtx()
                    .loanListState?.firstVisibleItemIndex ?: 0,
                initialFirstVisibleItemScrollOffset = ivyWalletCtx()
                    .loanListState?.firstVisibleItemScrollOffset ?: 0
            )

            val loans = if (state.selectedTab == LoanTab.PENDING) {
                state.pendingLoans
            } else {
                state.completedLoans
            }

            LazyColumn(
                state = scrollState,
                contentPadding = PaddingValues(bottom = ListBottomClearance),
            ) {
                items(loans) { item ->
                    LoanItem(
                        displayLoan = item,
                        modifier = Modifier.padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X2),
                    ) {
                        nav.navigateTo(
                            screen = LoanDetailsScreen(
                                loanId = item.loan.id
                            )
                        )
                    }
                }

                if (loans.isEmpty()) {
                    item {
                        NeoEmptyState(
                            title = stringResource(R.string.no_loans),
                            text = stringResource(R.string.no_loans_description),
                            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
                        )
                    }
                }
            }
        }

        NeoButton(
            text = stringResource(R.string.add_loan),
            onClick = { onEventHandler.invoke(LoanScreenEvent.OnAddLoan) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = NeoSpace.X5),
        )
    }

    ReorderModalSingleType(
        visible = state.reorderModalVisible,
        initialItems = if (state.selectedTab == LoanTab.PENDING) state.pendingLoans else state.completedLoans,
        dismiss = {
            onEventHandler.invoke(LoanScreenEvent.OnReOrderModalShow(show = false))
        },
        onReordered = {
            onEventHandler.invoke(LoanScreenEvent.OnReordered(reorderedList = it))
        }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp)
                .padding(vertical = 8.dp),
            text = item.loan.name,
            style = Neo.type.section.copy(color = Neo.colors.text)
        )
    }

    if (state.loanModalData != null) {
        LoanModal(
            accounts = state.accounts,
            onCreateAccount = {
                onEventHandler.invoke(LoanScreenEvent.OnCreateAccount(accountData = it))
            },
            modal = state.loanModalData,
            onCreateLoan = {
                onEventHandler.invoke(LoanScreenEvent.OnLoanCreate(createLoanData = it))
            },
            onEditLoan = { _, _ -> },
            dismiss = {
                onEventHandler.invoke(LoanScreenEvent.OnLoanModalDismiss)
            },
            dateTime = state.dateTime,
            onSetDate = {
                onEventHandler.invoke(LoanScreenEvent.OnChangeDate)
            },
            onSetTime = {
                onEventHandler.invoke(LoanScreenEvent.OnChangeTime)
            }
        )
    }
}

@Composable
private fun LoanTotals(
    totalOweAmount: String,
    totalOwedAmount: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
        if (totalOweAmount.isNotEmpty()) {
            Text(
                text = stringResource(R.string.you_owe, totalOweAmount),
                style = Neo.type.bodyMedium.copy(color = Neo.colors.outflow),
            )
        }
        if (totalOwedAmount.isNotEmpty()) {
            Text(
                text = stringResource(R.string.you_are_owed, totalOwedAmount),
                style = Neo.type.bodyMedium.copy(color = Neo.colors.inflow),
            )
        }
    }
}

@Composable
private fun LoanItem(
    displayLoan: DisplayLoan,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val loan = displayLoan.loan
    val currency = displayLoan.currencyCode ?: getDefaultFIATCurrency().currencyCode
    val leftToPay = displayLoan.loanTotalAmount - displayLoan.amountPaid
    val percent = (displayLoan.percentPaid * PERCENT).roundToInt().coerceIn(0, PERCENT.toInt())

    // a loan is a receipt: what is left on top, the tear-off stub says how much has been paid
    ReceiptStub(
        modifier = modifier
            .testTag("loan_item")
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick)),
        stub = {
            Text(
                text = displayLoan.formattedDisplayText,
                style = Neo.type.caption.copy(color = Neo.colors.muted),
            )
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
            Text(
                text = loan.name,
                style = Neo.type.section.copy(color = Neo.colors.text),
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false),
            )
            TypeBadge(text = loan.humanReadableType())
        }
        StepAmount(
            amount = leftToPay.toBigDecimal(),
            prefix = NeoMath.currencySymbol(currency),
            size = Neo.type.title.fontSize,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
            DotMatrixBar(
                fraction = displayLoan.percentPaid.toFloat().coerceIn(0f, 1f),
                columns = BarColumns,
                rows = 1,
            )
            Text(
                text = "$percent%",
                style = Neo.type.dotNumeral.copy(color = Neo.colors.text),
            )
        }
    }
}

private const val PERCENT = 100f
private const val BarColumns = 24
private val ListBottomClearance = 120.dp

/** For Preview purpose **/
private val testDateTime = LocalDateTime.of(2023, 4, 20, 0, 35)

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    val state = LoanScreenState(
        baseCurrency = "BGN",
        selectedTab = LoanTab.PENDING,
        completedLoans = persistentListOf(
            DisplayLoan(
                loan = Loan(
                    name = "Loan 3",
                    icon = "bank",
                    color = Blue.toArgb(),
                    amount = 7000.0,
                    type = LoanType.LEND,
                    dateTime = testDateTime
                ),
                loanTotalAmount = 7000.0,
                amountPaid = 8000.0,
                percentPaid = 0.8
            ),
        ),
        pendingLoans = persistentListOf(
            DisplayLoan(
                loan = Loan(
                    name = "Loan 3",
                    icon = "bank",
                    color = Blue.toArgb(),
                    amount = 7000.0,
                    type = LoanType.LEND,
                    dateTime = testDateTime
                ),
                loanTotalAmount = 7000.0,
                amountPaid = 8000.0,
                percentPaid = 0.8
            ),
        ),
        accounts = persistentListOf(),
        totalOweAmount = "1000.00 INR",
        totalOwedAmount = "1500.0 INR",
        loanModalData = null,
        reorderModalVisible = false,
        selectedAccount = null,
        paidOffLoanVisibility = true,
        dateTime = Instant.now()
    )
    IvyWalletPreview(theme) {
        UI(
            state = state
        ) {}
    }
}

/** For screenshot testing */
@Composable
fun LoanScreenUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme)
}