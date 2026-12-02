package com.ivy.ui.neo.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.ui.R
import com.ivy.ui.neo.LocalPrivacyVeil
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoSpace
import java.math.BigDecimal

/**
 * A money amount in the Neo style: whole part bold, decimals half size in `muted` (DESIGN.md §2.1).
 * While [veiled] (privacy mode) it shows [veilSquares] rounded squares at the same height and is announced
 * as "Amount hidden". Use 7 squares for the hero, 5 in rows.
 */
@Composable
fun StepAmount(
    amount: BigDecimal,
    modifier: Modifier = Modifier,
    size: TextUnit = Neo.type.body.fontSize,
    color: Color = Neo.colors.text,
    decimalsColor: Color = Neo.colors.muted,
    signed: Boolean = false,
    prefix: String = "",
    veiled: Boolean = LocalPrivacyVeil.current,
    veilSquares: Int = RowVeilSquares,
    animated: Boolean = true,
) {
    if (veiled) {
        VeiledAmount(size = size, color = color, squares = veilSquares, modifier = modifier)
        return
    }
    // Odometer: when the amount changes the digits count from the old to the new value on a spring instead of
    // jumping. The first composition (and every list row that scrolls in) shows the value at once.
    val shown = if (animated) rememberRollingAmount(amount) else amount
    val parts = NeoMath.splitAmount(shown, signed = signed)
    val style = Neo.type.body.copy(fontSize = size, fontWeight = FontWeight.Bold, color = color)
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = parts.sign + prefix + parts.whole,
            style = style,
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = parts.decimals,
            style = style.copy(fontSize = size * DecimalScale, fontWeight = FontWeight.Medium, color = decimalsColor),
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/**
 * The value to display while [target] is rolling: starts from what was on screen when the target changed
 * (so an interrupted roll continues smoothly) and settles on [target] exactly.
 */
@Composable
internal fun rememberRollingAmount(target: BigDecimal): BigDecimal {
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target.compareTo(to) != 0) {
            from = NeoMath.rolled(from, to, progress.value)
            to = target
            progress.snapTo(0f)
            progress.animateTo(1f, NeoMotion.odometer())
        }
    }
    return NeoMath.rolled(from, to, progress.value)
}

@Composable
private fun VeiledAmount(size: TextUnit, color: Color, squares: Int, modifier: Modifier = Modifier) {
    val hidden = stringResource(R.string.neo_amount_hidden)
    val square: Dp = with(LocalDensity.current) { (size * VeilSquareScale).toDp() }
    val radius = (square * VeilRadiusScale).coerceIn(MinVeilRadius, MaxVeilRadius)
    Box(
        modifier = modifier.clearAndSetSemantics { contentDescription = hidden },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Invisible digit keeps the exact text height, so toggling the veil never moves the layout.
        Text(text = "0", style = Neo.type.body.copy(fontSize = size, color = Color.Transparent))
        Row(horizontalArrangement = Arrangement.spacedBy(square * VeilGapScale)) {
            repeat(squares) {
                Box(
                    Modifier
                        .size(square)
                        .background(color, RoundedCornerShape(radius)),
                )
            }
        }
    }
}

const val HeroVeilSquares = 7
const val RowVeilSquares = 5
private const val DecimalScale = 0.5f
private const val VeilSquareScale = 0.28f
private const val VeilGapScale = 0.45f
private const val VeilRadiusScale = 0.25f
private val MinVeilRadius = 2.dp
private val MaxVeilRadius = 4.dp

@Suppress("MagicNumber") // sample data
@Composable
private fun StepAmountSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
        StepAmount(BigDecimal("124580.50"), size = Neo.type.display.fontSize, prefix = "₹", veiled = false)
        StepAmount(
            BigDecimal("124580.50"),
            size = Neo.type.display.fontSize,
            veiled = true,
            veilSquares = HeroVeilSquares,
        )
        StepAmount(BigDecimal("-4250.75"), size = 18.sp, color = Neo.colors.outflow, prefix = "₹", veiled = false)
        StepAmount(BigDecimal("1200"), signed = true, color = Neo.colors.inflow, prefix = "₹", veiled = false)
        StepAmount(BigDecimal("1200"), veiled = true)
    }
}

@Preview(name = "StepAmount · dark")
@Composable
private fun StepAmountDarkPreview() {
    NeoPreviewSurface(dark = true) { StepAmountSamples() }
}

@Preview(name = "StepAmount · light")
@Composable
private fun StepAmountLightPreview() {
    NeoPreviewSurface(dark = false) { StepAmountSamples() }
}
