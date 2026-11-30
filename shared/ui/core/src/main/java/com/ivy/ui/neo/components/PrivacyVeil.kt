package com.ivy.ui.neo.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke

/**
 * The privacy-veil eye on the (always dark) hero card: a 44dp circle with an inner hairline inside a 48dp
 * touch target. Veiled shows eye-off in `signal`.
 */
@Composable
fun PrivacyEyeButton(
    veiled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(if (veiled) R.string.privacy_show_amounts else R.string.privacy_hide_amounts)
    Box(
        modifier = modifier
            .size(NeoStroke.MinTouch)
            .clip(CircleShape)
            .clickable(
                onClickLabel = description,
                role = Role.Button,
                onClick = hapticOnClick(HapticKind.TICK, onToggle),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(EyeSize)
                .border(NeoStroke.Hairline, Neo.colors.onDarkHairline, CircleShape)
                .background(Neo.colors.hero, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (veiled) R.drawable.ic_hide_m else R.drawable.ic_visible),
                contentDescription = description,
                tint = if (veiled) Neo.colors.signal else Neo.colors.onDarkMuted,
            )
        }
    }
}

private val EyeSize = 44.dp

@Preview(name = "Eye · dark")
@Composable
private fun EyeDarkPreview() {
    NeoPreviewSurface(dark = true) {
        Row(Modifier.background(Neo.colors.hero).size(width = 140.dp, height = 64.dp)) {
            PrivacyEyeButton(veiled = false, onToggle = {})
            PrivacyEyeButton(veiled = true, onToggle = {})
        }
    }
}

@Preview(name = "Eye · light")
@Composable
private fun EyeLightPreview() {
    NeoPreviewSurface(dark = false) {
        Row(Modifier.background(Neo.colors.hero).size(width = 140.dp, height = NeoSpace.X12 + NeoSpace.X4)) {
            PrivacyEyeButton(veiled = false, onToggle = {})
            PrivacyEyeButton(veiled = true, onToggle = {})
        }
    }
}
