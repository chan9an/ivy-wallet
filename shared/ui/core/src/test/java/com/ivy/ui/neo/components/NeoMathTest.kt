package com.ivy.ui.neo.components

import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal

class NeoMathTest {

    @Test
    fun `amounts use indian grouping and split the decimals`() {
        NeoMath.splitAmount(BigDecimal("124580.5")) shouldBe AmountParts("", "1,24,580", ".50")
        NeoMath.splitAmount(BigDecimal("12458000")) shouldBe AmountParts("", "1,24,58,000", ".00")
        NeoMath.splitAmount(BigDecimal("999")) shouldBe AmountParts("", "999", ".00")
        NeoMath.splitAmount(BigDecimal("1000")) shouldBe AmountParts("", "1,000", ".00")
        NeoMath.splitAmount(BigDecimal("0.005")) shouldBe AmountParts("", "0", ".01")
    }

    @Test
    fun `signs`() {
        NeoMath.splitAmount(BigDecimal("-4250.75")) shouldBe AmountParts("−", "4,250", ".75")
        NeoMath.splitAmount(BigDecimal("250"), signed = true) shouldBe AmountParts("+", "250", ".00")
        NeoMath.splitAmount(BigDecimal.ZERO, signed = true).sign shouldBe ""
        NeoMath.splitAmount(BigDecimal("40000"), decimals = 0) shouldBe AmountParts("", "40,000", "")
    }

    @Test
    fun `currency symbols`() {
        NeoMath.currencySymbol("INR") shouldBe "₹"
        NeoMath.currencySymbol("BGN") shouldBe "BGN "
        NeoMath.currencySymbol("") shouldBe ""
        NeoMath.currencySymbol("not-a-code") shouldBe "not-a-code"
    }

    @Test
    fun `dial angle and value are inverse over the 270 degree arc`() {
        val cap = 10_000..100_000
        NeoMath.dialAngle(10_000, cap) shouldBe -135f
        NeoMath.dialAngle(100_000, cap) shouldBe 135f
        NeoMath.dialAngle(55_000, cap) shouldBe (0f plusOrMinus 0.001f)

        NeoMath.dialValue(0f, cap, 1_000) shouldBe 55_000
        NeoMath.dialValue(-135f, cap, 1_000) shouldBe 10_000
        NeoMath.dialValue(200f, cap, 1_000) shouldBe 100_000 // clamped
        listOf(10_000, 40_000, 73_000, 100_000).forEach { value ->
            NeoMath.dialValue(NeoMath.dialAngle(value, cap), cap, 1_000) shouldBe value
        }
        NeoMath.dialValue(NeoMath.dialAngle(6, 1..31), 1..31, 1) shouldBe 6
    }

    @Test
    fun `major ticks stay readable for any cap range`() {
        NeoMath.majorEvery(90) shouldBe 10 // 10k..1L in 1k steps → every 10k
        NeoMath.majorEvery(190) shouldBe 50 // up to 2L in 1k steps → every 50k
        NeoMath.majorEvery(30) shouldBe 5
        NeoMath.majorEvery(3) shouldBe 1
    }

    @Test
    fun `cap readout shrinks for long amounts`() {
        NeoMath.capReadoutSize("₹9,000".length) shouldBe 28
        NeoMath.capReadoutSize("₹40,000".length) shouldBe 24
        NeoMath.capReadoutSize("₹1,00,000".length) shouldBe 20
    }

    @Test
    fun `touch angle is zero at the top and grows clockwise`() {
        NeoMath.touchAngle(0f, -10f) shouldBe (0f plusOrMinus 0.01f)
        NeoMath.touchAngle(10f, 0f) shouldBe (90f plusOrMinus 0.01f)
        NeoMath.touchAngle(-10f, 0f) shouldBe (-90f plusOrMinus 0.01f)
        NeoMath.touchAngle(-10f, 10f) shouldBe (-135f plusOrMinus 0.01f)
    }

    @Test
    fun `dot heat ramp starts at 45 percent and is full at 85 percent`() {
        NeoMath.heat(0, 30) shouldBe 0f
        NeoMath.heat(13, 30) shouldBe 0f // 43 %
        NeoMath.heat(18, 30) shouldBe (0.375f plusOrMinus 0.001f) // 60 %
        NeoMath.heat(26, 30) shouldBe 1f // 87 %
        NeoMath.heatAt(0.65f) shouldBe (0.5f plusOrMinus 0.001f)
    }

    @Test
    fun `lit columns and dots`() {
        NeoMath.litColumns(0.5f, 30) shouldBe 15
        NeoMath.litColumns(1.4f, 30) shouldBe 30
        NeoMath.litColumns(-1f, 32) shouldBe 0
        NeoMath.litDots(BigDecimal("1200"), BigDecimal("500")) shouldBe 3
        NeoMath.litDots(BigDecimal("500"), BigDecimal("500")) shouldBe 1
        NeoMath.litDots(BigDecimal("99999"), BigDecimal("500")) shouldBe 15
        NeoMath.litDots(BigDecimal.ZERO, BigDecimal("500")) shouldBe 0
    }

    @Test
    fun `vernier snaps to the nearest index inside the range`() {
        NeoMath.vernierSnap(3.4f, 30) shouldBe 3
        NeoMath.vernierSnap(3.6f, 30) shouldBe 4
        NeoMath.vernierSnap(-2f, 30) shouldBe 0
        NeoMath.vernierSnap(40f, 30) shouldBe 29
        NeoMath.vernierOffset(center = 180f, position = 2f, spacing = 28f) shouldBe 124f
    }

    @Test
    fun `latch settles past 88 percent and its label fades over 70 percent`() {
        NeoMath.latchSettles(87f, 100f, 0.88f) shouldBe false
        NeoMath.latchSettles(88f, 100f, 0.88f) shouldBe true
        NeoMath.latchSettles(10f, 0f, 0.88f) shouldBe false
        NeoMath.latchLabelAlpha(0f, 100f) shouldBe 1f
        NeoMath.latchLabelAlpha(35f, 100f) shouldBe (0.5f plusOrMinus 0.001f)
        NeoMath.latchLabelAlpha(90f, 100f) shouldBe 0f
    }
}
