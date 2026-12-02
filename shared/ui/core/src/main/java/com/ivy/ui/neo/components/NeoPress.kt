package com.ivy.ui.neo.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.ivy.ui.neo.NeoMotion

/**
 * Press physics for anything tappable: the surface squeezes to [PressScale] on a spring while a finger is down
 * and overshoots slightly back on release, like a key with travel. Share [interaction] with the element's
 * `clickable` so the same press drives both.
 *
 * ```
 * val press = rememberPressScale()
 * Box(Modifier.pressScale(press).clip(shape).clickable(interactionSource = press.interaction, indication = …, onClick = …))
 * ```
 * Put [pressScale] **before** `clip`/`background`/`border` so the whole surface scales, not just its content.
 */
@Stable
class PressScale internal constructor(
    val interaction: MutableInteractionSource,
    internal val scale: State<Float>,
)

@Composable
fun rememberPressScale(pressedScale: Float = DefaultPressedScale): PressScale {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = NeoMotion.press(),
        label = "press scale",
    )
    return remember(interaction, scale) { PressScale(interaction, scale) }
}

fun Modifier.pressScale(press: PressScale): Modifier = graphicsLayer {
    val s = press.scale.value
    scaleX = s
    scaleY = s
}

const val DefaultPressedScale = 0.97f
const val KeyPressedScale = 0.93f
const val CardPressedScale = 0.985f
