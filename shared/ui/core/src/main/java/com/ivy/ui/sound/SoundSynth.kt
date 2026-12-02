package com.ivy.ui.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** The app's acoustic vocabulary, one sound per haptic. */
enum class TactileSound { TICK, CLICK, CHIME, THUD, END_STOP }

/**
 * Pure synthesis of the tactile sounds as 16-bit mono PCM (no Android classes, so it is unit-testable). Every
 * sound is a few tens of milliseconds, an exponentially decaying body plus a short noise transient, kept quiet
 * (peak ≤ [PEAK]) so it sits under system sounds instead of on top of them. A tiny fade-in and fade-out
 * guarantees there is never a click from a cut waveform.
 */
object SoundSynth {
    const val SAMPLE_RATE = 44_100
    const val PEAK = 0.32f
    private const val FADE_MS = 1.5f
    private const val MS = 1000f

    fun render(sound: TactileSound): ShortArray = when (sound) {
        TactileSound.TICK -> tone(durationMs = 16f, startHz = 2600f, endHz = 2400f, decayMs = 3.5f, noise = 0.45f)
        TactileSound.CLICK -> tone(durationMs = 26f, startHz = 1500f, endHz = 1100f, decayMs = 6f, noise = 0.6f)
        TactileSound.CHIME -> chime()
        TactileSound.THUD -> tone(durationMs = 110f, startHz = 150f, endHz = 55f, decayMs = 28f, noise = 0.25f)
        TactileSound.END_STOP -> tone(durationMs = 70f, startHz = 120f, endHz = 70f, decayMs = 18f, noise = 0.3f)
    }

    /** A decaying sine gliding from [startHz] to [endHz] plus a decaying noise burst for the "contact". */
    internal fun tone(
        durationMs: Float,
        startHz: Float,
        endHz: Float,
        decayMs: Float,
        noise: Float,
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs / MS).toInt()
        val out = FloatArray(count)
        var phase = 0.0
        var seed = NOISE_SEED
        for (i in 0 until count) {
            val t = i / SAMPLE_RATE.toFloat()
            val progress = i / count.toFloat()
            val hz = startHz + (endHz - startHz) * progress
            phase += 2.0 * PI * hz / SAMPLE_RATE
            val envelope = exp(-t * MS / decayMs)
            seed = seed * LCG_A + LCG_C
            val white = ((seed ushr LCG_SHIFT) and LCG_MASK) / LCG_HALF - 1f
            val burst = exp(-t * MS / NOISE_DECAY_MS)
            out[i] = (sin(phase).toFloat() * envelope + white * noise * burst) * PEAK
        }
        return finish(out)
    }

    /** "Warm confirmation": E5 then B5 (a fifth up) with a soft second harmonic, ringing out ~280 ms. */
    internal fun chime(): ShortArray {
        val count = (SAMPLE_RATE * CHIME_MS / MS).toInt()
        val out = FloatArray(count)
        val notes = listOf(0f to NOTE_E5, CHIME_SECOND_START_MS to NOTE_B5)
        for ((startMs, hz) in notes) {
            val start = (SAMPLE_RATE * startMs / MS).toInt()
            for (i in start until count) {
                val t = (i - start) / SAMPLE_RATE.toFloat()
                val envelope = exp(-t * MS / CHIME_DECAY_MS) * min(1f, t * MS / ATTACK_MS)
                val fundamental = sin(2.0 * PI * hz * t).toFloat()
                val harmonic = sin(2.0 * PI * hz * 2 * t).toFloat() * HARMONIC_MIX
                out[i] += (fundamental + harmonic) * envelope * CHIME_GAIN * PEAK
            }
        }
        return finish(out)
    }

    /** Applies the click-free fades, clamps to the peak and converts to 16-bit PCM. */
    private fun finish(samples: FloatArray): ShortArray {
        val fade = (SAMPLE_RATE * FADE_MS / MS).toInt().coerceAtLeast(1)
        val pcm = ShortArray(samples.size)
        for (i in samples.indices) {
            val gain = min(min(1f, (i + 1f) / fade), min(1f, (samples.size - i).toFloat() / fade))
            val clamped = (samples[i] * gain).coerceIn(-PEAK, PEAK)
            pcm[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }

    /** Largest absolute sample as a 0..1 fraction of full scale. Used by tests. */
    fun peakOf(pcm: ShortArray): Float = (pcm.maxOfOrNull { abs(it.toInt()) } ?: 0) / Short.MAX_VALUE.toFloat()

    private const val CHIME_MS = 300f
    private const val CHIME_SECOND_START_MS = 70f
    private const val CHIME_DECAY_MS = 90f
    private const val CHIME_GAIN = 0.6f
    private const val ATTACK_MS = 4f
    private const val HARMONIC_MIX = 0.25f
    private const val NOTE_E5 = 659.25f
    private const val NOTE_B5 = 987.77f
    private const val NOISE_DECAY_MS = 2.2f
    private const val NOISE_SEED = 0x2545F491L
    private const val LCG_A = 6364136223846793005L
    private const val LCG_C = 1442695040888963407L
    private const val LCG_SHIFT = 33
    private const val LCG_MASK = 0x7FFFFFFFL
    private const val LCG_HALF = 1_073_741_824f
}
