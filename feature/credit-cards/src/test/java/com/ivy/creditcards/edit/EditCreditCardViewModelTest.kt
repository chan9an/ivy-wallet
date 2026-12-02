package com.ivy.creditcards.edit

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.creditcards.reminder.CreditCardReminderScheduler
import com.ivy.data.db.dao.fake.FakeCreditCardDao
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CreditCardEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.AccountId
import com.ivy.data.model.CreditCardId
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CreditCardRepository
import com.ivy.domain.usecase.creditcard.CreditCardNetwork
import com.ivy.ui.neo.NeoCardFace
import com.ivy.ui.testing.ComposeViewModelTest
import com.ivy.ui.testing.runTest
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class EditCreditCardViewModelTest : ComposeViewModelTest() {

    private val cards = FakeCreditCardDao()
    private val accountDao = mockk<AccountDao>()
    private val settingsDao = mockk<SettingsDao>()
    private val accountRepository = mockk<AccountRepository>(relaxed = true)
    private val scheduler = mockk<CreditCardReminderScheduler>(relaxed = true)
    private val timeProvider = mockk<TimeProvider>()
    private val account = AccountEntity(name = "HDFC Card", currency = "INR", color = 0, orderNum = 0.0)

    private lateinit var viewModel: EditCreditCardViewModel

    @Before
    fun setup() {
        // start() launches on viewModelScope, which needs a Main dispatcher.
        Dispatchers.setMain(Dispatchers.Unconfined)
        coEvery { accountDao.findAll(any()) } returns listOf(account)
        coEvery { settingsDao.findFirstOrNull() } returns mockk<SettingsEntity>(relaxed = true) {
            every { currency } returns "INR"
        }
        every { timeProvider.localDateNow() } returns LocalDate.parse("2026-03-20")
        viewModel = EditCreditCardViewModel(
            creditCardDao = cards,
            repository = CreditCardRepository(cards, cards, TestDispatchersProvider),
            accountRepository = accountRepository,
            accountDao = accountDao,
            settingsDao = settingsDao,
            reminderScheduler = scheduler,
            timeProvider = timeProvider,
            dispatchers = TestDispatchersProvider,
        )
    }

    private fun storedCards() = runBlocking { cards.findAll() }

    @Test
    fun `a card saved without an account gets its own account so expenses can be paid by it`() {
        viewModel.start(null)
        viewModel.runTest(
            listOf(
                EditCreditCardEvent.NameChanged("Axis CC"),
                EditCreditCardEvent.LimitChanged("50000"),
                EditCreditCardEvent.Save,
            )
        ) {
            done shouldBe true
        }

        coVerify { accountRepository.save(any()) }
        (storedCards().single().accountId != null) shouldBe true
    }

    @Test
    fun `saving a new card stores it for the last closed statement and schedules reminders`() {
        viewModel.start(null)
        viewModel.runTest(
            listOf(
                EditCreditCardEvent.NameChanged("  Millennia "),
                EditCreditCardEvent.NetworkChanged(CreditCardNetwork.RUPAY),
                EditCreditCardEvent.AccountChanged(AccountId(account.id)),
                EditCreditCardEvent.LimitChanged("1,00,000"),
                EditCreditCardEvent.CapEnabledChanged(true),
                EditCreditCardEvent.StatementBalanceChanged("12500.50"),
                EditCreditCardEvent.StatementDayChanged(5),
                EditCreditCardEvent.DueDayChanged(25),
                EditCreditCardEvent.Save,
            )
        ) {
            done shouldBe true
            currency shouldBe "INR"
        }

        val saved = storedCards().single()
        saved.name shouldBe "Millennia"
        saved.network shouldBe "RUPAY"
        saved.accountId shouldBe account.id
        saved.creditLimit shouldBe 100_000.0
        // 30% of the limit, on the 1,000 dial step
        saved.safeSpendCap shouldBe 30_000.0
        saved.statementBalance shouldBe 12_500.5
        saved.statementEpochDay shouldBe LocalDate.parse("2026-03-05").toEpochDay()
        saved.remindersEnabled shouldBe true
        coVerify { scheduler.reschedule(saved.id, any()) }
    }

    @Test
    fun `missing name and limit block saving`() {
        viewModel.start(null)
        viewModel.runTest(listOf(EditCreditCardEvent.StatementBalanceChanged("abc"), EditCreditCardEvent.Save)) {
            errors shouldBe listOf(
                EditCreditCardError.NAME,
                EditCreditCardError.LIMIT,
                EditCreditCardError.STATEMENT_BALANCE,
            )
            done shouldBe false
        }
        storedCards() shouldBe emptyList()
    }

    @Test
    fun `the cap dial is limited to the credit limit`() {
        viewModel.start(null)
        viewModel.runTest(
            listOf(
                EditCreditCardEvent.LimitChanged("50000"),
                EditCreditCardEvent.CapEnabledChanged(true),
                EditCreditCardEvent.CapChanged(80_000),
            )
        ) {
            capMax shouldBe 50_000
            capStep shouldBe 500
            cap shouldBe 50_000
        }
    }

    @Test
    fun `editing a linked card without touching the balance keeps its statement date`() {
        val oldStatement = LocalDate.parse("2026-02-05").toEpochDay()
        val card = CreditCardEntity(
            name = "Old",
            accountId = account.id,
            creditLimit = 10_000.0,
            statementBalance = 900.0,
            statementEpochDay = oldStatement,
            statementDay = 5,
            dueDay = 25,
        )
        runBlocking { cards.save(card) }

        viewModel.start(CreditCardId(card.id))
        viewModel.runTest(listOf(EditCreditCardEvent.NameChanged("Renamed"), EditCreditCardEvent.Save)) {
            isNew shouldBe false
            done shouldBe true
        }

        storedCards().single().run {
            name shouldBe "Renamed"
            statementEpochDay shouldBe oldStatement
            id shouldBe card.id
        }
    }

    @Test
    fun `entering a new balance moves it to the last closed statement`() {
        val card = CreditCardEntity(
            name = "Old",
            accountId = account.id,
            creditLimit = 10_000.0,
            statementBalance = 900.0,
            statementEpochDay = LocalDate.parse("2026-02-05").toEpochDay(),
            statementDay = 5,
        )
        runBlocking { cards.save(card) }

        viewModel.start(CreditCardId(card.id))
        viewModel.runTest(listOf(EditCreditCardEvent.StatementBalanceChanged("1500"), EditCreditCardEvent.Save)) {
            done shouldBe true
        }

        storedCards().single().statementEpochDay shouldBe LocalDate.parse("2026-03-05").toEpochDay()
    }

    @Test
    fun `deleting removes the card and its reminders`() {
        val card = CreditCardEntity(name = "Gone", creditLimit = 1_000.0)
        runBlocking { cards.save(card) }

        viewModel.start(CreditCardId(card.id))
        viewModel.runTest(listOf(EditCreditCardEvent.ShowDeleteConfirm(true), EditCreditCardEvent.Delete)) {
            done shouldBe true
            showDeleteConfirm shouldBe false
        }

        storedCards() shouldBe emptyList()
        verify { scheduler.cancel(card.id) }
    }

    @Test
    fun `cap step is about a hundredth of the limit, rounded to 1-2-5`() {
        EditCreditCardViewModel.capStep(100) shouldBe 1
        EditCreditCardViewModel.capStep(15_000) shouldBe 200
        EditCreditCardViewModel.capStep(50_000) shouldBe 500
        EditCreditCardViewModel.capStep(100_000) shouldBe 1_000
        EditCreditCardViewModel.capStep(350_000) shouldBe 5_000
    }

    @Test
    fun `amounts accept grouping separators and reject negatives`() {
        EditCreditCardViewModel.parseAmount("1,00,000")?.toPlainString() shouldBe "100000"
        EditCreditCardViewModel.parseAmount(" 12 500.5 ")?.toPlainString() shouldBe "12500.5"
        EditCreditCardViewModel.parseAmount("-5") shouldBe null
        EditCreditCardViewModel.parseAmount("abc") shouldBe null
        EditCreditCardViewModel.parseAmount("") shouldBe null
    }

    @Test
    fun `card face, last digits and reminder lead time are saved`() {
        viewModel.start(null)
        viewModel.runTest(
            listOf(
                EditCreditCardEvent.NameChanged("Graphite"),
                EditCreditCardEvent.LimitChanged("50000"),
                EditCreditCardEvent.LastDigitsChanged("12a345"),
                EditCreditCardEvent.FaceChanged(NeoCardFace.GRAPHITE),
                EditCreditCardEvent.RemindDaysBeforeChanged(7),
                EditCreditCardEvent.Save,
            )
        ) {
            lastDigits shouldBe "1234"
            done shouldBe true
        }

        storedCards().single().run {
            lastDigits shouldBe "1234"
            face shouldBe "GRAPHITE"
            remindDaysBefore shouldBe 7
        }
    }
}
