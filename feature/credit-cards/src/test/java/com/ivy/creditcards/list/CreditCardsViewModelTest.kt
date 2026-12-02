package com.ivy.creditcards.list

import com.ivy.base.TestDispatchersProvider
import com.ivy.creditcards.reminder.CreditCardReminderScheduler
import com.ivy.data.db.dao.fake.FakeCreditCardDao
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CreditCardEntity
import com.ivy.data.model.AccountId
import com.ivy.data.model.CreditCardId
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.CreditCardRepository
import com.ivy.domain.usecase.creditcard.BillPayment
import com.ivy.domain.usecase.creditcard.CardMovement
import com.ivy.domain.usecase.creditcard.CreditCardCalculator
import com.ivy.domain.usecase.creditcard.CreditCardNetwork
import com.ivy.domain.usecase.creditcard.CreditCardOverview
import com.ivy.domain.usecase.creditcard.CreditCardOverviewLoader
import com.ivy.domain.usecase.creditcard.PayCardBillUseCase
import com.ivy.domain.usecase.creditcard.toTerms
import com.ivy.ui.neo.NeoCardFace
import com.ivy.ui.testing.ComposeViewModelTest
import com.ivy.ui.testing.runTest
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class CreditCardsViewModelTest : ComposeViewModelTest() {

    private val loader = mockk<CreditCardOverviewLoader>()
    private val cards = FakeCreditCardDao()
    private val accountDao = mockk<AccountDao>()
    private val payBill = mockk<PayCardBillUseCase>()
    private val scheduler = mockk<CreditCardReminderScheduler>(relaxed = true)
    private val cardAccount = AccountEntity(name = "Card", currency = "INR", color = 0, orderNum = 0.0)
    private val bank = AccountEntity(name = "Bank", currency = "INR", color = 0, orderNum = 1.0)
    private val usd = AccountEntity(name = "USD", currency = "USD", color = 0, orderNum = 2.0)

    private val travel = CreditCardEntity(
        name = "Travel",
        accountId = cardAccount.id,
        creditLimit = 100_000.0,
        safeSpendCap = 20_000.0,
        statementBalance = 12_000.0,
        statementEpochDay = LocalDate.parse("2026-03-05").toEpochDay(),
        statementDay = 5,
        dueDay = 25,
        lastDigits = "4821",
        face = "TITANIUM",
    )
    private val second = CreditCardEntity(name = "Second", creditLimit = 5_000.0, id = UUID.randomUUID())

    private fun overview(card: CreditCardEntity, linked: Boolean) = CreditCardOverview(
        card = card,
        network = CreditCardNetwork.AMEX,
        currency = "INR",
        accountName = if (linked) "Card" else null,
        status = CreditCardCalculator.status(
            terms = card.toTerms(hasLinkedAccount = linked),
            movements = listOf(CardMovement(LocalDate.parse("2026-03-10"), BigDecimal(5_000), CardMovement.Kind.SPEND)),
            today = LocalDate.parse("2026-03-20"),
        ),
    )

    private val timeProvider = mockk<com.ivy.base.time.TimeProvider>()
    private lateinit var viewModel: CreditCardsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        runBlocking { cards.save(travel) }
        coEvery { loader.loadAll() } answers {
            runBlocking { cards.findAll() }.map { overview(it, linked = it.accountId != null) }
        }
        coEvery { accountDao.findAll(any()) } returns listOf(cardAccount, bank, usd)
        every { timeProvider.localDateNow() } returns LocalDate.parse("2026-03-20")
        viewModel = CreditCardsViewModel(
            loader = loader,
            repository = CreditCardRepository(cards, cards, TestDispatchersProvider),
            accountDao = accountDao,
            payCardBill = payBill,
            reminderScheduler = scheduler,
            dispatchers = TestDispatchersProvider,
            timeProvider = timeProvider,
        )
    }

    @Test
    fun `statement, guardrail and deck for the selected card`() {
        viewModel.runTest {
            loading shouldBe false
            deck.single().run {
                name shouldBe "Travel"
                lastDigits shouldBe "4821"
                face shouldBe NeoCardFace.TITANIUM
                limit shouldBe "₹1,00,000"
            }
            val card = selected!!
            card.billed.toInt() shouldBe 12_000
            card.minDue.toInt() shouldBe 600
            card.cycleSpend.toInt() shouldBe 5_000
            card.cap shouldBe 20_000
            card.capLeft.toInt() shouldBe 15_000
            card.capRange shouldBe 10_000..100_000
            card.daysUntilDue shouldBe 5
            card.isLinked shouldBe true
            // the card's own account can't pay its bill; the default is the first account in its currency
            payFromOptions.map { it.name } shouldBe listOf("Bank", "USD")
            payFrom shouldBe AccountId(bank.id)
        }
    }

    @Test
    fun `turning the dial saves the card after a pause and reschedules its reminders`() {
        viewModel.runTest(listOf(CreditCardsEvent.SetCap(40_000), CreditCardsEvent.SetDueDay(10))) {
            // shown immediately, before the save lands
            selected!!.cap shouldBe 40_000
            selected!!.dueDay shouldBe 10
        }
        // runTest() resets Dispatchers.Main when it returns; the debounced save resumes on Main.
        Dispatchers.setMain(Dispatchers.Unconfined)
        Thread.sleep(SAVE_WAIT_MS)
        runBlocking { cards.findById(travel.id) }!!.run {
            safeSpendCap shouldBe 40_000.0
            dueDay shouldBe 10
        }
        coVerify { scheduler.reschedule(travel.id, any()) }
    }

    @Test
    fun `nudge toggle stores 80 percent`() {
        viewModel.runTest(listOf(CreditCardsEvent.SetCapNudge(true))) {}
        runBlocking { cards.findById(travel.id) }!!.capNudgeAt shouldBe 80
    }

    @Test
    fun `paying shows the paid state and undo reverts it`() {
        val payment = BillPayment.Transfer(BigDecimal(12_000), TransactionId(UUID.randomUUID()))
        coEvery { payBill.pay(travel.id, bank.id) } returns PayCardBillUseCase.Result.Paid(payment)
        coEvery { payBill.undo(payment) } returns Unit

        viewModel.runTest(listOf(CreditCardsEvent.PayBill)) {
            lastPayment?.toInt() shouldBe 12_000
            payError shouldBe null
        }
        viewModel.runTest(listOf(CreditCardsEvent.UndoPayment)) {
            lastPayment shouldBe null
        }
        coVerify { payBill.undo(payment) }
    }

    @Test
    fun `selecting another card and focusing a card from a reminder`() {
        runBlocking { cards.save(second.copy(orderNum = 1.0)) }
        viewModel.focusCardId = CreditCardId(second.id)

        viewModel.runTest {
            selectedIndex shouldBe 1
            selected!!.name shouldBe "Second"
            selected!!.isLinked shouldBe false
        }
        viewModel.runTest(listOf(CreditCardsEvent.SelectCard(0))) {
            selected!!.name shouldBe "Travel"
        }
    }

    @Test
    fun `cap dial range`() {
        CreditCardsViewModel.capRange(100_000) shouldBe (10_000..100_000 to 1_000)
        CreditCardsViewModel.capRange(250_500) shouldBe (10_000..251_000 to 1_000)
        CreditCardsViewModel.capRange(5_000) shouldBe (0..5_000 to 50)
    }

    private companion object {
        const val SAVE_WAIT_MS = 700L
    }
}
