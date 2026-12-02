package com.ivy.wallet.ui.theme.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.ui.R
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoAttributeRow

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun AddPrimaryAttributeButton(
    @DrawableRes icon: Int,
    text: String,
    onClick: () -> Unit
) {
    NeoAttributeRow(
        title = text,
        icon = icon,
        dashed = true,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
    )
}

@Preview
@Composable
private fun PreviewAddPrimaryAttributeButton() {
    IvyWalletComponentPreview {
        AddPrimaryAttributeButton(
            icon = R.drawable.ic_description,
            text = "Add description"
        ) {
        }
    }
}
