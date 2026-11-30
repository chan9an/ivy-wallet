package com.ivy.importdata.aiimport

import androidx.compose.runtime.Immutable

@Immutable
sealed interface AiPasteEvent {
    // Step 1
    data class InputChanged(val text: String) : AiPasteEvent
    data object CopyPrompt : AiPasteEvent
    data class CustomInstructionsChanged(val text: String) : AiPasteEvent
    data object ResetCustomInstructions : AiPasteEvent
    data object PromptCopied : AiPasteEvent
    data object Parse : AiPasteEvent

    // Step 2
    data class Edit(val key: Int, val field: Field, val value: String) : AiPasteEvent
    data class AddSplit(val key: Int) : AiPasteEvent

    @Suppress("DataClassTypedIDs") // per-screen list key, not an entity id
    data class EditSplit(val key: Int, val splitId: Int, val person: String?, val amount: String?) : AiPasteEvent

    @Suppress("DataClassTypedIDs") // per-screen list key, not an entity id
    data class RemoveSplit(val key: Int, val splitId: Int) : AiPasteEvent
    data class DeleteCard(val key: Int) : AiPasteEvent
    data object BackToInput : AiPasteEvent

    // Step 3
    data object Save : AiPasteEvent
    data object PasteAnother : AiPasteEvent

    /** Text fields and selections of a card. For selections [Edit.value] is the chosen name ("" = none). */
    enum class Field { TITLE, NOTE, AMOUNT, DATE_TIME, ACCOUNT, TO_ACCOUNT, CATEGORY, PERSON }
}
