package com.ivy.onboarding.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoIconButton

@Composable
fun OnboardingToolbar(
    hasSkip: Boolean,

    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Neo.colors.canvas)
            .padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NeoIconButton(
            contentDescription = stringResource(R.string.neo_back),
            icon = R.drawable.ic_back,
            onClick = onBack,
        )
        if (hasSkip) {
            Spacer(Modifier.weight(1f))
            NeoChipButton(text = stringResource(R.string.skip), onClick = onSkip)
        }
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletComponentPreview {
        OnboardingToolbar(
            hasSkip = true,
            onBack = {}
        ) {
        }
    }
}
