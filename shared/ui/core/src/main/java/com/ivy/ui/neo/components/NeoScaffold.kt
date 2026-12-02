package com.ivy.ui.neo.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.neoHeading
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** A hairline-bordered surface (no elevation, no shadow). */
@Composable
fun NeoCard(
    modifier: Modifier = Modifier,
    color: Color = Neo.colors.surface,
    borderColor: Color = Neo.colors.hairline,
    shape: Shape = NeoShapes.Card,
    contentPadding: Dp = NeoSpace.X5,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color, shape)
            .border(NeoStroke.Hairline, borderColor, shape)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X3),
        content = content,
    )
}

/** Mono, UPPERCASE label. */
@Composable
fun NeoLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Neo.colors.muted,
) {
    Text(text = text.uppercase(), style = Neo.type.label.copy(color = color), modifier = modifier)
}

/** Pill button, ≥ 48dp. [primary] = `signal` fill with `onSignal` text (never white). Plays `click`. */
@Composable
fun NeoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    height: Dp = NeoStroke.MinTouch,
    haptic: HapticKind? = HapticKind.CLICK,
    @DrawableRes icon: Int? = null,
) {
    val colors = Neo.colors
    val press = rememberPressScale()
    Box(
        modifier = modifier
            .pressScale(press)
            .heightIn(min = height)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .clip(NeoShapes.Pill)
            .background(if (primary) colors.signal else colors.surface, NeoShapes.Pill)
            .border(NeoStroke.Hairline, if (primary) colors.signal else colors.hairline, NeoShapes.Pill)
            .clickable(
                interactionSource = press.interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = hapticOnClick(haptic, onClick),
            )
            .padding(horizontal = NeoSpace.X5, vertical = NeoSpace.X3),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
            if (icon != null) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = if (primary) colors.onSignal else colors.text,
                )
            }
            Text(
                text = text,
                style = Neo.type.bodyMedium.copy(
                    color = if (primary) colors.onSignal else colors.text,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
            )
        }
    }
}

/** Small outlined pill for row actions (Pay, Skip, Undo…). */
@Composable
fun NeoChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Neo.colors.text,
    haptic: HapticKind? = HapticKind.CLICK,
) {
    Box(
        modifier = modifier
            .heightIn(min = NeoStroke.MinTouch)
            .clip(NeoShapes.Pill)
            .clickable(role = Role.Button, onClick = hapticOnClick(haptic, onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.uppercase(),
            style = Neo.type.label.copy(color = color),
            modifier = Modifier
                .border(NeoStroke.Hairline, Neo.colors.hairlineStrong, NeoShapes.Pill)
                .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X2),
        )
    }
}

/** Round 48dp icon/glyph button with a hairline. */
@Composable
fun NeoIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    glyph: String? = null,
    tint: Color = Neo.colors.text,
    haptic: HapticKind? = HapticKind.CLICK,
) {
    Box(
        modifier = modifier
            .size(NeoStroke.MinTouch)
            .clip(CircleShape)
            .background(Neo.colors.surface, CircleShape)
            .border(NeoStroke.Hairline, Neo.colors.hairline, CircleShape)
            .clickable(role = Role.Button, onClick = hapticOnClick(haptic, onClick))
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(painter = painterResource(icon), contentDescription = null, tint = tint)
        } else {
            Text(text = glyph.orEmpty(), style = Neo.type.section.copy(color = tint))
        }
    }
}

/** Screen header: mixed-weight title ("Good **evening**"), optional back button and trailing actions. */
@Composable
fun NeoTopBar(
    title: String,
    modifier: Modifier = Modifier,
    overline: String? = null,
    onBack: (() -> Unit)? = null,
    backHaptic: HapticKind? = HapticKind.CLICK,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = NeoSpace.X3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3),
    ) {
        if (onBack != null) {
            NeoIconButton(
                contentDescription = stringResource(R.string.neo_back),
                onClick = onBack,
                icon = R.drawable.ic_back,
                haptic = backHaptic,
            )
        }
        Column(Modifier.weight(1f)) {
            if (overline != null) NeoLabel(overline)
            Text(text = neoHeading(title), style = Neo.type.title.copy(color = Neo.colors.text))
        }
        trailing()
    }
}

