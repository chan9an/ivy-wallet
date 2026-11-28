package com.ivy.domain.usecase.loan

import com.ivy.base.model.LoanRecordType
import com.ivy.data.db.entity.LoanRecordEntity
import java.math.BigDecimal
import java.math.MathContext

/**
 * The single source of truth for a loan's numbers, used by the Loans screens, the People screen and
 * the AI import planner.
 *
 * - [total]: the loan's amount plus every INCREASE record (interest records are ignored).
 * - [paid]: the sum of DECREASE records (interest records are ignored).
 * - Records use `convertedAmount ?: amount`, i.e. the amount in the loan account's currency.
 */
data class LoanBalance(
    val total: BigDecimal,
    val paid: BigDecimal,
) {
    /** What is still owed: positive = open, zero = settled. */
    val remaining: BigDecimal get() = total - paid

    /** `paid / total`, 0 when the total is 0. */
    val percentPaid: Double
        get() = if (total.signum() != 0) paid.divide(total, MathContext.DECIMAL64).toDouble() else 0.0

    val isSettled: Boolean get() = remaining.signum() == 0

    companion object {
        fun of(loanAmount: Double, records: List<LoanRecordEntity>): LoanBalance {
            var total = BigDecimal.valueOf(loanAmount)
            var paid = BigDecimal.ZERO
            for (record in records) {
                if (record.interest) continue
                val value = BigDecimal.valueOf(record.convertedAmount ?: record.amount)
                when (record.loanRecordType) {
                    LoanRecordType.DECREASE -> paid += value
                    LoanRecordType.INCREASE -> total += value
                }
            }
            return LoanBalance(total = total, paid = paid)
        }
    }
}
