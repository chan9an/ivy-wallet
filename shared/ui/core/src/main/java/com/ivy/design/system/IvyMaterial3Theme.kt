package com.ivy.design.system

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import com.ivy.ui.neo.DefaultNeoType
import com.ivy.ui.neo.NeoColors
import com.ivy.ui.neo.NeoDarkColors
import com.ivy.ui.neo.NeoLightColors
import com.ivy.ui.neo.NeoRadius

/**
 * Material3 components (dialogs, menus, pickers, text fields) use the Neo-Hardware tokens too, so they
 * match the screens around them. [isTrueBlack] is kept for callers: Neo's dark canvas is already obsidian.
 */
@Composable
fun IvyMaterial3Theme(
    @Suppress("UNUSED_PARAMETER") isTrueBlack: Boolean,
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = neoColorScheme(if (dark) NeoDarkColors else NeoLightColors),
        typography = NeoMaterialTypography,
        shapes = NeoMaterialShapes,
        content = content,
    )
}

/** Material3 components (dialogs, menus, pickers) read Geist / Geist Mono through the Neo type tokens. */
private val NeoMaterialTypography = Typography(
    displayLarge = DefaultNeoType.display,
    displayMedium = DefaultNeoType.display,
    displaySmall = DefaultNeoType.title,
    headlineLarge = DefaultNeoType.title,
    headlineMedium = DefaultNeoType.title,
    headlineSmall = DefaultNeoType.section,
    titleLarge = DefaultNeoType.title,
    titleMedium = DefaultNeoType.section,
    titleSmall = DefaultNeoType.bodyMedium,
    bodyLarge = DefaultNeoType.body,
    bodyMedium = DefaultNeoType.body,
    bodySmall = DefaultNeoType.caption,
    labelLarge = DefaultNeoType.bodyMedium,
    labelMedium = DefaultNeoType.label,
    labelSmall = DefaultNeoType.label,
)

/** ...and get the Neo corner radii. */
private val NeoMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(NeoRadius.Badge),
    small = RoundedCornerShape(NeoRadius.Field),
    medium = RoundedCornerShape(NeoRadius.Row),
    large = RoundedCornerShape(NeoRadius.Card),
    extraLarge = RoundedCornerShape(NeoRadius.Hero),
)

private fun neoColorScheme(c: NeoColors): ColorScheme = ColorScheme(
    primary = c.signal,
    onPrimary = c.onSignal,
    primaryContainer = c.signalWash,
    onPrimaryContainer = c.text,
    inversePrimary = c.signalInk,
    secondary = c.inflow,
    onSecondary = c.onSignal,
    secondaryContainer = c.inflowRowTint,
    onSecondaryContainer = c.text,
    tertiary = c.inflow,
    onTertiary = c.onSignal,
    tertiaryContainer = c.inflowRowTint,
    onTertiaryContainer = c.text,

    error = c.outflow,
    onError = c.onSignal,
    errorContainer = c.outflowRowTint,
    onErrorContainer = c.text,

    background = c.canvas,
    onBackground = c.text,
    surface = c.surface,
    onSurface = c.text,
    surfaceVariant = c.field,
    onSurfaceVariant = c.muted,
    // Neo has no elevation, so no tint overlay either.
    surfaceTint = c.surface,
    inverseSurface = c.text,
    inverseOnSurface = c.canvas,

    outline = c.hairlineStrong,
    outlineVariant = c.hairline,
    scrim = c.canvas.copy(alpha = SCRIM_ALPHA)
)

private const val SCRIM_ALPHA = 0.8f
