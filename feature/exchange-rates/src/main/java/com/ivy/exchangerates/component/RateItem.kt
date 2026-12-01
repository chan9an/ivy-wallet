package com.ivy.exchangerates.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.exchangerates.data.RateUi
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoIconButton
import com.ivy.ui.neo.components.NeoLabel

@Composable
fun RateItem(
    rate: RateUi,
    onDelete: (() -> Unit)?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NeoCard(
        modifier = modifier
            .padding(horizontal = NeoSpace.Screen)
            .clip(NeoShapes.Card)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onClick)),
        contentPadding = NeoSpace.X4,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NeoSpace.X4)
        ) {
            val currencyValue: Double = 1.0
            RateColumn(
                label = "Sell",
                rate = rate.from,
                value = currencyValue.format(currencyCode = rate.from)
            )

            Text(text = "→", style = Neo.type.section.copy(color = Neo.colors.muted))

            RateColumn(
                label = "Buy",
                rate = rate.to,
                value = rate.rate.format(currencyCode = rate.to)
            )

            if (onDelete != null) {
                Spacer(Modifier.weight(1f))
                NeoIconButton(
                    contentDescription = stringResource(R.string.delete),
                    icon = R.drawable.ic_delete,
                    tint = Neo.colors.outflow,
                    haptic = HapticKind.WARNING,
                    onClick = onDelete,
                )
            }
        }
    }
}

@Composable
private fun RateColumn(label: String, rate: String, value: String) {
    Column {
        NeoLabel(label)
        Text(text = rate, style = Neo.type.section.copy(color = Neo.colors.text))
        Text(text = value, style = Neo.type.caption.copy(color = Neo.colors.muted))
    }
}

// region Preview
@Preview
@Composable
private fun Preview() {
    IvyWalletComponentPreview {
        RateItem(
            rate = RateUi(
            from = "BGN",
            to = "EUR",
            rate = 1.95583
        ),
            onDelete = null,
            onClick = {}
        )
    }
}

@Preview
@Composable
private fun Preview_Delete() {
    IvyWalletComponentPreview {
        RateItem(
            rate = RateUi(
                from = "BGN",
                to = "EUR",
                rate = 1.95583
        ),
            onDelete = { },
            onClick = {}
        )
    }
}
// endregion
