package com.ivy.ui.neo.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.ivy.ui.neo.NeoMotion

/**
 * One cohesive entrance for every screen: the new screen fades in while rising 14dp, 260ms on
 * `FastOutSlowIn`. Only the *entering* screen animates (the old one is already gone), so screens never
 * overlap, their ViewModels and the dock are never duplicated, and Back feels the same as Forward.
 * Re-keyed by [screenKey]: recomposing the same screen does not replay it.
 */
@Composable
fun BoxWithConstraintsScope.NeoScreenEnter(
    screenKey: Any?,
    content: @Composable BoxWithConstraintsScope.() -> Unit,
) {
    val inspecting = LocalInspectionMode.current
    val progress = remember(screenKey) { Animatable(if (inspecting) 1f else 0f) }
    LaunchedEffect(screenKey) {
        progress.animateTo(1f, tween(NeoMotion.ScreenEnterMs, easing = FastOutSlowInEasing))
    }
    val scope = this
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = progress.value
                alpha = p
                translationY = (1f - p) * RiseDp.dp.toPx()
            },
    ) {
        scope.content()
    }
}

private const val RiseDp = 14
