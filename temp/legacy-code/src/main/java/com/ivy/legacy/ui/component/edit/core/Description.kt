package com.ivy.legacy.ui.component.edit.core

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.ui.component.edit.PrimaryAttributeColumn
import com.ivy.legacy.utils.isNotNullOrBlank
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.wallet.ui.theme.components.AddPrimaryAttributeButton

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun Description(
    description: String?,
    onAddDescription: () -> Unit,
    onEditDescription: (String) -> Unit
) {
    if (description.isNotNullOrBlank()) {
        DescriptionText(
            description = description!!,
            onClick = {
                onEditDescription(description)
            }
        )
    } else {
        AddPrimaryAttributeButton(
            icon = R.drawable.ic_description,
            text = stringResource(R.string.add_description),
            onClick = onAddDescription
        )
    }
}

@Composable
private fun DescriptionText(
    description: String,
    onClick: () -> Unit,
) {
    PrimaryAttributeColumn(
        icon = R.drawable.ic_description,
        title = stringResource(R.string.description),
        onClick = onClick
    ) {
        Text(
            modifier = Modifier.testTag("trn_description"),
            text = description,
            style = Neo.type.body.copy(color = Neo.colors.text, textAlign = TextAlign.Left),
        )
    }
}

@Preview
@Composable
private fun PreviewDescription_Empty() {
    IvyWalletComponentPreview {
        Description(
            description = null,
            onAddDescription = {}
        ) {
        }
    }
}

@Preview
@Composable
private fun PreviewDescription_withText() {
    IvyWalletComponentPreview {
        Description(
            description = "This is my sample description.",
            onAddDescription = {}
        ) {
        }
    }
}
