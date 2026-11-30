package com.ivy.domain.usecase.aiimport

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.ivy.domain.usecase.aiimport.AiImportIssue.Code
import com.ivy.domain.usecase.aiimport.AiImportIssue.Field
import com.ivy.domain.usecase.aiimport.AiImportIssue.Severity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

/**
 * Turns the (possibly sloppy) text that an AI returned into validated [AiImportItem]s.
 *
 * - Tolerates markdown fences, surrounding prose, a bare transactions array and "smart" quotes.
 * - Never throws: unusable input is a [AiImportParseError], unusable *items* are kept with
 *   [AiImportItem.issues] so the preview can let the user fix them.
 * - All money math is [BigDecimal] so split shares can't drift past the total.
 */
class AiImportParser @Inject constructor(
    private val json: Json,
) {
    @Suppress("ReturnCount") // one early return per parse error kind
    fun parse(
        text: String,
        context: AiImportContext,
    ): Either<AiImportParseError, List<AiImportItem>> {
        if (!text.contains('{') && !text.contains('[')) {
            return AiImportParseError.NoJsonFound.left()
        }

        val payload = decodePayload(text)
            ?: decodePayload(text.normalizeQuotes())
            ?: return AiImportParseError.MalformedJson(
                detail = "No JSON matching the expected format was found."
            ).left()

        if (payload.transactions.isEmpty()) {
            return AiImportParseError.NoTransactions.left()
        }

        return payload.transactions
            .mapIndexed { index, dto -> validate(index, dto, context) }
            .right()
    }

    // region Extraction
    @Suppress("LoopWithTooManyJumpStatements") // skip unparsable candidates, stop at the first real one
    private fun decodePayload(text: String): AiImportPayloadDto? {
        // prefer the first block that actually has transactions (prose can contain a stray "[]")
        var emptyPayload: AiImportPayloadDto? = null
        for (candidate in jsonCandidates(text)) {
            val element = try {
                json.parseToJsonElement(candidate)
            } catch (e: Exception) {
                continue
            }
            val payload = decodeElement(element) ?: continue
            if (payload.transactions.isNotEmpty()) return payload
            if (emptyPayload == null) emptyPayload = payload
        }
        return emptyPayload
    }

    private fun decodeElement(element: JsonElement): AiImportPayloadDto? {
        val normalized: JsonObject = when {
            element is JsonArray -> buildJsonObject { put("transactions", element) }
            element is JsonObject && "transactions" in element -> element
            // a single transaction object without the wrapper
            element is JsonObject && "type" in element -> buildJsonObject {
                put("transactions", JsonArray(listOf(element)))
            }

            else -> return null
        }
        return try {
            json.decodeFromJsonElement(AiImportPayloadDto.serializer(), normalized)
        } catch (e: Exception) {
            null
        }
    }

    /** Top-level balanced `{...}` / `[...]` blocks, in order of appearance. */
    private fun jsonCandidates(text: String): Sequence<String> = sequence {
        var i = 0
        while (i < text.length) {
            if (text[i] == '{' || text[i] == '[') {
                val end = findBlockEnd(text, i)
                if (end != -1) {
                    yield(text.substring(i, end + 1))
                    i = end + 1
                    continue
                }
            }
            i++
        }
    }

    private fun findBlockEnd(text: String, start: Int): Int {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{', '[' -> depth++
                '}', ']' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return -1
    }

    private fun String.normalizeQuotes(): String = this
        .replace('“', '"').replace('”', '"')
        .replace('„', '"').replace('‟', '"')
    // endregion

    // region Validation
    @Suppress("CyclomaticComplexMethod") // one check per field, see AiImportParserTest
    private fun validate(
        index: Int,
        dto: AiTransactionDto,
        context: AiImportContext,
    ): AiImportItem {
        val issues = mutableListOf<AiImportIssue>()
        fun addError(field: Field, code: Code, message: String) {
            issues += AiImportIssue(field, code, Severity.ERROR, message)
        }

        fun addWarning(field: Field, code: Code, message: String) {
            issues += AiImportIssue(field, code, Severity.WARNING, message)
        }

        val type = AiTransactionType.fromJson(dto.type)
        if (type == null) {
            addError(Field.TYPE, Code.UNKNOWN_TYPE, "Unknown type \"${dto.type.orEmpty()}\".")
        }

        val account = match(dto.account, context.accounts)
        when {
            account.isBlank -> addError(Field.ACCOUNT, Code.MISSING_ACCOUNT, "Account is missing.")
            account.isUnknown -> addError(
                Field.ACCOUNT,
                Code.UNKNOWN_ACCOUNT,
                "Unknown account \"${account.raw}\"."
            )
        }
        warnIfAmbiguous(dto.account, context.accounts, Field.ACCOUNT, ::addWarning)

        val toAccount: AiNameMatch
        if (type == AiTransactionType.TRANSFER) {
            toAccount = match(dto.toAccount, context.accounts)
            when {
                toAccount.isBlank -> addError(
                    Field.TO_ACCOUNT,
                    Code.MISSING_TO_ACCOUNT,
                    "Destination account is missing."
                )

                toAccount.isUnknown -> addError(
                    Field.TO_ACCOUNT,
                    Code.UNKNOWN_TO_ACCOUNT,
                    "Unknown account \"${toAccount.raw}\"."
                )

                account.ref != null && account.ref.id == toAccount.ref?.id -> addError(
                    Field.TO_ACCOUNT,
                    Code.SAME_ACCOUNT,
                    "Can't transfer to the same account."
                )
            }
            warnIfAmbiguous(dto.toAccount, context.accounts, Field.TO_ACCOUNT, ::addWarning)
        } else {
            toAccount = AiNameMatch(raw = null, ref = null)
            if (dto.toAccount.cleaned() != null) {
                addWarning(
                    Field.TO_ACCOUNT,
                    Code.UNEXPECTED_FIELD,
                    "\"toAccount\" is only used for transfers and was ignored."
                )
            }
        }

        val category = if (type == AiTransactionType.REPAYMENT) {
            // A repayment only touches the person's loans (always in the "Loans" category).
            if (dto.category.cleaned() != null) {
                addWarning(
                    Field.CATEGORY,
                    Code.UNEXPECTED_FIELD,
                    "\"category\" isn't used for repayments and was ignored."
                )
            }
            AiNameMatch(raw = null, ref = null)
        } else {
            match(dto.category, context.categories)
        }
        if (category.isUnknown) {
            addError(
                Field.CATEGORY,
                Code.UNKNOWN_CATEGORY,
                "Unknown category \"${category.raw}\"."
            )
        }
        if (type != AiTransactionType.REPAYMENT) {
            warnIfAmbiguous(dto.category, context.categories, Field.CATEGORY, ::addWarning)
        }

        val amount = parseAmount(dto.amount)?.takeIf { it.signum() > 0 }
        if (amount == null) {
            addError(Field.AMOUNT, Code.INVALID_AMOUNT, "Amount must be a number greater than 0.")
        }

        val dateTime = parseDateTime(dto.dateTime, context)
        if (dto.dateTime.cleaned() != null && dateTime == null) {
            addWarning(
                Field.DATE_TIME,
                Code.INVALID_DATE_TIME,
                "Couldn't read the date \"${dto.dateTime}\", the current time will be used."
            )
        }

        var person: AiPerson? = null
        var splits: List<AiSplit> = emptyList()
        when (type) {
            AiTransactionType.BORROWED, AiTransactionType.REPAYMENT -> {
                person = dto.person.cleaned()?.let { resolvePerson(it, context.people) }
                if (person == null) {
                    addError(
                        Field.PERSON,
                        Code.MISSING_PERSON,
                        if (type == AiTransactionType.BORROWED) {
                            "Who paid for you is missing."
                        } else {
                            "Who you are settling up with is missing."
                        }
                    )
                }
            }

            AiTransactionType.SPLIT -> {
                splits = validateSplits(dto.splits, context, ::addError)
                val sum = splits.fold(BigDecimal.ZERO) { acc, split -> acc + split.amount }
                if (amount != null && sum > amount) {
                    addError(
                        Field.SPLITS,
                        Code.SPLITS_EXCEED_TOTAL,
                        "Friends' shares ($sum) exceed the total paid ($amount)."
                    )
                }
            }

            else -> Unit
        }
        if (type != AiTransactionType.SPLIT && !dto.splits.isNullOrEmpty()) {
            addWarning(
                Field.SPLITS,
                Code.UNEXPECTED_FIELD,
                "\"splits\" is only used for split transactions and was ignored."
            )
        }
        val usesPerson = type == AiTransactionType.BORROWED || type == AiTransactionType.REPAYMENT
        if (!usesPerson && dto.person.cleaned() != null) {
            addWarning(
                Field.PERSON,
                Code.UNEXPECTED_FIELD,
                "\"person\" is only used for borrowed and repayment transactions and was ignored."
            )
        }

        return AiImportItem(
            index = index,
            type = type,
            account = account,
            toAccount = toAccount,
            category = category,
            amount = amount,
            title = dto.title.cleaned(),
            note = dto.note.cleaned(),
            dateTime = dateTime,
            person = person,
            splits = splits,
            issues = issues,
            raw = AiRawInput(
                type = dto.type.cleaned(),
                amount = dto.amount.rawText(),
                dateTime = dto.dateTime.cleaned(),
                person = dto.person.cleaned(),
                splits = dto.splits.orEmpty().map { AiRawSplit(it.person.cleaned(), it.amount.rawText()) },
            ),
        )
    }

    private fun JsonElement?.rawText(): String? =
        (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.trim()?.ifEmpty { null }

    @Suppress("LoopWithTooManyJumpStatements") // skip blank/invalid split rows
    private fun validateSplits(
        dtos: List<AiSplitDto>?,
        context: AiImportContext,
        addError: (Field, Code, String) -> Unit,
    ): List<AiSplit> {
        if (dtos.isNullOrEmpty()) {
            addError(Field.SPLITS, Code.MISSING_SPLITS, "A split needs at least one friend.")
            return emptyList()
        }

        // merge the same person (case-insensitive), keep the first spelling
        val merged = LinkedHashMap<String, AiSplit>()
        for (dto in dtos) {
            val name = dto.person.cleaned()
            if (name == null) {
                addError(Field.PERSON, Code.MISSING_PERSON, "A friend's name is missing.")
                continue
            }
            val amount = parseAmount(dto.amount)?.takeIf { it.signum() > 0 }
            if (amount == null) {
                addError(
                    Field.SPLITS,
                    Code.INVALID_SPLIT_AMOUNT,
                    "$name's share must be a number greater than 0."
                )
                continue
            }
            val person = resolvePerson(name, context.people)
            val key = person.name.normalizeName()
            val existing = merged[key]
            merged[key] = if (existing == null) {
                AiSplit(person, amount)
            } else {
                existing.copy(amount = existing.amount + amount)
            }
        }
        return merged.values.toList()
    }

    private fun resolvePerson(name: String, knownPeople: List<String>): AiPerson {
        val known = knownPeople.firstOrNull { it.normalizeName() == name.normalizeName() }
        return AiPerson(name = known ?: name, isKnown = known != null)
    }
    // endregion

    // region Name matching
    private fun match(raw: String?, candidates: List<AiImportRef>): AiNameMatch {
        val cleaned = raw.cleaned() ?: return AiNameMatch(raw = null, ref = null)
        val ref = candidates.firstOrNull { it.name.normalizeName() == cleaned.normalizeName() }
        return AiNameMatch(raw = cleaned, ref = ref)
    }

    private fun warnIfAmbiguous(
        raw: String?,
        candidates: List<AiImportRef>,
        field: Field,
        warning: (Field, Code, String) -> Unit,
    ) {
        val cleaned = raw.cleaned() ?: return
        val matches = candidates.count { it.name.normalizeName() == cleaned.normalizeName() }
        if (matches > 1) {
            warning(
                field,
                Code.AMBIGUOUS_NAME,
                "More than one match for \"$cleaned\", the first one was used."
            )
        }
    }

    private fun String?.cleaned(): String? = this?.trim()?.replace(WHITESPACE, " ")?.ifEmpty { null }

    private fun String.normalizeName(): String = trim().replace(WHITESPACE, " ").lowercase(Locale.ROOT)
    // endregion

    // region Amount & date parsing
    /** Accepts JSON numbers and plain/US-formatted strings; ambiguous formats (e.g. "1,5") are rejected. */
    @Suppress("ReturnCount") // one early return per rejected amount format
    private fun parseAmount(element: JsonElement?): BigDecimal? {
        val primitive = element as? JsonPrimitive ?: return null
        if (primitive is JsonNull) return null

        val raw = primitive.content.trim()
        val number = if (primitive.isString) {
            val stripped = raw.replace(NON_NUMERIC, "")
            when {
                THOUSANDS_FORMAT.matches(stripped) -> stripped.replace(",", "")
                PLAIN_FORMAT.matches(stripped) -> stripped
                else -> return null
            }
        } else {
            raw
        }
        return try {
            BigDecimal(number).stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }
        } catch (e: NumberFormatException) {
            null
        }
    }

    private fun parseDateTime(raw: String?, context: AiImportContext): LocalDateTime? {
        val value = raw.cleaned() ?: return null
        return runCatching {
            OffsetDateTime.parse(value).atZoneSameInstant(context.zone).toLocalDateTime()
        }.recoverCatching {
            LocalDateTime.parse(value)
        }.recoverCatching {
            LocalDateTime.parse(value, SPACE_SEPARATED_DATE_TIME)
        }.recoverCatching {
            LocalDate.parse(value).atTime(context.now.toLocalTime().truncatedTo(ChronoUnit.MINUTES))
        }.getOrNull()
    }
    // endregion

    private companion object {
        val WHITESPACE = Regex("\\s+")
        val NON_NUMERIC = Regex("[^0-9.,\\-]")
        val THOUSANDS_FORMAT = Regex("^-?\\d{1,3}(,\\d{3})+(\\.\\d+)?$")
        val PLAIN_FORMAT = Regex("^-?\\d+(\\.\\d+)?$")
        val SPACE_SEPARATED_DATE_TIME: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]")
    }
}
