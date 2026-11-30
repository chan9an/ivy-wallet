package com.ivy.domain.usecase.creditcard

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.domain.usecase.creditcard.CardMovement.Kind.PAYMENT
import com.ivy.domain.usecase.creditcard.CardMovement.Kind.SPEND
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

class CreditCardCalculatorTest {

    private fun date(text: String) = LocalDate.parse(text)
    private fun num(value: BigDecimal?) = value?.stripTrailingZeros()?.toPlainString()
    private fun spend(day: String, amount: Int) = CardMovement(date(day), BigDecimal(amount), SPEND)
    private fun payment(day: String, amount: Int) = CardMovement(date(day), BigDecimal(amount), PAYMENT)

    private fun terms(
        limit: Int = 100_000,
        cap: Int? = null,
        statementBalance: Int = 0,
        statementDate: String? = null,
        linked: Boolean = true,
    ) = CardTerms(
        creditLimit = BigDecimal(limit),
        safeSpendCap = cap?.let(::BigDecimal),
        statementBalance = BigDecimal(statementBalance),
        statementDate = statementDate?.let(::date),
        statementDay = 5,
        dueDay = 25,
        hasLinkedAccount = linked,
    )

    // statement on the 5th, due on the 25th; today 2026-03-20 → last statement 03-05, open cycle 03-06..04-05

    @Test
    fun `entered statement with partial payment and current spends`() {
        val status = CreditCardCalculator.status(
            terms = terms(cap = 20_000, statementBalance = 12_000, statementDate = "2026-03-05"),
            movements = listOf(
                spend("2026-03-05", 999), // on the statement day: already in the entered balance
                spend("2026-03-10", 3_000),
                spend("2026-03-18", 2_000),
                payment("2026-03-15", 5_000),
            ),
            today = date("2026-03-20"),
        )

        num(status.billedAtStatement) shouldBe "12000"
        num(status.paidSinceStatement) shouldBe "5000"
        num(status.billedRemaining) shouldBe "7000"
        num(status.currentCycleSpend) shouldBe "5000"
        num(status.unbilled) shouldBe "5000"
        num(status.totalOutstanding) shouldBe "12000"
        num(status.availableCredit) shouldBe "88000"
        status.limitUtilizationPercent shouldBe 12
        status.safeCapUtilizationPercent shouldBe 25
        num(status.safeCapRemaining) shouldBe "15000"
        status.isOverSafeCap shouldBe false
        status.isOverdue shouldBe false
        status.needsStatementUpdate shouldBe false
    }

    @Test
    fun `overpayment reduces the unbilled spends`() {
        val status = CreditCardCalculator.status(
            terms = terms(statementBalance = 1_000, statementDate = "2026-03-05"),
            movements = listOf(spend("2026-03-10", 3_000), payment("2026-03-12", 2_500)),
            today = date("2026-03-20"),
        )

        num(status.billedRemaining) shouldBe "0"
        num(status.unbilled) shouldBe "1500"
        num(status.totalOutstanding) shouldBe "1500"
    }

    @Test
    fun `an older entered statement is rolled forward with the linked account`() {
        // entered for the Feb 5 statement; spends/payments until Mar 5 make up the Mar 5 statement
        val status = CreditCardCalculator.status(
            terms = terms(statementBalance = 4_000, statementDate = "2026-02-05"),
            movements = listOf(
                payment("2026-02-20", 4_000),
                spend("2026-02-25", 1_500),
                spend("2026-03-05", 500),
                spend("2026-03-07", 800),
            ),
            today = date("2026-03-20"),
        )

        num(status.billedAtStatement) shouldBe "2000"
        num(status.billedRemaining) shouldBe "2000"
        num(status.unbilled) shouldBe "800"
        status.needsStatementUpdate shouldBe false
    }

    @Test
    fun `unpaid dues after the due date are overdue`() {
        val status = CreditCardCalculator.status(
            terms = terms(statementBalance = 3_000, statementDate = "2026-03-05"),
            movements = listOf(payment("2026-03-20", 1_000)),
            today = date("2026-03-27"),
        )

        status.cycle.nextDueDate shouldBe date("2026-04-25")
        num(status.billedRemaining) shouldBe "2000"
        status.isOverdue shouldBe true
    }

