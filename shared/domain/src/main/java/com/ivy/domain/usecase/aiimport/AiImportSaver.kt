package com.ivy.domain.usecase.aiimport

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DbTransactionRunner
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

sealed interface AiImportSaveError {
    data class Plan(val error: AiPlanError) : AiImportSaveError

    /** The write failed; the transaction was rolled back and nothing was saved. */
    data class WriteFailed(val message: String?) : AiImportSaveError
}

/** Plans and saves a batch of validated AI items atomically. */
class AiImportSaver @Inject constructor(
    private val planner: AiImportPlanner,
    private val loansCategoryResolver: LoansCategoryProvider,
    private val transactionRunner: DbTransactionRunner,
    private val loanDao: LoanDao,
    private val loanRecordDao: LoanRecordDao,
    private val writeLoanDao: WriteLoanDao,
    private val writeLoanRecordDao: WriteLoanRecordDao,
    private val writeTransactionDao: WriteTransactionDao,
    private val dataObserver: DataObserver,
    private val dispatchers: DispatchersProvider,
) {
    /** Dry run for the preview: plans against current data without writing or creating the "Loans" category. */
    suspend fun preview(
        items: List<AiImportItem>,
        context: AiImportContext,
    ): Either<AiPlanError, AiImportPlan> = withContext(dispatchers.io) {
        val categoryId = loansCategoryResolver.findExisting() ?: UUID.randomUUID()
        planner.plan(items, context, loadLoans(), categoryId)
    }

    /**
     * Saves everything or nothing. The "Loans" category is resolved first (outside the transaction); then
     * the existing loans are read, planned against and the new rows written inside one transaction.
     * [DataWriteEvent.AllDataChange] is posted only after a successful commit.
     */
    suspend fun save(
        items: List<AiImportItem>,
        context: AiImportContext,
    ): Either<AiImportSaveError, AiImportPlan> = withContext(dispatchers.io) {
        // Cheap checks first so invalid input never creates the Loans category.
        planner.plan(items, context, emptyList(), UUID.randomUUID()).fold(
            ifLeft = { return@withContext AiImportSaveError.Plan(it).left() },
            ifRight = {},
        )
        val loansCategoryId = try {
            loansCategoryResolver.resolve()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext AiImportSaveError.WriteFailed(e.message).left()
        }

        val result = try {
            transactionRunner.runInTransaction {
                planner.plan(items, context, loadLoans(), loansCategoryId).onRight { plan ->
                    writeLoanDao.saveMany(plan.loans)
                    writeLoanRecordDao.saveMany(plan.loanRecords)
                    writeTransactionDao.saveMany(plan.transactions)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext AiImportSaveError.WriteFailed(e.message).left()
        }

        result.fold(
            ifLeft = { AiImportSaveError.Plan(it).left() },
            ifRight = { plan ->
                dataObserver.post(DataWriteEvent.AllDataChange)
                plan.right()
            },
        )
    }

    private suspend fun loadLoans(): List<LoanWithRecords> {
        val recordsByLoan = loanRecordDao.findAll().groupBy { it.loanId }
        return loanDao.findAll().map { LoanWithRecords(it, recordsByLoan[it.id].orEmpty()) }
    }
}
