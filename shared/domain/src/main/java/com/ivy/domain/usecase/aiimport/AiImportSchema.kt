package com.ivy.domain.usecase.aiimport

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Wire format of the AI JSON contract (version 1). Everything is nullable/lenient on purpose,
 * the [AiImportParser] validates it and reports per-item issues instead of failing wholesale.
 * Amounts are [JsonElement]s so both `12.5` and `"12.50"` are accepted and parsed exactly.
 */
@Serializable
@Suppress("DataClassDefaultValues") // wire DTO: every key is optional in the AI's JSON
internal data class AiImportPayloadDto(
    val version: Int? = null,
    val transactions: List<AiTransactionDto> = emptyList(),
)

@Serializable
@Suppress("DataClassDefaultValues") // wire DTO: every key is optional in the AI's JSON
internal data class AiTransactionDto(
    val type: String? = null,
    val account: String? = null,
    val toAccount: String? = null,
    val amount: JsonElement? = null,
    val category: String? = null,
    val title: String? = null,
    val note: String? = null,
    val dateTime: String? = null,
    val person: String? = null,
    val splits: List<AiSplitDto>? = null,
)

@Serializable
@Suppress("DataClassDefaultValues") // wire DTO: every key is optional in the AI's JSON
internal data class AiSplitDto(
    val person: String? = null,
    val amount: JsonElement? = null,
)
