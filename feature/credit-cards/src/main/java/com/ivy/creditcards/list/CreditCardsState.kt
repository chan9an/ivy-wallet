package com.ivy.creditcards.list

import androidx.compose.runtime.Immutable
import com.ivy.creditcards.edit.AccountOptionUi
import com.ivy.data.model.AccountId
import com.ivy.data.model.CreditCardId
import com.ivy.domain.usecase.creditcard.BillPaymentError
import com.ivy.ui.neo.components.DeckCard
import kotlinx.collections.immutable.ImmutableList
import java.math.BigDecimal

@Immutable
@Suppress("DataClassTypedIDs") // already typed ids; detekt-explicit 0.0.8 flags every `*Id` name
data class CreditCardsState(
    val loading: Boolean,
    val deck: ImmutableList<DeckCard>,
    val selectedIndex: Int,
    /** `null` while loading or without cards. */
    val selected: SelectedCardUi?,
    /** Accounts the bill can be paid from (not the card's own account). */
    val payFromOptions: ImmutableList<AccountOptionUi>,
    val payFrom: AccountId?,
    /** 0 = safe cap dial, 1 = due day dial, 2 = statement day dial. */
    val guardrailTab: Int,
    /** Set right after paying, for "Paid · Undo". */
    val lastPayment: BigDecimal?,
    val payError: BillPaymentError?,
)

/** Everything the statement, guardrail and settings cards show for the selected card. Money in card currency. */
@Immutable
@Suppress("DataClassTypedIDs") // already typed ids; detekt-explicit 0.0.8 flags every `*Id` name
data class SelectedCardUi(
    val id: CreditCardId,
    val name: String,
    val currencyPrefix: String,
    val isLinked: Boolean,
    /** Billed dues still to pay. */
    val billed: BigDecimal,
    /** 5 % of [billed], rounded up. */
    val minDue: BigDecimal,
    val daysUntilDue: Long,
    val isOverdue: Boolean,
    val dueDate: String,
    val outstanding: BigDecimal,
    val unbilled: BigDecimal,
    val available: BigDecimal,
    /** Outstanding / limit, 0..1+ ; `null` without a limit. */
    val limitFraction: Float?,
    val cycleSpend: BigDecimal,
    val cap: Int,
    val capRange: IntRange,
    val capStep: Int,
    val hasCap: Boolean,
    /** Cap − cycle spend (negative = over). */
    val capLeft: BigDecimal,
    val perDay: BigDecimal,
    val daysLeftInCycle: Long,
    val dueDay: Int,
    /** Day of month the statement closes (1–31) and the date of the last closed statement for it. */
    val statementDay: Int,
    val statementDateLabel: String,
    val remindersEnabled: Boolean,
    val remindDaysBefore: Int,
    val nudgeEnabled: Boolean,
    val nudgePercent: Int,
    /** Date of the last statement when a standalone card needs its balance re-entered. */
    val statementToUpdate: String?,
)
