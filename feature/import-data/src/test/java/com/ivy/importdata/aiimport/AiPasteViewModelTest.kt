package com.ivy.importdata.aiimport

import arrow.core.Either
import com.ivy.domain.usecase.aiimport.AiImportContext
import com.ivy.domain.usecase.aiimport.AiImportContextProvider
import com.ivy.domain.usecase.aiimport.AiImportIssue
import com.ivy.domain.usecase.aiimport.AiImportItem
import com.ivy.domain.usecase.aiimport.AiImportParser
import com.ivy.domain.usecase.aiimport.AiImportPlan
import com.ivy.domain.usecase.aiimport.AiImportPlanner
import com.ivy.domain.usecase.aiimport.AiImportRef
import com.ivy.domain.usecase.aiimport.AiImportSaveError
import com.ivy.domain.usecase.aiimport.AiImportSaver
import com.ivy.domain.usecase.aiimport.AiPromptBuilder
import com.ivy.domain.usecase.aiimport.AiPromptSettings
import com.ivy.domain.usecase.aiimport.AiTransactionType
import com.ivy.ui.testing.ComposeViewModelTest
import com.ivy.ui.testing.runTest
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class AiPasteViewModelTest : ComposeViewModelTest() {

    private val cash = AiImportRef(UUID.randomUUID(), "Cash", "INR")
    private val bank = AiImportRef(UUID.randomUUID(), "Bank", "INR")
    private val food = AiImportRef(UUID.randomUUID(), "Food", null)
    private val context = AiImportContext(
        accounts = listOf(cash, bank),
        categories = listOf(food, AiImportRef(UUID.randomUUID(), "Transport", null)),
        people = listOf("Alice"),
        baseCurrency = "INR",
        now = LocalDateTime.of(2026, 11, 28, 12, 0),
        zone = ZoneId.of("UTC"),
    )

    private val contextProvider = mockk<AiImportContextProvider>()
    private val saver = mockk<AiImportSaver>()
    private val planner = AiImportPlanner()
    private val settings = object : AiPromptSettings {
        override var customInstructions: String = ""
    }

    /** A fresh ViewModel: card and split keys are counted per instance, starting at 0. */
    private fun vm() = AiPasteViewModel(
        contextProvider = contextProvider,
        promptBuilder = AiPromptBuilder(),
        parser = AiImportParser(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            }
        ),
        saver = saver,
        promptSettings = settings,
    )

    @Before
    fun setup() {
        coEvery { contextProvider.load() } returns context
        // The real planner, so the balances preview is computed for real.
        coEvery { saver.preview(any(), any()) } answers {
            planner.plan(firstArg<List<AiImportItem>>(), secondArg(), emptyList(), UUID.randomUUID())
        }
    }

    private fun json(vararg transactions: String) = """{"version":1,"transactions":[${transactions.joinToString(
        ","
    )}]}"""

    private val lunch = """{"type":"expense","account":"cash","amount":120,"category":"FOOD","title":"Lunch"}"""
    private val dinnerSplit = """
        {"type":"split","account":"Bank","amount":900,"category":"Food","title":"Dinner",
         "splits":[{"person":"alice","amount":400},{"person":"Bob","amount":300}]}
    """.trimIndent()

    private fun parse(text: String) = listOf(AiPasteEvent.InputChanged(text), AiPasteEvent.Parse)

    // ---- step 1 ----

    @Test
    fun `parses fenced json with surrounding text into preview cards`() {
        val text = "Sure! Here you go:\n```json\n${json(lunch, dinnerSplit)}\n```\nAnything else?"
        vm().runTest(parse(text)) {
            step shouldBe AiPasteStep.PREVIEW
            parseError shouldBe null
            cards.map { it.type } shouldBe listOf(AiTransactionType.EXPENSE, AiTransactionType.SPLIT)
            cards[0].account.selectedId shouldBe cash.id
            cards[0].category?.selectedId shouldBe food.id
            cards[0].dateTime shouldBe "2026-11-28 12:00"
            canSave shouldBe true
        }
    }

    @Test
    fun `split card shows friends, read-only personal share and balance changes`() {
        vm().runTest(parse(json(dinnerSplit))) {
            val card = cards.single()
            card.splits!!.map { it.person to it.amount } shouldBe listOf("alice" to "400", "Bob" to "300")
            card.personalShare shouldBe "200"
            balances.map { it.person } shouldBe listOf("Alice", "Bob")
            balances[0].before shouldBe BalanceUi("0", BalanceDirection.SETTLED)
            balances[0].after shouldBe BalanceUi("400", BalanceDirection.THEY_OWE_YOU)
        }
    }

    @Test
    fun `text without json shows an error and stays on the input step`() {
        vm().runTest(parse("hello there")) {
            step shouldBe AiPasteStep.INPUT
            parseError shouldBe AiParseErrorUi.NoJson
        }
    }

    @Test
    fun `json without transactions and blank input are errors`() {
        vm().runTest(parse("""{"transactions": []}""")) {
            step shouldBe AiPasteStep.INPUT
            parseError.shouldBeInstanceOf<AiParseErrorUi>()
            (parseError == AiParseErrorUi.NoTransactions || parseError == AiParseErrorUi.NoJson) shouldBe true
        }
        vm().runTest(parse("   ")) {
            parseError shouldBe AiParseErrorUi.NoJson
        }
    }

    @Test
    fun `editing the input clears the parse error`() {
        vm().runTest(parse("nope") + AiPasteEvent.InputChanged("nope!")) {
            parseError shouldBe null
        }
    }

    @Test
    fun `copy prompt hands over a prompt built from live data, then confirms once copied`() {
        vm().runTest(listOf(AiPasteEvent.CopyPrompt)) {
            val text = prompt.textToCopy!!
            text shouldContain "Cash"
            text shouldContain "Transport"
            text shouldContain "Alice"
            prompt.copied shouldBe false
        }
        vm().runTest(listOf(AiPasteEvent.CopyPrompt, AiPasteEvent.PromptCopied)) {
            prompt shouldBe PromptUi.Idle.copy(copied = true)
        }
    }

    // ---- step 2 ----

    @Test
    fun `unknown names block saving until fixed in the card`() {
        val unknown = """{"type":"expense","account":"Wallet","amount":10,"category":"Snacks"}"""
        val fixed = listOf(
            AiPasteEvent.Edit(0, AiPasteEvent.Field.ACCOUNT, "cash"),
            AiPasteEvent.Edit(0, AiPasteEvent.Field.CATEGORY, "Food"),
        )
        vm().runTest(parse(json(unknown))) {
            canSave shouldBe false
            val codes = cards.single().issues.filter { it.isError }.map { it.field }
            codes shouldBe listOf(AiImportIssue.Field.ACCOUNT, AiImportIssue.Field.CATEGORY)
            cards.single().account.text shouldBe "Wallet"
            accounts.map { it.name } shouldBe listOf("Cash", "Bank")
        }
        vm().runTest(parse(json(unknown)) + fixed) {
            cards.single().issues.shouldBeEmpty()
            cards.single().account.selectedId shouldBe cash.id
            cards.single().category?.selectedId shouldBe food.id
            canSave shouldBe true
        }
    }

    @Test
    fun `editing amount re-validates and clearing the category is allowed`() {
        val key = 0
        vm().runTest(parse(json(lunch)) + AiPasteEvent.Edit(key, AiPasteEvent.Field.AMOUNT, "abc")) {
            canSave shouldBe false
            cards.single().issues.single().field shouldBe AiImportIssue.Field.AMOUNT
        }
        vm().runTest(
            parse(json(lunch)) + listOf(
                AiPasteEvent.Edit(key, AiPasteEvent.Field.AMOUNT, "0"),
                AiPasteEvent.Edit(key, AiPasteEvent.Field.AMOUNT, "99.5"),
                AiPasteEvent.Edit(key, AiPasteEvent.Field.CATEGORY, ""),
                AiPasteEvent.Edit(key, AiPasteEvent.Field.TITLE, "Late lunch"),
            )
        ) {
            canSave shouldBe true
            cards.single().amount shouldBe "99.5"
            cards.single().title shouldBe "Late lunch"
            cards.single().category?.selectedId shouldBe null
        }
    }

    @Test
    fun `split edits keep the share exact and block when shares exceed the total`() {
        vm().runTest(
            parse(json(dinnerSplit)) + AiPasteEvent.Edit(0, AiPasteEvent.Field.AMOUNT, "0.3")
        ) {
            canSave shouldBe false
            cards.single().issues.any { it.field == AiImportIssue.Field.SPLITS && it.isError } shouldBe true
        }
        vm().runTest(
            parse(json("""{"type":"split","account":"Bank","amount":0.3,"splits":[{"person":"A","amount":0.1}]}""")) +
                AiPasteEvent.EditSplit(0, 1, person = null, amount = "0.2")
        ) {
            canSave shouldBe true
            cards.single().personalShare shouldBe "0.1"
        }
    }

    @Test
    fun `friends can be added, renamed and removed`() {
        vm().runTest(
            parse(json(dinnerSplit)) + listOf(
                AiPasteEvent.AddSplit(0),
                AiPasteEvent.EditSplit(0, 3, person = "Carol", amount = "100"),
                AiPasteEvent.RemoveSplit(0, 2),
            )
        ) {
            val card = cards.single()
            card.splits!!.map { it.person } shouldBe listOf("alice", "Carol")
            card.personalShare shouldBe "400"
            canSave shouldBe true
        }
    }

    @Test
    fun `borrowed needs a person`() {
        val borrowed = """{"type":"borrowed","account":"Bank","amount":50,"category":"Food"}"""
        vm().runTest(parse(json(borrowed))) {
            canSave shouldBe false
            cards.single().person shouldBe ""
        }
        vm().runTest(parse(json(borrowed)) + AiPasteEvent.Edit(0, AiPasteEvent.Field.PERSON, "alice")) {
            canSave shouldBe true
            balances.single().after shouldBe BalanceUi("50", BalanceDirection.YOU_OWE_THEM)
        }
    }

    @Test
    fun `deleting cards removes them and can fix a blocked batch`() {
        val bad = """{"type":"expense","account":"Nope","amount":5}"""
        vm().runTest(parse(json(lunch, bad))) {
            cards.size shouldBe 2
            canSave shouldBe false
        }
        vm().runTest(parse(json(lunch, bad)) + AiPasteEvent.DeleteCard(1)) {
            cards.size shouldBe 1
            cards.single().title shouldBe "Lunch"
            canSave shouldBe true
        }
        vm().runTest(parse(json(lunch, bad)) + listOf(AiPasteEvent.DeleteCard(0), AiPasteEvent.DeleteCard(1))) {
            cards.shouldBeEmpty()
            canSave shouldBe false
        }
    }

    @Test
    fun `repayment card has a person and account but no category, with a live balance preview`() {
        val repayment = """{"type":"repayment","account":"cash","amount":400,"person":"rahul","title":"Paid back"}"""
        vm().runTest(parse(json(repayment))) {
            val card = cards.single()
            card.type shouldBe AiTransactionType.REPAYMENT
            card.person shouldBe "rahul"
            card.account.selectedId shouldBe cash.id
            card.category shouldBe null
            card.splits shouldBe null
            canSave shouldBe true
            // the mocked preview has no loans: recorded as money received, so the user now owes Rahul
            balances.single().after shouldBe BalanceUi("400", BalanceDirection.YOU_OWE_THEM)
            planWarnings.single() shouldContain "Nothing is owed"
        }
    }

    @Test
    fun `repayment person can be edited and is required`() {
        val repayment = """{"type":"repayment","account":"cash","amount":400}"""
        vm().runTest(parse(json(repayment))) {
            canSave shouldBe false
            cards.single().issues.single().field shouldBe AiImportIssue.Field.PERSON
        }
        vm().runTest(parse(json(repayment)) + AiPasteEvent.Edit(0, AiPasteEvent.Field.PERSON, "Alice")) {
            canSave shouldBe true
            balances.single().person shouldBe "Alice"
        }
    }

    // ---- prompt customizer ----

    @Test
    fun `custom instructions are stored and appended to the copied prompt`() {
        vm().runTest(
            listOf(AiPasteEvent.CustomInstructionsChanged("Default account is Bank."), AiPasteEvent.CopyPrompt)
        ) {
            customInstructions shouldBe "Default account is Bank."
            prompt.textToCopy!! shouldContain "Default account is Bank."
        }
        settings.customInstructions shouldBe "Default account is Bank."
    }

    @Test
    fun `saved custom instructions are loaded on start and can be reset`() {
        settings.customInstructions = "Be brief."
        vm().runTest { customInstructions shouldBe "Be brief." }
        vm().runTest(listOf(AiPasteEvent.ResetCustomInstructions, AiPasteEvent.CopyPrompt)) {
            customInstructions shouldBe ""
            prompt.textToCopy!! shouldNotContain "Be brief."
        }
        settings.customInstructions shouldBe ""
    }

    // ---- step 3 ----

    @Test
    fun `save writes all valid cards atomically and shows the confirmation`() {
        val plan = AiImportPlan(emptyList(), emptyList(), emptyList(), emptyList())
        coEvery { saver.save(any(), any()) } returns Either.Right(
            plan.copy(transactions = List(3) { mockk(relaxed = true) })
        )
        vm().runTest(parse(json(lunch, dinnerSplit)) + AiPasteEvent.Save) {
            step shouldBe AiPasteStep.SAVED
            saved shouldBe SavedUi(items = 2, transactions = 3)
            saving shouldBe false
        }
        coVerify(exactly = 1) { saver.save(match { it.size == 2 && it.all { item -> item.isValid } }, any()) }
    }

    @Test
    fun `save is ignored while cards are invalid`() {
        val bad = """{"type":"expense","account":"Nope","amount":5}"""
        vm().runTest(parse(json(bad)) + AiPasteEvent.Save) {
            step shouldBe AiPasteStep.PREVIEW
            canSave shouldBe false
        }
        coVerify(exactly = 0) { saver.save(any(), any()) }
    }

    @Test
    fun `a failed save keeps the cards, shows the error and can be retried`() {
        coEvery { saver.save(any(), any()) } returns Either.Left(AiImportSaveError.WriteFailed("disk full"))
        vm().runTest(parse(json(lunch)) + AiPasteEvent.Save) {
            step shouldBe AiPasteStep.PREVIEW
            saveError!! shouldContain "disk full"
            cards.size shouldBe 1
            canSave shouldBe true
        }
    }

    @Test
    fun `paste another resets to an empty input`() {
        val plan = AiImportPlan(emptyList(), emptyList(), emptyList(), emptyList())
        coEvery { saver.save(any(), any()) } returns Either.Right(plan)
        vm().runTest(parse(json(lunch)) + listOf(AiPasteEvent.Save, AiPasteEvent.PasteAnother)) {
            step shouldBe AiPasteStep.INPUT
            input shouldBe ""
            cards.shouldBeEmpty()
            saved shouldBe null
        }
    }

    @Test
    fun `back to input keeps the pasted text`() {
        vm().runTest(parse(json(lunch)) + AiPasteEvent.BackToInput) {
            step shouldBe AiPasteStep.INPUT
            input shouldContain "Lunch"
        }
    }
}
