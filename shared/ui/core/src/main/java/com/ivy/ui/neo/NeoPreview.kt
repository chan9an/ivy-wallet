package com.ivy.ui.neo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.ui.privacy.LocalPrivacyMode

/** Wraps a preview in [NeoTheme] on the canvas color. */
@Composable
fun NeoPreviewSurface(
    dark: Boolean,
    modifier: Modifier = Modifier,
    veiled: Boolean = false,
    content: @Composable () -> Unit,
) {
    NeoTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalPrivacyMode provides veiled) {
            Box(
                modifier = modifier
                    .background(Neo.colors.canvas)
                    .padding(NeoSpace.Screen),
            ) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TokensSheet() {
    val c = Neo.colors
    val swatches = listOf(
        "canvas" to c.canvas, "surface" to c.surface, "surface2" to c.surface2, "field" to c.field,
        "hairline" to c.hairline, "text" to c.text, "muted" to c.muted, "faint" to c.faint,
        "dotOff" to c.dotOff, "inflow" to c.inflow, "outflow" to c.outflow, "sageDot" to c.sageDot,
        "hero" to c.hero, "signal" to c.signal, "signalInk" to c.signalInk, "signalWash" to c.signalWash,
    )
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
        Text(neoHeading("Neo tokens"), style = Neo.type.title, color = c.text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
            swatches.forEach { (name, color) -> Swatch(name, color) }
        }
        Text("₹1,24,580.50", style = Neo.type.display, color = c.text)
        Text(neoHeading("Section heading"), style = Neo.type.section, color = c.text)
        Text("Body text in Geist", style = Neo.type.body, color = c.text)
        Text("Caption", style = Neo.type.caption, color = c.muted)
        Text("SAFE CAP / MONTH", style = Neo.type.label, color = c.muted)
        Text("06", style = Neo.type.dotNumeral, color = c.signalInk)
    }
}

@Composable
private fun Swatch(name: String, color: Color) {
    Column(modifier = Modifier.padding(bottom = NeoSpace.X2)) {
        Box(
            modifier = Modifier
                .size(NeoSpace.X12)
                .background(color, NeoShapes.Field)
                .border(NeoStroke.Hairline, Neo.colors.hairline, NeoShapes.Field),
        )
        Text(name, style = Neo.type.caption, color = Neo.colors.muted)
    }
}

@Preview(name = "Tokens · dark", widthDp = 380)
@Composable
private fun TokensDarkPreview() {
    NeoPreviewSurface(dark = true) { TokensSheet() }
}

@Preview(name = "Tokens · light", widthDp = 380)
@Composable
private fun TokensLightPreview() {
    NeoPreviewSurface(dark = false) { TokensSheet() }
}
