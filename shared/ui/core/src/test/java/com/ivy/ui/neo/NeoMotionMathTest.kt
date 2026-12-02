package com.ivy.ui.neo

import com.ivy.ui.neo.components.NeoMath
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.math.BigDecimal

class NeoMotionMathTest {

    @Test
    fun `odometer starts at from, passes through the middle and ends exactly on to`() {
        val from = BigDecimal("100")
        val to = BigDecimal("200")

        NeoMath.rolled(from, to, 0f).compareTo(from) shouldBe 0
        NeoMath.rolled(from, to, 0.5f).compareTo(BigDecimal("150")) shouldBe 0
        NeoMath.rolled(from, to, 1f) shouldBe to
        NeoMath.rolled(from, to, 1.04f) shouldBe to
    }

    @Test
    fun `odometer also rolls downwards`() {
        NeoMath.rolled(BigDecimal("200"), BigDecimal("100"), 0.25f).compareTo(BigDecimal("175")) shouldBe 0
    }

    @Test
    fun `cascade duration scales with the lit columns and is capped`() {
        NeoMath.cascadeMillis(0) shouldBe 0
        NeoMath.cascadeMillis(10) shouldBe 10 * NeoMotion.CascadeMsPerColumn
        NeoMath.cascadeMillis(1000) shouldBe NeoMotion.CascadeMaxMs
    }

    @Test
    fun `cascade fades each column in as the front passes`() {
        NeoMath.cascadeAlpha(column = 3, front = 2f) shouldBe 0f
        NeoMath.cascadeAlpha(column = 3, front = 3.5f) shouldBe 0.5f
        NeoMath.cascadeAlpha(column = 3, front = 9f) shouldBe 1f
    }
}
