package com.ivy.ui.neo.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoStroke

enum class DockTab(@DrawableRes val icon: Int, @StringRes val label: Int) {
    HOME(R.drawable.ic_home, R.string.neo_dock_home),
    CARDS(R.drawable.ic_vue_money_card, R.string.neo_dock_cards),
    PEOPLE(R.drawable.home_more_menu_people, R.string.neo_dock_people),
    REPORTS(R.drawable.home_more_menu_reports, R.string.neo_dock_reports),
}

/**
 * The floating navigation dock (DESIGN.md §2.9), dark in both modes, 22dp above the bottom, over a
 * 130dp canvas-colored scrim so content fades out underneath. Place it at the bottom of a `Box`.
 */
@Composable
fun PillDock(
    selected: DockTab,
    onSelect: (DockTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Neo.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ScrimHeight)
            .background(
                Brush.verticalGradient(listOf(colors.canvas.copy(alpha = 0f), colors.canvas.copy(alpha = ScrimAlpha)))
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = BottomGap)
                .background(colors.dock, NeoShapes.Pill)
                .border(NeoStroke.Hairline, colors.dockLine, NeoShapes.Pill)
                .padding(DockPadding)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(SlotGap),
        ) {
            DockTab.entries.forEach { tab ->
                val active = tab == selected
                val label = stringResource(tab.label)
                Box(
                    modifier = Modifier
                        .size(Slot)
                        .clip(CircleShape)
                        .background(if (active) colors.signal else colors.dock, CircleShape)
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            onClick = hapticOnClick(HapticKind.CLICK) { onSelect(tab) },
                        )
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(tab.icon),
                        contentDescription = null,
                        tint = if (active) colors.onSignal else colors.onDarkMuted,
                    )
                }
            }
        }
    }
}

private val ScrimHeight = 130.dp
private const val ScrimAlpha = 0.92f
private val BottomGap = 22.dp
private val DockPadding = 7.dp
private val Slot = 52.dp
private val SlotGap = 4.dp

@Preview(name = "Dock · dark", widthDp = 360)
@Composable
private fun DockDarkPreview() {
    NeoPreviewSurface(dark = true) { PillDock(selected = DockTab.HOME, onSelect = {}) }
}

@Preview(name = "Dock · light", widthDp = 360)
@Composable
private fun DockLightPreview() {
    NeoPreviewSurface(dark = false) { PillDock(selected = DockTab.PEOPLE, onSelect = {}) }
}
