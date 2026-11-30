package com.ivy.domain.usecase.loan

import com.ivy.base.model.LoanRecordType
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.model.LoanType
import com.ivy.domain.usecase.aiimport.LoanWithRecords
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

class PeopleLedgerTest {

    private fun num(value: BigDecimal) = value.stripTrailingZeros().toPlainString()

    private fun loan(
        name: String,
        type: LoanType,
        amount: Double,
        vararg records: Triple<LoanRecordType, Double, Boolean>,
    ): LoanWithRecords {
        val entity = LoanEntity(name = name, amount = amount, type = type)
        return LoanWithRecords(
            entity,
            records.map { (recordType, value, interest) ->
                LoanRecordEntity(
                    loanId = entity.id,
                    amount = value,
                    dateTime = Instant.EPOCH,
                    interest = interest,
                    loanRecordType = recordType,
                )
            }
        )
    }

    private fun dec(value: Double, interest: Boolean = false) = Triple(LoanRecordType.DECREASE, value, interest)
    private fun inc(value: Double, interest: Boolean = false) = Triple(LoanRecordType.INCREASE, value, interest)

    // ---- LoanBalance (same math the Loans screen used before) ----

    @Test
    fun `balance adds increases to the total and decreases to paid`() {
        val balance = LoanBalance.of(100.0, listOf(inc(50.0), dec(30.0), dec(20.0)).toRecords())
        num(balance.total) shouldBe "150"
        num(balance.paid) shouldBe "50"
        num(balance.remaining) shouldBe "100"
        (kotlin.math.abs(balance.percentPaid - 50.0 / 150.0) < 1e-9) shouldBe true
        balance.isSettled shouldBe false
    }

    @Test
    fun `balance ignores interest records and prefers the converted amount`() {
        val entity = LoanEntity(name = "A", amount = 100.0, type = LoanType.LEND)
        val records = listOf(
            LoanRecordEntity(
                loanId = entity.id,
                amount = 10.0,
                dateTime = Instant.EPOCH,
                interest = true,
                loanRecordType = LoanRecordType.INCREASE,
            ),
            LoanRecordEntity(
                loanId = entity.id,
                amount = 10.0,
                convertedAmount = 40.0,
                dateTime = Instant.EPOCH,
                loanRecordType = LoanRecordType.DECREASE,
            ),
        )
        val balance = LoanBalance.of(entity.amount, records)
        num(balance.total) shouldBe "100"
        num(balance.paid) shouldBe "40"
    }

    @Test
    fun `balance is exact in decimals and settled at zero`() {
        val balance = LoanBalance.of(0.3, listOf(dec(0.1), dec(0.2)).toRecords())
        balance.isSettled shouldBe true
        balance.percentPaid shouldBe 1.0
        LoanBalance.of(0.0, emptyList()).percentPaid shouldBe 0.0
    }

    private fun List<Triple<LoanRecordType, Double, Boolean>>.toRecords(): List<LoanRecordEntity> = map {
        LoanRecordEntity(
            loanId = UUID.randomUUID(),
            amount = it.second,
            dateTime = Instant.EPOCH,
            interest = it.third,
            loanRecordType = it.first,
        )
    }

    // ---- grouping ----

    @Test
    fun `loans are grouped case-insensitively by trimmed name`() {
        val summary = PeopleLedger.group(
            listOf(
                loan("Alice", LoanType.LEND, 100.0),
                loan("  alice ", LoanType.LEND, 50.0),
                loan("ALICE", LoanType.BORROW, 30.0),
                loan("Bob", LoanType.BORROW, 20.0),
            )
        )
        summary.people.map { it.name } shouldBe listOf("Alice", "Bob")
        val alice = summary.people.first()
        alice.loans.size shouldBe 3
        num(alice.owedToYou) shouldBe "150"
        num(alice.youOwe) shouldBe "30"
        num(alice.net) shouldBe "120"
    }

    @Test
    fun `totals match the sums the loans screen shows`() {
        val summary = PeopleLedger.group(
            listOf(
                loan("Alice", LoanType.LEND, 100.0, dec(40.0)),
                loan("Bob", LoanType.LEND, 10.0),
                loan("Carol", LoanType.BORROW, 70.0, dec(20.0)),
            )
        )
        num(summary.totalOwedToYou) shouldBe "70"
        num(summary.totalYouOwe) shouldBe "50"
    }

    @Test
    fun `a person is settled when the net is zero and settled people sort last`() {
        val summary = PeopleLedger.group(
            listOf(
                loan("Zed", LoanType.LEND, 100.0, dec(100.0)),
                loan("Small", LoanType.LEND, 5.0),
                loan("Big", LoanType.BORROW, 500.0),
                loan("Even", LoanType.LEND, 10.0),
                loan("even", LoanType.BORROW, 10.0),
            )
        )
        summary.people.map { it.name } shouldBe listOf("Big", "Small", "Even", "Zed")
        summary.people.map { it.isSettled } shouldBe listOf(false, false, true, true)
    }

    @Test
    fun `no loans means no people and zero totals`() {
        val summary = PeopleLedger.group(emptyList())
        summary.people shouldBe emptyList()
        num(summary.totalOwedToYou) shouldBe "0"
    }
}
