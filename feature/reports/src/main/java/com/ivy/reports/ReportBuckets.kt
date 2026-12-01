package com.ivy.reports

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.UUID

enum class BucketMode { DAY, WEEK }

/** Money of one day or week of the report. [balanceAfter] = income − expenses from the first bucket up to this one. */
data class ReportBucket(
    val start: LocalDate,
    val end: LocalDate,
    val income: BigDecimal,
    val expense: BigDecimal,
    val balanceAfter: BigDecimal,
)

/** Income and expenses of one account in the report. */
data class AccountTotals(val accountId: UUID, val income: BigDecimal, val expense: BigDecimal)

/** [category] = the category's id, `null` for uncategorized. */
data class CategorySpend(val category: UUID?, val amount: BigDecimal)

/**
 * Pure helpers for the Reports readout, dot columns and category bars, computed from the report's own
 * (already filtered) transactions so the ViewModel stays untouched. Planned (undated) transactions and
 * transfers are left out; amounts are summed as stored (no currency conversion), like the dot columns need.
 */
object ReportBuckets {

    fun build(
        transactions: List<Transaction>,
        mode: BucketMode,
        toLocalDate: (Instant) -> LocalDate,
    ): List<ReportBucket> {
        val dated = transactions.mapNotNull { trn -> trn.dateTime?.let { toLocalDate(it) to trn } }
            .filter { (_, trn) -> trn.type != TransactionType.TRANSFER }
        if (dated.isEmpty()) return emptyList()
        val first = bucketStart(dated.minOf { it.first }, mode)
        val last = bucketStart(dated.maxOf { it.first }, mode)
        val byStart = dated.groupBy { (date, _) -> bucketStart(date, mode) }

        var running = BigDecimal.ZERO
        return generateSequence(first) { next(it, mode) }
            .takeWhile { it <= last }
            .map { start ->
                val inBucket = byStart[start].orEmpty().map { it.second }
                val income = inBucket.sumOf(TransactionType.INCOME)
                val expense = inBucket.sumOf(TransactionType.EXPENSE)
                running += income - expense
                ReportBucket(start, next(start, mode).minusDays(1), income, expense, running)
            }
            .toList()
    }

    /** Spend of [bucket] relative to the average spend of all [buckets], e.g. 0.24 = 24 % above average. */
    fun vsAverage(bucket: ReportBucket, buckets: List<ReportBucket>): Float? {
        val average = if (buckets.isEmpty()) {
            BigDecimal.ZERO
        } else {
            buckets.fold(BigDecimal.ZERO) { acc, b -> acc + b.expense }
                .divide(BigDecimal(buckets.size), SCALE, RoundingMode.HALF_UP)
        }
        return average.takeIf { it.signum() != 0 }?.let {
            (bucket.expense.divide(it, SCALE, RoundingMode.HALF_UP) - BigDecimal.ONE).toFloat()
        }
    }

    /** Expenses by category, largest first. */
    fun categorySpend(transactions: List<Transaction>, limit: Int = TOP_CATEGORIES): List<CategorySpend> =
        transactions.filter { it.type == TransactionType.EXPENSE && it.dateTime != null }
            .groupBy { it.categoryId }
            .map { (category, trns) ->
                CategorySpend(category, trns.fold(BigDecimal.ZERO) { acc, t -> acc + t.amount.abs() })
            }
            .sortedByDescending { it.amount }
            .take(limit)

    /**
     * Income and expenses per account (transfers and planned transactions left out), biggest spender first.
     * Accounts without any movement are not listed.
     */
    fun accountTotals(transactions: List<Transaction>): List<AccountTotals> =
        transactions.filter { it.dateTime != null && it.type != TransactionType.TRANSFER }
            .groupBy { it.accountId }
            .map { (accountId, trns) ->
                AccountTotals(accountId, trns.sumOf(TransactionType.INCOME), trns.sumOf(TransactionType.EXPENSE))
            }
            .sortedWith(compareByDescending<AccountTotals> { it.expense }.thenByDescending { it.income })

    /** Start of a window of [size] columns that contains [selected], clamped to `0 until count`. */
    fun windowStart(selected: Int, count: Int, size: Int): Int =
        (selected - size / 2).coerceIn(0, (count - size).coerceAtLeast(0))

    fun bucketStart(date: LocalDate, mode: BucketMode): LocalDate = when (mode) {
        BucketMode.DAY -> date
        BucketMode.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    private fun next(start: LocalDate, mode: BucketMode): LocalDate = when (mode) {
        BucketMode.DAY -> start.plus(1, ChronoUnit.DAYS)
        BucketMode.WEEK -> start.plus(1, ChronoUnit.WEEKS)
    }

    private fun List<Transaction>.sumOf(type: TransactionType): BigDecimal =
        filter { it.type == type }.fold(BigDecimal.ZERO) { acc, t -> acc + t.amount.abs() }

    private const val SCALE = 6
    private const val TOP_CATEGORIES = 6
}
