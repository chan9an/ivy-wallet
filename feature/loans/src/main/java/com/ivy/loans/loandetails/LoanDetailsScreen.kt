package com.ivy.loans.loandetails

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color.Companion.Red
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.legacy.Theme
import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
import com.ivy.base.model.processByType
import com.ivy.data.model.LoanType
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.legacy.humanReadableType
import com.ivy.legacy.utils.clickableNoIndication
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatNicely
import com.ivy.legacy.utils.isNotNullOrBlank
import com.ivy.legacy.utils.rememberInteractionSource
import com.ivy.loans.loan.data.DisplayLoanRecord
import com.ivy.loans.loandetails.events.DeleteLoanModalEvent
import com.ivy.loans.loandetails.events.LoanDetailsScreenEvent
import com.ivy.loans.loandetails.events.LoanModalEvent
import com.ivy.loans.loandetails.events.LoanRecordModalEvent
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoEmptyState
import com.ivy.ui.neo.components.NeoIconButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.ReceiptLine
import com.ivy.ui.neo.components.ReceiptStub
import com.ivy.ui.neo.components.StepAmount
import com.ivy.ui.neo.components.TypeBadge
import com.ivy.ui.time.TimeFormatter
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.LoanModal
import com.ivy.wallet.ui.theme.modal.LoanRecordModal
import com.ivy.wallet.ui.theme.modal.ProgressModal
import kotlinx.collections.immutable.persistentListOf
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun BoxWithConstraintsScope.LoanDetailsScreen(screen: LoanDetailsScreen) {
    val viewModel: LoanDetailsViewModel = viewModel()
    viewModel.screen = screen
    val state = viewModel.uiState()

    UI(
        state = state,
        onEventHandler = viewModel::onEvent
    )
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: LoanDetailsScreenState,
    onEventHandler: (LoanDetailsScreenEvent) -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
    ) {
        val listState = rememberLazyListState()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X3),
            contentPadding = PaddingValues(bottom = ListBottomClearance),
        ) {
            if (state.loan != null) {
                item {
                    Header(
                        loan = state.loan,
                        baseCurrency = state.baseCurrency,
                        loanTotalAmount = state.loanTotalAmount,
                        amountPaid = state.amountPaid,
                        loanAmountPaid = state.loanAmountPaid,
                        selectedLoanAccount = state.selectedLoanAccount,
                        onAmountClick = {
                            onEventHandler.invoke(LoanDetailsScreenEvent.OnAmountClick)
                        },
                        onDeleteLoan = {
                            onEventHandler.invoke(
                                DeleteLoanModalEvent.OnDismissDeleteLoan(
                                    isDeleteModalVisible = true
                                )
                            )
                        },
                        onEditLoan = {
                            onEventHandler.invoke(LoanDetailsScreenEvent.OnEditLoanClick)
                        },
                        onAddRecord = {
                            onEventHandler.invoke(LoanDetailsScreenEvent.OnAddRecord)
                        }
                    )
                }

                loanRecords(
                    loan = state.loan,
                    displayLoanRecords = state.displayLoanRecords,
                    onClick = { displayLoanRecord ->
                        onEventHandler.invoke(
                            LoanRecordModalEvent.OnClickLoanRecord(
                                displayLoanRecord
                            )
                        )
                    }
                )
                item {
                    InitialRecordItem(
                        loan = state.loan,
                        amount = state.loan.amount,
                        baseCurrency = state.baseCurrency,
                    )
                }
            }

            if (state.displayLoanRecords.isEmpty()) {
                item {
                    NoLoanRecordsEmptyState()
                }
            }
        }
    }

    LoanModal(
        modal = state.loanModalData, onCreateLoan = {
        // do nothing
    }, onEditLoan = { loan, createLoanTransaction ->
        onEventHandler.invoke(LoanModalEvent.OnEditLoanModal(loan, createLoanTransaction))
    }, dismiss = {
        onEventHandler.invoke(LoanModalEvent.OnDismissLoanModal)
    }, onCreateAccount = { createAccountData ->
        onEventHandler.invoke(LoanDetailsScreenEvent.OnCreateAccount(createAccountData))
    }, accounts = state.accounts, onPerformCalculations = {
        onEventHandler.invoke(LoanModalEvent.PerformCalculation)
    }, dateTime = state.dateTime,
        onSetDate = {
            onEventHandler.invoke(LoanModalEvent.OnChangeDate)
        },
        onSetTime = {
            onEventHandler.invoke(LoanModalEvent.OnChangeTime)
        },
    )

    LoanRecordModal(
        modal = state.loanRecordModalData, onCreate = {
        onEventHandler.invoke(LoanRecordModalEvent.OnCreateLoanRecord(it))
    }, onEdit = {
        onEventHandler.invoke(LoanRecordModalEvent.OnEditLoanRecord(it))
    }, onDelete = { loanRecord ->
        onEventHandler.invoke(LoanRecordModalEvent.OnDeleteLoanRecord(loanRecord))
    }, accounts = state.accounts, dismiss = {
        onEventHandler.invoke(LoanRecordModalEvent.OnDismissLoanRecord)
    }, onCreateAccount = { createAccountData ->
        onEventHandler.invoke(LoanDetailsScreenEvent.OnCreateAccount(createAccountData))
    },
        dateTime = state.dateTime,
        onSetDate = {
            onEventHandler.invoke(LoanRecordModalEvent.OnChangeDate)
        },
        onSetTime = {
            onEventHandler.invoke(LoanRecordModalEvent.OnChangeTime)
        },
    )

    DeleteModal(
        visible = state.isDeleteModalVisible,
        title = stringResource(R.string.confirm_deletion),
        description = stringResource(R.string.loan_confirm_deletion_description),
        dismiss = {
            onEventHandler.invoke(DeleteLoanModalEvent.OnDismissDeleteLoan(isDeleteModalVisible = false))
        }
    ) {
        onEventHandler.invoke(DeleteLoanModalEvent.OnDeleteLoan)
    }

    ProgressModal(
        title = stringResource(R.string.confirm_account_change),
        description = stringResource(R.string.confirm_account_loan_change),
        visible = state.waitModalVisible
    )
}

