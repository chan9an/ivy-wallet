package com.ivy.reports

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ivy.base.model.IntervalType
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.legacy.data.model.LastNTimeRange
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** One date-range chip: "last [n] [unit]". */
private data class PeriodChip(val label: Int, val n: Int, val unit: IntervalType)

private val PeriodChips = listOf(
    PeriodChip(R.string.neo_filter_30d, 30, IntervalType.DAY),
    PeriodChip(R.string.neo_filter_3m, 3, IntervalType.MONTH),
    PeriodChip(R.string.neo_filter_6m, 6, IntervalType.MONTH),
    PeriodChip(R.string.neo_filter_1y, 1, IntervalType.YEAR),
)

/**
 * Slide-up Neo filter drawer for Reports: a [SegmentedPill] for the transaction type, latching keycaps for
 * accounts / cards and categories, and tactile date-range chips. Apply writes one [ReportFilter] (everything the
 * drawer doesn't touch - amounts, keywords, tags - is kept); Advanced opens the full legacy filter screen.
 * Must be placed in a `Box`; it covers the box while [visible].
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
fun NeoFilterDrawer(
    visible: Boolean,
    filter: ReportFilter?,
    allAccounts: List<Account>,
    categories: List<Category>,
    onApply: (ReportFilter) -> Unit,
    onAdvanced: () -> Unit,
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
            DrawerBody(filter, allAccounts, categories, onApply, onAdvanced, onClose)
        }
    }
}

@Suppress("LongMethod", "LongParameterList")
@Composable
private fun DrawerBody(
    filter: ReportFilter?,
    allAccounts: List<Account>,
    categories: List<Category>,
    onApply: (ReportFilter) -> Unit,
    onAdvanced: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = Neo.colors
    var typeIndex by remember(filter) { mutableIntStateOf(typeIndexOf(filter)) }
    var accountIds by remember(filter, allAccounts) {
        mutableStateOf((filter?.accounts ?: allAccounts).map { it.id.toString() }.toSet())
    }
    var categoryIds by remember(filter, categories) {
        mutableStateOf((filter?.categories ?: categories).map { it.id.value.toString() }.toSet())
    }
    var periodIndex by remember(filter) { mutableIntStateOf(periodIndexOf(filter)) }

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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.filter),
                style = Neo.type.section.copy(color = colors.text),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.neo_filter_advanced),
                style = Neo.type.label.copy(color = colors.signalInk),
                modifier = Modifier
                    .clip(NeoShapes.Pill)
                    .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK, onAdvanced))
                    .padding(NeoSpace.X3),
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

        NeoLabel(stringResource(R.string.neo_filter_period))
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2), modifier = Modifier.fillMaxWidth()) {
            PeriodChips.forEachIndexed { index, chip ->
                PeriodKey(
                    text = stringResource(chip.label),
                    selected = index == periodIndex,
                    onClick = { periodIndex = index },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        NeoLabel(stringResource(R.string.neo_filter_accounts))
        KeycapMultiGrid(
            items = allAccounts.map { KeycapItem(id = it.id.toString(), label = it.name, glyph = it.name.take(1)) }
                .toImmutableList(),
            selectedIds = accountIds,
            onToggle = { accountIds = accountIds.toggled(it) },
            columns = 3,
        )

        NeoLabel(stringResource(R.string.neo_filter_categories))
        KeycapMultiGrid(
            items = categories.map {
                KeycapItem(id = it.id.value.toString(), label = it.name.value, glyph = it.name.value.take(1))
            }.toImmutableList(),
            selectedIds = categoryIds,
            onToggle = { categoryIds = categoryIds.toggled(it) },
            columns = 3,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2), modifier = Modifier.fillMaxWidth()) {
            NeoButton(
                text = stringResource(R.string.neo_cancel),
                primary = false,
                onClick = onClose,
                modifier = Modifier.weight(1f),
            )
            NeoButton(
                text = stringResource(R.string.neo_filter_apply),
                enabled = accountIds.isNotEmpty() && categoryIds.isNotEmpty(),
                onClick = {
                    onApply(
                        buildFilter(
                            base = filter,
                            typeIndex = typeIndex,
                            periodIndex = periodIndex,
                            accounts = allAccounts.filter { it.id.toString() in accountIds },
                            categories = categories.filter { it.id.value.toString() in categoryIds },
                        )
                    )
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PeriodKey(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = Neo.colors
    Box(
        modifier = modifier
            .heightIn(min = NeoStroke.MinTouch)
            .clip(NeoShapes.Field)
            .background(if (selected) colors.surface2 else colors.field, NeoShapes.Field)
            .border(NeoStroke.Hairline, if (selected) colors.signal else colors.hairline, NeoShapes.Field)
            .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.TICK, onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = Neo.type.label.copy(color = colors.text))
    }
}

private fun Set<String>.toggled(id: String): Set<String> = if (id in this) this - id else this + id

private val TypeOrder = listOf(
    null,
    TransactionType.INCOME,
    TransactionType.EXPENSE,
    TransactionType.TRANSFER,
)

private fun typeIndexOf(filter: ReportFilter?): Int {
    val types = filter?.trnTypes.orEmpty()
    return if (types.size == 1) TypeOrder.indexOf(types.first()).coerceAtLeast(0) else 0
}

private fun periodIndexOf(filter: ReportFilter?): Int {
    val range = filter?.period?.lastNRange ?: return 1
    return PeriodChips.indexOfFirst { it.n == range.periodN && it.unit == range.periodType }.takeIf { it >= 0 } ?: 1
}

/** Pure: the drawer's choices on top of the current filter (or a fresh one). Internal for tests. */
internal fun buildFilter(
    base: ReportFilter?,
    typeIndex: Int,
    periodIndex: Int,
    accounts: List<Account>,
    categories: List<Category>,
): ReportFilter {
    val types = TypeOrder.getOrNull(typeIndex)?.let { listOf(it) }
        ?: listOf(TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.TRANSFER)
    val chip = PeriodChips[periodIndex.coerceIn(PeriodChips.indices)]
    val period = TimePeriod(lastNRange = LastNTimeRange(periodN = chip.n, periodType = chip.unit))
    val start = base ?: ReportFilter.emptyFilter(baseCurrency = "")
    return start.copy(trnTypes = types, period = period, accounts = accounts, categories = categories)
}

private const val DrawerZ = 2500f
private const val ScrimAlpha = 0.6f
private val DrawerMaxHeight = 620.dp
