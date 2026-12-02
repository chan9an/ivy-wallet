package com.ivy.ui.haptics

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.ivy.ui.sound.TactileSounds

/**
 * The app's tactile vocabulary. Every method is a no-op when the user turned haptics off in Settings.
 *
 * - [tick]: light. Tabs, chips, dropdown picks, toggles, keypad presses.
 * - [click]: medium, crisp. Primary buttons, card taps, expanding/collapsing, copying.
 * - [success]: rising confirmation. Saved, settled, created.
 * - [warning]/[delete]: heavy double thud. Deleting, destructive actions, validation errors.
 * - [detent]/[endStop]: rotary controls (`com.ivy.ui.component.AnalogDialSelector`); see [DialHapticFeedback].
 */
interface AppHaptics {
    fun tick()
    fun click()
    fun success()
    fun warning()

    /** Same feel as [warning]; a separate name so call sites read clearly. */
    fun delete(): Unit = warning()

    /** One notch of a weighted dial. [intensity] (0..1) is lower when the dial is spun fast. */
    fun detent(intensity: Float = 1f): Unit = tick()

    /** The dial hit the end of its range: a single heavy thud. */
    fun endStop(): Unit = click()
}

enum class HapticKind { TICK, CLICK, SUCCESS, WARNING }

/** Plays [kind]; `null` plays nothing, which lets components make their haptic optional. */
fun AppHaptics.perform(kind: HapticKind?) {
    when (kind) {
        HapticKind.TICK -> tick()
        HapticKind.CLICK -> click()
        HapticKind.SUCCESS -> success()
        HapticKind.WARNING -> warning()
        null -> Unit
    }
}

/** Default for previews, tests and anything outside [ProvideAppHaptics]. */
object NoOpAppHaptics : AppHaptics {
    override fun tick(): Unit = Unit
    override fun click(): Unit = Unit
    override fun success(): Unit = Unit
    override fun warning(): Unit = Unit
}

@Suppress("CompositionLocalAllowlist")
@SuppressLint("ComposeCompositionLocalUsage")
val LocalAppHaptics = staticCompositionLocalOf<AppHaptics> { NoOpAppHaptics }

/**
 * Provides [LocalAppHaptics] to [content]. [isEnabled] is read every time a haptic is requested, so
 * flipping the setting takes effect immediately without recomposition.
 */
@Composable
fun ProvideAppHaptics(
    isEnabled: () -> Boolean,
    soundsEnabled: () -> Boolean = { false },
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val currentIsEnabled by rememberUpdatedState(isEnabled)
    val currentSoundsEnabled by rememberUpdatedState(soundsEnabled)
    val haptics = remember(context, view) {
        val vibrations = VibratorAppHaptics(
            context = context.applicationContext,
            view = view,
            isEnabled = { currentIsEnabled() },
        )
        // The sound layer reads its switch on every sound, like haptics: toggling applies instantly.
        SoundedAppHaptics(
            delegate = vibrations,
            sounds = TactileSounds(context.applicationContext, isEnabled = { currentSoundsEnabled() }),
        )
    }
    CompositionLocalProvider(LocalAppHaptics provides haptics, content = content)
}

/**
 * Wraps [onClick] so that it first plays [kind] (nothing if `null`). Use it for existing click handlers:
 * `.clickable(onClick = hapticOnClick(HapticKind.CLICK, onClick))`.
 */
@Composable
fun hapticOnClick(
    kind: HapticKind?,
    onClick: () -> Unit,
): () -> Unit {
    val haptics = LocalAppHaptics.current
    val currentOnClick by rememberUpdatedState(onClick)
    return remember(haptics, kind) {
        {
            haptics.perform(kind)
            currentOnClick()
        }
    }
}

/** Same as [hapticOnClick] for handlers that receive a value (switches, selections). */
@Composable
fun <T> hapticOnValue(
    kind: HapticKind?,
    onValue: (T) -> Unit,
): (T) -> Unit {
    val haptics = LocalAppHaptics.current
    val currentOnValue by rememberUpdatedState(onValue)
    return remember(haptics, kind) {
        fun(value: T) {
            haptics.perform(kind)
            currentOnValue(value)
        }
    }
}
