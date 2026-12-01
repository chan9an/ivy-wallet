package com.ivy.ui.neo.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.privacy.maskedIfPrivate
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** 72dp squircle quick action with a caption (DESIGN.md §2.11). [primary] = `signal` fill (AI Paste only). */
@Composable
fun SquircleAction(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val colors = Neo.colors
    Column(
        modifier = modifier
            .clip(NeoShapes.Squircle)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick))
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        Box(
            modifier = Modifier
                .size(SquircleSize)
                .background(if (primary) colors.signal else colors.surface, NeoShapes.Squircle)
                .border(NeoStroke.Hairline, if (primary) colors.signal else colors.hairline, NeoShapes.Squircle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = if (primary) colors.onSignal else colors.text,
            )
        }
        Text(
            text = label,
            style = Neo.type.caption.copy(color = colors.text, textAlign = TextAlign.Center),
            maxLines = 1,
        )
    }
}

/** Doto day count + "days left" on `signalWash`. */
@Composable
fun DuePill(
    days: Int,
    modifier: Modifier = Modifier,
) {
    val colors = Neo.colors
    val unit = if (days == 1) stringResource(R.string.neo_day_left) else stringResource(R.string.neo_days_left)
    Row(
        modifier = modifier
            .background(colors.signalWash, NeoShapes.Pill)
            .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X1)
            .clearAndSetSemantics { contentDescription = "$days $unit" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X1),
    ) {
        Text(text = days.toString().padStart(2, '0'), style = Neo.type.dotNumeral.copy(color = colors.signalInk))
        Text(text = unit, style = Neo.type.caption.copy(color = colors.signalInk))
    }
}

/** A balance before (outlined) → after (tinted with [tint], e.g. `inflow`/`outflow`). */
@Composable
fun BalanceChip(
    before: String,
    after: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val colors = Neo.colors
    val beforeText = maskedIfPrivate(before)
    val afterText = maskedIfPrivate(after)
    val description = stringResource(R.string.neo_balance_change, beforeText, afterText)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        Text(
            text = beforeText,
            style = Neo.type.caption.copy(color = colors.muted),
            modifier = Modifier
                .border(NeoStroke.Hairline, colors.hairline, NeoShapes.Pill)
                .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X1),
        )
        Text(text = "→", style = Neo.type.caption.copy(color = colors.muted))
        Text(
            text = afterText,
            style = Neo.type.caption.copy(color = tint),
            modifier = Modifier
                .background(tint.copy(alpha = TintAlpha), NeoShapes.Pill)
                .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X1),
        )
    }
}

/** Outlined mono badge, e.g. the transaction type on an AI preview card. */
@Composable
fun TypeBadge(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Neo.colors.muted,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text.uppercase(),
        style = Neo.type.label.copy(fontSize = BadgeTextSize, color = color),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .border(NeoStroke.Hairline, color, NeoShapes.Badge)
            .padding(horizontal = NeoSpace.X2, vertical = BadgeVerticalPadding),
    )
}

/** Segmented control in a `field` pill; the selected segment is a raised `surface` pill. */
@Composable
fun SegmentedPill(
    options: ImmutableList<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Neo.colors
    // long labels (e.g. "Mastercard") get tighter tracking so they never wrap
    val tight = options.any { it.length > LongSegmentLabel }
    val labelStyle = if (tight) Neo.type.label.copy(letterSpacing = TightTracking) else Neo.type.label
    Row(
        modifier = modifier
            .background(colors.field, NeoShapes.Pill)
            .border(NeoStroke.Hairline, colors.hairline, NeoShapes.Pill)
            .padding(SegmentInset)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = SegmentHeight)
                    .clip(NeoShapes.Pill)
                    .background(if (active) colors.surface else colors.field, NeoShapes.Pill)
                    .then(
                        if (active) Modifier.border(NeoStroke.Hairline, colors.hairline, NeoShapes.Pill) else Modifier
                    )
                    .selectable(
                        selected = active,
                        role = Role.Tab,
                        onClick = hapticOnClick(HapticKind.CLICK) { onSelect(index) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.uppercase(),
                    style = labelStyle.copy(color = if (active) colors.text else colors.muted),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private val SquircleSize = 72.dp
private const val TintAlpha = 0.12f
private val BadgeTextSize = 10.sp
private val BadgeVerticalPadding = 2.dp
private val SegmentInset = 4.dp
private val SegmentHeight = 40.dp
private const val LongSegmentLabel = 7
private val TightTracking = 0.02.em

@Composable
private fun SmallPartsSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
            SquircleAction(R.drawable.home_more_menu_ai_import, "AI Paste", onClick = {}, primary = true)
            SquircleAction(R.drawable.ic_expense, "Expense", onClick = {})
        }
        DuePill(days = 6)
        BalanceChip(before = "₹0", after = "₹1,200", tint = Neo.colors.inflow)
        TypeBadge("Split")
        SegmentedPill(persistentListOf("D", "W"), selected = 0, onSelect = {}, modifier = Modifier.width(160.dp))
        SegmentedPill(persistentListOf("Cap", "Due"), selected = 1, onSelect = {}, modifier = Modifier.fillMaxWidth())
    }
}

@Preview(name = "Small parts · dark", widthDp = 360)
@Composable
private fun SmallPartsDarkPreview() {
    NeoPreviewSurface(dark = true) { SmallPartsSamples() }
}

@Preview(name = "Small parts · light", widthDp = 360)
@Composable
private fun SmallPartsLightPreview() {
    NeoPreviewSurface(dark = false) { SmallPartsSamples() }
}
