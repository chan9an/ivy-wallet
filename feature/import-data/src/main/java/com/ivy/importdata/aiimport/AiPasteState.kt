package com.ivy.importdata.aiimport

import androidx.compose.runtime.Immutable
import com.ivy.domain.usecase.aiimport.AiImportIssue
import com.ivy.domain.usecase.aiimport.AiTransactionType
import kotlinx.collections.immutable.ImmutableList
import java.util.UUID

enum class AiPasteStep { INPUT, PREVIEW, SAVED }

@Immutable
data class AiPasteState(
    val step: AiPasteStep,
    // Step 1
    val input: String,
    val parsing: Boolean,
    val parseError: AiParseErrorUi?,
    val prompt: PromptUi,
    /** Extra instructions appended to the copied prompt (stored on-device). Empty = default prompt. */
    val customInstructions: String,
    // Step 2
    val cards: ImmutableList<PreviewCardUi>,
    val accounts: ImmutableList<OptionUi>,
    val categories: ImmutableList<OptionUi>,
    val balances: ImmutableList<BalanceChangeUi>,
    /** Set when the cards are valid but the batch still can't be planned, e.g. a cross-currency transfer. */
    val planError: String?,
    /** Non-blocking notes from planning, e.g. a repayment larger than what was owed. */
    val planWarnings: ImmutableList<String>,
    // Step 3
    val canSave: Boolean,
    val saving: Boolean,
    val saveError: String?,
    val saved: SavedUi?,
)

@Immutable
sealed interface AiParseErrorUi {
    data object NoJson : AiParseErrorUi
    data class Malformed(val detail: String) : AiParseErrorUi
    data object NoTransactions : AiParseErrorUi
    data object LoadingDataFailed : AiParseErrorUi
}

/**
 * [textToCopy] is set once the prompt is ready: the UI puts it on the clipboard and
 * answers with [AiPasteEvent.PromptCopied], which turns it into the [copied] confirmation.
 */
@Immutable
data class PromptUi(
    val loading: Boolean,
    val textToCopy: String?,
    val copied: Boolean,
) {
    companion object {
        val Idle = PromptUi(loading = false, textToCopy = null, copied = false)
    }
}

@Immutable
@Suppress("DataClassTypedIDs") // account or category id, the UI only echoes it back
data class OptionUi(val id: UUID, val name: String)

@Immutable
@Suppress("DataClassTypedIDs") // account or category id, the UI only echoes it back
data class SelectionUi(
    /** The matched account/category, null if nothing (valid) is selected. */
    val selectedId: UUID?,
    /** The matched name, or what the AI wrote when it didn't match. Empty = nothing. */
    val text: String,
)

@Immutable
data class IssueUi(val field: AiImportIssue.Field, val message: String, val isError: Boolean)

@Immutable
@Suppress("DataClassTypedIDs") // per-screen list key, not an entity id
data class SplitUi(
    val id: Int,
    val person: String,
    val amount: String,
)

@Immutable
data class PreviewCardUi(
    val key: Int,
    /** null if the AI wrote a type that isn't supported: the card can only be deleted. */
    val type: AiTransactionType?,
    val title: String,
    val note: String,
    val amount: String,
    /** `yyyy-MM-dd HH:mm` */
    val dateTime: String,
    val account: SelectionUi,
    /** Only for transfers. */
    val toAccount: SelectionUi?,
    /** Not shown for transfers. */
    val category: SelectionUi?,
    /** Only for borrowed: who paid for me. */
    val person: String?,
    /** Only for split: the friends. */
    val splits: ImmutableList<SplitUi>?,
    /** Only for split, read-only: what's left of the total after the friends' shares. */
    val personalShare: String?,
    val issues: ImmutableList<IssueUi>,
) {
    val hasErrors: Boolean get() = issues.any { it.isError }
}

enum class BalanceDirection { THEY_OWE_YOU, YOU_OWE_THEM, SETTLED }

@Immutable
data class BalanceUi(val amount: String, val direction: BalanceDirection)

@Immutable
data class BalanceChangeUi(
    val person: String,
    val before: BalanceUi,
    val after: BalanceUi,
)

@Immutable
data class SavedUi(
    val items: Int,
    val transactions: Int,
)