@Composable
private fun Header(
    loan: Loan,
    baseCurrency: String,
    loanTotalAmount: Double,
    amountPaid: Double,
    onAmountClick: () -> Unit,
    onEditLoan: () -> Unit,
    onDeleteLoan: () -> Unit,
    loanAmountPaid: Double = 0.0,
    selectedLoanAccount: Account? = null,
    onAddRecord: () -> Unit
) {
    val nav = navigation()
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
        NeoTopBar(
            title = loan.name,
            overline = listOfNotNull(
                loan.humanReadableType(),
                loan.dateTime?.formatNicely(noWeekDay = false),
            ).joinToString(" · "),
            onBack = { nav.back() },
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
        ) {
            NeoIconButton(
                contentDescription = stringResource(R.string.edit),
                glyph = "✎",
                onClick = onEditLoan,
                modifier = Modifier.testTag("loan_name"),
            )
            NeoIconButton(
                contentDescription = stringResource(R.string.delete),
                icon = R.drawable.ic_delete,
                tint = Neo.colors.outflow,
                haptic = HapticKind.WARNING,
                onClick = onDeleteLoan,
            )
        }

        LoanInfoCard(
            loan = loan,
            baseCurrency = baseCurrency,
            amountPaid = amountPaid,
            loanAmountPaid = loanAmountPaid,
            loanTotalAmount = loanTotalAmount,
            selectedLoanAccount = selectedLoanAccount,
            onAmountClick = onAmountClick,
            onAddRecord = onAddRecord,
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
        )
    }
}



/**
 * The loan as a receipt: what is left on top, paid/total with a dot-matrix progress bar (and the interest
 * paid, if any), and a tear-off stub with the account and the "Add record" button.
 */
