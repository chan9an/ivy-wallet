package com.ivy.wallet.ui.theme

import androidx.annotation.ColorInt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import com.ivy.design.l0_system.UI
import com.ivy.ui.neo.NeoDarkColors

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val White = Color(0xFFFAFAFA)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Black = Color(0xFF111114)

// Primary
@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Violet = Color(0xFF6B4DFF)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Blue = Color(0xFF4CC3FF)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Green = Color(0xFF14CC9E)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Orange = Color(0xFFF29F30)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Red = Color(0xFFFF4060)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Red3 = Color(0xFFFF4CA6)

// Light
@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val IvyLight = Color(0xFFD5CCFF)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val GreenLight = Color(0xFFAAF2E0)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val OrangeLight = Color(0xFFFFDEB3)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val RedLight = Color(0xFFFFCCD5)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Red3Light = Color(0xFFFFCCE6)

// Dark
@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val IvyDark = Color(0xFF352680)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Purple1Dark = Color(0xFF622680)

val Purple = Color(0xFFA020F0)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val GreenDark = Color(0xFF0A664F)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val OrangeDark = Color(0xFF734B17)
// --------------------------------------------------------------------------------------------------

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val MediumBlack = Color(0xFF2B2C2D)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Gray = Color(0xFF939199)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val MediumWhite = Color(0xFFEFEEF0)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val Transparent = Color(0x00000000)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val GradientRed = Gradient.solid(NeoDarkColors.outflow)

val GradientPurple = Gradient.solid(NeoDarkColors.signal)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val GradientGreen = Gradient.solid(NeoDarkColors.inflow)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val GradientOrangeRevert = Gradient.solid(NeoDarkColors.signal)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
val GradientIvy = Gradient.solid(NeoDarkColors.signal)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun Modifier.gradientCutBackgroundTop(
    pure: Color,
    density: Density,
    endY: Dp = 32.dp
): Modifier {
    return background(
        brush = Brush.verticalGradient(
            colors = listOf(
                Transparent,
                pure,
            ),
            endY = with(density) {
                endY.toPx()
            }
        )
    ).padding(top = 16.dp)
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun Modifier.gradientCutBackgroundBottom(
    pure: Color,
    paddingBottom: Dp,
): Modifier {
    return background(
        brush = Brush.verticalGradient(
            colors = listOf(
                pure,
                Transparent
            ),
        )
    ).padding(bottom = paddingBottom)
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun pureBlur() = UI.colors.pure.copy(alpha = 0.95f)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun mediumBlur() = UI.colors.medium.copy(alpha = 0.95f)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun gradientExpenses() = Gradient(UI.colors.pureInverse, UI.colors.gray)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
data class Gradient(
    val startColor: Color,
    val endColor: Color
) {
    companion object {
        @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
        fun from(gradient: com.ivy.design.l0_system.Gradient) =
            Gradient(gradient.startColor, gradient.endColor)

        @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
        fun from(startColor: Int, endColor: Int?) = Gradient(
            startColor = startColor.toComposeColor(),
            endColor = (endColor ?: startColor).toComposeColor()
        )

        @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
        fun solid(color: Color) = Gradient(color, color)

        @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
        @Composable
        fun black() = Gradient(UI.colors.gray, UI.colors.pureInverse)
    }

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    fun asHorizontalBrush() = Brush.horizontalGradient(colors = listOf(startColor, endColor))

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    fun asVerticalBrush() = Brush.verticalGradient(colors = listOf(startColor, endColor))
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun findContrastTextColor(backgroundColor: Color): Color {
    return if (isDarkColor(backgroundColor.toArgb())) White else Black
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun isDarkColor(color: Color): Boolean {
    return isDarkColor(color.toArgb())
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun isDarkColor(@ColorInt color: Int): Boolean {
    return ColorUtils.calculateLuminance(color) <= 0.5
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun Color.dynamicContrast(): Color {
    val pickedColor = this.toHSVSpec()

    return when {
        pickedColor.s >= 0.5f && pickedColor.v >= 0.4f -> {
            // Primary
            if (isDarkColor(this)) {
                lighten()
            } else {
                darken()
            }
        }

        pickedColor.s <= 0.5f && pickedColor.v >= 0.8f -> {
            // Light
            darken()
        }

        pickedColor.s >= 0.1f && pickedColor.v <= 0.6f -> {
            // Dark
            lighten()
        }

        else -> {
            if (isDarkColor(this)) {
                lighten()
            } else {
                darken()
            }
        }
    }
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun Color.lighten(): Color {
    return this.hsv(
        s = 0.3f,
        v = 1f
    )
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun Color.darken(): Color {
    return this.hsv(
        s = 0.6f,
        v = 0.5f
    )
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun Color.toHSVSpec(): HSVSpec {
    val hsv = FloatArray(3)
    val color: Int = this.toArgb()
    android.graphics.Color.colorToHSV(color, hsv)
    return HSVSpec(hsv[0], hsv[1], hsv[2])
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
data class HSVSpec(
    val h: Float,
    val s: Float,
    val v: Float
)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun Color.hsv(
    h: Float? = null,
    s: Float,
    v: Float
): Color {
    val hsv = FloatArray(3)
    val color: Int = this.toArgb()
    android.graphics.Color.colorToHSV(color, hsv)

    if (h != null) {
        hsv[0] = h
    }

    hsv[1] = s
    hsv[2] = v

    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
fun Int.toComposeColor() = Color(this)
