package com.ivy.ui.neo.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.haptics.perform
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke

/**
 * Which transactions are ticked in a list. [active] turns the tactile checkboxes on; it is entered with a long
 * press on a row and left by [clear] (Cancel, Back, or after a delete). Ids are the transaction ids as strings.
 */
@Stable
class TransactionSelection {
    var active by mutableStateOf(false)
        private set
    private val ids = mutableStateListOf<String>()

    val count: Int get() = ids.size
    val selectedIds: List<String> get() = ids.toList()

    fun isSelected(id: String): Boolean = id in ids

    /** Long press: enters selection mode with [id] ticked. */
    fun begin(id: String) {
        active = true
        if (id !in ids) ids.add(id)
    }

    /** Tap in selection mode. Un-ticking the last row leaves the mode. */
    fun toggle(id: String) {
        if (!ids.remove(id)) ids.add(id)
        if (ids.isEmpty()) active = false
    }

    fun clear() {
        ids.clear()
        active = false
    }
}

@Composable
fun rememberTransactionSelection(): TransactionSelection = remember { TransactionSelection() }

/** A tactile square checkbox: a keycap-like box that latches `signal` with a check when ticked. */
@Composable
fun NeoSelectBox(selected: Boolean, modifier: Modifier = Modifier) {
    val colors = Neo.colors
    Box(
        modifier = modifier
            .size(SelectBoxSize)
            .background(if (selected) colors.signal else colors.field, NeoShapes.Badge)
            .border(NeoStroke.Hairline, if (selected) colors.signal else colors.hairlineStrong, NeoShapes.Badge)
            .semantics {
                role = Role.Checkbox
                this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Text(text = "✓", style = Neo.type.label.copy(color = colors.onSignal))
    }
}

/**
 * Floating bar shown while rows are ticked: "N selected", Cancel and Delete. Delete asks once more in place
 * ("Delete N?" → Confirm / Back), then calls [onDelete]. Place it at the bottom of a `Box`, above the dock.
 */
@Composable
fun NeoSelectionBar(
    count: Int,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Neo.colors
    val haptics = LocalAppHaptics.current
    var confirming by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X3)
            .fillMaxWidth()
            .background(colors.dock, NeoShapes.Pill)
            .border(NeoStroke.Hairline, colors.dockLine, NeoShapes.Pill)
            .padding(horizontal = NeoSpace.X4, vertical = NeoSpace.X2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        Text(
            text = if (confirming) {
                stringResource(R.string.neo_delete_n_confirm, count)
            } else {
                stringResource(R.string.neo_n_selected, count)
            },
            style = Neo.type.bodyMedium.copy(color = colors.onDarkText),
            modifier = Modifier.weight(1f),
        )
        NeoChipButton(
            text = stringResource(if (confirming) R.string.neo_back else R.string.neo_cancel),
            color = colors.onDarkText,
            onClick = { if (confirming) confirming = false else onCancel() },
        )
        NeoChipButton(
            text = stringResource(if (confirming) R.string.confirm else R.string.delete),
            color = colors.outflow,
            haptic = null,
            onClick = {
                if (confirming) {
                    haptics.perform(HapticKind.WARNING)
                    confirming = false
                    onDelete()
                } else {
                    haptics.perform(HapticKind.CLICK)
                    confirming = true
                }
            },
        )
    }
}

private val SelectBoxSize = 24.dp

@Preview(name = "Selection bar", widthDp = 360)
@Composable
private fun SelectionBarPreview() {
    NeoPreviewSurface(dark = true) { NeoSelectionBar(count = 3, onCancel = {}, onDelete = {}) }
}
