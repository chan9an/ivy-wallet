package com.ivy.domain.usecase.aiimport

import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.LoanType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class AiImportPlannerTest {
    private val planner = AiImportPlanner()

    private val cash = AiImportRef(UUID.randomUUID(), "Cash", "INR")
    private val bank = AiImportRef(UUID.randomUUID(), "Bank", "INR")
    private val usd = AiImportRef(UUID.randomUUID(), "Dollar", "USD")
    private val food = AiImportRef(UUID.randomUUID(), "Food", null)
    private val loansCategory = UUID.randomUUID()
    private val zone = ZoneId.of("UTC")
    private val now = LocalDateTime.of(2026, 11, 28, 12, 0)
    private val at = now.atZone(zone).toInstant()
    private val context = AiImportContext(
        accounts = listOf(cash, bank, usd),
        categories = listOf(food),
        people = emptyList(),
        baseCurrency = "INR",
        now = now,
        zone = zone,
    )

    private fun bd(value: String) = BigDecimal(value)

    /** Compares numerically, so `100`, `100.0` and `1E+2` are the same amount. */
    private infix fun BigDecimal.shouldBeNum(expected: String) {
        stripTrailingZeros().toPlainString() shouldBe BigDecimal(expected).stripTrailingZeros().toPlainString()
    }
    private fun match(ref: AiImportRef?) = AiNameMatch(ref?.name, ref)
    private fun person(name: String) = AiPerson(name, isKnown = false)

    private fun item(
        type: AiTransactionType,
        amount: String,
        account: AiImportRef = bank,
        toAccount: AiImportRef? = null,
        category: AiImportRef? = food,
        title: String? = "Dinner",
        note: String? = "with friends",
        dateTime: LocalDateTime? = null,
        person: String? = null,
        splits: List<Pair<String, String>> = emptyList(),
        index: Int = 0,
        issues: List<AiImportIssue> = emptyList(),
    ) = AiImportItem(
        index = index,
        type = type,
        account = match(account),
        toAccount = match(toAccount),
        category = match(category),
        amount = bd(amount),
        title = title,
        note = note,
        dateTime = dateTime,
        person = person?.let(::person),
        splits = splits.map { (name, share) -> AiSplit(person(name), bd(share)) },
        issues = issues,
    )

    private fun split(amount: String, vararg shares: Pair<String, String>, index: Int = 0, account: AiImportRef = bank) =
        item(AiTransactionType.SPLIT, amount, account = account, splits = shares.toList(), index = index)

    private fun borrowed(amount: String, who: String, index: Int = 0) =
        item(AiTransactionType.BORROWED, amount, person = who, index = index)

    private fun loan(
        name: String,
        type: LoanType,
        amount: Double,
        account: AiImportRef? = bank,
        vararg records: Pair<LoanRecordType, Double>,
    ): LoanWithRecords {
        val entity = LoanEntity(name = name, amount = amount, type = type, accountId = account?.id)
        return LoanWithRecords(
            entity,
            records.map { (recordType, value) ->
                LoanRecordEntity(
                    loanId = entity.id,
                    amount = value,
                    dateTime = Instant.EPOCH,
                    loanRecordType = recordType,
                )
            }
        )
    }

    private fun plan(items: List<AiImportItem>, loans: List<LoanWithRecords> = emptyList()): AiImportPlan =
        planner.plan(items, context, loans, loansCategory).fold({ error("plan failed: $it") }, { it })

    /** Net effect on an account's balance: incomes minus expenses (transfers handled separately). */
    private fun List<TransactionEntity>.accountDelta(accountId: UUID): BigDecimal = this
        .filter { it.accountId == accountId }
        .fold(BigDecimal.ZERO) { sum, t ->
            when (t.type) {
                TransactionType.INCOME -> sum + BigDecimal.valueOf(t.amount)
                TransactionType.EXPENSE -> sum - BigDecimal.valueOf(t.amount)
                TransactionType.TRANSFER -> sum - BigDecimal.valueOf(t.amount)
            }
        }

    private fun AiImportPlan.owedOn(loanId: UUID, existing: List<LoanWithRecords> = emptyList()): BigDecimal {
        val base = existing.firstOrNull { it.loan.id == loanId }
        val loan = base?.loan ?: loans.first { it.id == loanId }
        val records = base?.records.orEmpty() + loanRecords.filter { it.loanId == loanId }
        return AiImportPlanner.owed(loan, records)
    }

    // ---- simple types ----

    @Test
    fun `expense and income map to a single transaction`() {
        val plan = plan(
            listOf(
                item(AiTransactionType.EXPENSE, "12.50", index = 0),
                item(AiTransactionType.INCOME, "100", category = null, index = 1),
            )
        )
        plan.loans.shouldBeEmpty()
        plan.loanRecords.shouldBeEmpty()
        plan.transactions shouldHaveSize 2
        plan.transactions[0].type shouldBe TransactionType.EXPENSE
        plan.transactions[0].amount shouldBe 12.5
        plan.transactions[0].categoryId shouldBe food.id
        plan.transactions[0].title shouldBe "Dinner"
        plan.transactions[0].description shouldBe "with friends"
        plan.transactions[0].dateTime shouldBe at
        plan.transactions[1].type shouldBe TransactionType.INCOME
        plan.transactions[1].categoryId shouldBe null
    }

    @Test
    fun `transfer keeps both accounts and amounts`() {
        val plan = plan(listOf(item(AiTransactionType.TRANSFER, "50", account = bank, toAccount = cash)))
        val trn = plan.transactions.single()
        trn.type shouldBe TransactionType.TRANSFER
        trn.accountId shouldBe bank.id
        trn.toAccountId shouldBe cash.id
        trn.amount shouldBe 50.0
        trn.toAmount shouldBe 50.0
    }

    @Test
    fun `transfer between currencies is refused instead of guessing a rate`() {
        val result = planner.plan(
            listOf(item(AiTransactionType.TRANSFER, "50", account = bank, toAccount = usd)),
            context, emptyList(), loansCategory,
        )
        result.leftOrNull().shouldBeInstanceOf<AiPlanError.Unsupported>()
    }

    @Test
    fun `date time is converted using the context zone and defaults to now`() {
        val zoned = context.copy(zone = ZoneId.of("Asia/Kolkata"))
        val plan = planner.plan(
            listOf(
                item(AiTransactionType.EXPENSE, "1", dateTime = LocalDateTime.of(2026, 1, 1, 10, 30)),
                item(AiTransactionType.EXPENSE, "1", index = 1),
            ),
            zoned, emptyList(), loansCategory,
        ).getOrNull()!!
        plan.transactions[0].dateTime shouldBe Instant.parse("2026-01-01T05:00:00Z")
        plan.transactions[1].dateTime shouldBe Instant.parse("2026-11-28T06:30:00Z")
    }

    @Test
    fun `empty and invalid input is rejected`() {
        planner.plan(emptyList(), context, emptyList(), loansCategory).leftOrNull() shouldBe AiPlanError.NothingToImport
        val bad = item(
            AiTransactionType.EXPENSE, "1", index = 3,
            issues = listOf(
                AiImportIssue(
                    AiImportIssue.Field.AMOUNT, AiImportIssue.Code.INVALID_AMOUNT,
                    AiImportIssue.Severity.ERROR, "bad",
                )
            ),
        )
        planner.plan(listOf(item(AiTransactionType.EXPENSE, "1"), bad), context, emptyList(), loansCategory)
            .leftOrNull() shouldBe AiPlanError.InvalidItems(listOf(3))
    }

    // ---- splits ----

    @Test
    fun `multi person split debits the full amount and logs only my share in the category`() {
        val plan = plan(listOf(split("1200", "Alice" to "400", "Bob" to "300")))

        plan.transactions.accountDelta(bank.id) shouldBeNum "-1200"
        val mine = plan.transactions.filter { it.loanId == null }.single()
        mine.type shouldBe TransactionType.EXPENSE
        mine.amount shouldBe 500.0
        mine.categoryId shouldBe food.id

        val linked = plan.transactions.filter { it.loanId != null }
        linked shouldHaveSize 2
        linked.forEach {
            it.type shouldBe TransactionType.EXPENSE
            it.categoryId shouldBe loansCategory
            it.accountId shouldBe bank.id
            it.loanRecordId shouldBe null
        }
        plan.loans.map { it.name to it.type } shouldBe listOf(
            "Alice" to LoanType.LEND, "Bob" to LoanType.LEND
        )
        plan.loans.map { it.amount } shouldBe listOf(400.0, 300.0)
        plan.loanRecords.shouldBeEmpty()
        plan.balanceChanges.map { it.person } shouldBe listOf("Alice", "Bob")
        plan.balanceChanges.map { it.before.compareTo(BigDecimal.ZERO) } shouldBe listOf(0, 0)
        plan.balanceChanges.map { it.after.toInt() } shouldBe listOf(400, 300)
    }

    @Test
    fun `zero personal share skips the personal expense`() {
        val plan = plan(listOf(split("700", "Alice" to "400", "Bob" to "300")))
        plan.transactions.none { it.loanId == null } shouldBe true
        plan.transactions shouldHaveSize 2
        plan.transactions.accountDelta(bank.id) shouldBeNum "-700"
    }

    @Test
    fun `split amounts stay exact in decimals`() {
        val plan = plan(listOf(split("0.3", "Alice" to "0.1", "Bob" to "0.2")))
        plan.transactions.map { it.amount } shouldBe listOf(0.1, 0.2)
        plan.transactions.accountDelta(bank.id) shouldBeNum "-0.3"
    }

    @Test
    fun `same person in two items of one batch is matched case-insensitively`() {
        val plan = plan(
            listOf(
                split("1000", "Alice" to "400", index = 0),
                split("600", "  ALICE " to "300", index = 1),
            )
        )
        plan.loans shouldHaveSize 1
        plan.loanRecords shouldHaveSize 1
        val record = plan.loanRecords.single()
        record.loanId shouldBe plan.loans.single().id
        record.loanRecordType shouldBe LoanRecordType.INCREASE
        record.amount shouldBe 300.0
        plan.owedOn(plan.loans.single().id) shouldBeNum "700"

        // The second share is an itemised entry linked to the loan record, the first one to the loan only.
        val linked = plan.transactions.filter { it.loanId != null }
        linked shouldHaveSize 2
        linked[0].loanRecordId shouldBe null
        linked[1].loanRecordId shouldBe record.id
        plan.balanceChanges.single().let { it.before shouldBeNum "0"; it.after shouldBeNum "700" }
    }

    @Test
    fun `split reuses an existing loan of that person without changing it`() {
        val existing = loan("alice", LoanType.LEND, 100.0)
        val plan = plan(listOf(split("500", "Alice" to "250")), listOf(existing))
        plan.loans.shouldBeEmpty()
        plan.loanRecords.single().loanId shouldBe existing.loan.id
        plan.owedOn(existing.loan.id, listOf(existing)) shouldBeNum "350"
        plan.balanceChanges.single().let { it.before shouldBeNum "100"; it.after shouldBeNum "350" }
    }

    @Test
    fun `a settled loan is reopened by a new split`() {
        val settled = loan("Alice", LoanType.LEND, 500.0, bank, LoanRecordType.DECREASE to 500.0)
        AiImportPlanner.owed(settled.loan, settled.records) shouldBeNum "0"

        val plan = plan(listOf(split("400", "Alice" to "200")), listOf(settled))
        plan.loans.shouldBeEmpty()
        val record = plan.loanRecords.single()
        record.loanId shouldBe settled.loan.id
        record.loanRecordType shouldBe LoanRecordType.INCREASE
        plan.owedOn(settled.loan.id, listOf(settled)) shouldBeNum "200.0"
        plan.balanceChanges.single().let { it.before shouldBeNum "0.0"; it.after shouldBeNum "200.0" }
    }

    @Test
    fun `split nets down what I owe that person and puts the rest on a new receivable`() {
        val iOwe = loan("Bob", LoanType.BORROW, 300.0)
        val plan = plan(listOf(split("400", "Bob" to "400")), listOf(iOwe))

        // Cash out is still the full 400 ...
        plan.transactions.accountDelta(bank.id) shouldBeNum "-400"
        plan.transactions.none { it.loanId == null } shouldBe true
        // ... classified as repaying my 300 debt (DECREASE on BORROW => EXPENSE) plus a new 100 receivable.
        val decrease = plan.loanRecords.single()
        decrease.loanId shouldBe iOwe.loan.id
        decrease.loanRecordType shouldBe LoanRecordType.DECREASE
        decrease.amount shouldBe 300.0
        plan.loans.single().let { it.type shouldBe LoanType.LEND; it.amount shouldBe 100.0 }
        plan.owedOn(iOwe.loan.id, listOf(iOwe)) shouldBeNum "0.0"
        plan.balanceChanges.single().let { it.before shouldBeNum "-300"; it.after shouldBeNum "100" }
    }

    @Test
    fun `split that is smaller than my debt only reduces it`() {
        val iOwe = loan("Bob", LoanType.BORROW, 300.0)
        val plan = plan(listOf(split("100", "Bob" to "100")), listOf(iOwe))
        plan.loans.shouldBeEmpty()
        plan.loanRecords.single().amount shouldBe 100.0
        plan.balanceChanges.single().let { it.before shouldBeNum "-300"; it.after shouldBeNum "-200" }
    }

    @Test
    fun `loans in another currency are not appended to`() {
        val dollars = loan("Alice", LoanType.LEND, 10.0, usd)
        val plan = plan(listOf(split("100", "Alice" to "50")), listOf(dollars))
        plan.loanRecords.shouldBeEmpty()
        plan.loans.single().let { it.name shouldBe "Alice"; it.accountId shouldBe bank.id }
    }

    // ---- borrowed ----

    @Test
    fun `borrowed logs my expense but nets to zero on the account and records the debt`() {
        val plan = plan(listOf(borrowed("250", "Carol")))

        plan.transactions.accountDelta(bank.id) shouldBeNum "0"
        val expense = plan.transactions.single { it.loanId == null }
        expense.type shouldBe TransactionType.EXPENSE
        expense.categoryId shouldBe food.id
        expense.amount shouldBe 250.0
        val offset = plan.transactions.single { it.loanId != null }
        offset.type shouldBe TransactionType.INCOME
        offset.categoryId shouldBe loansCategory
        offset.amount shouldBe 250.0

        plan.loans.single().let {
            it.type shouldBe LoanType.BORROW
            it.name shouldBe "Carol"
            it.amount shouldBe 250.0
        }
        plan.balanceChanges.single().let { it.before shouldBeNum "0"; it.after shouldBeNum "-250" }
    }

    @Test
    fun `borrowed nets down what that person already owes me`() {
        val owesMe = loan("Carol", LoanType.LEND, 100.0)
        val plan = plan(listOf(borrowed("250", "carol")), listOf(owesMe))

        plan.transactions.accountDelta(bank.id) shouldBeNum "0"
        plan.transactions.filter { it.loanId != null }.forEach { it.type shouldBe TransactionType.INCOME }
        val decrease = plan.loanRecords.single()
        decrease.loanId shouldBe owesMe.loan.id
        decrease.loanRecordType shouldBe LoanRecordType.DECREASE
        decrease.amount shouldBe 100.0
        plan.loans.single().let { it.type shouldBe LoanType.BORROW; it.amount shouldBe 150.0 }
        plan.balanceChanges.single().let { it.before shouldBeNum "100"; it.after shouldBeNum "-150" }
    }

    @Test
    fun `borrowed smaller than what they owe me only reduces it`() {
        val owesMe = loan("Carol", LoanType.LEND, 100.0)
        val plan = plan(listOf(borrowed("40", "Carol")), listOf(owesMe))
        plan.loans.shouldBeEmpty()
        plan.loanRecords.single().amount shouldBe 40.0
        plan.balanceChanges.single().let { it.before shouldBeNum "100"; it.after shouldBeNum "60" }
    }

    @Test
    fun `repeated borrowing is itemised and never rewrites earlier amounts`() {
        val first = item(AiTransactionType.BORROWED, "100", person = "Dan", title = "Lunch", index = 0)
        val second = item(
            AiTransactionType.BORROWED, "60", person = "DAN", title = "Coffee", note = "rainy",
            dateTime = LocalDateTime.of(2026, 11, 29, 9, 0), index = 1,
        )
        val plan = plan(listOf(first, second))

        plan.loans.single().amount shouldBe 100.0
        val record = plan.loanRecords.single()
        record.amount shouldBe 60.0
        record.loanRecordType shouldBe LoanRecordType.INCREASE
        record.note shouldBe "rainy"
        record.dateTime shouldBe Instant.parse("2026-11-29T09:00:00Z")
        plan.owedOn(plan.loans.single().id) shouldBeNum "160"

        plan.transactions shouldHaveSize 4
        plan.transactions.accountDelta(bank.id) shouldBeNum "0"
        plan.transactions.map { it.title } shouldBe
            listOf("Lunch", "Lunch (Dan)", "Coffee", "Coffee (DAN)")
        plan.transactions.last().loanRecordId shouldBe record.id
        plan.transactions.last().description shouldBe "rainy"
    }

    @Test
    fun `mixed batch keeps one ledger per person and exact totals`() {
        val plan = plan(
            listOf(
                split("900", "Alice" to "300", "Bob" to "300", index = 0),
                borrowed("200", "alice", index = 1),
                item(AiTransactionType.EXPENSE, "50", account = cash, index = 2),
            )
        )
        // Alice: owed 300, then I borrow 200 from her -> DECREASE 200, she still owes 100.
        plan.balanceChanges.first { it.person == "Alice" }.let { it.before shouldBeNum "0"; it.after shouldBeNum "100" }
        plan.loans.map { it.name } shouldBe listOf("Alice", "Bob")
        plan.transactions.accountDelta(bank.id) shouldBeNum "-900"
        plan.transactions.accountDelta(cash.id) shouldBeNum "-50"
    }
}
