package com.ivy.ui.neo.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke

/** Pure formatting for [SplitFlapCounter]. */
object SplitFlapMath {
    /** [value] as digits, left padded with zeros to [minDigits]; negative values show as 0. */
    fun digits(value: Int, minDigits: Int): List<Char> =
        value.coerceAtLeast(0).toString().padStart(minDigits, '0').toList()
}

/**
 * A split-flap tally (departure-board style): each digit sits in its own cell with a hinge line across the
 * middle and flips down when it changes. For small counts such as transactions, days left or open items.
 * Plays a `tick` whenever [value] changes (not on first show).
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun SplitFlapCounter(
    value: Int,
    modifier: Modifier = Modifier,
    minDigits: Int = 2,
    description: String? = null,
) {
    val haptics = LocalAppHaptics.current
    var shown by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value != shown) haptics.tick()
        shown = value
    }
    val digits = SplitFlapMath.digits(value, minDigits)
    Row(
        modifier = modifier.semantics { contentDescription = description ?: value.toString() },
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X1),
    ) {
        digits.forEach { digit ->
            FlapCell(digit)
        }
    }
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun FlapCell(digit: Char) {
    val colors = Neo.colors
    Box(
        modifier = Modifier
            .size(width = CellWidth, height = CellHeight)
            .clip(NeoShapes.Badge)
            .background(colors.field, NeoShapes.Badge)
            .border(NeoStroke.Hairline, colors.hairline, NeoShapes.Badge),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = digit,
            transitionSpec = {
                (slideInVertically(NeoMotion.rocker()) { -it } + fadeIn(NeoMotion.rocker())) togetherWith
                    (slideOutVertically(NeoMotion.rocker()) { it } + fadeOut(NeoMotion.rocker()))
            },
            label = "flap",
        ) { target ->
            Text(
                text = target.toString(),
                style = Neo.type.dotNumeral.copy(color = colors.text, fontSize = DigitSize),
                textAlign = TextAlign.Center,
            )
        }
        // the hinge
        Box(
            Modifier
                .fillMaxWidth()
                .height(NeoStroke.Hairline)
                .background(colors.hairlineStrong)
        )
    }
}

private val CellWidth = 30.dp
private val CellHeight = 42.dp
private val DigitSize = 24.sp

@Preview(name = "Split-flap · dark")
@Composable
private fun FlapDarkPreview() {
    NeoPreviewSurface(dark = true) { SplitFlapCounter(value = 7) }
}

@Preview(name = "Split-flap · light")
@Composable
private fun FlapLightPreview() {
    NeoPreviewSurface(dark = false) { SplitFlapCounter(value = 128, minDigits = 3) }
}
