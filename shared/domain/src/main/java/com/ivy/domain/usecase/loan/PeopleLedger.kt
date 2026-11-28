package com.ivy.domain.usecase.loan

import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.model.LoanType
import com.ivy.domain.usecase.aiimport.LoanWithRecords
import java.math.BigDecimal
import java.util.Locale

/** Case-insensitive, trimmed, whitespace-collapsed key that identifies a person across loans. */
fun personKey(name: String): String = name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

data class PersonLoan(
    val loan: LoanEntity,
    val records: List<LoanRecordEntity>,
    val balance: LoanBalance,
)

/** All loans of one person. Amounts are summed as written (no currency conversion), like the Loans screen. */
data class PersonLedger(
    val key: String,
    val name: String,
    val loans: List<PersonLoan>,
) {
    /** Remaining on this person's LEND loans. */
    val owedToYou: BigDecimal =
        loans.filter { it.loan.type == LoanType.LEND }.sumOf { it.balance.remaining }

    /** Remaining on this person's BORROW loans. */
    val youOwe: BigDecimal =
        loans.filter { it.loan.type == LoanType.BORROW }.sumOf { it.balance.remaining }

    /** Positive: they owe you. Negative: you owe them. */
    val net: BigDecimal = owedToYou - youOwe

    val isSettled: Boolean get() = net.signum() == 0
}

data class PeopleSummary(
    val people: List<PersonLedger>,
    /** Sum of remaining on all LEND loans (same as the Loans screen header). */
    val totalOwedToYou: BigDecimal,
    /** Sum of remaining on all BORROW loans (same as the Loans screen header). */
    val totalYouOwe: BigDecimal,
)

object PeopleLedger {
    /**
     * Groups loans by person. People are ordered by what is open first (largest absolute net first),
     * settled people last, ties by name. Loans keep their given order inside a person.
     */
    fun group(loans: List<LoanWithRecords>): PeopleSummary {
        val people = loans
            .map { PersonLoan(it.loan, it.records, LoanBalance.of(it.loan.amount, it.records)) }
            .groupBy { personKey(it.loan.name) }
            .map { (key, personLoans) ->
                PersonLedger(
                    key = key,
                    name = personLoans.first().loan.name.trim().replace(Regex("\\s+"), " "),
                    loans = personLoans,
                )
            }
            .sortedWith(
                compareBy<PersonLedger> { it.isSettled }
                    .thenByDescending { it.net.abs() }
                    .thenBy { it.key }
            )
        return PeopleSummary(
            people = people,
            totalOwedToYou = people.fold(BigDecimal.ZERO) { sum, p -> sum + p.owedToYou },
            totalYouOwe = people.fold(BigDecimal.ZERO) { sum, p -> sum + p.youOwe },
        )
    }
}