@Suppress("LongMethod")
@Composable
private fun LoanInfoCard(
    loan: Loan,
    baseCurrency: String,
    loanTotalAmount: Double,
    amountPaid: Double,
    onAmountClick: () -> Unit,
    onAddRecord: () -> Unit,
    modifier: Modifier = Modifier,
    loanAmountPaid: Double = 0.0,
    selectedLoanAccount: Account? = null,
) {
    val percentPaid = if (loanTotalAmount != 0.0) amountPaid / loanTotalAmount else 0.0
    val loanPercentPaid = if (loanTotalAmount != 0.0) loanAmountPaid / loanTotalAmount else 0.0
    val leftToPay = loanTotalAmount - amountPaid
    val prefix = NeoMath.currencySymbol(baseCurrency)
    val nav = navigation()

    ReceiptStub(
        modifier = modifier,
        stub = {
            if (selectedLoanAccount != null) {
                NeoChipButton(
                    text = selectedLoanAccount.name,
                    color = Neo.colors.muted,
                    onClick = {
                        nav.navigateTo(
                            TransactionsScreen(
                                accountId = selectedLoanAccount.id,
                                categoryId = null
                            )
                        )
                    },
                )
            }
            NeoButton(
                text = stringResource(R.string.add_record),
                onClick = onAddRecord,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        NeoLabel(stringResource(R.string.neo_left_to_pay_label))
        StepAmount(
            modifier = Modifier
                .testTag("loan_amount")
                .clickableNoIndication(rememberInteractionSource()) { onAmountClick() },
            amount = leftToPay.toBigDecimal(),
            prefix = prefix,
            size = Neo.type.display.fontSize,
        )
        Text(
            modifier = Modifier.testTag("left_to_pay"),
            text = stringResource(R.string.left_to_pay, leftToPay.format(baseCurrency), baseCurrency),
            style = Neo.type.caption.copy(color = Neo.colors.muted),
        )

        ReceiptLine(stringResource(R.string.paid)) {
            Text(
                modifier = Modifier.testTag("amount_paid"),
                text = "${amountPaid.format(baseCurrency)} / ${loanTotalAmount.format(baseCurrency)}",
                style = Neo.type.bodyMedium.copy(color = Neo.colors.text),
            )
        }
        ProgressRow(percent = percentPaid, tag = "percent_paid")

        if (loanAmountPaid != 0.0) {
            ReceiptLine(stringResource(R.string.loan_interest)) {
                Text(
                    modifier = Modifier.testTag("interest_paid"),
                    text = stringResource(
                        R.string.interest_paid,
                        loanAmountPaid.format(baseCurrency),
                        baseCurrency
                    ),
                    style = Neo.type.bodyMedium.copy(color = Neo.colors.text),
                )
            }
            ProgressRow(percent = loanPercentPaid, tag = "loan_interest_percent_paid")
        }
    }
}

/** A 24-dot bar with the percentage as a dot numeral next to it. */
@Composable
private fun ProgressRow(percent: Double, tag: String) {
    val shown = (percent * PERCENT).roundToInt().coerceIn(0, PERCENT.toInt())
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
        DotMatrixBar(fraction = percent.toFloat().coerceIn(0f, 1f), columns = BarColumns, rows = 1)
        Text(
            modifier = Modifier.testTag(tag),
            text = "$shown%",
            style = Neo.type.dotNumeral.copy(color = Neo.colors.text),
        )
    }
}

fun LazyListScope.loanRecords(
    loan: Loan,
    displayLoanRecords: List<DisplayLoanRecord> = emptyList(),
    onClick: (DisplayLoanRecord) -> Unit
) {
    items(items = displayLoanRecords) { displayLoanRecord ->
        LoanRecordItem(
            loan = loan,
            loanRecord = displayLoanRecord.loanRecord,
            baseCurrency = displayLoanRecord.loanRecordCurrencyCode,
            account = displayLoanRecord.account,
            loanBaseCurrency = displayLoanRecord.loanCurrencyCode
        ) {
            onClick(displayLoanRecord)
        }
    }
}

@Composable
private fun LoanRecordItem(
    loan: Loan,
    loanRecord: LoanRecord,
    baseCurrency: String,
    loanBaseCurrency: String = "",
    account: Account? = null,
    onClick: () -> Unit
) {
    val nav = navigation()
    val transactionType = when (loan.type) {
        LoanType.LEND -> {
            loanRecord.loanRecordType.processByType(
                increaseAction = { TransactionType.EXPENSE },
                decreaseAction = { TransactionType.INCOME }
            )
        }

        LoanType.BORROW -> {
            loanRecord.loanRecordType.processByType(
                increaseAction = { TransactionType.INCOME },
                decreaseAction = { TransactionType.EXPENSE }
            )
        }
    }
    val timeFormatter = LocalTimeFormatter.current
    RecordCard(
        modifier = Modifier
            .padding(horizontal = NeoSpace.Screen)
            .testTag("loan_record_item"),
        onClick = onClick,
        badges = {
            if (account != null) {
                NeoChipButton(
                    text = account.name,
                    color = Neo.colors.muted,
                    onClick = {
                        nav.navigateTo(
                            TransactionsScreen(
                                accountId = account.id,
                                categoryId = null
                            )
                        )
                    },
                )
            }
            if (loanRecord.interest) {
                TypeBadge(text = stringResource(R.string.interest), color = Neo.colors.signalInk)
            }
        },
        date = with(timeFormatter) {
            loanRecord.dateTime.formatLocal(TimeFormatter.Style.DateAndTime(includeWeekDay = true))
        },
        note = loanRecord.note,
        type = transactionType,
        amount = loanRecord.amount,
        currency = baseCurrency,
        converted = loanRecord.convertedAmount?.let { it.format(baseCurrency) + " $loanBaseCurrency" },
    )
}

/** One entry of the loan's history: badges, date, note and the signed amount. */
@Composable
private fun RecordCard(
    badges: @Composable RowScope.() -> Unit,
    date: String?,
    note: String?,
    type: TransactionType,
    amount: Double,
    currency: String,
    modifier: Modifier = Modifier,
    converted: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = Neo.colors
    NeoCard(
        modifier = modifier.then(
            if (onClick != null) {
                Modifier
                    .clip(NeoShapes.Card)
                    .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick))
            } else {
                Modifier
            }
        ),
        contentPadding = NeoSpace.X4,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2), content = badges)
        date?.let { NeoLabel(it) }
        if (note.isNotNullOrBlank()) {
            Text(text = note!!, style = Neo.type.bodyMedium.copy(color = colors.text))
        }
        val value = amount.toBigDecimal()
        StepAmount(
            amount = if (type == TransactionType.EXPENSE) value.negate() else value,
            signed = type == TransactionType.INCOME,
            prefix = NeoMath.currencySymbol(currency),
            color = if (type == TransactionType.INCOME) colors.inflow else colors.outflow,
            size = Neo.type.section.fontSize,
        )
        converted?.let {
            Text(text = it, style = Neo.type.caption.copy(color = colors.muted))
        }
    }
}

