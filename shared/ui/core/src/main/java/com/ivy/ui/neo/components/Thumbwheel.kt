package com.ivy.ui.neo.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoPreviewSurface
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Pure helpers behind the wheels (unit tested). */
object ThumbwheelMath {
    /** The row that is in the middle of the window for the given scroll position. */
    fun centeredIndex(firstVisible: Int, firstOffsetPx: Int, rowHeightPx: Float, count: Int): Int {
        val rounded = firstVisible + if (firstOffsetPx > rowHeightPx / 2f) 1 else 0
        return rounded.coerceIn(0, (count - 1).coerceAtLeast(0))
    }

    /** [day] limited to what exists in that month, so 31 Jan → Feb gives 28/29 instead of an invalid date. */
    fun clampDay(year: Int, month: Int, day: Int): Int = day.coerceIn(1, LocalDate.of(year, month, 1).lengthOfMonth())

    fun withDay(date: LocalDate, day: Int): LocalDate = date.withDayOfMonth(clampDay(date.year, date.monthValue, day))

    fun withMonth(date: LocalDate, month: Int): LocalDate =
        date.withMonth(month).withDayOfMonth(clampDay(date.year, month, date.dayOfMonth))

    fun withYear(date: LocalDate, year: Int): LocalDate =
        date.withYear(year).withDayOfMonth(clampDay(year, date.monthValue, date.dayOfMonth))
}

/**
 * A knurled roller: a vertical drum of [labels] that snaps one row at a time, with a window around the
 * selected row and the rows fading away above and below. Plays a `tick` on every row it passes.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Thumbwheel(
    labels: ImmutableList<String>,
    selectedIndex: Int,
    onSelectedChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    description: String = "",
    width: Dp = DefaultWheelWidth,
) {
    val haptics = LocalAppHaptics.current
    val state = rememberLazyListState(
        initialFirstVisibleItemIndex = selectedIndex.coerceIn(0, labels.lastIndex.coerceAtLeast(0))
    )
    val rowPx = with(LocalDensity.current) { RowHeight.toPx() }
    val centered by remember(labels.size) {
        derivedStateOf {
            ThumbwheelMath.centeredIndex(
                state.firstVisibleItemIndex,
                state.firstVisibleItemScrollOffset,
                rowPx,
                labels.size,
            )
        }
    }
    val currentOnChange by rememberUpdatedState(onSelectedChange)

    // wheel -> value
    LaunchedEffect(centered) {
        if (centered != selectedIndex) {
            haptics.tick()
            currentOnChange(centered)
        }
    }
    // value -> wheel (e.g. the day was clamped when the month changed)
    LaunchedEffect(selectedIndex) {
        if (!state.isScrollInProgress && selectedIndex != centered && selectedIndex in labels.indices) {
            state.animateScrollToItem(selectedIndex)
        }
    }

    val colors = Neo.colors
    Box(
        modifier = modifier
            .width(width)
            .height(RowHeight * VisibleRows)
            .background(colors.field, NeoShapes.Field)
            .border(NeoStroke.Hairline, colors.hairline, NeoShapes.Field)
            .semantics { contentDescription = "$description: ${labels.getOrNull(selectedIndex).orEmpty()}" },
    ) {
        // the reading window
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(RowHeight)
                .border(NeoStroke.Hairline, colors.hairlineStrong)
        )
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state),
            contentPadding = PaddingValues(vertical = RowHeight * (VisibleRows / 2)),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(labels) { index, label ->
                Box(Modifier.fillMaxWidth().height(RowHeight), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = Neo.type.section.copy(color = if (index == centered) colors.text else colors.muted),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                }
            }
        }
        Fade(colors.field, top = true, modifier = Modifier.align(Alignment.TopCenter))
        Fade(colors.field, top = false, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun Fade(color: Color, top: Boolean, modifier: Modifier = Modifier) {
    val colors = if (top) listOf(color, Color.Transparent) else listOf(Color.Transparent, color)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(RowHeight)
            .background(Brush.verticalGradient(colors))
    )
}

/** Day · month · year wheels for [date]. */
@Composable
fun DateWheels(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    yearRange: IntRange = (date.year - YearsAround)..(date.year + YearsAround),
    dayDescription: String = "Day",
    monthDescription: String = "Month",
    yearDescription: String = "Year",
) {
    val days = remember { (1..MaxDay).map { it.toString().padStart(2, '0') }.toImmutableList() }
    val months = remember {
        Month.entries.map { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }.toImmutableList()
    }
    val years = remember(yearRange) { yearRange.map { it.toString() }.toImmutableList() }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2, Alignment.CenterHorizontally),
    ) {
        Thumbwheel(
            labels = days,
            selectedIndex = date.dayOfMonth - 1,
            onSelectedChange = { onDateChange(ThumbwheelMath.withDay(date, it + 1)) },
            description = dayDescription,
            width = SmallWheelWidth,
        )
        Thumbwheel(
            labels = months,
            selectedIndex = date.monthValue - 1,
            onSelectedChange = { onDateChange(ThumbwheelMath.withMonth(date, it + 1)) },
            description = monthDescription,
        )
        Thumbwheel(
            labels = years,
            selectedIndex = (date.year - yearRange.first).coerceIn(0, years.lastIndex),
            onSelectedChange = { onDateChange(ThumbwheelMath.withYear(date, yearRange.first + it)) },
            description = yearDescription,
        )
    }
}

/** Hour · minute wheels (24h, minutes in steps of [minuteStep]). */
@Composable
fun TimeWheels(
    time: LocalTime,
    onTimeChange: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    minuteStep: Int = 1,
    hourDescription: String = "Hour",
    minuteDescription: String = "Minute",
) {
    val hours = remember { (0 until HoursPerDay).map { it.toString().padStart(2, '0') }.toImmutableList() }
    val minuteValues = remember(minuteStep) { (0 until MinutesPerHour step minuteStep).toList() }
    val minutes = remember(minuteValues) { minuteValues.map { it.toString().padStart(2, '0') }.toImmutableList() }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2, Alignment.CenterHorizontally),
    ) {
        Thumbwheel(
            labels = hours,
            selectedIndex = time.hour,
            onSelectedChange = { onTimeChange(time.withHour(it)) },
            description = hourDescription,
            width = SmallWheelWidth,
        )
        Thumbwheel(
            labels = minutes,
            selectedIndex = (time.minute / minuteStep).coerceIn(0, minutes.lastIndex),
            onSelectedChange = { onTimeChange(time.withMinute(minuteValues[it])) },
            description = minuteDescription,
            width = SmallWheelWidth,
        )
    }
}

private val RowHeight = 40.dp
private const val VisibleRows = 3
private val DefaultWheelWidth = 88.dp
private val SmallWheelWidth = 72.dp
private const val MaxDay = 31
private const val YearsAround = 10
private const val HoursPerDay = 24
private const val MinutesPerHour = 60

@Preview(name = "Thumbwheels · dark", widthDp = 360)
@Composable
private fun WheelsDarkPreview() {
    NeoPreviewSurface(dark = true) {
        Box { DateWheels(date = LocalDate.of(2026, 12, 1), onDateChange = {}) }
    }
}

@Preview(name = "Thumbwheels · light", widthDp = 360)
@Composable
private fun WheelsLightPreview() {
    NeoPreviewSurface(dark = false) {
        Box { TimeWheels(time = LocalTime.of(9, 30), onTimeChange = {}) }
    }
}
