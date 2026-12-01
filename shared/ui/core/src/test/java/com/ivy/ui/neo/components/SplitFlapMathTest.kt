package com.ivy.ui.neo.components

import io.kotest.matchers.shouldBe
import org.junit.Test

class SplitFlapMathTest {

    @Test
    fun `digits are padded with zeros`() {
        SplitFlapMath.digits(7, minDigits = 2) shouldBe listOf('0', '7')
        SplitFlapMath.digits(7, minDigits = 3) shouldBe listOf('0', '0', '7')
    }

    @Test
    fun `big numbers grow the counter`() {
        SplitFlapMath.digits(1234, minDigits = 2) shouldBe listOf('1', '2', '3', '4')
    }

    @Test
    fun `negative numbers show as zero`() {
        SplitFlapMath.digits(-5, minDigits = 2) shouldBe listOf('0', '0')
    }
}
