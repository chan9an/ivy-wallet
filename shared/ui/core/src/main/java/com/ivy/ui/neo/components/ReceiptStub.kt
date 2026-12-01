package com.ivy.ui.neo.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import java.math.BigDecimal

/**
 * A receipt for loans, bills and planned payments: the [main] body on top, a dashed perforation with a
 * notch bitten out of each edge, and an optional tear-off [stub] below (due date, status, actions).
 * Flat like everything in Neo: a `surface` card with a 1dp rim, no shadow.
 */
@Composable
fun ReceiptStub(
    modifier: Modifier = Modifier,
    stub: (@Composable ColumnScope.() -> Unit)? = null,
    main: @Composable ColumnScope.() -> Unit,
) {
    val colors = Neo.colors
    val canvas = colors.canvas
    val rim = colors.hairline
    val perforation = colors.hairlineStrong
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(NeoShapes.Card)
            .background(colors.surface, NeoShapes.Card)
            .border(NeoStroke.Hairline, rim, NeoShapes.Card),
    ) {
        Column(
            modifier = Modifier.padding(start = NeoSpace.X5, end = NeoSpace.X5, top = NeoSpace.X5),
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X2),
            content = main,
        )
        if (stub != null) {
            Perforation(canvas = canvas, rim = rim, dash = perforation)
            Column(
                modifier = Modifier.padding(start = NeoSpace.X5, end = NeoSpace.X5, bottom = NeoSpace.X4),
                verticalArrangement = Arrangement.spacedBy(NeoSpace.X2),
                content = stub,
            )
        } else {
            Spacer(Modifier.height(NeoSpace.X5))
        }
    }
}

@Composable
private fun Perforation(canvas: Color, rim: Color, dash: Color) {
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(PerforationHeight)
            .drawBehind {
                val radius = NotchRadius.toPx()
                val y = size.height / 2f
                val stroke = NeoStroke.Hairline.toPx()
                // dashed tear line between the two notches
                drawLine(
                    color = dash,
                    start = Offset(radius * 2f, y),
                    end = Offset(size.width - radius * 2f, y),
                    strokeWidth = stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(DashOn.toPx(), DashOff.toPx())),
                )
                // the notches: a canvas-colored bite with the rim redrawn around it
                listOf(0f, size.width).forEach { x ->
                    drawCircle(color = canvas, radius = radius, center = Offset(x, y))
                    drawCircle(color = rim, radius = radius, center = Offset(x, y), style = Stroke(width = stroke))
                }
            },
    )
}

/** A label/value line of a receipt, like "Remaining ..... ₹4,000.00". */
@Composable
fun ReceiptLine(
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        NeoLabel(label)
        Text(
            text = LeaderDots,
            style = Neo.type.caption.copy(color = Neo.colors.faint),
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        value()
    }
}

private val PerforationHeight = 24.dp
private val NotchRadius = 10.dp
private val DashOn = 4.dp
private val DashOff = 4.dp
private const val LeaderDots = ". . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . . ."

@Preview(name = "Receipt · dark", widthDp = 360)
@Composable
private fun ReceiptDarkPreview() {
    NeoPreviewSurface(dark = true) { ReceiptSample() }
}

@Preview(name = "Receipt · light", widthDp = 360)
@Composable
private fun ReceiptLightPreview() {
    NeoPreviewSurface(dark = false) { ReceiptSample() }
}

@Composable
private fun ReceiptSample() {
    ReceiptStub(
        stub = { NeoLabel("Due 12 Dec · HDFC Savings") },
    ) {
        NeoLabel("Loan · Rahul")
        ReceiptLine("Total") { StepAmount(BigDecimal("10000"), prefix = "₹") }
        ReceiptLine("Remaining") { StepAmount(BigDecimal("4000"), prefix = "₹") }
    }
}
