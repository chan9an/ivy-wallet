package com.ivy.domain.usecase.creditcard

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Where [today] falls in a card's monthly billing cycle.
 *
 * Rules (all dates local):
 * - A statement closes at the **end** of its statement day, so spends made on that day are on that statement.
 * - Days that don't exist in a month are clamped to its last day (31 → 30 Apr, 28/29 Feb).
 * - The payment due date of a statement is the first due day strictly after the statement date.
 * - [nextDueDate] is the due date of the last closed statement while it hasn't passed, otherwise the due
 *   date of the statement that is still open.
 */
data class BillingCycle(
    /** The most recent statement date strictly before [today] (the last closed statement). */
    val lastStatementDate: LocalDate,
    /** First day of the open cycle: the day after [lastStatementDate]. */
    val cycleStart: LocalDate,
    /** The open cycle closes at the end of this day; may be [today]. */
    val nextStatementDate: LocalDate,
    /** Payment due date of the statement that closed on [lastStatementDate]. */
    val lastStatementDueDate: LocalDate,
    val nextDueDate: LocalDate,
    val daysUntilDue: Long,
    /** Days until the open cycle closes; 0 on the statement day itself. */
    val daysLeftInCycle: Long,
) {
    /** True once the last statement's due date has passed (its dues, if any, are overdue). */
    val lastStatementDuePassed: Boolean get() = nextDueDate != lastStatementDueDate

    companion object {
        fun of(statementDay: Int, dueDay: Int, today: LocalDate): BillingCycle {
            val sd = statementDay.coerceIn(MIN_DAY, MAX_DAY)
            val dd = dueDay.coerceIn(MIN_DAY, MAX_DAY)
            val thisMonth = YearMonth.from(today)

            val statementThisMonth = thisMonth.dayClamped(sd)
            val lastStatement = if (statementThisMonth < today) {
                statementThisMonth
            } else {
                thisMonth.minusMonths(1).dayClamped(sd)
            }
            val nextStatement = if (statementThisMonth >= today) {
                statementThisMonth
            } else {
                thisMonth.plusMonths(1).dayClamped(sd)
            }
            val lastDue = firstDueAfter(lastStatement, dd)
            val nextDue = if (today <= lastDue) lastDue else firstDueAfter(nextStatement, dd)

            return BillingCycle(
                lastStatementDate = lastStatement,
                cycleStart = lastStatement.plusDays(1),
                nextStatementDate = nextStatement,
                lastStatementDueDate = lastDue,
                nextDueDate = nextDue,
                daysUntilDue = ChronoUnit.DAYS.between(today, nextDue),
                daysLeftInCycle = ChronoUnit.DAYS.between(today, nextStatement),
            )
        }

        private fun firstDueAfter(date: LocalDate, dueDay: Int): LocalDate {
            val month = YearMonth.from(date)
            val sameMonth = month.dayClamped(dueDay)
            return if (sameMonth > date) sameMonth else month.plusMonths(1).dayClamped(dueDay)
        }

        private fun YearMonth.dayClamped(day: Int): LocalDate = atDay(minOf(day, lengthOfMonth()))

        const val MIN_DAY = 1
        const val MAX_DAY = 31
    }
}
