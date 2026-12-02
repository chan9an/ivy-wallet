package com.ivy.ui.neo.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoSpace
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal

/**
 * A horizontal dot-matrix meter (DESIGN.md §2.6): [columns] × [rows] dots of 6dp with 4dp gaps. Lit columns
 * run along the sage → signal heat ramp; unlit dots use `dotOff`.
 */
@Composable
fun DotMatrixBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    columns: Int = DefaultColumns,
    rows: Int = DefaultRows,
    contentDescription: String? = null,
    dot: Dp = BarDot,
    gap: Dp = BarGap,
) {
    val colors = Neo.colors
    val lit = NeoMath.litColumns(fraction, columns)
    // Cascade: the front sweeps left to right, each dot fading in as it passes; on a change it continues from
    // wherever it is, so a bar that shrinks or grows never restarts from empty.
    val inspecting = LocalInspectionMode.current // previews and screenshots show the final state
    val front = remember { Animatable(if (inspecting) lit.toFloat() else 0f) }
    LaunchedEffect(lit) {
        front.animateTo(lit.toFloat(), tween(NeoMath.cascadeMillis(abs(lit - front.value.toInt())), easing = LinearEasing))
    }
    val frontValue = front.value
    Canvas(
        modifier = modifier
            .size(gridSize(columns, dot, gap), gridSize(rows, dot, gap))
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(fraction.coerceIn(0f, 1f), 0f..1f)
                if (contentDescription != null) this.contentDescription = contentDescription
            },
    ) {
        val dotPx = dot.toPx()
        val pitch = dotPx + gap.toPx()
        for (c in 0 until columns) {
            val litColor = lerp(colors.sageDot, colors.signal, NeoMath.heat(c, columns))
            val color = lerp(colors.dotOff, litColor, NeoMath.cascadeAlpha(c, frontValue))
            for (r in 0 until rows) {
                drawCircle(color, dotPx / 2, Offset(c * pitch + dotPx / 2, r * pitch + dotPx / 2))
            }
        }
    }
}

/**
 * Spending columns (DESIGN.md §2.7): 15 rows each, one lit row per [unit] (rounded up). [dotsPerRow] = 1 for
 * days, 4 for weeks. The selected column is `signal`. Each column is selectable (also via accessibility).
 */
@Composable
fun DotMatrixColumns(
    values: ImmutableList<BigDecimal>,
    unit: BigDecimal,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dotsPerRow: Int = 1,
    columnLabel: (Int) -> String = { (it + 1).toString() },
) {
    val colors = Neo.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        values.forEachIndexed { index, value ->
            val lit = NeoMath.litDots(value, unit)
            val selected = index == selectedIndex
            val litColor = if (selected) colors.signal else colors.chartColumn
            Canvas(
                modifier = Modifier
                    .size(gridSize(dotsPerRow, ChartDot, ChartGap), gridSize(NeoMath.CHART_ROWS, ChartDot, ChartGap))
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = hapticOnClick(HapticKind.TICK) { onSelect(index) },
                    )
                    .semantics { contentDescription = columnLabel(index) },
            ) {
                val dot = ChartDot.toPx()
                val pitch = dot + ChartGap.toPx()
                for (row in 0 until NeoMath.CHART_ROWS) {
                    // row 0 is the bottom
                    val color = if (row < lit) litColor else colors.dotOff
                    val y = size.height - (row * pitch + dot / 2)
                    for (d in 0 until dotsPerRow) {
                        drawCircle(color, dot / 2, Offset(d * pitch + dot / 2, y))
                    }
                }
            }
        }
    }
}

private fun gridSize(count: Int, dot: Dp, gap: Dp): Dp = dot * count + gap * (count - 1).coerceAtLeast(0)

private const val DefaultColumns = 30
private const val DefaultRows = 3
private val BarDot = 6.dp
private val BarGap = 4.dp
private val ChartDot = 6.dp
private val ChartGap = 3.dp

@Suppress("MagicNumber") // sample data
@Composable
private fun DotSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
        DotMatrixBar(fraction = 0.72f)
        DotMatrixBar(fraction = 0.35f, columns = 32, rows = 2)
        DotMatrixColumns(
            values = persistentListOf(
                BigDecimal(800), BigDecimal(2400), BigDecimal(300), BigDecimal(5200), BigDecimal(1200),
                BigDecimal(0), BigDecimal(3100), BigDecimal(900), BigDecimal(7600), BigDecimal(450),
            ),
            unit = BigDecimal(500),
            selectedIndex = 3,
            onSelect = {},
        )
    }
}

@Preview(name = "Dot matrix · dark", widthDp = 360)
@Composable
private fun DotDarkPreview() {
    NeoPreviewSurface(dark = true) { DotSamples() }
}

@Preview(name = "Dot matrix · light", widthDp = 360)
@Composable
private fun DotLightPreview() {
    NeoPreviewSurface(dark = false) { DotSamples() }
}
