package com.ivy.domain.usecase.creditcard

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class BillingCycleTest {

    private fun date(text: String) = LocalDate.parse(text)

    @Test
    fun `due date in the same month as the statement`() {
        // statement on the 5th, due on the 25th, today the 20th
        val cycle = BillingCycle.of(statementDay = 5, dueDay = 25, today = date("2026-03-20"))

        cycle.lastStatementDate shouldBe date("2026-03-05")
        cycle.cycleStart shouldBe date("2026-03-06")
        cycle.nextStatementDate shouldBe date("2026-04-05")
        cycle.nextDueDate shouldBe date("2026-03-25")
        cycle.daysUntilDue shouldBe 5
        cycle.daysLeftInCycle shouldBe 16
        cycle.lastStatementDuePassed shouldBe false
    }

    @Test
    fun `after the due date the next due belongs to the open cycle`() {
        val cycle = BillingCycle.of(statementDay = 5, dueDay = 25, today = date("2026-03-27"))

        cycle.lastStatementDueDate shouldBe date("2026-03-25")
        cycle.nextDueDate shouldBe date("2026-04-25")
        cycle.daysUntilDue shouldBe 29
        cycle.lastStatementDuePassed shouldBe true
    }

    @Test
    fun `on the due date itself it is still the last statement's due`() {
        val cycle = BillingCycle.of(statementDay = 5, dueDay = 25, today = date("2026-03-25"))

        cycle.nextDueDate shouldBe date("2026-03-25")
        cycle.daysUntilDue shouldBe 0
        cycle.lastStatementDuePassed shouldBe false
    }

    @Test
    fun `due date in the month after the statement`() {
        // statement on the 20th, due on the 10th of the next month
        val cycle = BillingCycle.of(statementDay = 20, dueDay = 10, today = date("2026-03-05"))

        cycle.lastStatementDate shouldBe date("2026-02-20")
        cycle.nextStatementDate shouldBe date("2026-03-20")
        cycle.nextDueDate shouldBe date("2026-03-10")
        cycle.daysUntilDue shouldBe 5
    }

    @Test
    fun `the statement day belongs to the cycle that closes on it`() {
        val cycle = BillingCycle.of(statementDay = 15, dueDay = 5, today = date("2026-03-15"))

        cycle.lastStatementDate shouldBe date("2026-02-15")
        cycle.nextStatementDate shouldBe date("2026-03-15")
        cycle.daysLeftInCycle shouldBe 0
    }

    @Test
    fun `day 31 is clamped to short months`() {
        val cycle = BillingCycle.of(statementDay = 31, dueDay = 31, today = date("2026-03-01"))

        cycle.lastStatementDate shouldBe date("2026-02-28")
        cycle.nextStatementDate shouldBe date("2026-03-31")
        cycle.nextDueDate shouldBe date("2026-03-31")
    }

    @Test
    fun `leap year february`() {
        val cycle = BillingCycle.of(statementDay = 30, dueDay = 18, today = date("2028-03-10"))

        cycle.lastStatementDate shouldBe date("2028-02-29")
        cycle.nextDueDate shouldBe date("2028-03-18")
    }

    @Test
    fun `same statement and due day means due a month later`() {
        val cycle = BillingCycle.of(statementDay = 10, dueDay = 10, today = date("2026-03-11"))

        cycle.lastStatementDate shouldBe date("2026-03-10")
        cycle.nextDueDate shouldBe date("2026-04-10")
    }

    @Test
    fun `year boundary`() {
        val cycle = BillingCycle.of(statementDay = 28, dueDay = 15, today = date("2026-12-30"))

        cycle.lastStatementDate shouldBe date("2026-12-28")
        cycle.nextStatementDate shouldBe date("2027-01-28")
        cycle.nextDueDate shouldBe date("2027-01-15")
        cycle.daysUntilDue shouldBe 16
    }

    @Test
    fun `out of range days are coerced`() {
        val cycle = BillingCycle.of(statementDay = 0, dueDay = 99, today = date("2026-04-10"))

        cycle.lastStatementDate shouldBe date("2026-04-01")
        cycle.nextDueDate shouldBe date("2026-04-30")
    }

    @Test
    fun `reminders 3 days before and on the due date`() {
        val today = date("2026-03-20")
        val cycle = BillingCycle.of(statementDay = 5, dueDay = 25, today = today)

        CreditCardReminders.upcoming(cycle, today).map { it.date to it.daysBefore } shouldBe listOf(
            date("2026-03-22") to 3L,
            date("2026-03-25") to 0L,
        )
    }

    @Test
    fun `past reminders are dropped`() {
        val today = date("2026-03-24")
        val cycle = BillingCycle.of(statementDay = 5, dueDay = 25, today = today)

        CreditCardReminders.upcoming(cycle, today).map { it.daysBefore } shouldBe listOf(0L)
    }

    @Test
    fun `next reminder is 3 days before at 9am`() {
        val next = CreditCardReminders.nextToSchedule(5, 25, LocalDateTime.parse("2026-03-20T12:00")) { false }

        next?.at shouldBe LocalDateTime.parse("2026-03-22T09:00")
        next?.reminder?.daysBefore shouldBe 3L
    }

    @Test
    fun `a reminder for today that is past 9am fires now unless already shown`() {
        val now = LocalDateTime.parse("2026-03-22T18:30")

        CreditCardReminders.nextToSchedule(5, 25, now) { false }?.at shouldBe now

        val afterShown = CreditCardReminders.nextToSchedule(5, 25, now) { it.key == "2026-03-25_3" }
        afterShown?.at shouldBe LocalDateTime.parse("2026-03-25T09:00")
    }

    @Test
    fun `after the due-day reminder the next cycle is scheduled`() {
        val now = LocalDateTime.parse("2026-03-25T09:00:05")
        val shown = setOf("2026-03-25_3", "2026-03-25_0")

        val next = CreditCardReminders.nextToSchedule(5, 25, now) { it.key in shown }

        next?.reminder?.dueDate shouldBe date("2026-04-25")
        next?.at shouldBe LocalDateTime.parse("2026-04-22T09:00")
    }

    @Test
    fun `reminder lead time follows the card setting`() {
        val today = date("2026-03-10")
        val cycle = BillingCycle.of(statementDay = 5, dueDay = 25, today = today)

        CreditCardReminders.upcoming(cycle, today, remindDaysBefore = 7).map { it.date } shouldBe listOf(
            date("2026-03-18"),
            date("2026-03-25"),
        )
        // 0 = only on the due date; huge values are capped at 14 days
        CreditCardReminders.upcoming(cycle, today, remindDaysBefore = 0).map { it.daysBefore } shouldBe listOf(0L)
        CreditCardReminders.daysBefore(40) shouldBe listOf(14L, 0L)
        val next = CreditCardReminders.nextToSchedule(
            statementDay = 5,
            dueDay = 25,
            now = LocalDateTime.parse("2026-03-10T08:00"),
            remindDaysBefore = 7,
        ) { false }
        next?.at shouldBe LocalDateTime.parse("2026-03-18T09:00")
    }
}
