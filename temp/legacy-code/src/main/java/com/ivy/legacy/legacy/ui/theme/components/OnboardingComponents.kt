package com.ivy.wallet.ui.theme.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.ui.neo.components.NeoButton

@Composable
fun OnboardingButton(
    modifier: Modifier = Modifier,
    text: String,
    @DrawableRes iconStart: Int? = null,
    hasNext: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    NeoButton(
        text = if (hasNext && enabled) "$text  →" else text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = iconStart,
    )
}

@Preview
@Composable
private fun PreviewOnboardingTextField() {
    IvyWalletComponentPreview {
        IvyOutlinedTextField(
            modifier = Modifier.padding(horizontal = 24.dp),
            value = TextFieldValue("iliyan.germanov971@gmail.com"),
            hint = "Enter email",
            onValueChanged = {}
        )
    }
}

@Preview
@Composable
private fun PreviewOnboardingButton() {
    IvyWalletComponentPreview {
        OnboardingButton(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth(),
            text = "Login",
            hasNext = true,
            iconStart = null,
            enabled = false,
            onClick = { }
        )
    }
}
