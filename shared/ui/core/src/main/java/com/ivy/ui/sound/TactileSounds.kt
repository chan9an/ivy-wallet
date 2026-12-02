package com.ivy.ui.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.Executors

/**
 * Plays the [TactileSound]s. Design rules:
 * - **Never interrupts other audio**: tracks use `USAGE_ASSISTANCE_SONIFICATION` (UI feedback) and the engine
 *   never requests audio focus, so music, podcasts and calls keep playing and are not ducked.
 * - **Respects silent/vibrate**: nothing plays unless the ringer mode is normal (UI-sound streams are muted by
 *   the system in the other modes as well; this is a second guard).
 * - **Instant**: each sound is rendered once into a static `AudioTrack` on a single background thread and only
 *   rewound and started afterwards, so a tap never waits for synthesis and never blocks the UI thread.
 * - Failures (no audio device, too many tracks) are swallowed: sound is decoration.
 */
class TactileSounds(
    context: Context,
    private val isEnabled: () -> Boolean,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tactile-sounds").apply { isDaemon = true }
    }
    private val tracks = mutableMapOf<TactileSound, AudioTrack?>()

    init {
        // Warm the tracks up so the first tap is as fast as the rest.
        executor.execute { TactileSound.entries.forEach { trackFor(it) } }
    }

    /** [volume] 0..1 scales the sound (dials play quieter ticks when spun fast). */
    fun play(sound: TactileSound, volume: Float = 1f) {
        if (!isEnabled() || audioManager?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        executor.execute {
            runCatching {
                val track = trackFor(sound) ?: return@runCatching
                track.stop()
                track.setVolume(volume.coerceIn(0f, 1f))
                track.setPlaybackHeadPosition(0)
                track.play()
            }
        }
    }

    private fun trackFor(sound: TactileSound): AudioTrack? = tracks.getOrPut(sound) {
        runCatching {
            val pcm = SoundSynth.render(sound)
            val bytes = pcm.size * Short.SIZE_BYTES
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SoundSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(bytes)
                .build()
                .also { it.write(pcm, 0, pcm.size) }
        }.getOrNull()
    }
}
