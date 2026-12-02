package com.ivy.ui.haptics

import com.ivy.ui.sound.TactileSound
import com.ivy.ui.sound.TactileSounds

/**
 * [AppHaptics] that also plays the matching sound, so every existing haptic call site (buttons, keycaps,
 * rockers, dials, latches, deletes) gets its acoustic twin without any change: tick → crisp tick, click → soft
 * keycap click, success → warm chime, warning/delete → muted thud, detent → quieter tick when the dial is spun
 * fast, end stop → short low thud. Sound has its own Settings switch and does not depend on the haptics one.
 */
internal class SoundedAppHaptics(
    private val delegate: AppHaptics,
    private val sounds: TactileSounds,
) : AppHaptics {
    override fun tick() {
        delegate.tick()
        sounds.play(TactileSound.TICK)
    }

    override fun click() {
        delegate.click()
        sounds.play(TactileSound.CLICK)
    }

    override fun success() {
        delegate.success()
        sounds.play(TactileSound.CHIME)
    }

    override fun warning() {
        delegate.warning()
        sounds.play(TactileSound.THUD)
    }

    override fun delete() {
        delegate.delete()
        sounds.play(TactileSound.THUD)
    }

    override fun detent(intensity: Float) {
        delegate.detent(intensity)
        sounds.play(TactileSound.TICK, volume = DETENT_MIN_VOLUME + (1f - DETENT_MIN_VOLUME) * intensity)
    }

    override fun endStop() {
        delegate.endStop()
        sounds.play(TactileSound.END_STOP)
    }

    private companion object {
        const val DETENT_MIN_VOLUME = 0.4f
    }
}
