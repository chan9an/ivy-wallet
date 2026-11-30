package com.ivy.domain.usecase.creditcard

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeCreditCardDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CreditCardEntity
import com.ivy.data.repository.CreditCardRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class PayCardBillUseCaseTest {

    private val loader = mockk<CreditCardOverviewLoader>()
    private val cards = FakeCreditCardDao()
    private val accounts = FakeAccountDao()
    private val transactions = FakeTransactionDao()
    private val timeProvider = mockk<TimeProvider> {
        every { utcNow() } returns Instant.parse("2026-03-20T10:00:00Z")
    }
    private val bank = AccountEntity(name = "Bank", currency = "INR", color = 0, orderNum = 0.0)
    private val usdBank = AccountEntity(name = "USD", currency = "USD", color = 0, orderNum = 1.0)
    private val cardAccount = AccountEntity(name = "Card", currency = "INR", color = 0, orderNum = 2.0)

    private val useCase = PayCardBillUseCase(
        overviewLoader = loader,
        creditCardRepository = CreditCardRepository(cards, cards, TestDispatchersProvider),
        accountDao = accounts,
        settingsDao = FakeSettingsDao(),
        writeTransactionDao = transactions,
        dataObserver = DataObserver(),
        timeProvider = timeProvider,
        dispatchers = TestDispatchersProvider,
    )

    private suspend fun givenCard(linked: Boolean, billed: Int): CreditCardEntity {
        listOf(bank, usdBank, cardAccount).forEach { accounts.save(it) }
        val card = CreditCardEntity(
            name = "Millennia",
            accountId = if (linked) cardAccount.id else null,
            creditLimit = 100_000.0,
            statementBalance = billed.toDouble(),
            statementEpochDay = LocalDate.parse("2026-03-05").toEpochDay(),
            statementDay = 5,
            dueDay = 25,
        )
        cards.save(card)
        val status = CreditCardCalculator.status(card.toTerms(linked), emptyList(), LocalDate.parse("2026-03-20"))
        coEvery { loader.load(card.id) } returns CreditCardOverview(
            card = card,
            network = CreditCardNetwork.VISA,
            currency = "INR",
            accountName = if (linked) cardAccount.name else null,
            status = status,
        )
        return card
    }

    @Test
    fun `linked card is paid with a transfer into the card account, and undo deletes it`() = runTest {
        val card = givenCard(linked = true, billed = 12_000)

        val result = useCase.pay(card.id, fromAccountId = bank.id)

        val payment = result.shouldBeInstanceOf<PayCardBillUseCase.Result.Paid>().payment
            .shouldBeInstanceOf<BillPayment.Transfer>()
        payment.amount.toInt() shouldBe 12_000
        transactions.findAll().single().run {
            type shouldBe TransactionType.TRANSFER
            accountId shouldBe bank.id
            toAccountId shouldBe cardAccount.id
            amount shouldBe 12_000.0
            toAmount shouldBe 12_000.0
            title shouldBe "Millennia bill"
        }

        useCase.undo(payment)

        transactions.findAll() shouldBe emptyList()
    }

    @Test
    fun `standalone card clears its statement, and undo restores it`() = runTest {
        val card = givenCard(linked = false, billed = 4_500)

        val payment = useCase.pay(card.id, fromAccountId = null)
            .shouldBeInstanceOf<PayCardBillUseCase.Result.Paid>().payment

        cards.findById(card.id)!!.statementBalance shouldBe 0.0
        transactions.findAll() shouldBe emptyList()

        useCase.undo(payment)

        cards.findById(card.id)!!.statementBalance shouldBe 4_500.0
    }

    @Test
    fun `refusals`() = runTest {
        val paid = givenCard(linked = true, billed = 0)
        useCase.pay(paid.id, bank.id) shouldBe PayCardBillUseCase.Result.Failed(BillPaymentError.NOTHING_DUE)

        val card = givenCard(linked = true, billed = 1_000)
        useCase.pay(card.id, null) shouldBe PayCardBillUseCase.Result.Failed(BillPaymentError.NO_SOURCE_ACCOUNT)
        useCase.pay(card.id, cardAccount.id) shouldBe PayCardBillUseCase.Result.Failed(BillPaymentError.SAME_ACCOUNT)
        useCase.pay(card.id, usdBank.id) shouldBe PayCardBillUseCase.Result.Failed(BillPaymentError.CURRENCY_MISMATCH)

        coEvery { loader.load(any()) } returns null
        useCase.pay(UUID.randomUUID(), bank.id) shouldBe
            PayCardBillUseCase.Result.Failed(BillPaymentError.CARD_NOT_FOUND)
        transactions.findAll() shouldBe emptyList()
    }
}
