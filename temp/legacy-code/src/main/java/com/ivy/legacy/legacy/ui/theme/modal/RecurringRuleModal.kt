package com.ivy.wallet.ui.theme.modal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.data.model.IntervalType
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.forDisplay
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.legacy.utils.onScreenStart
import com.ivy.ui.R
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.DateWheels
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.SegmentedPill
import com.ivy.ui.neo.components.Thumbwheel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDateTime
import java.util.UUID

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
data class RecurringRuleModalData(
    val initialStartDate: LocalDateTime?,
    val initialIntervalN: Int?,
    val initialIntervalType: IntervalType?,
    val initialOneTime: Boolean = false,
    val id: UUID = UUID.randomUUID()
)

@Deprecated("Old design system. Use the Neo design system (com.ivy.ui.neo)")
@Suppress("ParameterNaming")
@Composable
fun BoxWithConstraintsScope.RecurringRuleModal(
    modal: RecurringRuleModalData?,

    dismiss: () -> Unit,
    onRuleChanged: (LocalDateTime, oneTime: Boolean, Int?, IntervalType?) -> Unit,
) {
    val timeProvider = LocalTimeProvider.current
    var startDate by remember(modal) {
        mutableStateOf(modal?.initialStartDate ?: timeProvider.localNow())
    }
    var oneTime by remember(modal) {
        mutableStateOf(modal?.initialOneTime ?: false)
    }
    var intervalN by remember(modal) {
        mutableStateOf(modal?.initialIntervalN ?: 1)
    }
    var intervalType by remember(modal) {
        mutableStateOf(modal?.initialIntervalType ?: IntervalType.MONTH)
    }

    IvyModal(
        id = modal?.id,
        visible = modal != null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalSet(
                modifier = Modifier.testTag("recurringModalSet"),
                enabled = validate(oneTime, intervalN, intervalType)
            ) {
                dismiss()
                onRuleChanged(
                    startDate,
                    oneTime,
                    intervalN,
                    intervalType
                )
            }
        }
    ) {
        Spacer(Modifier.height(32.dp))

        val rootView = LocalView.current
        onScreenStart {
            hideKeyboard(rootView)
        }

        ModalTitle(text = stringResource(R.string.plan_for))

        Spacer(Modifier.height(16.dp))

        // One-time & Multiple Times
        TimesSelector(oneTime = oneTime) {
            oneTime = it
        }

        if (oneTime) {
            OneTime(
                date = startDate,
                onDatePicked = {
                    startDate = it
                }
            )
        } else {
            MultipleTimes(
                startDate = startDate,
                intervalN = intervalN,
                intervalType = intervalType,

                onSetStartDate = {
                    startDate = it
                },
                onSetIntervalN = {
                    intervalN = it
                },
                onSetIntervalType = {
                    intervalType = it
                }
            )
        }
    }
}

private fun validate(
    oneTime: Boolean,
    intervalN: Int?,
    intervalType: IntervalType?
): Boolean {
    return oneTime || intervalN != null && intervalN > 0 && intervalType != null
}

@Composable
private fun TimesSelector(
    oneTime: Boolean,

    onSetOneTime: (Boolean) -> Unit
) {
    SegmentedPill(
        options = persistentListOf(
            stringResource(R.string.one_time),
            stringResource(R.string.multiple_times),
        ),
        selected = if (oneTime) 0 else 1,
        onSelect = { onSetOneTime(it == 0) },
        modifier = Modifier
            .padding(horizontal = NeoSpace.Screen)
            .fillMaxWidth(),
    )
}



@Composable
@Suppress("ParameterNaming")
private fun OneTime(
    date: LocalDateTime,
    onDatePicked: (LocalDateTime) -> Unit
) {
    Spacer(Modifier.height(24.dp))

    DateWheels(
        date = date.toLocalDate(),
        onDateChange = { onDatePicked(it.atTime(date.toLocalTime())) },
        modifier = Modifier.testTag("recurring_modal_pick_date"),
    )

    Spacer(Modifier.height(32.dp))
}

@Composable
private fun MultipleTimes(
    startDate: LocalDateTime,
    intervalN: Int,
    intervalType: IntervalType,

    onSetStartDate: (LocalDateTime) -> Unit,
    onSetIntervalN: (Int) -> Unit,
    onSetIntervalType: (IntervalType) -> Unit
) {
    Spacer(Modifier.height(24.dp))

    NeoLabel(
        text = stringResource(R.string.starts_on),
        modifier = Modifier.padding(start = NeoSpace.Screen),
    )

    Spacer(Modifier.height(12.dp))

    DateWheels(
        date = startDate.toLocalDate(),
        onDateChange = { onSetStartDate(it.atTime(startDate.toLocalTime())) },
        modifier = Modifier.testTag("recurring_modal_pick_date"),
    )

    Spacer(Modifier.height(24.dp))

    NeoLabel(
        text = stringResource(R.string.repeats_every_text),
        modifier = Modifier.padding(start = NeoSpace.Screen),
    )

    Spacer(Modifier.height(12.dp))

    // "every [ 3 ] [ weeks ]": two knurled wheels, the unit label follows the number (1 week / 2 weeks)
    val numbers = remember { (1..MaxInterval).map { it.toString() }.toImmutableList() }
    val types = IntervalType.entries
    val typeLabels = types.map { it.forDisplay(intervalN) }.toImmutableList()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2, Alignment.CenterHorizontally),
    ) {
        Thumbwheel(
            labels = numbers,
            selectedIndex = (intervalN - 1).coerceIn(0, numbers.lastIndex),
            onSelectedChange = { onSetIntervalN(it + 1) },
            description = stringResource(R.string.repeats_every_text),
            width = IntervalWheelWidth,
        )
        Thumbwheel(
            labels = typeLabels,
            selectedIndex = types.indexOf(intervalType).coerceAtLeast(0),
            onSelectedChange = { onSetIntervalType(types[it]) },
            description = stringResource(R.string.repeats_every_text),
            width = IntervalWheelWidth,
        )
    }

    Spacer(Modifier.height(32.dp))
}

private const val MaxInterval = 99
private val IntervalWheelWidth = 120.dp





@Preview
@Composable
private fun Preview_oneTime() {
    IvyWalletPreview {
        BoxWithConstraints(Modifier.padding(bottom = 48.dp)) {
            RecurringRuleModal(
                modal = RecurringRuleModalData(
                    initialStartDate = null,
                    initialIntervalN = null,
                    initialIntervalType = null,
                    initialOneTime = true
                ),
                dismiss = {},
                onRuleChanged = { _, _, _, _ -> }
            )
        }
    }
}

@Preview
@Composable
private fun Preview_multipleTimes() {
    IvyWalletPreview {
        BoxWithConstraints(Modifier.padding(bottom = 48.dp)) {
            RecurringRuleModal(
                modal = RecurringRuleModalData(
                    initialStartDate = null,
                    initialIntervalN = null,
                    initialIntervalType = null,
                    initialOneTime = false
                ),
                dismiss = {},
                onRuleChanged = { _, _, _, _ -> }
            )
        }
    }
}
