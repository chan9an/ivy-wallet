package com.ivy.ui.component

import io.kotest.matchers.shouldBe
import org.junit.Test

class DialMathTest {

    @Test
    fun `snap clamps to the range and rounds to the step`() {
        DialMath.snap(value = 1_240, range = 0..10_000, step = 500) shouldBe 1_000
        DialMath.snap(value = 1_260, range = 0..10_000, step = 500) shouldBe 1_500
        DialMath.snap(value = -5, range = 0..10_000, step = 500) shouldBe 0
        DialMath.snap(value = 99_999, range = 0..10_000, step = 500) shouldBe 10_000
        DialMath.snap(value = 15, range = 1..31, step = 1) shouldBe 15
    }

    @Test
    fun `snap never leaves the range when the range is not a multiple of the step`() {
        DialMath.snap(value = 1_000, range = 0..950, step = 100) shouldBe 900
    }

    @Test
    fun `angle delta takes the shortest way across the 180 degree seam`() {
        DialMath.angleDelta(from = 170f, to = -170f) shouldBe 20f
        DialMath.angleDelta(from = -170f, to = 170f) shouldBe -20f
        DialMath.angleDelta(from = 10f, to = 40f) shouldBe 30f
    }

    @Test
    fun `accumulator releases whole steps and keeps the remainder`() {
        val accumulator = DialMath.Accumulator(degreesPerStep = 18f)

        accumulator.add(10f) shouldBe 0
        accumulator.add(10f) shouldBe 1 // 20 degrees
        accumulator.add(34f) shouldBe 2 // 2 + 34 = 36 degrees
        accumulator.add(-40f) shouldBe -2
        accumulator.reset()
        accumulator.add(-17f) shouldBe 0
    }

    @Test
    fun `fraction and step index`() {
        DialMath.fraction(value = 16, range = 1..31) shouldBe 0.5f
        DialMath.fraction(value = 5, range = 5..5) shouldBe 0f
        DialMath.stepIndex(value = 1_500, range = 0..10_000, step = 500) shouldBe 3
        DialMath.stepCount(range = 1..31, step = 1) shouldBe 31
    }
}