    @Test
    fun `paid in full is never overdue`() {
        val status = CreditCardCalculator.status(
            terms = terms(statementBalance = 3_000, statementDate = "2026-03-05"),
            movements = listOf(payment("2026-03-20", 3_000)),
            today = date("2026-03-27"),
        )

        status.isOverdue shouldBe false
        num(status.totalOutstanding) shouldBe "0"
    }

    @Test
    fun `over the safe cap`() {
        val status = CreditCardCalculator.status(
            terms = terms(limit = 50_000, cap = 10_000),
            movements = listOf(spend("2026-03-06", 7_000), spend("2026-03-19", 5_500)),
            today = date("2026-03-20"),
        )

        status.safeCapUtilizationPercent shouldBe 125
        num(status.safeCapRemaining) shouldBe "-2500"
        status.isOverSafeCap shouldBe true
        status.limitUtilizationPercent shouldBe 25
    }

    @Test
    fun `no limit and no cap give no percentages`() {
        val status = CreditCardCalculator.status(
            terms = terms(limit = 0),
            movements = listOf(spend("2026-03-10", 100)),
            today = date("2026-03-20"),
        )

        status.limitUtilizationPercent shouldBe null
        status.safeCapUtilizationPercent shouldBe null
        num(status.availableCredit) shouldBe "0"
    }

    @Test
    fun `future and pre-statement movements outside the window are ignored`() {
        val status = CreditCardCalculator.status(
            terms = terms(statementBalance = 1_000, statementDate = "2026-03-05"),
            movements = listOf(spend("2026-03-01", 9_999), spend("2026-03-21", 9_999)),
            today = date("2026-03-20"),
        )

        num(status.totalOutstanding) shouldBe "1000"
    }

    @Test
    fun `standalone card with an old statement needs a manual update`() {
        val status = CreditCardCalculator.status(
            terms = terms(statementBalance = 2_000, statementDate = "2026-02-05", linked = false),
            movements = emptyList(),
            today = date("2026-03-20"),
        )

        num(status.billedAtStatement) shouldBe "2000"
        status.needsStatementUpdate shouldBe true
    }

    @Test
    fun `transactions map to spends and payments`() {
        val card = UUID.randomUUID()
        val other = UUID.randomUUID()
        val time = Instant.parse("2026-03-10T10:00:00Z")
        fun trn(type: TransactionType, from: UUID, to: UUID? = null, amount: Double = 10.0, toAmount: Double? = null) =
            TransactionEntity(
                accountId = from,
                type = type,
                amount = amount,
                toAccountId = to,
                toAmount = toAmount,
                dateTime = time,
            )
        val planned = trn(TransactionType.EXPENSE, card).copy(dateTime = null)
        val transactions = listOf(
            trn(TransactionType.EXPENSE, card, amount = 100.0),
            trn(TransactionType.INCOME, card, amount = 20.0),
            trn(TransactionType.TRANSFER, card, to = other, amount = 30.0),
            trn(TransactionType.TRANSFER, other, to = card, amount = 40.0, toAmount = 45.0),
            trn(TransactionType.EXPENSE, other, amount = 999.0),
            planned,
        )

        val movements = CardMovements.from(card, transactions) { it.atZone(ZoneOffset.UTC).toLocalDate() }

        movements.map { it.kind to num(it.amount) } shouldBe listOf(
            SPEND to "100",
            PAYMENT to "20",
            SPEND to "30",
            PAYMENT to "45",
        )
        movements.all { it.date == date("2026-03-10") } shouldBe true
    }

    @Test
    fun `safe cap nudge fires at the configured percent, once per cycle key`() {
        val status = CreditCardCalculator.status(
            terms = terms(cap = 10_000),
            movements = listOf(spend("2026-03-10", 8_000)),
            today = date("2026-03-20"),
        )

        CreditCardReminders.shouldNudge(status, capNudgeAt = 80) shouldBe true
        CreditCardReminders.shouldNudge(status, capNudgeAt = 90) shouldBe false
        CreditCardReminders.shouldNudge(status, capNudgeAt = null) shouldBe false
        CreditCardReminders.nudgeKey(status.cycle) shouldBe "nudge_2026-03-06"

        val noCap = CreditCardCalculator.status(terms(), listOf(spend("2026-03-10", 8_000)), date("2026-03-20"))
        CreditCardReminders.shouldNudge(noCap, capNudgeAt = 80) shouldBe false
    }
}
