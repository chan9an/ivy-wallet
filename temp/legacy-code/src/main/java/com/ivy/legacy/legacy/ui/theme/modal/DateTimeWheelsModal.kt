package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.neo.components.DateWheels
import com.ivy.ui.neo.components.TimeWheels
import java.time.LocalDateTime
import java.util.UUID

/**
 * Sets a date and a time on knurled thumbwheels (day · month · year, hour · minute) in one sheet.
 * [onPicked] gets the chosen local date-time when "Set" is pressed.
 */
@Composable
fun BoxScope.DateTimeWheelsModal(
    id: UUID,
    visible: Boolean,
    initial: LocalDateTime,
    dismiss: () -> Unit,
    onPicked: (LocalDateTime) -> Unit,
) {
    var picked by remember(id, initial) { mutableStateOf(initial) }

    IvyModal(
        id = id,
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            ModalPositiveButton(
                text = stringResource(R.string.set),
                iconStart = R.drawable.ic_check,
            ) {
                onPicked(picked)
                dismiss()
            }
        },
    ) {
        Spacer(Modifier.height(16.dp))
        ModalTitle(text = stringResource(R.string.created_on))
        Spacer(Modifier.height(16.dp))
        DateWheels(
            date = picked.toLocalDate(),
            onDateChange = { picked = it.atTime(picked.toLocalTime()) },
        )
        Spacer(Modifier.height(12.dp))
        TimeWheels(
            time = picked.toLocalTime(),
            onTimeChange = { picked = picked.toLocalDate().atTime(it) },
        )
        Spacer(Modifier.height(24.dp))
    }
}
