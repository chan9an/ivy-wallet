package com.ivy.transactions

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ui.component.transaction.TransactionListFilter
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class TransactionListFilterTest {

    private val bank = UUID.randomUUID()
    private val card = UUID.randomUUID()
    private val food = UUID.randomUUID()

    private fun trn(type: TransactionType, account: UUID = bank, category: UUID? = null) = Transaction(
        accountId = account,
        type = type,
        amount = BigDecimal.TEN,
        categoryId = category,
    )

    private fun day(d: Int) = TransactionHistoryDateDivider(LocalDate.of(2026, 11, d), income = 0.0, expenses = 0.0)

    @Test
    fun `an empty filter changes nothing`() {
        val history = listOf(day(2), trn(TransactionType.EXPENSE))

        TransactionListFilter().apply(history) shouldBe history
        TransactionListFilter().isActive shouldBe false
    }

    @Test
    fun `type account and category narrow the list together`() {
        val expenseOnCard = trn(TransactionType.EXPENSE, card, food)
        val filter = TransactionListFilter(
            types = setOf(TransactionType.EXPENSE),
            accountIds = setOf(card),
            categoryIds = setOf(food),
        )

        filter.matches(expenseOnCard) shouldBe true
        filter.matches(trn(TransactionType.INCOME, card, food)) shouldBe false
        filter.matches(trn(TransactionType.EXPENSE, bank, food)) shouldBe false
        filter.matches(trn(TransactionType.EXPENSE, card, null)) shouldBe false
        filter.activeCount shouldBe 3
    }

    @Test
    fun `day dividers survive only when a transaction is left under them`() {
        val keep = trn(TransactionType.EXPENSE)
        val drop = trn(TransactionType.INCOME)
        val history = listOf(day(3), drop, day(2), keep, day(1), drop)

        val result = TransactionListFilter(types = setOf(TransactionType.EXPENSE)).apply(history)

        result shouldBe listOf(day(2), keep)
    }

    @Test
    fun `month window ends with the current month and finds a period in it`() {
        val today = LocalDate.of(2026, 12, 2)
        val window = monthWindow(today, count = 24)

        window.size shouldBe 24
        window.last() shouldBe YearMonth.of(2026, 12)
        window.first() shouldBe YearMonth.of(2025, 1)
        periodIndex(TimePeriod(month = Month(11, "November"), year = 2026), window, today) shouldBe 22
        periodIndex(TimePeriod(), window, today) shouldBe 23
    }

    @Test
    fun `selecting everything means no narrowing`() {
        val all = setOf(bank, card)

        buildListFilter(0, all, all, setOf(food), setOf(food)).isActive shouldBe false
        buildListFilter(2, setOf(bank), all, setOf(food), setOf(food)).activeCount shouldBe 2
    }
}
