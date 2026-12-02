package com.ivy.ui.neo.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.haptics.perform
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import java.math.BigDecimal

enum class MoneyFlow { IN, OUT, NEUTRAL }

@Immutable
data class NeoTransactionRowUi(
    val key: String,
    val title: String,
    val subtitle: String,
    /** Always positive; [flow] decides sign and tint. */
    val amount: BigDecimal,
    val currencyPrefix: String,
    val flow: MoneyFlow,
    /** The account the money moved through (a transfer's source). Shown as a pill on every row. */
    val accountLabel: String? = null,
)

/**
 * A tinted list row (inflow 6 %, outflow 4.5 % in dark), radius 18, hairline. Optional trailing [actions].
 * [onLongClick] starts multi-select; with [selectionMode] the row shows a tactile checkbox ([selected]) and a
 * ticked row gets a `signal` outline.
 */
@OptIn(ExperimentalFoundationApi::class)
@Suppress("LongParameterList")
@Composable
fun NeoTransactionRow(
    row: NeoTransactionRowUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
) {
    val colors = Neo.colors
    val haptics = LocalAppHaptics.current
    val press = rememberPressScale(CardPressedScale)
    val (tint, amountColor) = when (row.flow) {
        MoneyFlow.IN -> colors.inflowRowTint to colors.inflow
        MoneyFlow.OUT -> colors.outflowRowTint to colors.outflow
        MoneyFlow.NEUTRAL -> colors.surface to colors.text
    }
    Column(
        modifier = modifier
            .pressScale(press)
            .fillMaxWidth()
            .clip(NeoShapes.Row)
            .background(colors.surface, NeoShapes.Row)
            .background(tint, NeoShapes.Row)
            .border(NeoStroke.Hairline, if (selected) colors.signal else colors.hairline, NeoShapes.Row)
            .combinedClickable(
                interactionSource = press.interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = hapticOnClick(if (selectionMode) HapticKind.TICK else HapticKind.CLICK, onClick),
                onLongClick = onLongClick?.let { longClick ->
                    {
                        haptics.perform(HapticKind.CLICK)
                        longClick()
                    }
                },
            )
            .heightIn(min = RowHeight)
            .padding(horizontal = NeoSpace.X4, vertical = NeoSpace.X3),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
            if (selectionMode) NeoSelectBox(selected = selected)
            Column(Modifier.weight(1f)) {
                Text(text = row.title, style = Neo.type.bodyMedium.copy(color = colors.text), maxLines = 1)
                if (row.accountLabel != null || row.subtitle.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
                    ) {
                        row.accountLabel?.let {
                            TypeBadge(text = it, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        }
                        if (row.subtitle.isNotBlank()) {
                            Text(
                                text = row.subtitle,
                                style = Neo.type.caption.copy(color = colors.muted),
                                maxLines = 1,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                    }
                }
            }
            StepAmount(
                amount = if (row.flow == MoneyFlow.OUT) row.amount.negate() else row.amount,
                signed = row.flow == MoneyFlow.IN,
                color = amountColor,
                prefix = row.currencyPrefix,
            )
        }
        if (actions != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2), content = actions)
        }
    }
}

/** Day divider: mono date on the left, the day's net on the right. */
@Composable
fun NeoDateHeader(
    label: String,
    net: BigDecimal?,
    currencyPrefix: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = NeoSpace.X5, bottom = NeoSpace.X2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NeoLabel(label, modifier = Modifier.weight(1f))
        if (net != null && net.signum() != 0) {
            StepAmount(
                amount = net,
                signed = true,
                size = Neo.type.caption.fontSize,
                color = Neo.colors.muted,
                prefix = currencyPrefix,
            )
        }
    }
}

/** Collapsible section header, e.g. "Upcoming · 3". */
@Composable
fun NeoSectionToggle(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = NeoStroke.MinTouch)
            .clip(NeoShapes.Row)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onToggle))
            .semantics { stateDescription = if (expanded) "expanded" else "collapsed" }
            .padding(vertical = NeoSpace.X2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        NeoLabel("$title · $count", color = Neo.colors.text)
        Text(if (expanded) "▴" else "▾", style = Neo.type.caption.copy(color = Neo.colors.muted))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
            content = trailing,
        )
    }
}

private val RowHeight = 64.dp

@Composable
private fun RowSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
        NeoDateHeader("Today", BigDecimal("-1240.50"), "₹")
        NeoTransactionRow(
            NeoTransactionRowUi("1", "Groceries", "Food", BigDecimal("1240.50"), "₹", MoneyFlow.OUT, "HDFC Regalia"),
            onClick = {},
        )
        NeoTransactionRow(
            NeoTransactionRowUi("2", "Salary", "Income", BigDecimal("85000"), "₹", MoneyFlow.IN, "HDFC Savings"),
            onClick = {},
        )
        NeoSectionToggle("Upcoming", count = 2, expanded = true, onToggle = {})
        NeoTransactionRow(
            NeoTransactionRowUi("3", "Rent", "Due 1 Dec", BigDecimal("22000"), "₹", MoneyFlow.OUT, "HDFC Savings"),
            onClick = {},
            actions = {
                NeoChipButton("Pay", onClick = {})
                NeoChipButton("Skip", onClick = {})
            },
        )
    }
}

@Preview(name = "Rows · dark", widthDp = 360)
@Composable
private fun RowsDarkPreview() {
    NeoPreviewSurface(dark = true) { RowSamples() }
}

@Preview(name = "Rows · light", widthDp = 360)
@Composable
private fun RowsLightPreview() {
    NeoPreviewSurface(dark = false) { RowSamples() }
}
