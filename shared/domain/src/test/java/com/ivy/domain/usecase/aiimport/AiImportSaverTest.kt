package com.ivy.domain.usecase.aiimport

import arrow.core.Either
import com.ivy.base.TestDispatchersProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DbTransactionRunner
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.LoanType
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class AiImportSaverTest {
    private val bank = AiImportRef(UUID.randomUUID(), "Bank", "INR")
    private val food = AiImportRef(UUID.randomUUID(), "Food", null)
    private val loansCategory = UUID.randomUUID()
    private val context = AiImportContext(
        accounts = listOf(bank),
        categories = listOf(food),
        people = emptyList(),
        baseCurrency = "INR",
        now = LocalDateTime.of(2026, 11, 28, 12, 0),
        zone = ZoneId.of("UTC"),
    )

    private val loanDao = mockk<LoanDao>()
    private val loanRecordDao = mockk<LoanRecordDao>()
    private val writeLoanDao = mockk<WriteLoanDao>(relaxed = true)
    private val writeLoanRecordDao = mockk<WriteLoanRecordDao>(relaxed = true)
    private val writeTransactionDao = mockk<WriteTransactionDao>(relaxed = true)
    private val dataObserver = mockk<DataObserver>(relaxed = true)
    private val categories = object : LoansCategoryProvider {
        var resolved = 0
        override suspend fun resolve(): UUID = loansCategory.also { resolved++ }
        override suspend fun findExisting(): UUID? = null
    }

    /** Buffers the events of a "transaction" and drops them if the block throws, like a rollback. */
    private val runner = object : DbTransactionRunner {
        var committed = 0
        var rolledBack = 0
        override suspend fun <T> runInTransaction(block: suspend () -> T): T = try {
            block().also { committed++ }
        } catch (e: Exception) {
            rolledBack++
            throw e
        }
    }

    private val saver = AiImportSaver(
        planner = AiImportPlanner(),
        loansCategoryResolver = categories,
        transactionRunner = runner,
        loanDao = loanDao,
        loanRecordDao = loanRecordDao,
        writeLoanDao = writeLoanDao,
        writeLoanRecordDao = writeLoanRecordDao,
        writeTransactionDao = writeTransactionDao,
        dataObserver = dataObserver,
        dispatchers = TestDispatchersProvider,
    )

    private fun splitItem() = AiImportItem(
        index = 0, type = AiTransactionType.SPLIT,
        account = AiNameMatch("Bank", bank), toAccount = AiNameMatch(null, null),
        category = AiNameMatch("Food", food), amount = BigDecimal("100"), title = "Dinner", note = null,
        dateTime = null, person = null,
        splits = listOf(AiSplit(AiPerson("Alice", false), BigDecimal("40"))),
        issues = emptyList(),
    )

    private fun givenNoLoans() {
        coEvery { loanDao.findAll() } returns emptyList()
        coEvery { loanRecordDao.findAll() } returns emptyList()
    }

    @Test
    fun `writes loans then records then transactions in one transaction and notifies after commit`() = runBlocking {
        givenNoLoans()
        val result = saver.save(listOf(splitItem()), context)

        result.shouldBeInstanceOf<Either.Right<AiImportPlan>>()
        runner.committed shouldBe 1
        coVerifyOrder {
            writeLoanDao.saveMany(match { it.size == 1 && it[0].type == LoanType.LEND })
            writeLoanRecordDao.saveMany(emptyList())
            writeTransactionDao.saveMany(match { it.size == 2 })
            dataObserver.post(DataWriteEvent.AllDataChange)
        }
    }

    @Test
    fun `a failure mid batch rolls back and does not notify`() = runBlocking {
        givenNoLoans()
        coEvery {
            writeTransactionDao.saveMany(any<List<TransactionEntity>>())
        } throws IllegalStateException("disk full")

        val result = saver.save(listOf(splitItem()), context)

        (result.leftOrNull() as AiImportSaveError.WriteFailed).message shouldBe "disk full"
        runner.rolledBack shouldBe 1
        runner.committed shouldBe 0
        coVerify(exactly = 0) { dataObserver.post(any()) }
    }

    @Test
    fun `invalid items never reach the database or create the loans category`() = runBlocking {
        val bad = splitItem().copy(
            issues = listOf(
                AiImportIssue(
                    AiImportIssue.Field.ACCOUNT,
                    AiImportIssue.Code.UNKNOWN_ACCOUNT,
                    AiImportIssue.Severity.ERROR,
                    "unknown",
                )
            )
        )
        val result = saver.save(listOf(bad), context)

        result.leftOrNull() shouldBe AiImportSaveError.Plan(AiPlanError.InvalidItems(listOf(0)))
        categories.resolved shouldBe 0
        runner.committed shouldBe 0
        coVerify(exactly = 0) { writeLoanDao.saveMany(any<List<LoanEntity>>()) }
        coVerify(exactly = 0) { dataObserver.post(any()) }
    }

    @Test
    fun `plans against loans read inside the transaction`() = runBlocking {
        val existing = LoanEntity(name = "alice", amount = 10.0, type = LoanType.LEND, accountId = bank.id)
        coEvery { loanDao.findAll() } returns listOf(existing)
        coEvery { loanRecordDao.findAll() } returns emptyList<LoanRecordEntity>()

        val plan = saver.save(listOf(splitItem()), context).getOrNull()!!

        plan.loans.isEmpty() shouldBe true
        plan.loanRecords.single().loanId shouldBe existing.id
        plan.balanceChanges.single().let {
            it.before.toInt() shouldBe 10
            it.after.toInt() shouldBe 50
        }
        Unit
    }

    @Test
    fun `preview writes nothing`() = runBlocking {
        givenNoLoans()
        saver.preview(listOf(splitItem()), context).isRight() shouldBe true
        coVerify(exactly = 0) { writeTransactionDao.saveMany(any<List<TransactionEntity>>()) }
        categories.resolved shouldBe 0
        Unit
    }
}
