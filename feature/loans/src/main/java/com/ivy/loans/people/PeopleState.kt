package com.ivy.loans.people

import androidx.compose.runtime.Immutable
import com.ivy.data.model.LoanType
import kotlinx.collections.immutable.ImmutableList
import java.math.BigDecimal
import java.util.UUID

enum class PersonStatus { OWES_YOU, YOU_OWE, SETTLED }

@Immutable
data class PeopleState(
    val loading: Boolean,
    val currency: String,
    /** Total remaining on all loans you gave, e.g. "1,200.00 INR". */
    val owedToYou: String,
    /** Total remaining on all loans you took. */
    val youOwe: String,
    /** Already filtered by [showSettled]. */
    val people: ImmutableList<PersonUi>,
    val showSettled: Boolean,
    val settledCount: Int,
    /** Number of people with at least one loan, settled or not. */
    val totalPeople: Int,
    val currencyPrefix: String,
    val owedToYouAmount: BigDecimal,
    val youOweAmount: BigDecimal,
    /** Positive: you're owed more than you owe. */
    val netAmount: BigDecimal,
    /** The person just settled with the slide; shows "All square" with Undo. */
    val justSettled: JustSettledUi?,
)

@Immutable
data class JustSettledUi(val key: String, val name: String)

@Immutable
data class PersonUi(
    /** Case-insensitive, trimmed name: the id of the person. */
    val key: String,
    val name: String,
    val status: PersonStatus,
    /** The net amount, formatted with the currency. Empty when settled. */
    val amount: String,
    val expanded: Boolean,
    val loans: ImmutableList<PersonLoanUi>,
    /** |net|, for the slide label and the header amount. */
    val netAmount: BigDecimal,
    val total: BigDecimal,
    val paid: BigDecimal,
    val remaining: BigDecimal,
    /** paid / total, 0..1. */
    val repaidFraction: Float,
)

@Immutable
@Suppress("DataClassTypedIDs") // passed straight to LoanDetailsScreen(loanId: UUID)
data class PersonLoanUi(
    val loanId: UUID,
    val type: LoanType,
    /** The loan's note, if any. */
    val note: String?,
    val remaining: String,
    val total: String,
    val paid: String,
    val settled: Boolean,
    /** Newest first; includes the loan's initial amount. */
    val history: ImmutableList<HistoryEntryUi>,
)

@Immutable
data class HistoryEntryUi(
    /** `yyyy-MM-dd HH:mm`, empty if unknown. */
    val dateTime: String,
    val note: String?,
    /** Formatted with the currency, always positive. */
    val amount: String,
    /** True when it adds to the loan, false when it is a repayment. */
    val isIncrease: Boolean,
    val isInterest: Boolean,
)
