package com.ivy.ui.haptics

import io.kotest.matchers.shouldBe
import org.junit.Test

class AppHapticsTest {

    private class Recorder : AppHaptics {
        val played = mutableListOf<String>()
        override fun tick() { played += "tick" }
        override fun click() { played += "click" }
        override fun success() { played += "success" }
        override fun warning() { played += "warning" }
    }

    @Test
    fun `perform maps every kind to its haptic`() {
        val haptics = Recorder()

        HapticKind.entries.forEach { haptics.perform(it) }

        haptics.played shouldBe listOf("tick", "click", "success", "warning")
    }

    @Test
    fun `a null kind plays nothing`() {
        val haptics = Recorder()

        haptics.perform(null)

        haptics.played shouldBe emptyList()
    }

    @Test
    fun `delete feels like a warning`() {
        val haptics = Recorder()

        haptics.delete()

        haptics.played shouldBe listOf("warning")
    }

    @Test
    fun `the default haptics do nothing and never throw`() {
        NoOpAppHaptics.tick()
        NoOpAppHaptics.click()
        NoOpAppHaptics.success()
        NoOpAppHaptics.warning()
        NoOpAppHaptics.delete()
    }
}
