package com.ivy.ui.neo.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.ui.R
import com.ivy.ui.haptics.rememberDialHapticFeedback
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoColors
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoStroke
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class DialMode {
    /** Monthly safe spend cap, e.g. 10,000–1,00,000 in steps of 1,000. */
    CAP,

    /** Day of month 1–31. */
    DUE_DAY,
}

/**
 * Neo-Hardware rotary dial (DESIGN.md §2.3). The arc spans 270° (−135°..+135°, 0° at the top). Ticks up to
 * [spent] are heat-ramped sage → signal, ticks up to the set point use `text`, the rest `faint`.
 * Dragging follows the finger with no easing and plays a detent on every step; −/+ fine-tune it.
 */
@Suppress("LongMethod")
@Composable
fun AnalogDialSelector(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int,
    mode: DialMode,
    modifier: Modifier = Modifier,
    spent: Int? = null,
    currencyPrefix: String = "₹",
    caption: String? = null,
) {
    val colors = Neo.colors
    val feedback = rememberDialHapticFeedback()
    val current by rememberUpdatedState(NeoMath.snap(value, range, step))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var dragging by remember { mutableStateOf(false) }
    val set: (Int) -> Unit = remember(range, step, feedback) {
        fun(target: Int) {
            val new = NeoMath.snap(target, range, step)
            // Crossing the gap at the bottom would jump from one end to the other; ignore that.
            if (new != current && abs(new - current) <= (range.last - range.first) / 2) {
                feedback.onValueChanged(current, new, range)
                currentOnValueChange(new)
            }
        }
    }
    val readout = when (mode) {
        DialMode.CAP -> currencyPrefix + NeoMath.groupIndian(current.toString())
        DialMode.DUE_DAY -> current.toString().padStart(2, '0')
    }
    val defaultCaption = stringResource(if (mode == DialMode.CAP) R.string.neo_safe_cap_month else R.string.neo_due_day)
    val label = caption ?: defaultCaption
    val measurer = rememberTextMeasurer()
    val labelStyle = Neo.type.label.copy(fontSize = 10.sp, color = colors.muted, letterSpacing = 0.sp)
    val majorEvery = if (mode == DialMode.CAP) NeoMath.majorEvery((range.last - range.first) / step) else DayMajorEvery

    Box(
        modifier = modifier
            .widthIn(max = MaxDialSize)
            .fillMaxWidth()
            .aspectRatio(1f),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    contentDescription = label
                    stateDescription = readout
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = current.toFloat(),
                        range = range.first.toFloat()..range.last.toFloat(),
                        steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
                    )
                    setProgress { target ->
                        set(target.roundToInt())
                        true
                    }
                }
                .pointerInput(range, step) {
                    detectDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        val angle = NeoMath.touchAngle(
                            change.position.x - size.width / 2f,
                            change.position.y - size.height / 2f,
                        )
                        set(NeoMath.dialValue(angle, range, step))
                        change.consume()
                    }
                },
        ) {
            val unit = size.minDimension / ViewBox
            drawTicks(colors, range, step, current, spent, majorEvery, unit)
            // major labels at r = 97
            range.step(step * majorEvery).forEach { tickValue ->
                val text = measurer.measure(majorLabel(tickValue, mode), labelStyle)
                val p = polar(NeoMath.dialAngle(tickValue, range), LabelRadius * unit)
                drawText(text, topLeft = Offset(p.x - text.size.width / 2f, p.y - text.size.height / 2f))
            }
            // knob with knurling that turns with the value, and the needle
            val angle = NeoMath.dialAngle(current, range)
            drawCircle(colors.surface2, KnobRadius * unit, center)
            drawCircle(colors.hairline, KnobRadius * unit, center, style = Stroke(NeoStroke.Hairline.toPx()))
            rotate(angle) {
                repeat(KnurlCount) { i ->
                    val a = i * FullTurn / KnurlCount
                    drawLine(colors.hairline, polar(a, KnurlInner * unit), polar(a, KnurlOuter * unit), unit)
                }
            }
            drawLine(
                colors.signal,
                polar(angle, NeedleInner * unit),
                polar(angle, NeedleOuter * unit),
                NeedleWidth * unit,
                cap = StrokeCap.Round,
            )
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val readoutColor = if (dragging) colors.signalInk else colors.text
            Text(
                text = readout,
                style = if (mode == DialMode.CAP) {
                    // spec: Geist 28; longer amounts step down so they stay inside the needle (r = 52)
                    Neo.type.title.copy(color = readoutColor, fontSize = NeoMath.capReadoutSize(readout.length).sp)
                } else {
                    Neo.type.dotNumeral.copy(fontSize = DayReadoutSize, color = readoutColor)
                },
            )
            Text(text = label.uppercase(), style = Neo.type.label.copy(color = colors.muted))
        }

        StepButton(
            symbol = "−",
            description = stringResource(R.string.neo_decrease),
            onClick = { set(current - step) },
            modifier = Modifier.align(Alignment.BottomStart),
        )
        StepButton(
            symbol = "+",
            description = stringResource(R.string.neo_increase),
            onClick = { set(current + step) },
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawTicks(
    colors: NeoColors,
    range: IntRange,
    step: Int,
    setPoint: Int,
    spent: Int?,
    majorEvery: Int,
    unit: Float,
) {
    var index = 0
    for (tickValue in range step step) {
        val angle = NeoMath.dialAngle(tickValue, range)
        val major = index % majorEvery == 0
        val color: Color = when {
            spent != null && tickValue <= spent ->
                lerp(colors.sageDot, colors.signal, NeoMath.heatAt(tickValue.toFloat() / setPoint.coerceAtLeast(1)))
            tickValue <= setPoint -> colors.text
            else -> colors.faint
        }
        val inner = if (major) MajorInner else TickInner
        drawLine(color, polar(angle, inner * unit), polar(angle, TickOuter * unit), TickWidth * unit)
        index++
    }
    val angle = NeoMath.dialAngle(setPoint, range)
    drawLine(
        colors.signal,
        polar(angle, SetPointInner * unit),
        polar(angle, TickOuter * unit),
        SetPointWidth * unit,
        cap = StrokeCap.Round,
    )
}

/** Point at [radius] px from the center in direction [angleDeg] (0° = up, clockwise). */
private fun DrawScope.polar(angleDeg: Float, radius: Float): Offset {
    val rad = Math.toRadians(angleDeg.toDouble())
    return Offset(center.x + radius * sin(rad).toFloat(), center.y - radius * cos(rad).toFloat())
}

private fun majorLabel(value: Int, mode: DialMode): String = when (mode) {
    DialMode.CAP -> "${value / Thousand}k"
    DialMode.DUE_DAY -> value.toString()
}

@Composable
private fun StepButton(
    symbol: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(NeoStroke.MinTouch)
            .clip(CircleShape)
            .border(NeoStroke.Hairline, Neo.colors.hairline, CircleShape)
            .background(Neo.colors.surface2, CircleShape)
            .clickable(onClickLabel = description, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = symbol, style = Neo.type.section.copy(color = Neo.colors.text))
    }
}

