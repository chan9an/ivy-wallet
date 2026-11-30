package com.ivy.ui.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi

/**
 * Android 11+ devices that support them get crisp [VibrationEffect.Composition] primitives. Everything
 * else (older Android, or hardware without primitives) falls back to [HapticFeedbackConstants] on [view].
 * Nothing happens when [isEnabled] is false or the system's "touch feedback" is off.
 */
internal class VibratorAppHaptics(
    private val context: Context,
    private val view: View,
    private val isEnabled: () -> Boolean,
) : AppHaptics {

    private enum class Effect { TICK, CLICK, SUCCESS, WARNING, DETENT, END_STOP }

    private class Step(val primitive: Int, val scale: Float, val delayMs: Int = 0)

    private val vibrator: Vibrator? by lazy { findVibrator() }

    override fun tick(): Unit = play(Effect.TICK)
    override fun click(): Unit = play(Effect.CLICK)
    override fun success(): Unit = play(Effect.SUCCESS)
    override fun warning(): Unit = play(Effect.WARNING)
    override fun detent(intensity: Float): Unit = play(Effect.DETENT, intensity)
    override fun endStop(): Unit = play(Effect.END_STOP)

    private fun play(effect: Effect, intensity: Float = 1f) {
        if (!isEnabled() || !systemTouchFeedbackEnabled()) return
        // Haptics must never crash the app (missing permission, dead vibrator service, ...).
        runCatching {
            if (!playPrimitives(effect, intensity)) {
                view.performHapticFeedback(fallbackConstant(effect))
            }
        }
    }

    private fun playPrimitives(effect: Effect, intensity: Float): Boolean {
        val vibrator = vibrator?.takeIf { it.hasVibrator() }
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator != null &&
            playComposition(vibrator, steps(effect, intensity))
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun playComposition(vibrator: Vibrator, steps: List<Step>): Boolean {
        val primitives = steps.map { it.primitive }.toIntArray()
        @Suppress("SpreadOperator") // tiny array (1-2 items), once per haptic
        if (!vibrator.areAllPrimitivesSupported(*primitives)) return false
        val composition = VibrationEffect.startComposition()
        steps.forEach { composition.addPrimitive(it.primitive, it.scale, it.delayMs) }
        vibrator.vibrate(composition.compose())
        return true
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun steps(effect: Effect, intensity: Float): List<Step> = when (effect) {
        Effect.TICK -> listOf(Step(VibrationEffect.Composition.PRIMITIVE_TICK, TICK_SCALE))
        Effect.CLICK -> listOf(Step(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f))
        Effect.SUCCESS -> listOf(
            Step(VibrationEffect.Composition.PRIMITIVE_CLICK, SOFT_SCALE),
            Step(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, RISE_SCALE, delayMs = SUCCESS_DELAY_MS),
        )

        Effect.WARNING -> listOf(
            Step(VibrationEffect.Composition.PRIMITIVE_THUD, 1f),
            Step(VibrationEffect.Composition.PRIMITIVE_THUD, SOFT_SCALE, delayMs = WARNING_DELAY_MS),
        )

        Effect.DETENT -> listOf(
            Step(VibrationEffect.Composition.PRIMITIVE_TICK, intensity.coerceIn(MIN_DETENT_SCALE, 1f))
        )

        Effect.END_STOP -> listOf(Step(VibrationEffect.Composition.PRIMITIVE_THUD, 1f))
    }

    private fun fallbackConstant(effect: Effect): Int = when (effect) {
        Effect.TICK, Effect.DETENT -> HapticFeedbackConstants.CLOCK_TICK
        Effect.END_STOP -> HapticFeedbackConstants.LONG_PRESS
        Effect.CLICK -> HapticFeedbackConstants.VIRTUAL_KEY
        Effect.SUCCESS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }

        Effect.WARNING -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
    }

    /** Respects the system-wide "Touch feedback / vibration" switch, which raw vibrator calls ignore. */
    private fun systemTouchFeedbackEnabled(): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
    }.getOrDefault(true)

    private companion object {
        /** Below this a PRIMITIVE_TICK is imperceptible on most motors. */
        const val MIN_DETENT_SCALE = 0.3f
        const val TICK_SCALE = 0.8f
        const val SOFT_SCALE = 0.7f
        const val RISE_SCALE = 0.9f
        const val SUCCESS_DELAY_MS = 50
        const val WARNING_DELAY_MS = 80
    }

    private fun findVibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}
