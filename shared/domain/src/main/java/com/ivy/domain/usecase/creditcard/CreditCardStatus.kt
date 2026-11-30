package com.ivy.domain.usecase.creditcard

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** A money movement on the card's linked account, already converted to a local date. */
data class CardMovement(
    val date: LocalDate,
    /** Always positive. */
    val amount: BigDecimal,
    val kind: Kind,
) {
    enum class Kind {
        /** Expenses and transfers out of the card account. */
        SPEND,

        /** Income and transfers into the card account (bill payments, refunds, cashback). */
        PAYMENT,
    }
}

/** The card settings the math needs. Money is in the card's currency. */
data class CardTerms(
    val creditLimit: BigDecimal,
    val safeSpendCap: BigDecimal?,
    /** Balance of the statement that closed on [statementDate], as entered by the user. */
    val statementBalance: BigDecimal,
    /** `null` when never entered: the balance is then treated as 0 at the last statement. */
    val statementDate: LocalDate?,
    val statementDay: Int,
    val dueDay: Int,
    /** False for standalone cards: there are no movements, so a past statement can't be rolled forward. */
    val hasLinkedAccount: Boolean,
)

data class CreditCardStatus(
    val cycle: BillingCycle,
    /** What the last closed statement came to (entered balance rolled forward by movements up to it). */
    val billedAtStatement: BigDecimal,
    val paidSinceStatement: BigDecimal,
    /** Billed dues still to pay; 0 when paid in full. */
    val billedRemaining: BigDecimal,
    /** Spends in the open cycle (gross, before any payments). */
    val currentCycleSpend: BigDecimal,
    /** Open-cycle spends not yet covered by payments in excess of the billed amount. */
    val unbilled: BigDecimal,
    val totalOutstanding: BigDecimal,
    val availableCredit: BigDecimal,
    /** [totalOutstanding] / limit in percent; `null` without a limit. */
    val limitUtilizationPercent: Int?,
    /** [currentCycleSpend] / safe cap in percent; `null` without a cap. */
    val safeCapUtilizationPercent: Int?,
    /** Safe cap minus [currentCycleSpend]; negative when over the cap. `null` without a cap. */
    val safeCapRemaining: BigDecimal?,
    /** The last statement's due date passed with [billedRemaining] > 0. */
    val isOverdue: Boolean,
    /** Standalone card whose entered statement is older than the last statement: needs a manual update. */
    val needsStatementUpdate: Boolean,
) {
    val isOverSafeCap: Boolean get() = safeCapRemaining != null && safeCapRemaining.signum() < 0
}

object CreditCardCalculator {

    /**
     * Rolls the entered statement balance forward:
     * - billed = max(0, entered + spends − payments in (entered statement, last statement])
     * - payments after the last statement pay the billed amount first; any excess reduces the unbilled spends.
     */
    fun status(terms: CardTerms, movements: List<CardMovement>, today: LocalDate): CreditCardStatus {
        val cycle = BillingCycle.of(terms.statementDay, terms.dueDay, today)
        val lastStatement = cycle.lastStatementDate
        // An entered statement can't be newer than the last one (e.g. after moving the statement day back).
        val enteredAt = terms.statementDate?.takeIf { it <= lastStatement } ?: lastStatement
        val opening = terms.statementBalance.max(BigDecimal.ZERO)

        val beforeStatement = movements.filter { it.date > enteredAt && it.date <= lastStatement }
        val billed = opening
            .plus(beforeStatement.sum(CardMovement.Kind.SPEND))
            .minus(beforeStatement.sum(CardMovement.Kind.PAYMENT))
            .max(BigDecimal.ZERO)

        val openCycle = movements.filter { it.date > lastStatement && it.date <= today }
        val paid = openCycle.sum(CardMovement.Kind.PAYMENT)
        val cycleSpend = openCycle.sum(CardMovement.Kind.SPEND)
        val billedRemaining = (billed - paid).max(BigDecimal.ZERO)
        val excessPayment = (paid - billed).max(BigDecimal.ZERO)
        val unbilled = (cycleSpend - excessPayment).max(BigDecimal.ZERO)
        val outstanding = billedRemaining + unbilled

        val limit = terms.creditLimit.takeIf { it.signum() > 0 }
        val cap = terms.safeSpendCap?.takeIf { it.signum() > 0 }
        return CreditCardStatus(
            cycle = cycle,
            billedAtStatement = billed,
            paidSinceStatement = paid,
            billedRemaining = billedRemaining,
            currentCycleSpend = cycleSpend,
            unbilled = unbilled,
            totalOutstanding = outstanding,
            availableCredit = (terms.creditLimit - outstanding).max(BigDecimal.ZERO),
            limitUtilizationPercent = limit?.let { percent(outstanding, it) },
            safeCapUtilizationPercent = cap?.let { percent(cycleSpend, it) },
            safeCapRemaining = cap?.let { it - cycleSpend },
            isOverdue = cycle.lastStatementDuePassed && billedRemaining.signum() > 0,
            needsStatementUpdate = !terms.hasLinkedAccount &&
                (terms.statementDate == null || terms.statementDate < lastStatement),
        )
    }

    private fun List<CardMovement>.sum(kind: CardMovement.Kind): BigDecimal =
        filter { it.kind == kind }.fold(BigDecimal.ZERO) { acc, m -> acc + m.amount }

    private fun percent(part: BigDecimal, whole: BigDecimal): Int =
        part.multiply(HUNDRED).divide(whole, 0, RoundingMode.HALF_UP).toInt()

    private val HUNDRED = BigDecimal(100)
}
