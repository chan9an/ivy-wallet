package com.ivy.transactions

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.transaction.TransactionListFilter
import com.ivy.ui.R
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoMotion
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.KeycapItem
import com.ivy.ui.neo.components.KeycapMultiGrid
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.SegmentedPill
import com.ivy.ui.neo.components.VernierScrubber
import com.ivy.ui.neo.components.WeekMinorTicks
import com.ivy.ui.neo.components.WeekSpacing
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val TypeOrder = listOf<TransactionType?>(
    null,
    TransactionType.INCOME,
    TransactionType.EXPENSE,
    TransactionType.TRANSFER,
)

/** The last [count] months ending with the month of [today], oldest first: the vernier's scale. */
internal fun monthWindow(today: LocalDate, count: Int = MonthWindowSize): List<YearMonth> {
    val current = YearMonth.from(today)
    return (count - 1 downTo 0).map { current.minusMonths(it.toLong()) }
}

/** Index of [period] in [window]; the latest month when it is not a plain month (or outside the window). */
internal fun periodIndex(period: TimePeriod, window: List<YearMonth>, today: LocalDate): Int {
    val month = period.month ?: return window.lastIndex
    val target = YearMonth.of(period.year ?: today.year, month.monthValue)
    return window.indexOf(target).takeIf { it >= 0 } ?: window.lastIndex
}

internal fun YearMonth.toTimePeriod(): TimePeriod =
    TimePeriod(month = Month.fromMonthValue(monthValue), year = year)

/** Pure: the drawer's choices as a filter. A dimension with everything selected becomes "all" (empty set). */
internal fun buildListFilter(
    typeIndex: Int,
    accountIds: Set<UUID>,
    allAccountIds: Set<UUID>,
    categoryIds: Set<UUID>,
    allCategoryIds: Set<UUID>,
): TransactionListFilter = TransactionListFilter(
    types = TypeOrder.getOrNull(typeIndex)?.let { setOf(it) } ?: emptySet(),
    accountIds = if (accountIds == allAccountIds) emptySet() else accountIds,
    categoryIds = if (categoryIds == allCategoryIds) emptySet() else categoryIds,
)