@Composable
private fun InitialRecordItem(
    loan: Loan,
    amount: Double,
    baseCurrency: String,
) {
    val timeFormatter = LocalTimeFormatter.current
    RecordCard(
        modifier = Modifier
            .padding(horizontal = NeoSpace.Screen)
            .testTag("loan_record_item"),
        badges = { TypeBadge(text = stringResource(id = R.string.initial_loan_record)) },
        date = loan.dateTime?.let { dateTime ->
            with(timeFormatter) {
                dateTime.format(TimeFormatter.Style.DateAndTime(includeWeekDay = true))
            }
        },
        note = loan.note,
        type = if (loan.type == LoanType.LEND) TransactionType.EXPENSE else TransactionType.INCOME,
        amount = amount,
        currency = baseCurrency,
    )
}

@Composable
private fun NoLoanRecordsEmptyState() {
    NeoEmptyState(
        title = stringResource(R.string.no_records),
        text = stringResource(R.string.no_records_for_the_loan),
        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
    )
}

private const val PERCENT = 100.0
private const val BarColumns = 24
private val ListBottomClearance = 48.dp

@Preview
@Composable
private fun Preview_Empty() {
    IvyWalletPreview {
        UI(
            LoanDetailsScreenState(
                baseCurrency = "BGN",
                loan = Loan(
                    name = "Loan 1",
                    amount = 4023.54,
                    color = Red.toArgb(),
                    type = LoanType.LEND,
                    dateTime = LocalDateTime.now()
                ),
                displayLoanRecords = persistentListOf(),
                amountPaid = 3821.00,
                loanTotalAmount = 4023.54,
                loanAmountPaid = 100.0,
                accounts = persistentListOf(),
                selectedLoanAccount = null,
                createLoanTransaction = false,
                isDeleteModalVisible = false,
                loanModalData = null,
                loanRecordModalData = null,
                waitModalVisible = false,
                dateTime = Instant.now()
            )
        ) {}
    }
}

/** For Preview purpose **/
private val testDateTime = LocalDateTime.of(2023, 4, 27, 0, 35)

@Preview
@Composable
private fun Preview_Records(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            LoanDetailsScreenState(
                baseCurrency = "BGN",
                loan = Loan(
                    name = "Loan 1",
                    amount = 4023.54,
                    color = Red.toArgb(),
                    type = LoanType.LEND,
                    dateTime = testDateTime,
                ),
                displayLoanRecords = persistentListOf(
                    DisplayLoanRecord(
                        LoanRecord(
                            amount = 123.45,
                            dateTime = testDateTime.minusDays(1).toInstant(ZoneOffset.UTC),
                            note = "Cash",
                            loanId = UUID.randomUUID(),
                            loanRecordType = LoanRecordType.INCREASE
                        )
                    ),
                    DisplayLoanRecord(
                        LoanRecord(
                            amount = 0.50,
                            dateTime = testDateTime.minusYears(1).toInstant(ZoneOffset.UTC),
                            loanId = UUID.randomUUID(),
                            loanRecordType = LoanRecordType.DECREASE
                        )
                    ),
                    DisplayLoanRecord(
                        LoanRecord(
                            amount = 1000.00,
                            dateTime = testDateTime.minusMonths(1).toInstant(ZoneOffset.UTC),
                            note = "Revolut",
                            loanId = UUID.randomUUID(),
                            loanRecordType = LoanRecordType.INCREASE
                        )
                    ),
                ),
                loanTotalAmount = 4023.54,
                amountPaid = 3821.00,
                loanAmountPaid = 100.0,
                accounts = persistentListOf(),
                selectedLoanAccount = null,
                createLoanTransaction = false,
                isDeleteModalVisible = false,
                loanModalData = null,
                loanRecordModalData = null,
                waitModalVisible = false,
                dateTime = Instant.now()
            )
        ) {}
    }
}

/** For screenshot testing */
@Composable
fun LoanDetailScreenUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview_Records(theme)
}