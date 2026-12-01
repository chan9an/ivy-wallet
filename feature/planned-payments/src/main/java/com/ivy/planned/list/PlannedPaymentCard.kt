package com.ivy.planned.list

import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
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
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.api.LocalTimeConverter
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.forDisplay
import com.ivy.legacy.utils.formatDateOnly
import com.ivy.legacy.utils.formatDateOnlyWithYear
import com.ivy.legacy.utils.isNotNullOrBlank
import com.ivy.legacy.utils.timeNowUTC
import com.ivy.legacy.utils.uppercaseLocal
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.ReceiptStub
import com.ivy.ui.neo.components.StepAmount
import com.ivy.wallet.ui.theme.Blue
import com.ivy.wallet.ui.theme.Green
import com.ivy.wallet.ui.theme.Orange
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID

@SuppressLint("ComposeModifierMissing")
@Composable
fun LazyItemScope.PlannedPaymentCard(
    baseCurrency: String,
    categories: ImmutableList<Category>,
    accounts: ImmutableList<Account>,
    plannedPayment: PlannedPaymentRule,
    onClick: (PlannedPaymentRule) -> Unit,
) {
    val account = accounts.find { it.id == plannedPayment.accountId }
    val currency = account?.currency ?: baseCurrency
    val colors = Neo.colors
    ReceiptStub(
        modifier = Modifier
            .padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X2)
            .clickable(
                role = Role.Button,
                onClick = hapticOnClick(HapticKind.CLICK) {
                    if (account != null) onClick(plannedPayment)
                },
            )
            .testTag("planned_payment_card"),
        stub = {
            RuleTextRow(
                oneTime = plannedPayment.oneTime,
                startDate = with(LocalTimeConverter.current) {
                    plannedPayment.startDate?.toLocalDateTime()
                },
                intervalN = plannedPayment.intervalN,
                intervalType = plannedPayment.intervalType
            )
        },
    ) {
        PlannedPaymentHeaderRow(
            plannedPayment = plannedPayment,
            categories = categories,
            accounts = accounts
        )

        if (plannedPayment.title.isNotNullOrBlank()) {
            Text(
                text = plannedPayment.title!!,
                style = Neo.type.section.copy(color = colors.text),
            )
        }

        val amount = plannedPayment.amount.toBigDecimal()
        StepAmount(
            amount = when (plannedPayment.type) {
                TransactionType.EXPENSE -> amount.negate()
                else -> amount
            },
            signed = plannedPayment.type == TransactionType.INCOME,
            prefix = NeoMath.currencySymbol(currency),
            size = Neo.type.title.fontSize,
            color = when (plannedPayment.type) {
                TransactionType.INCOME -> colors.inflow
                TransactionType.EXPENSE -> colors.outflow
                TransactionType.TRANSFER -> colors.text
            },
        )
    }
}

@Composable
private fun PlannedPaymentHeaderRow(
    plannedPayment: PlannedPaymentRule,
    categories: ImmutableList<Category>,
    accounts: ImmutableList<Account>
) {
    val nav = navigation()

    if (plannedPayment.type != TransactionType.TRANSFER) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
        ) {
            val category =
                plannedPayment.categoryId?.let { targetId -> categories.find { it.id.value == targetId } }
            if (category != null) {
                NeoChipButton(
                    text = category.name.value,
                    onClick = {
                        nav.navigateTo(
                            TransactionsScreen(
                                accountId = null,
                                categoryId = category.id.value
                            )
                        )
                    },
                )
            }

            val account = accounts.find { it.id == plannedPayment.accountId }
            NeoChipButton(
                text = account?.name ?: stringResource(R.string.deleted),
                color = Neo.colors.muted,
                onClick = {
                    account?.let {
                        nav.navigateTo(
                            TransactionsScreen(
                                accountId = account.id,
                                categoryId = null
                            )
                        )
                    }
                },
            )
        }
    }
}

/** The schedule line on the receipt's stub: "Planned for 12 Dec 2026" or "Starts 12 Dec · Repeats every 1 month". */
@Composable
private fun RuleTextRow(
    oneTime: Boolean,
    startDate: LocalDateTime?,
    intervalN: Int?,
    intervalType: IntervalType?
) {
    val text = if (oneTime) {
        stringResource(R.string.planned_for_uppercase) +
            (startDate?.toLocalDate()?.formatDateOnlyWithYear()?.uppercaseLocal()
                ?: stringResource(R.string.null_text))
    } else {
        val startDateFormatted = startDate?.toLocalDate()?.formatDateOnly()?.uppercaseLocal()
        val intervalTypeFormatted = intervalType?.forDisplay(intervalN ?: 0)?.uppercaseLocal()
        stringResource(R.string.starts_date, startDateFormatted ?: "") +
            " · " +
            stringResource(R.string.repeats_every, intervalN ?: 0, intervalTypeFormatted ?: "")
    }
    NeoLabel(text = text, color = Neo.colors.signalInk)
}

@Preview
@Composable
private fun Preview_oneTime() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val cash = Account(name = "Cash", Green.toArgb())
            val food = Category(
                name = NotBlankTrimmedString.unsafe("Food"),
                color = ColorInt(Blue.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            )

            item {
                Spacer(Modifier.height(68.dp))

                PlannedPaymentCard(
                    baseCurrency = "BGN",
                    categories = persistentListOf(food),
                    accounts = persistentListOf(cash),
                    plannedPayment = PlannedPaymentRule(
                        accountId = cash.id,
                        title = "Lidl pazar",
                        categoryId = food.id.value,
                        amount = 250.75,
                        startDate = timeNowUTC().plusDays(5).toInstant(ZoneOffset.UTC),
                        oneTime = true,
                        intervalType = null,
                        intervalN = null,
                        type = TransactionType.EXPENSE
                    )
                ) {}
            }
        }
    }
}

@Preview
@Composable
private fun Preview_recurring() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val account = Account(name = "Revolut", Blue.toArgb())
            val shisha = Category(
                name = NotBlankTrimmedString.unsafe("Shisha"),
                color = ColorInt(Orange.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            )

            item {
                Spacer(Modifier.height(68.dp))

                PlannedPaymentCard(
                    baseCurrency = "BGN",
                    categories = persistentListOf(shisha),
                    accounts = persistentListOf(account),
                    plannedPayment = PlannedPaymentRule(
                        accountId = account.id,
                        title = "Tabu",
                        categoryId = shisha.id.value,
                        amount = 250.75,
                        startDate = timeNowUTC().plusDays(5).toInstant(ZoneOffset.UTC),
                        oneTime = false,
                        intervalType = IntervalType.MONTH,
                        intervalN = 1,
                        type = TransactionType.EXPENSE
                    )
                ) {}
            }
        }
    }
}

@Preview
@Composable
private fun Preview_recurringError() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val account = Account(name = "Revolut", Blue.toArgb())
            val shisha = Category(
                name = NotBlankTrimmedString.unsafe("Shisha"),
                color = ColorInt(Orange.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            )

            item {
                Spacer(Modifier.height(68.dp))

                PlannedPaymentCard(
                    baseCurrency = "BGN",
                    categories = persistentListOf(shisha),
                    accounts = persistentListOf(account),
                    plannedPayment = PlannedPaymentRule(
                        accountId = account.id,
                        title = "Tabu",
                        categoryId = shisha.id.value,
                        amount = 250.75,
                        startDate = timeNowUTC().plusDays(5).toInstant(ZoneOffset.UTC),
                        oneTime = false,
                        intervalType = null,
                        intervalN = null,
                        type = TransactionType.EXPENSE
                    ),
                ) {}
            }
        }
    }
}
