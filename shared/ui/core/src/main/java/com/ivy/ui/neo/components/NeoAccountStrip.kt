package com.ivy.ui.neo.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.util.UUID

/** One account (bank account, cash wallet or credit card) in a [NeoAccountStrip]. */
@Immutable
data class NeoAccountChip(
    val id: UUID,
    val name: String,
    /** Shown after the name in mono, e.g. the currency code. */
    val detail: String? = null,
)

/**
 * "Which account?" in one tap: a labelled, horizontally scrolling row of account chips with the
 * selected one raised. It scrolls to the selection, so a long list never hides the current choice.
 */
@Composable
fun NeoAccountStrip(
    label: String,
    chips: ImmutableList<NeoAccountChip>,
    selectedId: UUID?,
    onSelect: (UUID) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = NeoSpace.Screen),
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedId, chips) {
        val index = chips.indexOfFirst { it.id == selectedId }
        if (index >= 0) listState.animateScrollToItem(index)
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
        NeoLabel(label, modifier = Modifier.padding(horizontal = NeoSpace.Screen))
        LazyRow(
            state = listState,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
        ) {
            items(chips, key = { it.id }) { chip ->
                AccountChipItem(chip = chip, selected = chip.id == selectedId, onClick = { onSelect(chip.id) })
            }
        }
    }
}

@Composable
private fun AccountChipItem(chip: NeoAccountChip, selected: Boolean, onClick: () -> Unit) {
    val colors = Neo.colors
    val shape = NeoShapes.Pill
    Row(
        modifier = Modifier
            .heightIn(min = NeoStroke.MinTouch)
            .clip(shape)
            .background(if (selected) colors.surface2 else colors.surface, shape)
            .border(NeoStroke.Hairline, if (selected) colors.text else colors.hairline, shape)
            .clickable(role = Role.Tab, onClick = hapticOnClick(HapticKind.TICK, onClick))
            .semantics { this.selected = selected }
            .padding(horizontal = NeoSpace.X4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        Text(
            text = chip.name,
            style = Neo.type.bodyMedium.copy(color = if (selected) colors.text else colors.muted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        chip.detail?.takeIf { it.isNotBlank() }?.let {
            Text(text = it.uppercase(), style = Neo.type.label.copy(color = colors.muted), maxLines = 1)
        }
    }
}

private val PreviewChips = persistentListOf(
    NeoAccountChip(UUID.fromString("00000000-0000-0000-0000-000000000001"), "HDFC Savings", "INR"),
    NeoAccountChip(UUID.fromString("00000000-0000-0000-0000-000000000002"), "HDFC Regalia", "INR"),
    NeoAccountChip(UUID.fromString("00000000-0000-0000-0000-000000000003"), "Cash", "INR"),
)

@Preview(name = "Account strip · dark", widthDp = 360)
@Composable
private fun AccountStripDarkPreview() {
    NeoPreviewSurface(dark = true) {
        NeoAccountStrip("Pay with", PreviewChips, PreviewChips[1].id, onSelect = {})
    }
}

@Preview(name = "Account strip · light", widthDp = 360)
@Composable
private fun AccountStripLightPreview() {
    NeoPreviewSurface(dark = false) {
        NeoAccountStrip("Pay with", PreviewChips, PreviewChips[0].id, onSelect = {})
    }
}
