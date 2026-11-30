package com.ivy.ui.neo.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A latch to confirm money actions (DESIGN.md §2.4). Releasing the thumb past 88 % of the track snaps it to
 * the end, plays `success` and calls [onSettle]; otherwise it springs back. Accessibility: a click action
 * (TalkBack double-tap) and Enter confirm too. The latch resets when [label] changes.
 */
@Suppress("LongMethod")
@Composable
fun SlideToSettle(
    label: String,
    onSettle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalAppHaptics.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val currentOnSettle by rememberUpdatedState(onSettle)
    LaunchedEffect(label) { offset.snapTo(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(TrackHeight)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .background(Neo.colors.track, NeoShapes.Pill)
            .border(NeoStroke.Hairline, Neo.colors.dockLine, NeoShapes.Pill),
    ) {
        val density = LocalDensity.current
        val maxOffset = with(density) { (maxWidth - ThumbSize - ThumbInset * 2).toPx() }.coerceAtLeast(0f)
        val settle: () -> Unit = {
            scope.launch {
                offset.animateTo(maxOffset, NeoMotion.latch())
                haptics.success()
                currentOnSettle()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .semantics {
                    role = Role.Button
                    if (enabled) {
                        onClick(label) {
                            settle()
                            true
                        }
                    } else {
                        disabled()
                    }
                }
                .focusable(enabled)
                .onKeyEvent { event ->
                    val confirm = enabled && event.type == KeyEventType.KeyUp &&
                        (event.key == Key.Enter || event.key == Key.NumPadEnter)
                    if (confirm) settle()
                    confirm
                }
                .pointerInput(enabled, maxOffset) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (NeoMath.latchSettles(offset.value, maxOffset, NeoMotion.LatchThreshold)) {
                                settle()
                            } else {
                                scope.launch { offset.animateTo(0f, NeoMotion.latch()) }
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f, NeoMotion.latch()) } },
                    ) { change, delta ->
                        change.consume()
                        scope.launch { offset.snapTo((offset.value + delta).coerceIn(0f, maxOffset)) }
                    }
                },
        ) {
            // orange trail behind the thumb
            Box(
                modifier = Modifier
                    .padding(ThumbInset)
                    .height(ThumbSize)
                    .width(ThumbSize + with(density) { offset.value.toDp() })
                    .background(Neo.colors.signal.copy(alpha = TrailAlpha), NeoShapes.Pill),
            )
            Text(
                text = label,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(start = ThumbSize, end = NeoSpace.X4)
                    .alpha(NeoMath.latchLabelAlpha(offset.value, maxOffset)),
                style = Neo.type.body.copy(
                    fontSize = LabelSize,
                    fontWeight = FontWeight.SemiBold,
                    color = Neo.colors.onDarkText,
                ),
                maxLines = 1,
            )
            Box(
                modifier = Modifier
                    .offset { IntOffset(offset.value.roundToInt(), 0) }
                    .padding(ThumbInset)
                    .size(ThumbSize)
                    .background(Neo.colors.signal, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Chevrons()
            }
        }
    }
}

/** The ">>>" glyph on the thumb, drawn so it stays crisp at any density. */
@Composable
private fun Chevrons() {
    val color = Neo.colors.onSignal
    Canvas(Modifier.size(width = ChevronsWidth, height = ChevronHeight)) {
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = size.width / ChevronCount
        repeat(ChevronCount) { i ->
            val x = i * w
            val path = Path().apply {
                moveTo(x + w * ChevronStart, 0f)
                lineTo(x + w * ChevronTip, size.height / 2)
                lineTo(x + w * ChevronStart, size.height)
            }
            drawPath(path, color, style = stroke)
        }
    }
}

private val TrackHeight = 64.dp
private val ThumbSize = 52.dp
private val ThumbInset = 6.dp
private val LabelSize = 14.sp
private val ChevronsWidth = 20.dp
private val ChevronHeight = 12.dp
private const val ChevronCount = 3
private const val ChevronStart = 0.15f
private const val ChevronTip = 0.75f
private const val TrailAlpha = 0.18f
private const val DisabledAlpha = 0.45f

@Preview(name = "Slide · dark", widthDp = 360)
@Composable
private fun SlideDarkPreview() {
    NeoPreviewSurface(dark = true) {
        Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
            SlideToSettle("Slide to settle ₹1,200 with Asha", onSettle = {})
            SlideToSettle("Slide to pay ₹18,400 bill", onSettle = {}, enabled = false)
        }
    }
}

@Preview(name = "Slide · light", widthDp = 360)
@Composable
private fun SlideLightPreview() {
    NeoPreviewSurface(dark = false) { SlideToSettle("Slide to pay ₹18,400 bill", onSettle = {}) }
}
