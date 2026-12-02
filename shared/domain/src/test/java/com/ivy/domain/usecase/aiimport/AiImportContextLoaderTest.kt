package com.ivy.domain.usecase.aiimport

import arrow.core.Some
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.fake.FakeCreditCardDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.LoanType
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.testing.account
import com.ivy.data.model.testing.category
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.CreditCardRepository
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.next
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class AiImportContextLoaderTest {

    private val accountRepository = mockk<AccountRepository>()
    private val categoryRepository = mockk<CategoryRepository>()
    private val loanDao = mockk<LoanDao>()
    private val settingsDao = mockk<SettingsDao>()
    private val timeProvider = mockk<TimeProvider>()

    private val loader = AiImportContextLoader(
        accountRepository = accountRepository,
        categoryRepository = categoryRepository,
        loanDao = loanDao,
        creditCardRepository = CreditCardRepository(FakeCreditCardDao(), FakeCreditCardDao(), TestDispatchersProvider),
        settingsDao = settingsDao,
        timeProvider = timeProvider,
        dispatchers = TestDispatchersProvider,
    )

    private fun loan(name: String, type: LoanType = LoanType.LEND) =
        LoanEntity(name = name, amount = 10.0, type = type)

    @Test
    fun `loads ordered accounts categories distinct people and settings`() = runTest {
        val bank = Arb.account(asset = Some(AssetCode.EUR), orderNum = Some(2.0)).next()
            .copy(name = NotBlankTrimmedString.unsafe("Bank"))
        val cash = Arb.account(asset = Some(AssetCode.USD), orderNum = Some(1.0)).next()
            .copy(name = NotBlankTrimmedString.unsafe("Cash"))
        val travel = Arb.category().next()
            .copy(name = NotBlankTrimmedString.unsafe("Travel"), orderNum = 2.0)
        val food = Arb.category().next()
            .copy(name = NotBlankTrimmedString.unsafe("Food"), orderNum = 1.0)
        coEvery { accountRepository.findAll() } returns listOf(bank, cash)
        coEvery { categoryRepository.findAll() } returns listOf(travel, food)
        coEvery { loanDao.findAll() } returns listOf(
            loan("Rahul"), loan(" rahul "), loan("Priya", LoanType.BORROW), loan("  ")
        )
        coEvery { settingsDao.findFirstOrNull() } returns mockk<SettingsEntity> {
            every { currency } returns "EUR"
        }
        val now = LocalDateTime.of(2026, 11, 27, 9, 0)
        every { timeProvider.localNow() } returns now
        every { timeProvider.getZoneId() } returns ZoneId.of("Europe/Sofia")

        val context = loader.load()

        context.accounts.map { it.name to it.detail } shouldContainExactly
            listOf("Cash" to "USD", "Bank" to "EUR")
        context.accounts.map { it.id } shouldContainExactly listOf(cash.id.value, bank.id.value)
        context.categories.map { it.name } shouldContainExactly listOf("Food", "Travel")
        context.people shouldContainExactly listOf("Rahul", "Priya")
        context.baseCurrency shouldBe "EUR"
        context.now shouldBe now
        context.zone shouldBe ZoneId.of("Europe/Sofia")
    }

    @Test
    fun `missing settings yields a blank base currency`() = runTest {
        coEvery { accountRepository.findAll() } returns emptyList()
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { loanDao.findAll() } returns emptyList()
        coEvery { settingsDao.findFirstOrNull() } returns null
        every { timeProvider.localNow() } returns LocalDateTime.of(2026, 1, 1, 0, 0)
        every { timeProvider.getZoneId() } returns ZoneId.of("UTC")

        loader.load().baseCurrency shouldBe ""
    }
}
