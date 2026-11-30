package com.ivy.domain.usecase.aiimport

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.LoanType
import com.ivy.domain.usecase.loan.LoanBalance
import com.ivy.domain.usecase.loan.personKey
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject

/**
 * Turns validated [AiImportItem]s into the exact Room rows to insert. Pure: no I/O, no schema changes.
 * Everything is expressed with the existing `transactions`, `loans` and `loan_records` tables.
 *
 * ## Ledger rules (a "person ledger" is that person's loans, matched case-insensitively by name)
 * - A new debt of a friend towards me ("receivable") is first netted against what I owe them
 *   (open BORROW loans, DECREASE records) and the rest goes onto a LEND loan: the open one, else the
 *   most recent one (this re-opens a settled loan), else a new loan. Mirror image for "payable".
 * - Every change is its own `loan_records` row (or the loan's first amount) plus its own transaction.
 *   Existing rows are never touched; the owed amount is always derived from the records.
 * - Transaction types follow the in-app loans screens: LEND increase / BORROW decrease are EXPENSEs,
 *   BORROW increase / LEND decrease are INCOMEs.
 *
 * ## Per item type
 * - `split`: one EXPENSE of the personal share (if > 0) in the chosen category, and each friend's share as
 *   loan-linked EXPENSE(s) in the "Loans" category. Total debited from `account` = the full amount.
 * - `repayment`: loan-linked legs only, no category expense. If they owe me (or nothing is owed) the money
 *   comes in: INCOME legs that DECREASE their LEND loans, any excess becomes a BORROW loan. If I owe them
 *   the money goes out: EXPENSE legs that DECREASE my BORROW loans, any excess becomes a LEND loan.
 *   Nothing owed, or an excess, adds a [PlanWarning].
 * - `borrowed`: an EXPENSE of the full amount in the chosen category plus loan-linked INCOME(s) of the same
 *   total on the same account, so the account balance nets to zero while the debt is recorded.
 */
class AiImportPlanner @Inject constructor() {

    /**
     * @param loansCategoryId the "Loans" category, already resolved/created by the caller.
     * @param newId id generator, replaceable in tests.
     */
    @Suppress("ReturnCount") // early returns for each rejected batch; covered by AiImportPlannerTest
    fun plan(
        items: List<AiImportItem>,
        context: AiImportContext,
        existingLoans: List<LoanWithRecords>,
        loansCategoryId: UUID,
        newId: () -> UUID = UUID::randomUUID,
    ): Either<AiPlanError, AiImportPlan> {
        if (items.isEmpty()) return AiPlanError.NothingToImport.left()
        val invalid = items.filterNot { it.isValid }.map { it.index }
        if (invalid.isNotEmpty()) return AiPlanError.InvalidItems(invalid).left()

        val session = Session(context, existingLoans, loansCategoryId, newId)
        for (item in items) {
            val error = session.add(item)
            if (error != null) return error.left()
        }
        return session.toPlan().right()
    }

    private class Ledger(
        val loan: UUID,
        val type: LoanType,
        val currency: String,
        var owed: BigDecimal,
    )

    private class Entry(val itemIndex: Int, val account: AiImportRef, val currency: String, val at: Instant)

