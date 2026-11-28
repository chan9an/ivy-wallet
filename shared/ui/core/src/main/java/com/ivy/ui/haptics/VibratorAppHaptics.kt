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

    private enum class Effect { TICK, CLICK, SUCCESS, WARNING }

    private class Step(val primitive: Int, val scale: Float, val delayMs: Int = 0)

    private val vibrator: Vibrator? by lazy { findVibrator() }

    override fun tick() = play(Effect.TICK)
    override fun click() = play(Effect.CLICK)
    override fun success() = play(Effect.SUCCESS)
    override fun warning() = play(Effect.WARNING)

    private fun play(effect: Effect) {
        if (!isEnabled() || !systemTouchFeedbackEnabled()) return
        // Haptics must never crash the app (missing permission, dead vibrator service, ...).
        runCatching {
            if (!playPrimitives(effect)) {
                view.performHapticFeedback(fallbackConstant(effect))
            }
        }
    }

    private fun playPrimitives(effect: Effect): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val vibrator = vibrator?.takeIf { it.hasVibrator() } ?: return false
        return playComposition(vibrator, steps(effect))
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun playComposition(vibrator: Vibrator, steps: List<Step>): Boolean {
        if (!vibrator.areAllPrimitivesSupported(*steps.map { it.primitive }.toIntArray())) return false
        val composition = VibrationEffect.startComposition()
        steps.forEach { composition.addPrimitive(it.primitive, it.scale, it.delayMs) }
        vibrator.vibrate(composition.compose())
        return true
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun steps(effect: Effect): List<Step> = when (effect) {
        Effect.TICK -> listOf(Step(VibrationEffect.Composition.PRIMITIVE_TICK, 0.8f))
        Effect.CLICK -> listOf(Step(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f))
        Effect.SUCCESS -> listOf(
            Step(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f),
            Step(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.9f, delayMs = 50),
        )

        Effect.WARNING -> listOf(
            Step(VibrationEffect.Composition.PRIMITIVE_THUD, 1f),
            Step(VibrationEffect.Composition.PRIMITIVE_THUD, 0.7f, delayMs = 80),
        )
    }

    private fun fallbackConstant(effect: Effect): Int = when (effect) {
        Effect.TICK -> HapticFeedbackConstants.CLOCK_TICK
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

    private fun findVibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}
