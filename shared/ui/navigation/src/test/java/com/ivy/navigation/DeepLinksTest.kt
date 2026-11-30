package com.ivy.navigation

import com.ivy.base.model.TransactionType
import com.ivy.data.model.CreditCardId
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.util.UUID

class DeepLinksTest {

    @Test
    fun `launcher shortcut targets map to their screens`() {
        DeepLinks.screenFor("ai_paste") shouldBe AiPasteScreen
        DeepLinks.screenFor("people") shouldBe PeopleScreen
        DeepLinks.screenFor("reports") shouldBe ReportScreen
        DeepLinks.screenFor("add_expense") shouldBe EditTransactionScreen(
            initialTransactionId = null,
            type = TransactionType.EXPENSE
        )
    }

    @Test
    fun `credit card reminders open the card`() {
        val id = UUID.randomUUID()

        DeepLinks.screenFor("credit_cards", id.toString()) shouldBe CreditCardsScreen(focusCardId = CreditCardId(id))
        DeepLinks.screenFor("credit_cards", "not-a-uuid") shouldBe CreditCardsScreen(focusCardId = null)
    }

    @Test
    fun `unknown or missing targets open nothing`() {
        DeepLinks.screenFor(null) shouldBe null
        DeepLinks.screenFor("") shouldBe null
        DeepLinks.screenFor("settings") shouldBe null
    }
}
