package com.ivy.ui.neo.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.zIndex
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke

/**
 * Neo confirmation sheet: a canvas scrim and a `surface` card that springs up from the bottom with a title, a
 * sentence and Cancel / confirm buttons. [destructive] makes the confirm button `outflow`-toned and plays the
 * `warning` haptic + thud; otherwise it is a normal `signal` button with the `success` chime. Place it in a `Box`.
 */
@Suppress("LongParameterList")
@Composable
fun NeoConfirmSheet(
    visible: Boolean,
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String = stringResource(R.string.confirm),
    destructive: Boolean = false,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.zIndex(SheetZ),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Neo.colors.canvas.copy(alpha = ScrimAlpha))
                .clickable(onClick = onDismiss, indication = null, interactionSource = remember { MutableInteractionSource() })
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(NeoMotion.sheet()) { it },
        exit = slideOutVertically(NeoMotion.sheet()) { it },
        modifier = modifier.zIndex(SheetZ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val colors = Neo.colors
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NeoShapes.Hero)
                    .background(colors.surface, NeoShapes.Hero)
                    .border(NeoStroke.Hairline, colors.hairlineStrong, NeoShapes.Hero)
                    .navigationBarsPadding()
                    .padding(NeoSpace.X5),
                verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
            ) {
                Text(text = title, style = Neo.type.section.copy(color = colors.text))
                Text(text = text, style = Neo.type.body.copy(color = colors.muted))
                Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2), modifier = Modifier.fillMaxWidth()) {
                    NeoButton(
                        text = stringResource(R.string.neo_cancel),
                        primary = false,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    NeoButton(
                        text = confirmLabel,
                        onClick = onConfirm,
                        primary = !destructive,
                        haptic = if (destructive) HapticKind.WARNING else HapticKind.SUCCESS,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private const val SheetZ = 2600f
private const val ScrimAlpha = 0.6f

@Preview(name = "Confirm sheet", widthDp = 360, heightDp = 360)
@Composable
private fun ConfirmSheetPreview() {
    NeoPreviewSurface(dark = true) {
        Box(Modifier.fillMaxSize()) {
            NeoConfirmSheet(
                visible = true,
                title = "Confirm deletion",
                text = "This transaction will be removed from every account.",
                destructive = true,
                confirmLabel = "Delete",
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}
