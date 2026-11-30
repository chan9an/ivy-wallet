package com.ivy.ui.neo

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.ivy.ui.privacy.LocalPrivacyMode

@Suppress("CompositionLocalAllowlist")
@SuppressLint("ComposeCompositionLocalUsage")
val LocalNeoColors = staticCompositionLocalOf { NeoDarkColors }

@Suppress("CompositionLocalAllowlist")
@SuppressLint("ComposeCompositionLocalUsage")
val LocalNeoType = staticCompositionLocalOf { DefaultNeoType }

/**
 * True while money amounts must be veiled (DESIGN.md §2.2). It is the app's privacy mode, stored in
 * `SharedPrefs.HIDE_CURRENT_BALANCE` and provided by `ProvidePrivacyMode` at the root, so the Neo screens and
 * the legacy screens always agree.
 */
@Suppress("CompositionLocalAllowlist")
@SuppressLint("ComposeCompositionLocalUsage")
val LocalPrivacyVeil = LocalPrivacyMode

/** Neo-Hardware theme. [darkTheme] follows the app's theme setting (AMOLED Obsidian vs Warm Alabaster). */
@Composable
fun NeoTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalNeoColors provides if (darkTheme) NeoDarkColors else NeoLightColors,
        LocalNeoType provides DefaultNeoType,
        content = content,
    )
}

/** Shorthand: `Neo.colors.signal`, `Neo.type.label`. */
object Neo {
    val colors: NeoColors
        @Composable @ReadOnlyComposable
        get() = LocalNeoColors.current

    val type: NeoType
        @Composable @ReadOnlyComposable
        get() = LocalNeoType.current

    val veiled: Boolean
        @Composable
        get() = LocalPrivacyVeil.current
}
