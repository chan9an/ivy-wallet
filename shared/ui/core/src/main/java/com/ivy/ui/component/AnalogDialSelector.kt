package com.ivy.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.haptics.rememberDialHapticFeedback
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt

/**
 * A rotary knob for picking an integer from [range] in steps of [step]. Turning it by [degreesPerStep]
 * moves one step and plays a detent tick (fast spins tick lighter); hitting either end plays a thud.
 * The −/+ buttons below move one step for precise or accessible input, with the same haptics.
 *
 * Stateless: show [value] and apply [onValueChange]; values are always snapped to [step] within [range].
 */
@Suppress("LongMethod")
@Composable
fun AnalogDialSelector(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    step: Int = 1,
    degreesPerStep: Float = DefaultDegreesPerStep,
    label: (Int) -> String = { it.toString() },
    caption: String? = null,
    dialSize: Dp = 176.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val feedback = rememberDialHapticFeedback()
    val currentValue by rememberUpdatedState(DialMath.snap(value, range, step))
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val moveBy: (Int) -> Unit = remember(range, step, feedback) {
        fun(steps: Int) {
            val old = currentValue
            val new = DialMath.snap(old + steps * step, range, step)
            if (new != old) {
                feedback.onValueChanged(old, new, range)
                currentOnValueChange(new)
            }
        }
    }
    val text = label(currentValue)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(dialSize)
                .semantics {
                    contentDescription = caption ?: text
                    stateDescription = text
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = currentValue.toFloat(),
                        range = range.first.toFloat()..range.last.toFloat(),
                        steps = DialMath.stepCount(range, step) - 1,
                    )
                    setProgress { target ->
                        val snapped = DialMath.snap(target.roundToInt(), range, step)
                        moveBy((snapped - currentValue) / step)
                        true
                    }
                }
                .pointerInput(range, step, degreesPerStep) {
                    val accumulator = DialMath.Accumulator(degreesPerStep)
                    var lastAngle = 0f
                    detectDragGestures(
                        onDragStart = { start ->
                            accumulator.reset()
                            lastAngle = angleOf(start, size.width / 2f, size.height / 2f)
                        },
                    ) { change, _ ->
                        val angle = angleOf(change.position, size.width / 2f, size.height / 2f)
                        val steps = accumulator.add(DialMath.angleDelta(lastAngle, angle))
                        lastAngle = angle
                        if (steps != 0) {
                            change.consume()
                            moveBy(steps)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val fraction = DialMath.fraction(currentValue, range)
            val rotation = DialMath.stepIndex(currentValue, range, step) * degreesPerStep
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = TrackWidth.dp.toPx()
                val inset = stroke / 2 + NotchLength.dp.toPx() + 4.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                drawArc(
                    trackColor,
                    StartAngle,
                    SweepAngle,
                    false,
                    topLeft,
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    accentColor,
                    StartAngle,
                    SweepAngle * fraction,
                    false,
                    topLeft,
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                // Knurled notches that turn with the knob, like a physical dial.
                rotate(rotation) {
                    val notchLength = NotchLength.dp.toPx()
                    repeat(NotchCount) { index ->
                        rotate(index * FullTurn / NotchCount) {
                            val isMarker = index == 0
                            drawLine(
                                color = if (isMarker) accentColor else trackColor,
                                start = Offset(center.x, 0f),
                                end = Offset(center.x, notchLength * if (isMarker) MarkerLengthFactor else 1f),
                                strokeWidth = (if (isMarker) 3f else 1.5f).dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    textAlign = TextAlign.Center,
                )
                if (caption != null) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelMedium,
                        color = textColor.copy(alpha = CaptionAlpha),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            TextButton(onClick = { moveBy(-1) }, enabled = currentValue > range.first) {
                Text(text = "−", style = MaterialTheme.typography.titleLarge, color = accentColor)
            }
            TextButton(onClick = { moveBy(1) }, enabled = currentValue < range.last) {
                Text(text = "+", style = MaterialTheme.typography.titleLarge, color = accentColor)
            }
        }
    }
}

private fun angleOf(position: Offset, centerX: Float, centerY: Float): Float =
    (atan2(position.y - centerY, position.x - centerX) * DegreesPerRadian).toFloat()

/** Pure dial math, unit tested. */
internal object DialMath {
    /** Clamps [value] to [range] and snaps it to the nearest multiple of [step] from `range.first`. */
    fun snap(value: Int, range: IntRange, step: Int): Int {
        val safeStep = step.coerceAtLeast(1)
        val clamped = value.coerceIn(range)
        val index = ((clamped - range.first).toDouble() / safeStep).roundToInt()
        val lastIndex = (range.last - range.first) / safeStep
        return range.first + index.coerceIn(0, lastIndex) * safeStep
    }

    fun stepIndex(value: Int, range: IntRange, step: Int): Int = (value - range.first) / step.coerceAtLeast(1)

    fun stepCount(range: IntRange, step: Int): Int = (range.last - range.first) / step.coerceAtLeast(1) + 1

    fun fraction(value: Int, range: IntRange): Float =
        if (range.last == range.first) 0f else (value - range.first).toFloat() / (range.last - range.first)

    /** Shortest signed rotation from [from] to [to] in degrees, in (-180, 180]; clockwise is positive. */
    fun angleDelta(from: Float, to: Float): Float {
        var delta = (to - from) % FullTurn
        if (delta > HalfTurn) delta -= FullTurn
        if (delta <= -HalfTurn) delta += FullTurn
        return delta
    }

    /** Collects rotation and releases it as whole steps, keeping the remainder for the next drag event. */
    class Accumulator(private val degreesPerStep: Float) {
        private var pending = 0f

        fun add(degrees: Float): Int {
            pending += degrees
            val steps = (pending / degreesPerStep).toInt()
            pending -= steps * degreesPerStep
            return steps
        }

        fun reset() {
            pending = 0f
        }
    }
}

private const val DefaultDegreesPerStep = 18f
private const val StartAngle = 120f
private const val SweepAngle = 300f
private const val FullTurn = 360f
private const val HalfTurn = 180f
private const val NotchCount = 24
private const val NotchLength = 8
private const val TrackWidth = 6
private const val CaptionAlpha = 0.6f
private const val MarkerLengthFactor = 1.6f
private const val DegreesPerRadian = 180.0 / PI
