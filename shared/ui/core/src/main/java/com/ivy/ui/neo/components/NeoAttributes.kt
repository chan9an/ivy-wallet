package com.ivy.ui.neo.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoRadius
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke

/** A dashed 1dp rim for "add something" affordances (DESIGN.md: `hairlineStrong` dashed). */
fun Modifier.dashedBorder(color: Color, radius: Dp = NeoRadius.Row): Modifier =
    drawBehind {
        val stroke = Stroke(
            width = NeoStroke.Hairline.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(DashLength.toPx(), DashGap.toPx())),
        )
        drawRoundRect(color = color, cornerRadius = CornerRadius(radius.toPx()), style = stroke)
    }

/**
 * One attribute of a record as a tappable hairline row: icon, mono title, and the current [value]
 * on the right. With [dashed] and no value it reads as an "add" slot (add description, add tags…).
 */
@Composable
fun NeoAttributeRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    value: String? = null,
    valueColor: Color = Neo.colors.text,
    dashed: Boolean = false,
    haptic: HapticKind? = HapticKind.CLICK,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = Neo.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .clip(NeoShapes.Row)
            .background(if (dashed) Color.Transparent else colors.surface, NeoShapes.Row)
            .then(
                if (dashed) {
                    Modifier.dashedBorder(colors.hairlineStrong)
                } else {
                    Modifier.border(NeoStroke.Hairline, colors.hairline, NeoShapes.Row)
                }
            )
            .clickable(role = Role.Button, onClick = hapticOnClick(haptic, onClick))
            .padding(horizontal = NeoSpace.X4, vertical = NeoSpace.X3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3),
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = if (dashed) colors.muted else colors.text,
            )
        }
        Text(
            text = title,
            style = Neo.type.bodyMedium.copy(color = if (dashed) colors.muted else colors.text),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = value == null && trailing == null),
        )
        if (value != null) {
            Text(
                text = value,
                style = Neo.type.bodyMedium.copy(color = valueColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        trailing?.invoke(this)
    }
}

/**
 * A tappable hairline card with a title row (icon + mono title) and free [content] below, e.g. the
 * description of a transaction. [titleExtra] sits on the right of the title row.
 */
@Composable
fun NeoAttributeCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    titleExtra: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = Neo.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(NeoShapes.Row)
            .background(colors.surface, NeoShapes.Row)
            .border(NeoStroke.Hairline, colors.hairline, NeoShapes.Row)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick))
            .padding(NeoSpace.X4),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
        ) {
            if (icon != null) Icon(painter = painterResource(icon), contentDescription = null, tint = colors.muted)
            NeoLabel(title, modifier = Modifier.weight(1f))
            titleExtra?.invoke(this)
        }
        content()
    }
}

private val RowMinHeight = 56.dp
private val DashLength = 4.dp
private val DashGap = 4.dp

@Composable
private fun AttributeSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
        NeoAttributeRow(
            title = "Created on",
            value = "1 Dec 2026 · 09:30",
            icon = R.drawable.ic_calendar,
            onClick = {},
        )
        NeoAttributeRow(title = "Add description", dashed = true, icon = R.drawable.ic_description, onClick = {})
        NeoAttributeCard(title = "Description", icon = R.drawable.ic_description, onClick = {}) {
            Text("Dinner with the team", style = Neo.type.body.copy(color = Neo.colors.text))
        }
    }
}

@Preview(name = "Attributes · dark", widthDp = 360)
@Composable
private fun AttributesDarkPreview() {
    NeoPreviewSurface(dark = true) { AttributeSamples() }
}

@Preview(name = "Attributes · light", widthDp = 360)
@Composable
private fun AttributesLightPreview() {
    NeoPreviewSurface(dark = false) { AttributeSamples() }
}
