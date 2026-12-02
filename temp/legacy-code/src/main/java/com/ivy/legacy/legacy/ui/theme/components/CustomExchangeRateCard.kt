package com.ivy.wallet.ui.theme.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoAttributeCard
import com.ivy.ui.neo.components.NeoIconButton
import com.ivy.wallet.domain.data.IvyCurrency

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun CustomExchangeRateCard(
    fromCurrencyCode: String,
    toCurrencyCode: String,
    exchangeRate: Double,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.exchange_rate),
    onRefresh: () -> Unit = {},
    onClick: () -> Unit,
) {
    NeoAttributeCard(
        title = title,
        icon = R.drawable.ic_currency,
        onClick = onClick,
        modifier = modifier.padding(horizontal = NeoSpace.Screen),
        titleExtra = {
            NeoIconButton(
                contentDescription = stringResource(R.string.exchange_rate),
                icon = R.drawable.ic_refresh,
                onClick = onRefresh,
            )
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
            Text(text = "1 $fromCurrencyCode", style = Neo.type.bodyMedium.copy(color = Neo.colors.text))
            Text(text = "→", style = Neo.type.bodyMedium.copy(color = Neo.colors.muted))
            Text(
                text = exchangeRate.format(IvyCurrency.getDecimalPlaces(toCurrencyCode)) + " " + toCurrencyCode,
                style = Neo.type.bodyMedium.copy(color = Neo.colors.signalInk),
            )
        }
    }
}

@Preview
@Composable
private fun Preview_OneTime() {
    IvyWalletComponentPreview {
        CustomExchangeRateCard(
            fromCurrencyCode = "INR",
            toCurrencyCode = "EUR",
            exchangeRate = (86.2)
        ) {
        }
    }
}
