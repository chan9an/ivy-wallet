package com.ivy.ui.neo.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnValue
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke

/**
 * A physical rocker (DESIGN.md §2.5): the knob slides in 180 ms and a 6dp LED on the free side lights up in
 * `signal` when on. The track color never changes. Plays a `tick`.
 */
@Composable
fun RockerSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val knobX by animateDpAsState(if (checked) KnobOnX else KnobOffX, NeoMotion.rocker(), label = "rocker")
    val ledX = if (checked) LedOnX else LedOffX
    Box(
        modifier = modifier
            .sizeIn(minWidth = NeoStroke.MinTouch, minHeight = NeoStroke.MinTouch)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = hapticOnValue(HapticKind.TICK, onCheckedChange),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(TrackWidth, TrackHeight)
                .background(Neo.colors.field, NeoShapes.Pill)
                .border(NeoStroke.Hairline, Neo.colors.hairline, NeoShapes.Pill),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = ledX)
                    .size(LedSize)
                    .background(if (checked) Neo.colors.signal else Neo.colors.dotOff, CircleShape),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = knobX)
                    .size(KnobWidth, KnobHeight)
                    .background(Neo.colors.knob, NeoShapes.Pill)
                    .border(NeoStroke.Hairline, Neo.colors.hairlineStrong, NeoShapes.Pill),
                horizontalArrangement = Arrangement.spacedBy(GrooveGap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(2) {
                    Box(Modifier.size(GrooveWidth, GrooveHeight).background(Neo.colors.hairlineStrong))
                }
            }
        }
    }
}

private val TrackWidth = 62.dp
private val TrackHeight = 34.dp
private val KnobWidth = 30.dp
private val KnobHeight = 26.dp
private val KnobOffX = 3.dp
private val KnobOnX = 29.dp
private val LedSize = 6.dp
private val LedOnX = 13.dp // centered in the free left part (0..29dp)
private val LedOffX = 44.dp // centered in the free right part (33..62dp)
private val GrooveWidth = 1.dp
private val GrooveHeight = 10.dp
private val GrooveGap = 4.dp

@Preview(name = "Rocker · dark")
@Composable
private fun RockerDarkPreview() {
    NeoPreviewSurface(dark = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
            RockerSwitch(checked = false, onCheckedChange = {})
            RockerSwitch(checked = true, onCheckedChange = {})
        }
    }
}

@Preview(name = "Rocker · light")
@Composable
private fun RockerLightPreview() {
    NeoPreviewSurface(dark = false) {
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
            RockerSwitch(checked = false, onCheckedChange = {})
            RockerSwitch(checked = true, onCheckedChange = {})
        }
    }
}
