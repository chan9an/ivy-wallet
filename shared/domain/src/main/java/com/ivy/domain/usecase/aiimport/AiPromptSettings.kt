package com.ivy.domain.usecase.aiimport

/** The user's own, locally stored extra instructions that are appended to the generated AI prompt. */
interface AiPromptSettings {
    /** Blank = no extra instructions (the default prompt is used as is). */
    var customInstructions: String
}