/**
 * Text input in a `field` well (44dp min), label above in mono. Errors switch the hairline to `outflow`.
 */
@Composable
fun NeoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    val colors = Neo.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
        if (label != null) NeoLabel(label, color = if (isError) colors.outflow else colors.muted)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = if (singleLine) 1 else MaxLines,
            textStyle = Neo.type.body.copy(color = colors.text),
            cursorBrush = SolidColor(colors.signal),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    if (label != null) contentDescription = label
                    if (isError) error(label.orEmpty())
                },
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = FieldHeight)
                        .background(colors.field, NeoShapes.Field)
                        .border(NeoStroke.Hairline, if (isError) colors.outflow else colors.hairline, NeoShapes.Field)
                        .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X3),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = Neo.type.body.copy(color = colors.muted))
                    }
                    inner()
                }
            },
        )
    }
}

/** Read-only field that opens a menu; [onSelect] gets the picked option ("" for none). */
@Composable
fun NeoSelectField(
    label: String,
    value: String,
    options: ImmutableList<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    noneLabel: String? = null,
) {
    val colors = Neo.colors
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
        NeoLabel(label, color = if (isError) colors.outflow else colors.muted)
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = FieldHeight)
                    .clip(NeoShapes.Field)
                    .background(colors.field, NeoShapes.Field)
                    .border(NeoStroke.Hairline, if (isError) colors.outflow else colors.hairline, NeoShapes.Field)
                    .clickable(role = Role.DropdownList, onClick = hapticOnClick(HapticKind.TICK) { expanded = true })
                    .padding(horizontal = NeoSpace.X3)
                    .semantics { contentDescription = "$label: ${value.ifEmpty { noneLabel.orEmpty() }}" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value.ifEmpty { noneLabel.orEmpty() },
                    style = Neo.type.body.copy(color = if (value.isEmpty()) colors.muted else colors.text),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text("▾", style = Neo.type.body.copy(color = colors.muted))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (noneLabel != null) {
                    DropdownMenuItem(text = { Text(noneLabel) }, onClick = {
                        onSelect("")
                        expanded = false
                    })
                }
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = {
                        onSelect(option)
                        expanded = false
                    })
                }
            }
        }
    }
}

/** Centered empty state inside a card. */
@Composable
fun NeoEmptyState(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
) {
    NeoCard(modifier = modifier) {
        Text(text = neoHeading(title), style = Neo.type.section.copy(color = Neo.colors.text))
        Text(text = text, style = Neo.type.body.copy(color = Neo.colors.muted))
    }
}

private val FieldHeight = 44.dp
private const val MaxLines = 12
private const val DisabledAlpha = 0.45f

@Composable
private fun ScaffoldSamples() {
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X4)) {
        NeoTopBar(title = "AI paste", overline = "Step 1 of 3", onBack = {})
        NeoCard {
            NeoLabel("Paste the answer")
            NeoTextField(value = "", onValueChange = {}, placeholder = "Paste the AI's JSON here", label = "Answer")
            NeoSelectField("Account", "HDFC Card", persistentListOf("HDFC Card", "Cash"), onSelect = {})
            NeoTextField(value = "abc", onValueChange = {}, label = "Amount", isError = true)
        }
        NeoButton("Copy AI prompt", onClick = {}, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
            NeoButton("Back", onClick = {}, primary = false)
            NeoChipButton("Skip", onClick = {})
        }
        NeoEmptyState("No transactions", "Nothing in this period yet.")
    }
}

@Preview(name = "Scaffold · dark", widthDp = 360)
@Composable
private fun ScaffoldDarkPreview() {
    NeoPreviewSurface(dark = true) { ScaffoldSamples() }
}

@Preview(name = "Scaffold · light", widthDp = 360)
@Composable
private fun ScaffoldLightPreview() {
    NeoPreviewSurface(dark = false) { ScaffoldSamples() }
}
