package com.ivy.design.api.systems

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.ivy.base.legacy.Theme
import com.ivy.design.api.IvyDesign
import com.ivy.design.l0_system.IvyColors
import com.ivy.design.l0_system.IvyShapes
import com.ivy.design.l0_system.IvyTypography
import com.ivy.ui.neo.NeoColors
import com.ivy.ui.neo.NeoDarkColors
import com.ivy.ui.neo.NeoFonts
import com.ivy.ui.neo.NeoLightColors
import com.ivy.ui.neo.NeoRadius

/**
 * The legacy design system, re-skinned on the Neo-Hardware tokens: every screen that still reads
 * `UI.colors`, `UI.typo` or `UI.shapes` gets the Neo palette, Geist type and Neo radii without being
 * rewritten (shared components such as buttons and modals are adapted on top, see `IvyButton`).
 */
@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
abstract class IvyWalletDesign : IvyDesign {

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    override fun typography(): IvyTypography {
        val geist = NeoFonts.Geist
        val h1 = 40.sp
        val h2 = 32.sp
        val b1 = 20.sp
        val b2 = 16.sp
        val c = 12.sp

        fun style(family: FontFamily, weight: FontWeight, size: TextUnit) =
            TextStyle(fontFamily = family, fontWeight = weight, fontSize = size)

        return object : IvyTypography {
            override val h1 = style(geist, FontWeight.Bold, h1)
            override val h2 = style(geist, FontWeight.Bold, h2)
            override val b1 = style(geist, FontWeight.SemiBold, b1)
            override val b2 = style(geist, FontWeight.Medium, b2)
            override val c = style(NeoFonts.GeistMono, FontWeight.Medium, c)

            override val nH1 = style(geist, FontWeight.Bold, h1)
            override val nH2 = style(geist, FontWeight.Bold, h2)
            override val nB1 = style(geist, FontWeight.SemiBold, b1)
            override val nB2 = style(geist, FontWeight.Normal, b2)
            override val nC = style(geist, FontWeight.Medium, c)
        }
    }

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    override fun colors(theme: Theme, isDarkModeEnabled: Boolean): IvyColors = when (theme) {
        Theme.LIGHT -> neoIvyColors(NeoLightColors, NeoDarkColors)
        // Neo's dark palette already is true black-ish obsidian, so AMOLED shares it.
        Theme.DARK, Theme.AMOLED_DARK -> neoIvyColors(NeoDarkColors, NeoLightColors)
        Theme.AUTO -> colors(if (isDarkModeEnabled) Theme.DARK else Theme.LIGHT, isDarkModeEnabled)
    }

    @Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
    override fun shapes(): IvyShapes {
        return object : IvyShapes() {
            override val r1 = RoundedCornerShape(NeoRadius.Hero)
            override val r1Top = RoundedCornerShape(topStart = NeoRadius.Hero, topEnd = NeoRadius.Hero)
            override val r1Bot = RoundedCornerShape(bottomStart = NeoRadius.Hero, bottomEnd = NeoRadius.Hero)

            override val r2 = RoundedCornerShape(NeoRadius.Card)
            override val r2Top = RoundedCornerShape(topStart = NeoRadius.Card, topEnd = NeoRadius.Card)
            override val r2Bot = RoundedCornerShape(bottomStart = NeoRadius.Card, bottomEnd = NeoRadius.Card)

            override val r3 = RoundedCornerShape(NeoRadius.Row)
            override val r3Top = RoundedCornerShape(topStart = NeoRadius.Row, topEnd = NeoRadius.Row)
            override val r3Bot = RoundedCornerShape(bottomStart = NeoRadius.Row, bottomEnd = NeoRadius.Row)

            override val r4 = RoundedCornerShape(NeoRadius.Row)
            override val r4Top = RoundedCornerShape(topStart = NeoRadius.Row, topEnd = NeoRadius.Row)
            override val r4Bot = RoundedCornerShape(bottomStart = NeoRadius.Row, bottomEnd = NeoRadius.Row)
        }
    }
}

/** [c] is the active palette, [inverse] the opposite one (for the few `...Inverse` colors). */
private fun neoIvyColors(c: NeoColors, inverse: NeoColors): IvyColors = object : IvyColors {
    override val pure = c.canvas
    override val pureInverse = c.text
    override val gray = c.muted
    override val medium = c.surface
    override val mediumInverse = inverse.surface

    override val primary = c.signal
    override val primary1 = c.signalWash

    override val green = c.inflow
    override val green1 = c.inflow.copy(alpha = TINT_ALPHA)

    override val orange = c.signalInk
    override val orange1 = c.signalWash

    override val red = c.outflow
    override val red1 = c.outflow.copy(alpha = TINT_ALPHA)
    override val red1Inverse = c.outflow

    override val isLight = !c.isDark
}

private const val TINT_ALPHA = 0.2f