/**
 * Slide-up Neo filter drawer for the account/category Transactions screen: `SegmentedPill` for the type,
 * latching keycaps for accounts / cards and categories, and (when the screen shows a month) a month
 * `VernierScrubber`: drag the ruler, every month passing under the needle ticks (and clicks), release to snap.
 * Type/account/category narrow the loaded list locally; the month is a real period change ([onApply]'s second
 * argument, `null` when the scrubber was not moved).
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
fun TransactionsFilterDrawer(
    visible: Boolean,
    filter: TransactionListFilter,
    accounts: List<Account>,
    categories: List<Category>,
    period: TimePeriod,
    canPickPeriod: Boolean,
    onApply: (TransactionListFilter, TimePeriod?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.zIndex(DrawerZ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Neo.colors.canvas.copy(alpha = ScrimAlpha))
                .clickable(onClick = onClose, indication = null, interactionSource = remember { MutableInteractionSource() }),
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(NeoMotion.sheet()) { it },
        exit = slideOutVertically(NeoMotion.sheet()) { it },
        modifier = modifier.zIndex(DrawerZ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            DrawerBody(filter, accounts, categories, period, canPickPeriod, onApply)
        }
    }
}

@Suppress("LongMethod", "LongParameterList")
@Composable
private fun DrawerBody(
    filter: TransactionListFilter,
    accounts: List<Account>,
    categories: List<Category>,
    period: TimePeriod,
    canPickPeriod: Boolean,
    onApply: (TransactionListFilter, TimePeriod?) -> Unit,
) {
    val colors = Neo.colors
    val today = remember { LocalDate.now() }
    val window = remember(today) { monthWindow(today) }
    val startIndex = remember(period) { periodIndex(period, window, today) }
    val allAccountIds = remember(accounts) { accounts.map { it.id }.toSet() }
    val allCategoryIds = remember(categories) { categories.map { it.id.value }.toSet() }

    var typeIndex by remember(filter) { mutableIntStateOf(TypeOrder.indexOf(filter.types.singleOrNull()).coerceAtLeast(0)) }
    var accountIds by remember(filter, accounts) {
        mutableStateOf(filter.accountIds.ifEmpty { allAccountIds })
    }
    var categoryIds by remember(filter, categories) {
        mutableStateOf(filter.categoryIds.ifEmpty { allCategoryIds })
    }
    var position by remember(startIndex) { mutableFloatStateOf(startIndex.toFloat()) }
    val monthIndex = position.roundToInt().coerceIn(window.indices)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(NeoShapes.Hero)
            .background(colors.surface, NeoShapes.Hero)
            .border(NeoStroke.Hairline, colors.hairlineStrong, NeoShapes.Hero)
            .navigationBarsPadding()
            .heightIn(max = DrawerMaxHeight)
            .verticalScroll(rememberScrollState())
            .padding(NeoSpace.X5),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
    ) {
        Text(
            text = stringResource(R.string.filter),
            style = Neo.type.section.copy(color = colors.text),
        )

        if (canPickPeriod) {
            NeoLabel(stringResource(R.string.neo_filter_period))
            Text(
                text = window[monthIndex].let { "${it.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${it.year}" },
                style = Neo.type.bodyMedium.copy(color = colors.text),
            )
            VernierScrubber(
                position = position,
                count = window.size,
                onPositionChange = { position = it },
                spacing = WeekSpacing,
                minorTicks = WeekMinorTicks,
                label = { index ->
                    val month = window[index]
                    val short = month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    if (month.monthValue == 1) "$short ${month.year % CENTURY}" else short
                },
            )
        }

        NeoLabel(stringResource(R.string.neo_filter_type))
        SegmentedPill(
            options = persistentListOf(
                stringResource(R.string.neo_filter_all),
                stringResource(R.string.neo_filter_income),
                stringResource(R.string.neo_filter_expense),
                stringResource(R.string.neo_filter_transfers),
            ),
            selected = typeIndex,
            onSelect = { typeIndex = it },
        )

        if (accounts.size > 1) {
            NeoLabel(stringResource(R.string.neo_filter_accounts))
            KeycapMultiGrid(
                items = accounts.map { KeycapItem(id = it.id.toString(), label = it.name, glyph = it.name.take(1)) }
                    .toImmutableList(),
                selectedIds = accountIds.map { it.toString() }.toSet(),
                onToggle = { key ->
                    val id = UUID.fromString(key)
                    accountIds = if (id in accountIds) accountIds - id else accountIds + id
                },
                columns = 3,
            )
        }

        if (categories.size > 1) {
            NeoLabel(stringResource(R.string.neo_filter_categories))
            KeycapMultiGrid(
                items = categories.map {
                    KeycapItem(id = it.id.value.toString(), label = it.name.value, glyph = it.name.value.take(1))
                }.toImmutableList(),
                selectedIds = categoryIds.map { it.toString() }.toSet(),
                onToggle = { key ->
                    val id = UUID.fromString(key)
                    categoryIds = if (id in categoryIds) categoryIds - id else categoryIds + id
                },
                columns = 3,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2), modifier = Modifier.fillMaxWidth()) {
            NeoButton(
                text = stringResource(R.string.clean_filter),
                primary = false,
                onClick = { onApply(TransactionListFilter(), null) },
                modifier = Modifier.weight(1f),
            )
            NeoButton(
                text = stringResource(R.string.neo_filter_apply),
                enabled = accountIds.isNotEmpty() && categoryIds.isNotEmpty(),
                onClick = {
                    onApply(
                        buildListFilter(typeIndex, accountIds, allAccountIds, categoryIds, allCategoryIds),
                        if (canPickPeriod && monthIndex != startIndex) window[monthIndex].toTimePeriod() else null,
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private const val MonthWindowSize = 24
private const val CENTURY = 100
private const val DrawerZ = 2500f
private const val ScrimAlpha = 0.6f
private val DrawerMaxHeight = 640.dp
