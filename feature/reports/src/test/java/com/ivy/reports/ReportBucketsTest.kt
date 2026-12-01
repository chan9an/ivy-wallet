package com.ivy.reports

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

class ReportBucketsTest {

    private val account = UUID.randomUUID()
    private val food = UUID.randomUUID()
    private val rent = UUID.randomUUID()
    private val toDate: (Instant) -> LocalDate = { it.atZone(ZoneOffset.UTC).toLocalDate() }

    private fun trn(type: TransactionType, amount: Int, day: String, category: UUID? = null) = Transaction(
        accountId = account,
        type = type,
        amount = BigDecimal(amount),
        dateTime = Instant.parse("${day}T10:00:00Z"),
        categoryId = category,
    )

    private val transactions = listOf(
        trn(TransactionType.INCOME, 5000, "2026-11-02"), // Monday
        trn(TransactionType.EXPENSE, 300, "2026-11-02", food),
        trn(TransactionType.EXPENSE, 1200, "2026-11-04", rent),
        trn(TransactionType.EXPENSE, 600, "2026-11-10", food), // next week
        trn(TransactionType.TRANSFER, 999, "2026-11-05"),
        trn(TransactionType.EXPENSE, 50, "2026-11-03").copy(dateTime = null), // planned
    )

    @Test
    fun `day buckets cover every day with a running balance`() {
        val days = ReportBuckets.build(transactions, BucketMode.DAY, toDate)

        days.size shouldBe 9 // 2nd .. 10th
        days.first().run {
            start shouldBe LocalDate.parse("2026-11-02")
            income.toInt() shouldBe 5000
            expense.toInt() shouldBe 300
            balanceAfter.toInt() shouldBe 4700
        }
        days[1].expense.toInt() shouldBe 0 // the planned one is ignored
        days[2].balanceAfter.toInt() shouldBe 3500
        days.last().balanceAfter.toInt() shouldBe 2900
    }

    @Test
    fun `week buckets start on monday and ignore transfers`() {
        val weeks = ReportBuckets.build(transactions, BucketMode.WEEK, toDate)

        weeks.map { it.start } shouldBe listOf(LocalDate.parse("2026-11-02"), LocalDate.parse("2026-11-09"))
        weeks[0].end shouldBe LocalDate.parse("2026-11-08")
        weeks[0].expense.toInt() shouldBe 1500
        weeks[1].expense.toInt() shouldBe 600
    }

    @Test
    fun `spend compared with the average`() {
        val weeks = ReportBuckets.build(transactions, BucketMode.WEEK, toDate)

        // average 1050
        ReportBuckets.vsAverage(weeks[0], weeks)!! shouldBe (0.4286f plusOrMinus 0.001f)
        ReportBuckets.vsAverage(weeks[1], weeks)!! shouldBe (-0.4286f plusOrMinus 0.001f)
        ReportBuckets.vsAverage(weeks[0], emptyList()) shouldBe null
    }

    @Test
    fun `category spend is sorted, largest first`() {
        ReportBuckets.categorySpend(transactions).map { it.category to it.amount.toInt() } shouldBe listOf(
            rent to 1200,
            food to 900,
        )
    }

    @Test
    fun `column window follows the selection`() {
        ReportBuckets.windowStart(selected = 0, count = 30, size = 14) shouldBe 0
        ReportBuckets.windowStart(selected = 20, count = 30, size = 14) shouldBe 13
        ReportBuckets.windowStart(selected = 29, count = 30, size = 14) shouldBe 16
        ReportBuckets.windowStart(selected = 3, count = 5, size = 8) shouldBe 0
    }

    @Test
    fun `account totals split income and spending per account, biggest spender first`() {
        val card = UUID.randomUUID()
        val all = transactions + listOf(
            trn(TransactionType.EXPENSE, 4000, "2026-11-06").copy(accountId = card),
            trn(TransactionType.INCOME, 100, "2026-11-06").copy(accountId = card),
        )

        val totals = ReportBuckets.accountTotals(all)

        totals.map { it.accountId } shouldBe listOf(card, account)
        totals[0].expense.toInt() shouldBe 4000
        totals[0].income.toInt() shouldBe 100
        // the transfer and the planned transaction are not counted
        totals[1].expense.toInt() shouldBe 2100
        totals[1].income.toInt() shouldBe 5000
    }

    @Test
    fun `account totals of nothing is empty`() {
        ReportBuckets.accountTotals(emptyList()) shouldBe emptyList()
    }

    @Test
    fun `no dated transactions means no buckets`() {
        ReportBuckets.build(emptyList(), BucketMode.DAY, toDate) shouldBe emptyList()
    }
}
