package com.ivy.domain.usecase.aiimport

import arrow.core.Either
import com.ivy.domain.usecase.aiimport.AiImportIssue.Code
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class AiImportParserTest {

    private val cash = AiImportRef(UUID.randomUUID(), "Cash", "USD")
    private val card = AiImportRef(UUID.randomUUID(), "Credit Card", "USD")
    private val food = AiImportRef(UUID.randomUUID(), "Food")
    private val travel = AiImportRef(UUID.randomUUID(), "Travel")

    private val context = AiImportContext(
        accounts = listOf(cash, card),
        categories = listOf(food, travel),
        people = listOf("Rahul", "Priya"),
        baseCurrency = "USD",
        now = LocalDateTime.of(2026, 11, 27, 18, 30, 45),
        zone = ZoneId.of("UTC"),
    )

    private val parser = AiImportParser(
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    )

    private fun parse(text: String): List<AiImportItem> = when (val result = parser.parse(text, context)) {
        is Either.Left -> error("Expected items but got ${result.value}")
        is Either.Right -> result.value
    }

    private fun parseSingle(transactionJson: String): AiImportItem =
        parse("""{"transactions": [$transactionJson]}""").single()

    private fun AiImportItem.codes() = issues.map { it.code }

    // region Sloppy input
    @Test
    fun `parses a fenced json block with surrounding prose`() {
        val items = parse(
            """
            Sure! Here's your data {as requested}:
            ```json
            {"version": 1, "transactions": [
              {"type": "expense", "account": "Cash", "amount": 12.5, "category": "Food", "title": "Lunch"}
            ]}
            ```
            Let me know if you need changes [anything].
            """.trimIndent()
        )

        items.size shouldBe 1
        items[0].isValid shouldBe true
        items[0].type shouldBe AiTransactionType.EXPENSE
        items[0].account.ref shouldBe cash
        items[0].category.ref shouldBe food
        items[0].amount shouldBe BigDecimal("12.5")
        items[0].title shouldBe "Lunch"
    }

    @Test
    fun `accepts a bare transactions array`() {
        val items = parse("""[{"type": "income", "account": "Cash", "amount": 100}]""")

        items.single().type shouldBe AiTransactionType.INCOME
        items.single().isValid shouldBe true
    }

    @Test
    fun `accepts a single transaction object without the wrapper`() {
        val items = parse("""{"type": "income", "account": "Cash", "amount": 100}""")

        items.single().isValid shouldBe true
    }

    @Test
    fun `accepts smart quotes copied from chat apps`() {
        val items = parse(
            "{“transactions”: [{“type”: “expense”, “account”: “Cash”, “amount”: 5}]}"
        )

        items.single().isValid shouldBe true
    }

    @Test
    fun `braces inside strings do not break extraction`() {
        val item = parseSingle(
            """{"type": "expense", "account": "Cash", "amount": 5, "note": "a } tricky { note"}"""
        )

        item.note shouldBe "a } tricky { note"
    }

    @Test
    fun `text without json is NoJsonFound`() {
        parser.parse("I spent 10 on lunch", context).leftOrNull() shouldBe AiImportParseError.NoJsonFound
    }

    @Test
    fun `broken json is MalformedJson`() {
        val result = parser.parse("""{"transactions": [{"type": "expense",""", context)

        (result.leftOrNull() is AiImportParseError.MalformedJson) shouldBe true
    }

    @Test
    fun `unrelated json is MalformedJson`() {
        val result = parser.parse("""{"foo": "bar"}""", context)

        (result.leftOrNull() is AiImportParseError.MalformedJson) shouldBe true
    }

    @Test
    fun `an empty array in the prose does not hide the real json`() {
        val items = parse(
            """
            Here you go [] :
            {"transactions": [{"type": "income", "account": "Cash", "amount": 3}]}
            """.trimIndent()
        )

        items.single().isValid shouldBe true
    }

    @Test
    fun `empty transactions is NoTransactions`() {
        parser.parse("""{"transactions": []}""", context).leftOrNull() shouldBe AiImportParseError.NoTransactions
    }

    @Test
    fun `keeps good items when others are broken`() {
        val items = parse(
            """
            {"transactions": [
              {"type": "expense", "account": "Cash", "amount": 5},
              {"type": "lottery", "account": "Cash", "amount": 5},
              {"type": "expense", "account": "Cash", "amount": 7}
            ]}
            """.trimIndent()
        )

        items.map { it.isValid } shouldContainExactly listOf(true, false, true)
        items[1].codes() shouldContainExactly listOf(Code.UNKNOWN_TYPE)
        items.map { it.index } shouldContainExactly listOf(0, 1, 2)
    }
    // endregion

    // region Name matching
    @Test
    fun `matches accounts and categories case-insensitively ignoring extra whitespace`() {
        val item = parseSingle(
            """{"type": "expense", "account": "  credit   CARD ", "amount": 5, "category": "fOOd"}"""
        )

        item.account.ref shouldBe card
        item.category.ref shouldBe food
        item.isValid shouldBe true
    }

    @Test
    fun `unknown account is flagged but keeps the raw name`() {
        val item = parseSingle("""{"type": "expense", "account": "Savings", "amount": 5}""")

        item.isValid shouldBe false
        item.codes() shouldContainExactly listOf(Code.UNKNOWN_ACCOUNT)
        item.account.raw shouldBe "Savings"
        item.account.ref shouldBe null
    }

    @Test
    fun `missing account is flagged`() {
        val item = parseSingle("""{"type": "expense", "amount": 5}""")

        item.codes() shouldContainExactly listOf(Code.MISSING_ACCOUNT)
    }

    @Test
    fun `unknown category is an error but missing category is fine`() {
        val unknown = parseSingle(
            """{"type": "expense", "account": "Cash", "amount": 5, "category": "Pets"}"""
        )
        val none = parseSingle(
            """{"type": "expense", "account": "Cash", "amount": 5, "category": null}"""
        )

        unknown.codes() shouldContainExactly listOf(Code.UNKNOWN_CATEGORY)
        none.isValid shouldBe true
        none.category.isBlank shouldBe true
    }

    @Test
    fun `duplicate names warn and use the first match`() {
        val dupe = AiImportRef(UUID.randomUUID(), "cash")
        val ctx = context.copy(accounts = listOf(cash, dupe))

        val item = parser.parse(
            """{"type": "expense", "account": "Cash", "amount": 5}""",
            ctx
        ).getOrNull()!!.single()

        item.account.ref shouldBe cash
        item.isValid shouldBe true
        item.codes() shouldContainExactly listOf(Code.AMBIGUOUS_NAME)
    }
    // endregion

    // region Transfers
    @Test
    fun `valid transfer`() {
        val item = parseSingle(
            """{"type": "transfer", "account": "Cash", "toAccount": "credit card", "amount": 50}"""
        )

        item.isValid shouldBe true
        item.toAccount.ref shouldBe card
    }

    @Test
    fun `transfer needs a different known destination`() {
        val missing = parseSingle("""{"type": "transfer", "account": "Cash", "amount": 50}""")
        val unknown = parseSingle(
            """{"type": "transfer", "account": "Cash", "toAccount": "Nope", "amount": 50}"""
        )
        val same = parseSingle(
            """{"type": "transfer", "account": "Cash", "toAccount": "CASH", "amount": 50}"""
        )

        missing.codes() shouldContainExactly listOf(Code.MISSING_TO_ACCOUNT)
        unknown.codes() shouldContainExactly listOf(Code.UNKNOWN_TO_ACCOUNT)
        same.codes() shouldContainExactly listOf(Code.SAME_ACCOUNT)
    }

    @Test
    fun `toAccount on a non-transfer is ignored with a warning`() {
        val item = parseSingle(
            """{"type": "expense", "account": "Cash", "toAccount": "Credit Card", "amount": 5}"""
        )

        item.isValid shouldBe true
        item.toAccount.isBlank shouldBe true
        item.codes() shouldContainExactly listOf(Code.UNEXPECTED_FIELD)
    }
    // endregion

    // region Amounts
    @Test
    fun `parses numeric and string amounts exactly`() {
        fun amount(raw: String) =
            parseSingle("""{"type": "income", "account": "Cash", "amount": $raw}""").amount

        amount("1200") shouldBe BigDecimal("1200")
        amount("12.50") shouldBe BigDecimal("12.5")
        amount("\"1,200.50\"") shouldBe BigDecimal("1200.5")
        amount("\"$12.99\"") shouldBe BigDecimal("12.99")
        amount("\"  42 \"") shouldBe BigDecimal("42")
        amount("0.1") shouldBe BigDecimal("0.1")
    }

    @Test
    fun `rejects zero negative missing and ambiguous amounts`() {
        listOf("0", "-5", "null", "\"abc\"", "\"1,5\"", "\"1.200,50\"", "[1]").forEach { raw ->
            val item = parseSingle("""{"type": "income", "account": "Cash", "amount": $raw}""")
            item.codes() shouldContainExactly listOf(Code.INVALID_AMOUNT)
            item.amount shouldBe null
        }
        parseSingle("""{"type": "income", "account": "Cash"}""")
            .codes() shouldContainExactly listOf(Code.INVALID_AMOUNT)
    }
    // endregion

    // region Date & time
    @Test
    fun `parses supported date formats`() {
        fun date(raw: String) = parseSingle(
            """{"type": "income", "account": "Cash", "amount": 1, "dateTime": "$raw"}"""
        ).dateTime

        date("2026-11-26T09:15") shouldBe LocalDateTime.of(2026, 11, 26, 9, 15)
        date("2026-11-26 09:15") shouldBe LocalDateTime.of(2026, 11, 26, 9, 15)
        date("2026-11-26T09:15:30") shouldBe LocalDateTime.of(2026, 11, 26, 9, 15, 30)
        date("2026-11-26T09:15:00Z") shouldBe LocalDateTime.of(2026, 11, 26, 9, 15)
        // date-only uses the current time of day (to the minute)
        date("2026-11-26") shouldBe LocalDateTime.of(2026, 11, 26, 18, 30)
    }

    @Test
    fun `offset date time is converted to the context zone`() {
        val ctx = context.copy(zone = ZoneId.of("Asia/Kolkata"))

        val item = parser.parse(
            """{"type": "income", "account": "Cash", "amount": 1, "dateTime": "2026-11-26T09:15:00Z"}""",
            ctx
        ).getOrNull()!!.single()

        item.dateTime shouldBe LocalDateTime.of(2026, 11, 26, 14, 45)
    }

    @Test
    fun `missing date is null and invalid date only warns`() {
        val missing = parseSingle("""{"type": "income", "account": "Cash", "amount": 1}""")
        val invalid = parseSingle(
            """{"type": "income", "account": "Cash", "amount": 1, "dateTime": "last tuesday"}"""
        )

        missing.dateTime shouldBe null
        missing.issues shouldContainExactly emptyList()
        invalid.dateTime shouldBe null
        invalid.isValid shouldBe true
        invalid.codes() shouldContainExactly listOf(Code.INVALID_DATE_TIME)
    }
    // endregion

    // region Splits
    @Test
    fun `split computes my personal share as the remainder`() {
        val item = parseSingle(
            """
            {"type": "split", "account": "Cash", "amount": 1000, "category": "Food",
             "splits": [{"person": "Rahul", "amount": 300}, {"person": "Sam", "amount": 250.5}]}
            """.trimIndent()
        )

        item.isValid shouldBe true
        item.personalShare shouldBe BigDecimal("449.5")
        item.splits.map { it.person.name to it.person.isKnown } shouldContainExactly
            listOf("Rahul" to true, "Sam" to false)
    }

    @Test
    fun `split math is exact - no floating point drift`() {
        // with doubles 0.1 + 0.2 > 0.3
        val item = parseSingle(
            """
            {"type": "split", "account": "Cash", "amount": 0.3,
             "splits": [{"person": "Rahul", "amount": 0.1}, {"person": "Sam", "amount": 0.2}]}
            """.trimIndent()
        )

        item.isValid shouldBe true
        item.personalShare!!.signum() shouldBe 0
    }

    @Test
    fun `split with nothing left for me is valid`() {
        val item = parseSingle(
            """
            {"type": "split", "account": "Cash", "amount": 600,
             "splits": [{"person": "Rahul", "amount": 400}, {"person": "Sam", "amount": 200}]}
            """.trimIndent()
        )

        item.isValid shouldBe true
        item.personalShare!!.signum() shouldBe 0
    }

    @Test
    fun `shares exceeding the total are an error`() {
        val item = parseSingle(
            """
            {"type": "split", "account": "Cash", "amount": 500,
             "splits": [{"person": "Rahul", "amount": 300}, {"person": "Sam", "amount": 200.01}]}
            """.trimIndent()
        )

        item.isValid shouldBe false
        item.codes() shouldContainExactly listOf(Code.SPLITS_EXCEED_TOTAL)
    }

    @Test
    fun `same person is merged case-insensitively and uses the known spelling`() {
        val item = parseSingle(
            """
            {"type": "split", "account": "Cash", "amount": 1000,
             "splits": [{"person": "rahul", "amount": 100}, {"person": " RAHUL ", "amount": 50},
                        {"person": "priya", "amount": 25}]}
            """.trimIndent()
        )

        item.splits.map { it.person.name to it.amount } shouldContainExactly
            listOf("Rahul" to BigDecimal("150"), "Priya" to BigDecimal("25"))
        item.personalShare shouldBe BigDecimal("825")
    }

    @Test
    fun `merged duplicates are still checked against the total`() {
        val item = parseSingle(
            """
            {"type": "split", "account": "Cash", "amount": 100,
             "splits": [{"person": "Sam", "amount": 60}, {"person": "sam", "amount": 60}]}
            """.trimIndent()
        )

        item.codes() shouldContainExactly listOf(Code.SPLITS_EXCEED_TOTAL)
    }

    @Test
    fun `split needs valid splits`() {
        val none = parseSingle("""{"type": "split", "account": "Cash", "amount": 100}""")
        val empty = parseSingle(
            """{"type": "split", "account": "Cash", "amount": 100, "splits": []}"""
        )
        val bad = parseSingle(
            """
            {"type": "split", "account": "Cash", "amount": 100,
             "splits": [{"person": "Sam", "amount": 0}, {"person": "", "amount": 10},
                        {"person": "Ann", "amount": "x"}]}
            """.trimIndent()
        )

        none.codes() shouldContainExactly listOf(Code.MISSING_SPLITS)
        empty.codes() shouldContainExactly listOf(Code.MISSING_SPLITS)
        bad.isValid shouldBe false
        bad.codes() shouldContainExactly listOf(
            Code.INVALID_SPLIT_AMOUNT, Code.MISSING_PERSON, Code.INVALID_SPLIT_AMOUNT
        )
    }

    @Test
    fun `invalid total amount on a split is flagged without a personal share`() {
        val item = parseSingle(
            """
            {"type": "split", "account": "Cash", "amount": 0,
             "splits": [{"person": "Sam", "amount": 10}]}
            """.trimIndent()
        )

        item.codes() shouldContainExactly listOf(Code.INVALID_AMOUNT)
        item.personalShare shouldBe null
    }

    @Test
    fun `splits on a non-split type are ignored with a warning`() {
        val item = parseSingle(
            """
            {"type": "expense", "account": "Cash", "amount": 100,
             "splits": [{"person": "Sam", "amount": 10}]}
            """.trimIndent()
        )

        item.isValid shouldBe true
        item.splits shouldBe emptyList()
        item.codes() shouldContainExactly listOf(Code.UNEXPECTED_FIELD)
    }
    // endregion

    // region Borrowed
    @Test
    fun `borrowed requires a person and resolves known spelling`() {
        val ok = parseSingle(
            """
            {"type": "borrowed", "account": "Cash", "amount": 60, "category": "Travel",
             "person": " priya "}
            """.trimIndent()
        )
        val missing = parseSingle(
            """{"type": "borrowed", "account": "Cash", "amount": 60, "category": "Travel"}"""
        )

        ok.isValid shouldBe true
        ok.person shouldBe AiPerson("Priya", isKnown = true)
        ok.personalShare shouldBe null
        missing.codes() shouldContainExactly listOf(Code.MISSING_PERSON)
    }

    @Test
    fun `borrowed accepts the borrow alias and a new person`() {
        val item = parseSingle(
            """{"type": "Borrow", "account": "Cash", "amount": 60, "person": "Zed"}"""
        )

        item.type shouldBe AiTransactionType.BORROWED
        item.person shouldBe AiPerson("Zed", isKnown = false)
    }

    @Test
    fun `person on a non-borrowed type is ignored with a warning`() {
        val item = parseSingle(
            """{"type": "expense", "account": "Cash", "amount": 60, "person": "Zed"}"""
        )

        item.isValid shouldBe true
        item.person shouldBe null
        item.codes() shouldContainExactly listOf(Code.UNEXPECTED_FIELD)
    }
    // endregion

    // region Repayment
    @Test
    fun `repayment needs a person and an account and resolves the known spelling`() {
        val ok = parseSingle(
            """{"type": "repayment", "account": "Cash", "amount": 400, "person": " rahul ", "title": "Paid back"}"""
        )
        val missing = parseSingle("""{"type": "repayment", "account": "Cash", "amount": 400}""")

        ok.isValid shouldBe true
        ok.type shouldBe AiTransactionType.REPAYMENT
        ok.person shouldBe AiPerson("Rahul", isKnown = true)
        ok.personalShare shouldBe null
        missing.codes() shouldContainExactly listOf(Code.MISSING_PERSON)
    }

    @Test
    fun `repayment accepts aliases and new people`() {
        listOf("settle", "Settle_Up", "settlement", "repaid").forEach { alias ->
            val item = parseSingle("""{"type": "$alias", "account": "Cash", "amount": 5, "person": "Zed"}""")
            item.type shouldBe AiTransactionType.REPAYMENT
            item.person shouldBe AiPerson("Zed", isKnown = false)
        }
    }

    @Test
    fun `repayment ignores its category with a warning and never errors on it`() {
        val unknown = parseSingle(
            """{"type": "repayment", "account": "Cash", "amount": 5, "person": "Zed", "category": "Nope"}"""
        )
        val none = parseSingle(
            """{"type": "repayment", "account": "Cash", "amount": 5, "person": "Zed", "category": null}"""
        )

        unknown.isValid shouldBe true
        unknown.category.ref shouldBe null
        unknown.codes() shouldContainExactly listOf(Code.UNEXPECTED_FIELD)
        none.issues shouldBe emptyList()
    }

    @Test
    fun `repayment validates the amount and keeps the raw text`() {
        val bad = parseSingle("""{"type": "repayment", "account": "Cash", "amount": "abc", "person": "Zed"}""")

        bad.codes() shouldContainExactly listOf(Code.INVALID_AMOUNT)
        bad.raw.amount shouldBe "abc"
        bad.raw.person shouldBe "Zed"
        bad.raw.type shouldBe "repayment"
    }
    // endregion
}
