package com.ivy.reports

import com.ivy.base.model.IntervalType
import com.ivy.base.model.TransactionType
import io.kotest.matchers.shouldBe
import org.junit.Test

class NeoFilterDrawerTest {

    private fun filter() = ReportFilter.emptyFilter(baseCurrency = "INR")

    @Test
    fun `All means income, expense and transfer`() {
        val result = buildFilter(filter(), typeIndex = 0, periodIndex = 1, accounts = emptyList(), categories = emptyList())

        result.trnTypes shouldBe listOf(TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.TRANSFER)
    }

    @Test
    fun `a single type narrows the filter`() {
        val result = buildFilter(filter(), typeIndex = 2, periodIndex = 1, accounts = emptyList(), categories = emptyList())

        result.trnTypes shouldBe listOf(TransactionType.EXPENSE)
    }

    @Test
    fun `date chips map to last-N ranges and the rest of the filter is kept`() {
        val base = filter().copy(minAmount = 10.0, includeKeywords = listOf("coffee"))

        val result = buildFilter(base, typeIndex = 0, periodIndex = 0, accounts = emptyList(), categories = emptyList())

        result.period?.lastNRange?.periodN shouldBe 30
        result.period?.lastNRange?.periodType shouldBe IntervalType.DAY
        result.minAmount shouldBe 10.0
        result.includeKeywords shouldBe listOf("coffee")
        result.currency shouldBe "INR"
    }
}
