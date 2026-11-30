package com.ivy.ui.neo.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.NeoPreviewSurface
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A vernier-style scrubber (DESIGN.md §2.8). The strip moves under a fixed `signal` needle; drag is
 * continuous, release snaps to the nearest index in 300 ms, and every index change plays a `tick`.
 * Left/Right arrow keys and the accessibility "set progress" action step through the indices.
 *
 * @param position continuous index (0 until [count]) — hoisted.
 * @param spacing distance between indices: 28dp for days, 70dp for weeks.
 * @param minorTicks minor ticks between two indices: 3 for days, 9 for weeks.
 */
@Suppress("LongMethod")
@Composable
fun VernierScrubber(
    position: Float,
    count: Int,
    onPositionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = DaySpacing,
    minorTicks: Int = DayMinorTicks,
    fadeColor: Color = Neo.colors.surface,
    label: (Int) -> String = { (it + 1).toString() },
) {
    val colors = Neo.colors
    val haptics = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    val currentPosition by rememberUpdatedState(position)
    val currentOnChange by rememberUpdatedState(onPositionChange)
    val measurer = rememberTextMeasurer()
    val labelStyle = Neo.type.label.copy(fontSize = 10.sp, color = colors.muted, letterSpacing = 0.sp)
    val last = (count - 1).coerceAtLeast(0).toFloat()

    fun moveTo(newPosition: Float) {
        val clamped = newPosition.coerceIn(0f, last)
        if (clamped.roundToInt() != currentPosition.roundToInt()) haptics.tick()
        currentOnChange(clamped)
    }

    fun snapToNearest() {
        val target = NeoMath.vernierSnap(currentPosition, count).toFloat()
        scope.launch {
            animate(currentPosition, target, animationSpec = NeoMotion.vernierSnap()) { v, _ -> moveTo(v) }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(Height)
            .semantics {
                stateDescription = label(NeoMath.vernierSnap(position, count))
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = position,
                    range = 0f..last.coerceAtLeast(1f),
                    steps = (count - 2).coerceAtLeast(0),
                )
                setProgress { target ->
                    moveTo(target.roundToInt().toFloat())
                    true
                }
            }
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val delta = when (event.key) {
                    Key.DirectionLeft -> -1
                    Key.DirectionRight -> 1
                    else -> 0
                }
                if (delta != 0) moveTo((NeoMath.vernierSnap(currentPosition, count) + delta).toFloat())
                delta != 0
            }
            .pointerInput(count, spacing) {
                val spacingPx = spacing.toPx()
                detectHorizontalDragGestures(
                    onDragEnd = { snapToNearest() },
                    onDragCancel = { snapToNearest() },
                ) { change, delta ->
                    change.consume()
                    moveTo(currentPosition - delta / spacingPx)
                }
            },
    ) {
        val spacingPx = spacing.toPx()
        val origin = NeoMath.vernierOffset(size.width / 2f, position, spacingPx)
        val baseline = MajorTick.toPx()
        for (i in 0 until count) {
            val x = origin + i * spacingPx
            if (x < -spacingPx || x > size.width + spacingPx) continue
            drawLine(colors.text, Offset(x, 0f), Offset(x, baseline), TickWidth.toPx())
            val text = measurer.measure(label(i), labelStyle)
            drawText(text, topLeft = Offset(x - text.size.width / 2f, baseline + LabelGap.toPx()))
            if (i < count - 1) {
                for (m in 1..minorTicks) {
                    val mx = x + spacingPx * m / (minorTicks + 1)
                    drawLine(colors.faint, Offset(mx, 0f), Offset(mx, MinorTick.toPx()), TickWidth.toPx())
                }
            }
        }
        // edge fades
        val fade = EdgeFade.toPx()
        drawRect(
            Brush.horizontalGradient(listOf(fadeColor, fadeColor.copy(alpha = 0f)), startX = 0f, endX = fade),
            size = Size(fade, size.height),
        )
        drawRect(
            Brush.horizontalGradient(
                listOf(fadeColor.copy(alpha = 0f), fadeColor),
                startX = size.width - fade,
                endX = size.width,
            ),
            topLeft = Offset(size.width - fade, 0f),
            size = Size(fade, size.height),
        )
        // fixed center needle with a small triangle on top
        val cx = size.width / 2f
        drawLine(colors.signal, Offset(cx, 0f), Offset(cx, baseline + NeedleOvershoot.toPx()), NeedleWidth.toPx())
        val t = Triangle.toPx()
        drawPath(
            Path().apply {
                moveTo(cx - t, 0f)
                lineTo(cx + t, 0f)
                lineTo(cx, t * TriangleDepth)
                close()
            },
            colors.signal,
        )
    }
}

val DaySpacing = 28.dp
val WeekSpacing = 70.dp
const val DayMinorTicks = 3
const val WeekMinorTicks = 9
private val Height = 56.dp
private val MajorTick = 22.dp
private val MinorTick = 10.dp
private val TickWidth = 1.dp
private val LabelGap = 6.dp
private val NeedleWidth = 2.dp
private val NeedleOvershoot = 4.dp
private val Triangle = 5.dp
private const val TriangleDepth = 1.4f
private val EdgeFade = 70.dp

@Preview(name = "Vernier · dark", widthDp = 360)
@Composable
private fun VernierDarkPreview() {
    NeoPreviewSurface(dark = true) {
        VernierScrubber(position = 12f, count = 30, onPositionChange = {}, fadeColor = Neo.colors.canvas)
    }
}

@Preview(name = "Vernier · light", widthDp = 360)
@Composable
private fun VernierLightPreview() {
    NeoPreviewSurface(dark = false) {
        VernierScrubber(
            position = 2.4f,
            count = 5,
            onPositionChange = {},
            spacing = WeekSpacing,
            minorTicks = WeekMinorTicks,
            fadeColor = Neo.colors.canvas,
        )
    }
}
