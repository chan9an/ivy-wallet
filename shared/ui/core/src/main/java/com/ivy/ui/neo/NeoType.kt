package com.ivy.ui.neo

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ivy.ui.R

/** Tabular figures so amounts don't jitter as digits change. */
private const val TabularNums = "tnum"

// Variable-font instances need API 26+; minSdk is 28.
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int): Font = Font(
    resId = res,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Bundled OFL variable fonts (`res/font/neo_*.ttf`); each weight is an instance of one file (API 26+). */
object NeoFonts {
    val Geist = FontFamily(
        variable(R.font.neo_geist, 300),
        variable(R.font.neo_geist, 400),
        variable(R.font.neo_geist, 500),
        variable(R.font.neo_geist, 600),
        variable(R.font.neo_geist, 700),
    )
    val GeistMono = FontFamily(
        variable(R.font.neo_geist_mono, 400),
        variable(R.font.neo_geist_mono, 500),
    )
    val Doto = FontFamily(
        variable(R.font.neo_doto, 700),
        variable(R.font.neo_doto, 900),
    )
}

/** Type scale (DESIGN.md §1.2). Mixed-weight headings: see [neoHeading]. */
@Immutable
data class NeoType(
    val display: TextStyle,
    val title: TextStyle,
    val section: TextStyle,
    val body: TextStyle,
    val bodyMedium: TextStyle,
    val caption: TextStyle,
    /** Geist Mono, UPPERCASE: apply `.uppercase()` to the text. */
    val label: TextStyle,
    /** Doto 900; components set the size (18–46sp). */
    val dotNumeral: TextStyle,
)

private fun geist(size: Int, weight: Int, spacingEm: Double = 0.0): TextStyle = TextStyle(
    fontFamily = NeoFonts.Geist,
    fontSize = size.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = spacingEm.em,
    fontFeatureSettings = TabularNums,
)

val DefaultNeoType = NeoType(
    display = geist(size = 48, weight = 700, spacingEm = -0.035),
    title = geist(size = 28, weight = 700, spacingEm = -0.02),
    section = geist(size = 18, weight = 700, spacingEm = -0.01),
    body = geist(size = 15, weight = 400),
    bodyMedium = geist(size = 15, weight = 500),
    caption = geist(size = 12, weight = 400),
    label = TextStyle(
        fontFamily = NeoFonts.GeistMono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.14.em,
        fontFeatureSettings = TabularNums,
    ),
    dotNumeral = TextStyle(
        fontFamily = NeoFonts.Doto,
        fontSize = 18.sp,
        fontWeight = FontWeight.Black,
        fontFeatureSettings = TabularNums,
    ),
)

/** Weight of the words after the first in a mixed-weight heading ("Good **evening**" → "evening" at 300). */
val NeoLightWeight = FontWeight.Light

/**
 * "Good evening" → "Good" in the style's own weight and " evening" at [NeoLightWeight].
 * A single word stays as is.
 */
fun neoHeading(text: String): AnnotatedString = buildAnnotatedString {
    val trimmed = text.trim()
    val split = trimmed.indexOf(' ')
    if (split < 0) {
        append(trimmed)
    } else {
        append(trimmed.substring(0, split))
        withStyle(SpanStyle(fontWeight = NeoLightWeight)) { append(trimmed.substring(split)) }
    }
}