    private class Session(
        val context: AiImportContext,
        existingLoans: List<LoanWithRecords>,
        val loansCategoryId: UUID,
        val newId: () -> UUID,
    ) {
        val transactions = mutableListOf<TransactionEntity>()
        val newLoans = mutableListOf<LoanEntity>()
        val newRecords = mutableListOf<LoanRecordEntity>()
        val warnings = mutableListOf<PlanWarning>()

        private val ledgers = LinkedHashMap<String, MutableList<Ledger>>()
        private val before = LinkedHashMap<String, Pair<String, BigDecimal>>()
        private var nextOrderNum = (existingLoans.maxOfOrNull { it.loan.orderNum } ?: 0.0) + 1.0

        init {
            existingLoans
                .sortedWith(
                    compareBy<LoanWithRecords> { it.loan.dateTime ?: LocalDateTime.MIN }
                        .thenBy { it.loan.orderNum }
                        .thenBy { it.loan.id }
                )
                .forEach { (loan, records) ->
                    ledgers.getOrPut(normalize(loan.name)) { mutableListOf() }.add(
                        Ledger(
                            loan = loan.id,
                            type = loan.type,
                            currency = currencyOf(loan.accountId),
                            owed = owed(loan, records),
                        )
                    )
                }
        }

        @Suppress("ReturnCount", "CyclomaticComplexMethod") // one branch per transaction type, see tests
        fun add(item: AiImportItem): AiPlanError? {
            val type = item.type ?: return unsupported(item, "missing type")
            val amount = item.amount ?: return unsupported(item, "missing amount")
            val account = item.account.ref ?: return unsupported(item, "missing account")
            val at = (item.dateTime ?: context.now).atZone(context.zone).toInstant()
            val entry = Entry(item.index, account, currencyOf(account.id), at)
            val category = item.category.ref?.id

            when (type) {
                AiTransactionType.EXPENSE, AiTransactionType.INCOME -> {
                    val trnType = if (type == AiTransactionType.EXPENSE) {
                        TransactionType.EXPENSE
                    } else {
                        TransactionType.INCOME
                    }
                    transactions += trn(entry, trnType, amount, item.title, item.note, category)
                }

                AiTransactionType.TRANSFER -> {
                    val to = item.toAccount.ref ?: return unsupported(item, "missing toAccount")
                    if (!sameCurrency(entry.currency, currencyOf(to.id))) {
                        return unsupported(
                            item,
                            "transfer between different currencies (${entry.currency} -> ${currencyOf(to.id)}) " +
                                "needs an exchange rate"
                        )
                    }
                    transactions += trn(entry, TransactionType.TRANSFER, amount, item.title, item.note, category)
                        .copy(toAccountId = to.id, toAmount = amount.toDouble())
                }

                AiTransactionType.SPLIT -> {
                    val personal = item.personalShare ?: return unsupported(item, "missing amount")
                    if (personal.signum() < 0) return unsupported(item, "splits exceed the total")
                    if (personal.signum() > 0) {
                        transactions += trn(entry, TransactionType.EXPENSE, personal, item.title, item.note, category)
                    }
                    for (split in item.splits) {
                        ledgerChange(
                            entry,
                            item,
                            split.person,
                            split.amount,
                            theyOweMeMore = true,
                            fallbackTitle = "Split",
                        )
                    }
                }

                AiTransactionType.BORROWED -> {
                    val person = item.person ?: return unsupported(item, "missing person")
                    transactions += trn(entry, TransactionType.EXPENSE, amount, item.title, item.note, category)
                    ledgerChange(
                        entry,
                        item,
                        person,
                        amount,
                        theyOweMeMore = false,
                        fallbackTitle = "Borrowed",
                    )
                }

                AiTransactionType.REPAYMENT -> {
                    val person = item.person ?: return unsupported(item, "missing person")
                    // Direction comes from the ledger: if they owe me (or nothing is owed) they paid me,
                    // money comes in; if I owe them, I paid them, money goes out.
                    val mine = ledgers[normalize(person.name)].orEmpty()
                        .filter { sameCurrency(it.currency, entry.currency) && it.owed.signum() > 0 }
                    val owedToMe = mine.filter { it.type == LoanType.LEND }.sumOf { it.owed }
                    val iOwe = mine.filter { it.type == LoanType.BORROW }.sumOf { it.owed }
                    val received = owedToMe >= iOwe
                    warnAboutRepayment(item, person.name, amount, received, if (received) owedToMe else iOwe)
                    ledgerChange(
                        entry,
                        item,
                        person,
                        amount,
                        theyOweMeMore = !received,
                        fallbackTitle = "Repayment",
                    )
                }
            }
            return null
        }

        fun toPlan(): AiImportPlan = AiImportPlan(
            transactions = transactions.toList(),
            loans = newLoans.toList(),
            loanRecords = newRecords.toList(),
            balanceChanges = before.map { (key, nameAndBefore) ->
                PersonBalanceChange(nameAndBefore.first, nameAndBefore.second, net(key))
            },
            warnings = warnings.toList(),
        )

        private fun warnAboutRepayment(
            item: AiImportItem,
            name: String,
            amount: BigDecimal,
            received: Boolean,
            settleable: BigDecimal,
        ) {
            val message = when {
                settleable.signum() == 0 ->
                    "Nothing is owed between you and $name. Recorded as money you received, " +
                        "so you now owe $name ${plain(amount)}."

                amount > settleable -> {
                    val extra = plain(amount - settleable)
                    if (received) {
                        "$name only owed you ${plain(settleable)}. The extra $extra is recorded as you owing $name."
                    } else {
                        "You only owed $name ${plain(settleable)}. The extra $extra is recorded as $name owing you."
                    }
                }

                else -> return
            }
            warnings += PlanWarning(item.index, message)
        }

        /** Applies "[person] owes me [amount] more" (or, if [theyOweMeMore] is false, "I owe them more"). */
        private fun ledgerChange(
            entry: Entry,
            item: AiImportItem,
            person: AiPerson,
            amount: BigDecimal,
            theyOweMeMore: Boolean,
            fallbackTitle: String,
        ) {
            val key = normalize(person.name)
            before.getOrPut(key) { person.name to net(key) }

            val nettedType = if (theyOweMeMore) LoanType.BORROW else LoanType.LEND
            val targetType = if (theyOweMeMore) LoanType.LEND else LoanType.BORROW
            val title = "${item.title ?: fallbackTitle} (${person.name})"
            val note = item.note ?: item.title
            val mine = ledgers.getOrPut(key) { mutableListOf() }
                .filter { sameCurrency(it.currency, entry.currency) }

            var rest = amount
            for (ledger in mine.filter { it.type == nettedType && it.owed.signum() > 0 }) {
                if (rest.signum() == 0) break
                val take = rest.min(ledger.owed)
                addRecord(entry, ledger, LoanRecordType.DECREASE, take, title, item.note, note)
                rest -= take
            }
            if (rest.signum() == 0) return

            val target = mine.filter { it.type == targetType }.let { sameType ->
                sameType.firstOrNull { it.owed.signum() > 0 } ?: sameType.lastOrNull()
            }
            if (target != null) {
                addRecord(entry, target, LoanRecordType.INCREASE, rest, title, item.note, note)
            } else {
                createLoan(entry, key, person.name, targetType, rest, title, item.note, note)
            }
        }

        private fun addRecord(
            entry: Entry,
            ledger: Ledger,
            recordType: LoanRecordType,
            amount: BigDecimal,
            title: String,
            description: String?,
            recordNote: String?,
        ) {
            val record = LoanRecordEntity(
                loanId = ledger.loan,
                amount = amount.toDouble(),
                note = recordNote,
                dateTime = entry.at,
                accountId = entry.account.id,
                loanRecordType = recordType,
                id = newId(),
            )
            newRecords += record
            transactions += trn(
                entry, loanTrnType(ledger.type, recordType), amount, title, description, loansCategoryId,
                loanId = ledger.loan, loanRecordId = record.id,
            )
            ledger.owed = if (recordType == LoanRecordType.INCREASE) ledger.owed + amount else ledger.owed - amount
        }

        private fun createLoan(
            entry: Entry,
            key: String,
            name: String,
            type: LoanType,
            amount: BigDecimal,
            title: String,
            description: String?,
            loanNote: String?,
        ) {
            val loan = LoanEntity(
                name = name,
                amount = amount.toDouble(),
                type = type,
                color = LOAN_COLOR,
                orderNum = nextOrderNum++,
                accountId = entry.account.id,
                note = loanNote,
                dateTime = LocalDateTime.ofInstant(entry.at, context.zone),
                id = newId(),
            )
            newLoans += loan
            transactions += trn(
                entry, loanTrnType(type, LoanRecordType.INCREASE), amount, title, description, loansCategoryId,
                loanId = loan.id,
            )
            ledgers.getValue(key) += Ledger(loan.id, type, entry.currency, amount)
        }

        private fun trn(
            entry: Entry,
            type: TransactionType,
            amount: BigDecimal,
            title: String?,
            description: String?,
            categoryId: UUID?,
            loanId: UUID? = null,
            loanRecordId: UUID? = null,
        ): TransactionEntity = TransactionEntity(
            accountId = entry.account.id,
            type = type,
            amount = amount.toDouble(),
            title = title,
            description = description,
            dateTime = entry.at,
            categoryId = categoryId,
            loanId = loanId,
            loanRecordId = loanRecordId,
            id = newId(),
        )

        private fun net(key: String): BigDecimal = ledgers[key].orEmpty().fold(BigDecimal.ZERO) { sum, l ->
            if (l.type == LoanType.LEND) sum + l.owed else sum - l.owed
        }

        private fun currencyOf(accountId: UUID?): String =
            context.accounts.firstOrNull { it.id == accountId }?.detail?.takeIf { it.isNotBlank() }
                ?: context.baseCurrency

        private fun unsupported(item: AiImportItem, reason: String): AiPlanError.Unsupported =
            AiPlanError.Unsupported(item.index, reason)
    }

    companion object {
        /** Same color as the in-app default for new loans (`IVY_COLOR_PICKER_COLORS_FREE[4]`, 0xFF45E6E6). */
        const val LOAN_COLOR: Int = 0xFF45E6E6.toInt()

        /** What is currently owed on a loan: the shared [LoanBalance] math. */
        fun owed(loan: LoanEntity, records: List<LoanRecordEntity>): BigDecimal =
            LoanBalance.of(loan.amount, records).remaining

        internal fun normalize(name: String): String = personKey(name)

        private fun plain(value: BigDecimal): String =
            value.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString()

        private fun sameCurrency(a: String, b: String): Boolean = a.equals(b, ignoreCase = true)

        private fun loanTrnType(loan: LoanType, record: LoanRecordType): TransactionType = when {
            record == LoanRecordType.DECREASE ->
                if (loan == LoanType.BORROW) TransactionType.EXPENSE else TransactionType.INCOME

            else -> if (loan == LoanType.BORROW) TransactionType.INCOME else TransactionType.EXPENSE
        }
    }
}
