package com.ivy.ui.neo.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoCardFace
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoSpace
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

/** Renders every Neo component in both modes, so layout/drawing/font problems show up without a device. */
@RunWith(TestParameterInjector::class)
class NeoComponentsPaparazziTest(
    @TestParameter private val dark: Boolean,
) {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6_PRO.copy(screenHeight = 3600))

    private fun gallery(veiled: Boolean = false, content: @Composable () -> Unit) {
        paparazzi.snapshot {
            NeoPreviewSurface(
                dark = dark,
                veiled = veiled,
                modifier = Modifier.fillMaxWidth()
            ) { content() }
        }
    }

    @Test
    fun `amounts, dial and controls`() = gallery {
        Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
            StepAmount(BigDecimal("124580.50"), size = Neo.type.display.fontSize, prefix = "₹")
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
                StepAmount(BigDecimal("-4250.75"), color = Neo.colors.outflow, prefix = "₹")
                StepAmount(BigDecimal("1200"), signed = true, color = Neo.colors.inflow, prefix = "₹")
            }
            AnalogDialSelector(40_000, {}, 10_000..100_000, 1_000, DialMode.CAP, spent = 26_000)
            Box(Modifier.width(220.dp)) { AnalogDialSelector(6, {}, 1..31, 1, DialMode.DUE_DAY) }
            SlideToSettle("Slide to settle ₹1,200 with Asha", onSettle = {})
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
                RockerSwitch(checked = false, onCheckedChange = {})
                RockerSwitch(checked = true, onCheckedChange = {})
                SquircleAction(R.drawable.home_more_menu_ai_import, "AI Paste", onClick = {}, primary = true)
                SquircleAction(R.drawable.ic_expense, "Expense", onClick = {})
            }
        }
    }

    @Test
    fun `meters, scrubber, deck and dock`() = gallery {
        Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
            DotMatrixBar(fraction = 0.72f)
            DotMatrixBar(fraction = 0.35f, columns = 32, rows = 2)
            DotMatrixColumns(
                values = persistentListOf(800, 2400, 300, 5200, 1200, 0, 3100, 900, 7600, 450).map { BigDecimal(it) }
                    .let { persistentListOf(*it.toTypedArray()) },
                unit = BigDecimal(500),
                selectedIndex = 3,
                onSelect = {},
            )
            VernierScrubber(position = 3.3f, count = 10, onPositionChange = {}, fadeColor = Neo.colors.canvas)
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
                DuePill(days = 6)
                TypeBadge("Split")
                BalanceChip(before = "₹0", after = "₹1,200", tint = Neo.colors.inflow)
            }
            SegmentedPill(persistentListOf("D", "W"), selected = 0, onSelect = {}, modifier = Modifier.fillMaxWidth())
            CardDeck(
                cards = persistentListOf(
                    DeckCard("Millennia", "4821", "₹2,00,000", NeoCardFace.OBSIDIAN),
                    DeckCard("Travel Amex", "1009", "₹3,50,000", NeoCardFace.TITANIUM),
                    DeckCard("RuPay Select", "", "₹75,000", NeoCardFace.GRAPHITE),
                ),
                selected = 0,
                onSelect = {},
            )
            PillDock(selected = DockTab.HOME, onSelect = {})
        }
    }

    @Test
    fun `privacy veil`() = gallery(veiled = true) {
        Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
            StepAmount(BigDecimal("124580.50"), size = Neo.type.display.fontSize, veilSquares = HeroVeilSquares)
            StepAmount(BigDecimal("1200"))
            BalanceChip(before = "₹0", after = "₹1,200", tint = Neo.colors.inflow)
        }
    }
}
