package com.ivy.ui.neo

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test

class NeoTokensTest {

    private fun contrast(a: Color, b: Color): Double {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test
    fun `text token pairs meet 4_5 to 1 contrast`() {
        listOf(NeoDarkColors, NeoLightColors).forEach { c ->
            contrast(c.text, c.canvas) shouldBeGreaterThanOrEqual 4.5
            contrast(c.text, c.surface) shouldBeGreaterThanOrEqual 4.5
            contrast(c.muted, c.surface) shouldBeGreaterThanOrEqual 4.5
            contrast(c.signalInk, c.surface) shouldBeGreaterThanOrEqual 4.5
            contrast(c.onSignal, c.signal) shouldBeGreaterThanOrEqual 4.5
            contrast(c.onDarkText, c.hero) shouldBeGreaterThanOrEqual 4.5
            contrast(c.onDarkMuted, c.hero) shouldBeGreaterThanOrEqual 4.5
        }
    }

    @Test
    fun `dock and slide track are dark in both modes`() {
        listOf(NeoDarkColors, NeoLightColors).forEach { c ->
            (c.dock.luminance() < 0.05f) shouldBe true
            (c.track.luminance() < 0.05f) shouldBe true
            (c.hero.luminance() < 0.05f) shouldBe true
        }
    }

    @Test
    fun `mixed weight heading makes every word after the first light`() {
        val heading = neoHeading("  Good evening ")

        heading.text shouldBe "Good evening"
        heading.spanStyles.single().run {
            item.fontWeight shouldBe FontWeight.Light
            start shouldBe 4
            end shouldBe heading.text.length
        }
        neoHeading("People").spanStyles shouldBe emptyList()
    }
}
