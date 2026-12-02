package com.ivy.wallet.ui.edit.core

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoIconButton
import java.util.UUID

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun Toolbar(
    type: TransactionType,
    initialTransactionId: UUID?,
    onDeleteTrnModal: () -> Unit,
    onChangeTransactionTypeModal: () -> Unit,
    showDuplicateButton: Boolean,
    onDuplicate: () -> Unit,
) {
    val nav = navigation()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NeoSpace.Screen),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
    ) {
        NeoIconButton(
            contentDescription = stringResource(R.string.neo_back),
            icon = R.drawable.ic_back,
            onClick = { nav.back() },
            modifier = Modifier.testTag("modal_close_button"),
        )
        Spacer(Modifier.weight(1f))
        // The type badge opens the type switcher; transfers (and loan records) can't be switched.
        when (type) {
            TransactionType.INCOME ->
                NeoChipButton(text = stringResource(R.string.income), onClick = onChangeTransactionTypeModal)

            TransactionType.EXPENSE ->
                NeoChipButton(text = stringResource(R.string.expense), onClick = onChangeTransactionTypeModal)

            else -> Unit
        }
        if (initialTransactionId != null) {
            if (showDuplicateButton) {
                NeoIconButton(
                    contentDescription = "duplicate_button",
                    glyph = "⧉",
                    onClick = onDuplicate,
                    modifier = Modifier.testTag("duplicate_button"),
                )
            }
            NeoIconButton(
                contentDescription = stringResource(R.string.delete),
                icon = R.drawable.ic_delete,
                tint = Neo.colors.outflow,
                haptic = HapticKind.WARNING,
                onClick = onDeleteTrnModal,
                modifier = Modifier.testTag("delete_button"),
            )
        }
    }
}
