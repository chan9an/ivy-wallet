package com.ivy.loans.people

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.model.LoanRecordType
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.LoanType
import com.ivy.ui.testing.ComposeViewModelTest
import com.ivy.ui.testing.runTest
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class PeopleViewModelTest : ComposeViewModelTest() {

    private val loanDao = mockk<LoanDao>()
    private val loanRecordDao = mockk<LoanRecordDao>()
    private val settingsDao = mockk<SettingsDao>()
    private val timeProvider = mockk<TimeProvider>()
    private val settler = mockk<PersonSettler>()

    private val aliceLend = LoanEntity(name = "Alice", amount = 500.0, type = LoanType.LEND, note = "Trip")
    private val aliceMore = LoanEntity(name = " alice", amount = 100.0, type = LoanType.LEND)
    private val bobSettled = LoanEntity(name = "Bob", amount = 50.0, type = LoanType.BORROW)
    private val records = listOf(
        LoanRecordEntity(
            loanId = aliceLend.id,
            amount = 200.0,
            dateTime = Instant.parse("2026-11-01T10:00:00Z"),
            note = "Part payment",
            loanRecordType = LoanRecordType.DECREASE,
        ),
        LoanRecordEntity(
            loanId = bobSettled.id,
            amount = 50.0,
            dateTime = Instant.parse("2026-11-02T10:00:00Z"),
            loanRecordType = LoanRecordType.DECREASE,
        ),
    )

    private lateinit var viewModel: PeopleViewModel

    private fun newViewModel() =
        PeopleViewModel(loanDao, loanRecordDao, settingsDao, timeProvider, TestDispatchersProvider, settler)

    @Before
    fun setup() {
        coEvery { loanDao.findAll() } returns listOf(aliceLend, aliceMore, bobSettled)
        coEvery { loanRecordDao.findAll() } returns records
        coEvery { settingsDao.findFirst() } returns mockk<SettingsEntity>(relaxed = true) {
            every { currency } returns "INR"
        }
        every { timeProvider.getZoneId() } returns ZoneId.of("UTC")
        viewModel = newViewModel()
    }

    @Test
    fun `groups loans by person and hides settled people by default`() {
        viewModel.runTest {
            loading shouldBe false
            people.map { it.name } shouldBe listOf("Alice")
            people.single().status shouldBe PersonStatus.OWES_YOU
            people.single().amount shouldContain "400"
            settledCount shouldBe 1
            totalPeople shouldBe 2
            owedToYou shouldContain "400"
        }
    }

    @Test
    fun `settled people show up when the filter is on`() {
        viewModel.runTest(listOf(PeopleEvent.ToggleShowSettled)) {
            showSettled shouldBe true
            people.map { it.name } shouldBe listOf("Alice", "Bob")
            people.last().status shouldBe PersonStatus.SETTLED
            people.last().amount shouldBe ""
        }
    }

    @Test
    fun `toggling a person expands the itemized history, newest first`() {
        viewModel.runTest(listOf(PeopleEvent.TogglePerson("alice"))) {
            val alice = people.single()
            alice.expanded shouldBe true
            val trip = alice.loans.first { it.note == "Trip" }
            trip.history.map { it.isIncrease } shouldBe listOf(false, true)
            trip.history.first().note shouldBe "Part payment"
            trip.settled shouldBe false
        }
        // A fresh ViewModel: the one above keeps Alice expanded.
        newViewModel().runTest(
            listOf(PeopleEvent.TogglePerson("alice"), PeopleEvent.TogglePerson("alice"))
        ) {
            people.single().expanded shouldBe false
        }
    }

    @Test
    fun `summary amounts for the bento`() {
        viewModel.runTest {
            owedToYouAmount.toInt() shouldBe 400
            youOweAmount.toInt() shouldBe 0
            netAmount.toInt() shouldBe 400
            currencyPrefix shouldBe "₹"
            val alice = people.single()
            alice.netAmount.toInt() shouldBe 400
            alice.total.toInt() shouldBe 600
            alice.paid.toInt() shouldBe 200
            alice.remaining.toInt() shouldBe 400
            alice.repaidFraction shouldBe (200f / 600f)
        }
    }

    @Test
    fun `sliding to settle records the repayments and shows all square until undo`() {
        val recordId = UUID.randomUUID()
        coEvery { settler.settle(any(), any()) } returns listOf(recordId)
        coEvery { settler.undo(any()) } returns Unit

        viewModel.runTest(listOf(PeopleEvent.SettlePerson("alice"))) {
            justSettled?.name shouldBe "Alice"
            // still listed (as "All square") even though settled people are hidden
            people.map { it.key } shouldBe listOf("alice")
        }
        coVerify { settler.settle(match { loans -> loans.size == 2 }, any()) }

        viewModel.runTest(listOf(PeopleEvent.UndoSettle)) {
            justSettled shouldBe null
        }
        coVerify { settler.undo(listOf(recordId)) }
    }
}
