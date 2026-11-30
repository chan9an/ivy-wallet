package com.ivy.ui.privacy

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue

/** True while privacy mode masks money amounts. Defaults to false (previews, tests, widgets). */
@Suppress("CompositionLocalAllowlist")
@SuppressLint("ComposeCompositionLocalUsage")
val LocalPrivacyMode = compositionLocalOf { false }

@Composable
fun ProvidePrivacyMode(
    controller: PrivacyModeController,
    content: @Composable () -> Unit,
) {
    val enabled by controller.enabled.collectAsState()
    CompositionLocalProvider(LocalPrivacyMode provides enabled, content = content)
}

/** [text] as is, or [PrivacyMask] while privacy mode is on. */
@Composable
fun maskedIfPrivate(text: String): String = if (LocalPrivacyMode.current) PrivacyMask else text