// Geometry on a 300-unit square (DESIGN.md §2.3).
private const val ViewBox = 300f
private const val TickInner = 119f
private const val TickOuter = 130f
private const val MajorInner = 112f
private const val SetPointInner = 104f
private const val SetPointWidth = 3f
private const val TickWidth = 1.5f
private const val LabelRadius = 97f
private const val KnobRadius = 84f
private const val KnurlCount = 60
private const val KnurlInner = 76f
private const val KnurlOuter = 82f
private const val NeedleInner = 52f
private const val NeedleOuter = 70f
private const val NeedleWidth = 4f
private const val FullTurn = 360f
private const val DayMajorEvery = 5
private const val Thousand = 1000
private val DayReadoutSize = 46.sp
private val MaxDialSize = 300.dp

@Suppress("MagicNumber") // sample data
@Preview(name = "Dial · cap · dark", widthDp = 340)
@Composable
private fun DialCapDarkPreview() {
    NeoPreviewSurface(dark = true) {
        AnalogDialSelector(40_000, {}, 10_000..100_000, 1_000, DialMode.CAP, spent = 26_000)
    }
}

@Suppress("MagicNumber") // sample data
@Preview(name = "Dial · due day · light", widthDp = 340)
@Composable
private fun DialDayLightPreview() {
    NeoPreviewSurface(dark = false) {
        AnalogDialSelector(6, {}, 1..31, 1, DialMode.DUE_DAY)
    }
}

@Suppress("MagicNumber") // sample data
@Preview(name = "Dial · cap · light", widthDp = 340)
@Composable
private fun DialCapLightPreview() {
    NeoPreviewSurface(dark = false) {
        AnalogDialSelector(40_000, {}, 10_000..100_000, 1_000, DialMode.CAP, spent = 26_000)
    }
}
