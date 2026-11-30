package com.ivy.ui.haptics

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Turns value steps of a rotary control into the feel of a weighted mechanical dial:
 * - every step plays a [AppHaptics.detent] tick, throttled to at most one per [minIntervalMs] so a fast spin
 *   doesn't smear into a buzz, and lighter the faster the dial turns (fast = [FAST_INTENSITY], slow = 1);
 * - reaching either end of the range plays one [AppHaptics.endStop] thud.
 */
class DialHapticFeedback(
    private val haptics: AppHaptics,
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
    private val fastStepsPerSecond: Float = DEFAULT_FAST_STEPS_PER_SECOND,
    private val clockMs: () -> Long = SystemClock::uptimeMillis,
) {
    private var lastDetentAt: Long? = null

    /** Call after the value changed from [old] to [new] (both already clamped to [range]). */
    fun onValueChanged(old: Int, new: Int, range: IntRange) {
        if (old == new) return
        if (new == range.first || new == range.last) {
            haptics.endStop()
            lastDetentAt = null
            return
        }
        detentIntensity(clockMs())?.let(haptics::detent)
    }

    /** The intensity for a step at [nowMs], or `null` when it comes too soon after the last tick. */
    internal fun detentIntensity(nowMs: Long): Float? {
        val last = lastDetentAt
        val interval = if (last == null) null else nowMs - last
        if (interval != null && interval < minIntervalMs) return null
        lastDetentAt = nowMs
        val stepsPerSecond = if (interval == null || interval == 0L) 0f else MS_PER_SECOND / interval
        val speed = (stepsPerSecond / fastStepsPerSecond).coerceIn(0f, 1f)
        return 1f - (1f - FAST_INTENSITY) * speed
    }

    companion object {
        const val DEFAULT_MIN_INTERVAL_MS = 30L
        const val DEFAULT_FAST_STEPS_PER_SECOND = 25f
        const val FAST_INTENSITY = 0.45f
        private const val MS_PER_SECOND = 1000f
    }
}

@Composable
fun rememberDialHapticFeedback(): DialHapticFeedback {
    val haptics = LocalAppHaptics.current
    return remember(haptics) { DialHapticFeedback(haptics) }
}
