package com.ivy.ui.haptics

import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.Test

class DialHapticFeedbackTest {

    private class Recorder : AppHaptics {
        val played = mutableListOf<String>()
        override fun tick() { played += "tick" }
        override fun click() { played += "click" }
        override fun success() { played += "success" }
        override fun warning() { played += "warning" }
        override fun detent(intensity: Float) { played += "detent" }
        override fun endStop() { played += "endStop" }
    }

    private var now = 0L
    private val haptics = Recorder()
    private val feedback = DialHapticFeedback(haptics, minIntervalMs = 30, fastStepsPerSecond = 25f) { now }

    @Test
    fun `each slow step plays a full detent`() {
        feedback.detentIntensity(0) shouldBe 1f
        feedback.detentIntensity(500)!! shouldBe (1f - 0.55f * (2f / 25f) plusOrMinus 0.001f)
    }

    @Test
    fun `steps faster than the minimum interval are skipped`() {
        feedback.detentIntensity(0) shouldBe 1f
        feedback.detentIntensity(10) shouldBe null
        feedback.detentIntensity(29) shouldBe null
        (feedback.detentIntensity(30) != null) shouldBe true
    }

    @Test
    fun `fast spins tick lighter, down to the fast intensity`() {
        feedback.detentIntensity(0)
        val medium = feedback.detentIntensity(100)!! // 10 steps/s
        val fast = feedback.detentIntensity(130)!! // 33 steps/s, above the fast threshold

        (medium < 1f) shouldBe true
        fast shouldBe DialHapticFeedback.FAST_INTENSITY
    }

    @Test
    fun `hitting either end plays an end stop instead of a detent`() {
        val range = 1..31

        now = 0
        feedback.onValueChanged(old = 2, new = 1, range = range)
        now = 1000
        feedback.onValueChanged(old = 30, new = 31, range = range)

        haptics.played shouldBe listOf("endStop", "endStop")
    }

    @Test
    fun `steps inside the range play detents and no change plays nothing`() {
        val range = 0..100

        now = 0
        feedback.onValueChanged(old = 10, new = 11, range = range)
        now = 5 // throttled
        feedback.onValueChanged(old = 11, new = 12, range = range)
        now = 200
        feedback.onValueChanged(old = 12, new = 13, range = range)
        feedback.onValueChanged(old = 13, new = 13, range = range)

        haptics.played shouldBe listOf("detent", "detent")
    }

    @Test
    fun `default detent and end stop fall back to tick and click`() {
        val legacy = object : AppHaptics {
            val played = mutableListOf<String>()
            override fun tick() { played += "tick" }
            override fun click() { played += "click" }
            override fun success() = Unit
            override fun warning() = Unit
        }

        legacy.detent(0.5f)
        legacy.endStop()

        legacy.played shouldBe listOf("tick", "click")
    }
}
