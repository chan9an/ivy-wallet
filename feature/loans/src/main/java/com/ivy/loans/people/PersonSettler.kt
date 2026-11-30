package com.ivy.loans.people

import com.ivy.base.model.LoanRecordType
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.domain.usecase.loan.PersonLoan
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.wallet.domain.deprecated.logic.LoanRecordCreator
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LoanTransactionsLogic
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanRecordData
import java.util.UUID
import javax.inject.Inject

/**
 * Settles a person in one go with the same calls the Loan details screen makes for a repayment:
 * [LoanRecordCreator.create] a DECREASE record for what's left on each open loan, then
 * `createAssociatedLoanRecordTransaction` books it on the loan's account (income for money they owed you,
 * expense for money you owed). [undo] removes exactly those records and their transactions.
 */
class PersonSettler @Inject constructor(
    private val loanRecordCreator: LoanRecordCreator,
    private val loanTransactionsLogic: LoanTransactionsLogic,
    private val accountDao: AccountDao,
    private val loanRecordDao: LoanRecordDao,
    private val timeProvider: TimeProvider,
) {
    /** @return ids of the created loan records, for [undo]. */
    suspend fun settle(loans: List<PersonLoan>, note: String): List<UUID> {
        val now = timeProvider.utcNow()
        return loans.filter { it.balance.remaining.signum() > 0 }.mapNotNull { personLoan ->
            val loan = personLoan.loan.toLegacyDomain()
            val account = loan.accountId?.let { accountDao.findById(it)?.toLegacyDomain() }
            val base = CreateLoanRecordData(
                note = note,
                amount = personLoan.balance.remaining.toDouble(),
                dateTime = now,
                account = account,
                createLoanRecordTransaction = account != null,
                loanRecordType = LoanRecordType.DECREASE,
            )
            val data = base.copy(
                convertedAmount = loanTransactionsLogic.LoanRecord.calculateConvertedAmount(
                    data = base,
                    loanAccountId = loan.accountId,
                )
            )
            loanRecordCreator.create(loanId = loan.id, data = data) {}?.also { recordId ->
                loanTransactionsLogic.LoanRecord.createAssociatedLoanRecordTransaction(
                    loan = loan,
                    loanRecordId = recordId,
                    data = data,
                )
            }
        }
    }

    suspend fun undo(recordIds: List<UUID>) {
        recordIds.forEach { id ->
            loanRecordDao.findById(id)?.toLegacyDomain()?.let { loanRecordCreator.delete(it) {} }
            loanTransactionsLogic.LoanRecord.deleteAssociatedLoanRecordTransaction(loanRecordId = id)
        }
    }
}
