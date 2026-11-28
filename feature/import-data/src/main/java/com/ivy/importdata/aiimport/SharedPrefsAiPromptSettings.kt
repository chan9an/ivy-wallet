package com.ivy.importdata.aiimport

import android.content.Context
import com.ivy.domain.usecase.aiimport.AiPromptSettings
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores the custom prompt instructions on-device in a dedicated SharedPreferences file, so they are
 * independent from the legacy app prefs and are not part of the JSON backup.
 */
@Singleton
class SharedPrefsAiPromptSettings @Inject constructor(
    @ApplicationContext context: Context,
) : AiPromptSettings {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override var customInstructions: String
        get() = prefs.getString(KEY_CUSTOM_INSTRUCTIONS, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_CUSTOM_INSTRUCTIONS, value).apply()
        }

    private companion object {
        const val PREFS_NAME = "ivy_ai_import_prefs"
        const val KEY_CUSTOM_INSTRUCTIONS = "custom_instructions"
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface AiImportBindingsModule {
    @Binds
    fun bindAiPromptSettings(impl: SharedPrefsAiPromptSettings): AiPromptSettings
}
