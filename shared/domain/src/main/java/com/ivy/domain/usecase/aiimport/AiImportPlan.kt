package com.ivy.domain.usecase.aiimport

import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.TransactionEntity
import java.math.BigDecimal

/** An existing loan and all of its records, used to compute what is currently owed. */
data class LoanWithRecords(
    val loan: LoanEntity,
    val records: List<LoanRecordEntity>,
)

/**
 * The exact Room rows that saving a batch of AI items produces. Only **new** rows are listed:
 * existing loans are never modified (their owed amount is derived from their records),
 * so past amounts are never overwritten.
 */
@Suppress("DataClassDefaultValues") // warnings are optional
data class AiImportPlan(
    val transactions: List<TransactionEntity>,
    val loans: List<LoanEntity>,
    val loanRecords: List<LoanRecordEntity>,
    /** How each mentioned person's net balance changes, in order of first mention. */
    val balanceChanges: List<PersonBalanceChange>,
    /** Non-blocking notes for the preview, e.g. a repayment that is larger than what was owed. */
    val warnings: List<PlanWarning> = emptyList(),
) {
    val isEmpty: Boolean get() = transactions.isEmpty() && loans.isEmpty() && loanRecords.isEmpty()
}

/**
 * Net balance with a person. Positive = they owe me, negative = I owe them.
 * (Sum of owed amounts of their LEND loans minus the owed amounts of their BORROW loans.)
 */
data class PersonBalanceChange(
    val person: String,
    val before: BigDecimal,
    val after: BigDecimal,
)

data class PlanWarning(
    /** [AiImportItem.index] of the item the note is about. */
    val itemIndex: Int,
    val message: String,
)

sealed interface AiPlanError {
    data object NothingToImport : AiPlanError

    /** The preview must not offer saving items that still have ERROR issues. */
    data class InvalidItems(val indices: List<Int>) : AiPlanError

    /** The AI item can't be planned in this state, e.g. a transfer between accounts of different currencies. */
    data class Unsupported(val index: Int, val reason: String) : AiPlanError
}
