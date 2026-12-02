package com.ivy.legacy.ui.component.edit

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.ui.R
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.NeoAttributeRow
import com.ivy.ui.time.TimeFormatter
import java.time.Instant

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Suppress("MultipleEmitters")
@Composable
fun TransactionDateTime(
    dateTime: Instant?,
    dueDateTime: Instant?,
    onEditDate: () -> Unit,
    onEditTime: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (dueDateTime == null || dateTime != null) {
        Spacer(modifier.height(12.dp))
        val localDateTime = with(LocalTimeConverter.current) {
            (dateTime ?: LocalTimeProvider.current.utcNow()).toLocalDateTime()
        }
        val timeFormatter = LocalTimeFormatter.current
        val date = with(timeFormatter) {
            localDateTime.format(TimeFormatter.Style.DateOnly(includeWeekDay = false))
        }
        val time = with(timeFormatter) { localDateTime.toLocalTime().format() }
        // One row, one sheet: the date and the time are set together on the thumbwheels.
        NeoAttributeRow(
            title = stringResource(R.string.created_on),
            icon = R.drawable.ic_calendar,
            value = "$date · $time",
            onClick = onEditDate,
            modifier = Modifier.padding(horizontal = NeoSpace.Screen),
        )
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletComponentPreview {
        TransactionDateTime(
            dateTime = LocalTimeProvider.current.utcNow(),
            dueDateTime = null,
            onEditDate = {
            },
            onEditTime = {
            }
        )
    }
}
