package com.ivy.domain.usecase.aiimport

import java.math.BigDecimal
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/**
 * The types of transactions that the AI JSON contract supports.
 *
 * - [EXPENSE], [INCOME]: money leaves/enters `account`.
 * - [TRANSFER]: `account` -> `toAccount`.
 * - [SPLIT]: I paid `amount` (the full bill) from `account` for myself and friends.
 *   `splits` lists only the friends' shares, my personal share is the remainder.
 * - [BORROWED]: `person` paid `amount` for me. It's my expense under `category`
 *   but `account` isn't debited and I owe `person` (or what they owe me is netted down).
 * - [REPAYMENT]: settling up with `person`. Money arrives in (they paid me back) or leaves (I paid them
 *   back) `account`; the direction is inferred from the person's ledger by the planner.
 */
enum class AiTransactionType(val jsonName: String) {
    EXPENSE("expense"),
    INCOME("income"),
    TRANSFER("transfer"),
    SPLIT("split"),
    BORROWED("borrowed"),
    REPAYMENT("repayment");

    companion object {
        private val REPAYMENT_ALIASES = setOf("settle", "settle_up", "settleup", "settlement", "repaid")

        @Suppress("ReturnCount")
        fun fromJson(raw: String?): AiTransactionType? {
            val normalized = raw?.trim()?.lowercase() ?: return null
            if (normalized == "borrow") return BORROWED
            if (normalized in REPAYMENT_ALIASES) return REPAYMENT
            return entries.firstOrNull { it.jsonName == normalized }
        }
    }
}

/** A lightweight reference to an existing account/category used for name matching. */
@Suppress("DataClassDefaultValues", "DataClassTypedIDs") // id of an account or a category
data class AiImportRef(
    val id: UUID,
    val name: String,
    /** Extra info shown to the AI, e.g. an account's currency code. */
    val detail: String? = null,
)

/** Live data the parser validates against and the prompt builder describes to the AI. */
data class AiImportContext(
    /** Every account the AI may use, credit cards included (a card is an account). */
    val accounts: List<AiImportRef>,
    val categories: List<AiImportRef>,
    /** The subset of [accounts] that are credit cards, so the prompt can list them separately. */
    val creditCards: List<AiImportRef> = emptyList(),
    /** Names of people that already exist (e.g. as loans), to reuse their exact spelling. */
    val people: List<String>,
    val baseCurrency: String,
    val now: LocalDateTime,
    val zone: ZoneId,
)

/**
 * The result of matching a name from the AI against existing data.
 * [raw] is what the AI wrote (null if absent), [ref] is the matched account/category if any.
 */
data class AiNameMatch(
    val raw: String?,
    val ref: AiImportRef?,
) {
    val isBlank: Boolean get() = raw == null
    val isUnknown: Boolean get() = raw != null && ref == null
}

data class AiPerson(
    /** Canonical spelling: the existing person's name if known, otherwise as written by the AI. */
    val name: String,
    val isKnown: Boolean,
)

data class AiSplit(
    val person: AiPerson,
    val amount: BigDecimal,
)

@Suppress("DataClassDefaultValues") // optional parts of one parsed AI item
data class AiImportItem(
    /** 0-based position in the AI's response. */
    val index: Int,
    val type: AiTransactionType?,
    val account: AiNameMatch,
    val toAccount: AiNameMatch,
    val category: AiNameMatch,
    val amount: BigDecimal?,
    val title: String?,
    val note: String?,
    /** null means "not specified" - the importer should use the current time. */
    val dateTime: LocalDateTime?,
    /** Only for [AiTransactionType.BORROWED] and [AiTransactionType.REPAYMENT]. */
    val person: AiPerson?,
    /** Only for [AiTransactionType.SPLIT]; people are already merged case-insensitively. */
    val splits: List<AiSplit>,
    val issues: List<AiImportIssue>,
    /** What the AI literally wrote, so an editor can show (and let the user fix) values that failed validation. */
    val raw: AiRawInput = AiRawInput(),
) {
    val isValid: Boolean get() = issues.none { it.severity == AiImportIssue.Severity.ERROR }

    /** For [AiTransactionType.SPLIT]: what's left of [amount] after the friends' shares. */
    val personalShare: BigDecimal?
        get() = if (type == AiTransactionType.SPLIT && amount != null) {
            amount - splits.fold(BigDecimal.ZERO) { sum, split -> sum + split.amount }
        } else {
            null
        }
}

/** Unvalidated text values as written by the AI. Split friends are listed unmerged, in the original order. */
@Suppress("DataClassDefaultValues") // optional parts of one parsed AI item
data class AiRawInput(
    val type: String? = null,
    val amount: String? = null,
    val dateTime: String? = null,
    val person: String? = null,
    val splits: List<AiRawSplit> = emptyList(),
)

data class AiRawSplit(val person: String?, val amount: String?)

data class AiImportIssue(
    val field: Field,
    val code: Code,
    val severity: Severity,
    val message: String,
) {
    enum class Field { TYPE, ACCOUNT, TO_ACCOUNT, CATEGORY, AMOUNT, DATE_TIME, PERSON, SPLITS }

    enum class Severity { ERROR, WARNING }

    enum class Code {
        UNKNOWN_TYPE,
        MISSING_ACCOUNT,
        UNKNOWN_ACCOUNT,
        AMBIGUOUS_NAME,
        MISSING_TO_ACCOUNT,
        UNKNOWN_TO_ACCOUNT,
        SAME_ACCOUNT,
        UNKNOWN_CATEGORY,
        INVALID_AMOUNT,
        INVALID_DATE_TIME,
        MISSING_PERSON,
        MISSING_SPLITS,
        INVALID_SPLIT_AMOUNT,
        SPLITS_EXCEED_TOTAL,
        UNEXPECTED_FIELD,
    }
}

sealed interface AiImportParseError {
    /** The pasted text contains no JSON object/array at all. */
    data object NoJsonFound : AiImportParseError

    /** JSON was found but none of it matches the contract. */
    data class MalformedJson(val detail: String?) : AiImportParseError

    /** Valid JSON but with zero transactions. */
    data object NoTransactions : AiImportParseError
}
