package com.ivy.ui.neo.components

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The physical keycap: a raised `surface2` key with a 1dp rim and a faint top highlight. While pressed it
 * sinks 1dp and darkens to `field`. Used by the amount keypad matrix and the [KeycapGrid].
 * [selected] latches the key down with a `signal` rim.
 */
@SuppressLint("ComposableModifierFactory", "ModifierFactoryExtensionFunction")
@Composable
fun keycapModifier(
    pressed: Boolean,
    selected: Boolean = false,
    shape: Shape = NeoShapes.Field,
): Modifier {
    val colors = Neo.colors
    val rim = when {
        selected -> colors.signal
        pressed -> colors.hairline
        else -> colors.hairlineStrong
    }
    return Modifier
        .clip(shape)
        .background(if (pressed || selected) colors.field else colors.surface2, shape)
        .border(NeoStroke.Hairline, rim, shape)
}

/** Faint 1dp highlight along the top edge of a raised key. */
@Composable
private fun KeyHighlight(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(horizontal = KeyHighlightInset)
            .fillMaxWidth()
            .height(NeoStroke.Hairline)
            .background(Neo.colors.text.copy(alpha = HighlightAlpha))
    )
}

/**
 * A single key. [content] is laid out centered; it moves down 1dp while the key is pressed.
 * Plays [haptic] (a `tick` by default, like every key of a keypad).
 */
@Composable
fun Keycap(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    contentDescription: String? = null,
    role: Role = Role.Button,
    haptic: HapticKind? = HapticKind.TICK,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .heightIn(min = NeoStroke.MinTouch)
            .then(keycapModifier(pressed = pressed, selected = selected))
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = role,
                onClick = hapticOnClick(haptic, onClick),
            )
            .semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        if (!pressed) KeyHighlight(Modifier.align(Alignment.TopCenter))
        Box(modifier = Modifier.offset(y = if (pressed) PressDepth else 0.dp), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

/** A keycap with a text legend (digits, "+/-", "."). Uses the mono type so every digit has the same width. */
@Composable
fun KeycapLabel(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Neo.colors.text,
    contentDescription: String? = null,
) {
    Keycap(onClick = onClick, modifier = modifier, contentDescription = contentDescription ?: text) {
        Text(text = text, style = Neo.type.section.copy(color = color), textAlign = TextAlign.Center)
    }
}

@Immutable
data class KeycapItem(
    val id: String,
    val label: String,
    /** Resolved by the caller (the icon set lives in the screens' modules). */
    @DrawableRes val icon: Int? = null,
    /** Used instead of an icon, e.g. the first letter. */
    val glyph: String? = null,
    /** A small extra line under the label, e.g. an amount. */
    val value: String? = null,
)

/**
 * A grid of keycaps, e.g. categories or icons: icon (or glyph) over a mono caption. The selected key stays
 * pressed with a `signal` rim. [columns] keys per row; missing cells keep the grid aligned.
 */
@Composable
fun KeycapGrid(
    items: ImmutableList<KeycapItem>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = DefaultColumns,
) {
    KeycapMultiGrid(
        items = items,
        selectedIds = setOfNotNull(selectedId),
        onToggle = onSelect,
        modifier = modifier,
        columns = columns,
    )
}

/** Same grid with any number of latched keys: tapping a key reports it, the caller adds or removes it. */
@Composable
fun KeycapMultiGrid(
    items: ImmutableList<KeycapItem>,
    selectedIds: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = DefaultColumns,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
        items.chunked(columns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
                rowItems.forEach { item ->
                    val selected = item.id in selectedIds
                    Keycap(
                        onClick = { onToggle(item.id) },
                        selected = selected,
                        contentDescription = item.label,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = KeycapHeight),
                    ) {
                        KeycapFace(item = item, selected = selected)
                    }
                }
                repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun KeycapFace(item: KeycapItem, selected: Boolean) {
    val colors = Neo.colors
    Column(
        modifier = Modifier.padding(horizontal = NeoSpace.X1, vertical = NeoSpace.X2),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X1),
    ) {
        when {
            item.icon != null -> Icon(
                painter = painterResource(item.icon),
                contentDescription = null,
                tint = if (selected) colors.signal else colors.text,
                modifier = Modifier.size(IconSize),
            )

            item.glyph != null -> Text(
                text = item.glyph,
                style = Neo.type.section.copy(color = if (selected) colors.signal else colors.text),
            )
        }
        Text(
            text = item.label.uppercase(),
            style = Neo.type.label.copy(color = if (selected) colors.text else colors.muted),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        item.value?.let {
            Text(
                text = it,
                style = Neo.type.caption.copy(color = colors.muted),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val DefaultColumns = 4
private const val HighlightAlpha = 0.08f
private val KeyHighlightInset = 10.dp
private val PressDepth = 1.dp
private val KeycapHeight = 72.dp
private val IconSize = 24.dp

private val PreviewItems = persistentListOf(
    KeycapItem("food", "Food", glyph = "F"),
    KeycapItem("rent", "Rent", glyph = "R"),
    KeycapItem("fun", "Fun", glyph = "U"),
    KeycapItem("travel", "Travel", glyph = "T"),
    KeycapItem("pets", "Pets", glyph = "P"),
)

@Preview(name = "Keycaps · dark", widthDp = 360)
@Composable
private fun KeycapsDarkPreview() {
    NeoPreviewSurface(dark = true) {
        Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
                listOf("1", "2", "3").forEach { KeycapLabel(it, onClick = {}, modifier = Modifier.weight(1f)) }
            }
            KeycapGrid(PreviewItems, selectedId = "rent", onSelect = {})
        }
    }
}

@Preview(name = "Keycaps · light", widthDp = 360)
@Composable
private fun KeycapsLightPreview() {
    NeoPreviewSurface(dark = false) {
        KeycapGrid(PreviewItems, selectedId = "food", onSelect = {})
    }
}
