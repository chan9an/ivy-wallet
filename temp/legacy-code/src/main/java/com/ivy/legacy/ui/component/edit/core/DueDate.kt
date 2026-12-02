package com.ivy.wallet.ui.edit.core

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.ui.R
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoAttributeRow
import com.ivy.ui.time.TimeFormatter
import java.time.Instant
import java.util.concurrent.TimeUnit

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Composable
fun DueDate(
    dueDate: Instant,
    onPickDueDate: () -> Unit,
) {
    NeoAttributeRow(
        title = stringResource(R.string.planned_for),
        icon = R.drawable.ic_planned_payments,
        value = with(LocalTimeFormatter.current) {
            dueDate.formatLocal(TimeFormatter.Style.DateOnly(includeWeekDay = false))
        },
        onClick = onPickDueDate,
        modifier = Modifier.padding(horizontal = NeoSpace.Screen),
    )
}

@Preview
@Composable
private fun Preview_OneTime() {
    IvyWalletComponentPreview {
        DueDate(
            dueDate = LocalTimeProvider.current.utcNow()
                .plusSeconds(TimeUnit.DAYS.toSeconds(6)),
        ) {
        }
    }
}
