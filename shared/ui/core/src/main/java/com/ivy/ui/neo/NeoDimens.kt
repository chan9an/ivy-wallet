package com.ivy.ui.neo

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Spacing scale (DESIGN.md §1.3). */
object NeoSpace {
    val X1 = 4.dp
    val X2 = 8.dp
    val X3 = 12.dp
    val X4 = 16.dp
    val X5 = 20.dp
    val X6 = 24.dp
    val X8 = 32.dp
    val X12 = 48.dp

    /** Left/right screen padding. */
    val Screen = 20.dp
}

object NeoRadius {
    val Badge = 6.dp
    val Field = 12.dp
    val Row = 18.dp
    val Card = 24.dp
    val Hero = 28.dp
    val Squircle = 24.dp
}

object NeoShapes {
    val Badge = RoundedCornerShape(NeoRadius.Badge)
    val Field = RoundedCornerShape(NeoRadius.Field)
    val Row = RoundedCornerShape(NeoRadius.Row)
    val Card = RoundedCornerShape(NeoRadius.Card)
    val Hero = RoundedCornerShape(NeoRadius.Hero)
    val Squircle = RoundedCornerShape(NeoRadius.Squircle)
    val Pill = RoundedCornerShape(percent = 50)
}

object NeoStroke {
    /** Every surface has this border; there is no elevation or shadow anywhere. */
    val Hairline = 1.dp
    val MinTouch = 48.dp
}

/** Motion tokens (DESIGN.md §1.4). */
object NeoMotion {
    const val VernierSnapMs = 300
    const val RockerMs = 180
    const val DeckMs = 380
    const val LatchDamping = 0.75f
    const val LatchStiffness = 500f

    /** Fraction of the latch track that confirms on release. */
    const val LatchThreshold = 0.88f

    fun <T> vernierSnap(): TweenSpec<T> = tween(VernierSnapMs, easing = FastOutSlowInEasing)
    fun <T> rocker(): TweenSpec<T> = tween(RockerMs)
    fun <T> deck(): TweenSpec<T> = tween(DeckMs)
    fun <T> latch(): SpringSpec<T> = spring(dampingRatio = LatchDamping, stiffness = LatchStiffness)

    /** Press squeeze: quick and slightly springy (a key with travel). */
    const val PressDamping = 0.55f
    const val PressStiffness = 900f
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = PressDamping, stiffness = PressStiffness)

    /** Drawers and sheets: settles without a visible bounce. */
    const val SheetDamping = 0.85f
    const val SheetStiffness = 380f
    fun <T> sheet(): SpringSpec<T> = spring(dampingRatio = SheetDamping, stiffness = SheetStiffness)

    /** Odometer: soft spring, tiny overshoot. */
    fun <T> odometer(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 120f)

    /** Dot-matrix cascade: milliseconds per lit column, capped. */
    const val CascadeMsPerColumn = 18
    const val CascadeMaxMs = 700

    /** Screen entrance. */
    const val ScreenEnterMs = 260
}
