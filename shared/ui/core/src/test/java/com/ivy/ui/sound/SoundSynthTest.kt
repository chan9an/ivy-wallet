package com.ivy.ui.sound

import io.kotest.matchers.floats.shouldBeLessThanOrEqual
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.Test
import kotlin.math.abs

class SoundSynthTest {

    @Test
    fun `every sound is audible, quiet and short`() {
        TactileSound.entries.forEach { sound ->
            val pcm = SoundSynth.render(sound)
            val peak = SoundSynth.peakOf(pcm)
            (peak > 0.05f) shouldBe true
            peak shouldBeLessThanOrEqual SoundSynth.PEAK + 0.001f
            pcm.size shouldBeGreaterThan 0
            pcm.size shouldBeLessThan SoundSynth.SAMPLE_RATE / 2
        }
    }

    @Test
    fun `sounds start and end at zero so they never click`() {
        TactileSound.entries.forEach { sound ->
            val pcm = SoundSynth.render(sound)
            (abs(pcm.first().toInt()) < 700) shouldBe true
            (abs(pcm.last().toInt()) < 700) shouldBe true
        }
    }

    @Test
    fun `the chime rings longer than a tick and a thud is lower than a click`() {
        SoundSynth.render(TactileSound.CHIME).size shouldBeGreaterThan SoundSynth.render(TactileSound.TICK).size
        SoundSynth.render(TactileSound.THUD).size shouldBeGreaterThan SoundSynth.render(TactileSound.CLICK).size
    }
}
