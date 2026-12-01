package com.ivy.ui.neo.components

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate

class ThumbwheelMathTest {

    @Test
    fun `the centered row switches at half a row of scroll`() {
        ThumbwheelMath.centeredIndex(firstVisible = 4, firstOffsetPx = 0, rowHeightPx = 100f, count = 10) shouldBe 4
        ThumbwheelMath.centeredIndex(firstVisible = 4, firstOffsetPx = 50, rowHeightPx = 100f, count = 10) shouldBe 4
        ThumbwheelMath.centeredIndex(firstVisible = 4, firstOffsetPx = 51, rowHeightPx = 100f, count = 10) shouldBe 5
    }

    @Test
    fun `the centered row stays inside the list`() {
        ThumbwheelMath.centeredIndex(firstVisible = 9, firstOffsetPx = 90, rowHeightPx = 100f, count = 10) shouldBe 9
        ThumbwheelMath.centeredIndex(firstVisible = 0, firstOffsetPx = 0, rowHeightPx = 100f, count = 0) shouldBe 0
    }

    @Test
    fun `a day is limited to what exists in the month`() {
        ThumbwheelMath.clampDay(2026, 2, 31) shouldBe 28
        ThumbwheelMath.clampDay(2028, 2, 31) shouldBe 29
        ThumbwheelMath.clampDay(2026, 4, 31) shouldBe 30
        ThumbwheelMath.clampDay(2026, 1, 0) shouldBe 1
    }

    @Test
    fun `changing the month never makes an invalid date`() {
        val jan31 = LocalDate.of(2026, 1, 31)

        ThumbwheelMath.withMonth(jan31, 2) shouldBe LocalDate.of(2026, 2, 28)
        ThumbwheelMath.withMonth(jan31, 4) shouldBe LocalDate.of(2026, 4, 30)
        ThumbwheelMath.withMonth(jan31, 12) shouldBe LocalDate.of(2026, 12, 31)
    }

    @Test
    fun `changing the year keeps a leap day valid`() {
        val leapDay = LocalDate.of(2028, 2, 29)

        ThumbwheelMath.withYear(leapDay, 2029) shouldBe LocalDate.of(2029, 2, 28)
        ThumbwheelMath.withYear(leapDay, 2032) shouldBe LocalDate.of(2032, 2, 29)
    }

    @Test
    fun `setting the day respects the month`() {
        ThumbwheelMath.withDay(LocalDate.of(2026, 2, 10), 31) shouldBe LocalDate.of(2026, 2, 28)
        ThumbwheelMath.withDay(LocalDate.of(2026, 3, 10), 31) shouldBe LocalDate.of(2026, 3, 31)
    }
}
