package com.ivy.loans.people

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.data.model.LoanType
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.PeopleScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.openDockTab
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.DockTab
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoEmptyState
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.PillDock
import com.ivy.ui.neo.components.RockerSwitch
import com.ivy.ui.neo.components.SlideToSettle
import com.ivy.ui.neo.components.StepAmount
import com.ivy.ui.neo.neoHeading
import com.ivy.ui.privacy.maskedIfPrivate
import java.math.BigDecimal
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun PeopleScreen(
    @Suppress("UNUSED_PARAMETER") screen: PeopleScreen,
    modifier: Modifier = Modifier,
) {
    val viewModel: PeopleViewModel = viewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    Box(modifier.fillMaxSize()) {
        PeopleUi(
            state = state,
            onEvent = viewModel::onEvent,
            onOpenLoan = { nav.navigateTo(LoanDetailsScreen(loanId = it)) },
        )
        PillDock(
            selected = DockTab.PEOPLE,
            onSelect = { nav.openDockTab(it) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * Bento summary (owed to you / you owe / net with a 12-dot ratio), the "show settled" rocker and one expandable
 * card per person with totals, a 24-dot repaid bar, itemized history and a slide-to-settle latch.
 */
@Composable
fun PeopleUi(
    state: PeopleState,
    onEvent: (PeopleEvent) -> Unit,
    onOpenLoan: (UUID) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = NeoSpace.Screen, end = NeoSpace.Screen, bottom = DockClearance),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X3),
    ) {
        item { NeoTopBar(title = stringResource(R.string.people_title)) }
        item { Bento(state) }

        if (state.settledCount > 0) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.people_show_settled, state.settledCount),
                        style = Neo.type.bodyMedium.copy(color = Neo.colors.text),
                    )
                    RockerSwitch(
                        checked = state.showSettled,
                        onCheckedChange = { onEvent(PeopleEvent.ToggleShowSettled) },
                    )
                }
            }
        }

        if (!state.loading && state.people.isEmpty()) {
            item {
                NeoEmptyState(
                    title = stringResource(R.string.people_title),
                    text = if (state.totalPeople == 0) {
                        stringResource(R.string.people_empty)
                    } else {
                        stringResource(R.string.people_all_settled)
                    },
                )
            }
        }

        items(state.people, key = { it.key }) { person ->
            if (state.justSettled?.key == person.key) {
                AllSquareCard(name = person.name, onUndo = { onEvent(PeopleEvent.UndoSettle) })
            } else {
                PersonCard(
                    person = person,
                    prefix = state.currencyPrefix,
                    onEvent = onEvent,
                    onOpenLoan = onOpenLoan,
                )
            }
        }
    }
}

@Composable
private fun Bento(state: PeopleState) {
    val colors = Neo.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3),
    ) {
        // tall dark hero
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(NeoShapes.Hero)
                .background(colors.hero, NeoShapes.Hero)
                .border(NeoStroke.Hairline, colors.onDarkHairline, NeoShapes.Hero)
                .padding(NeoSpace.X5),
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X3),
        ) {
            NeoLabel(stringResource(R.string.people_owed_to_you), color = colors.onDarkMuted)
            StepAmount(
                amount = state.owedToYouAmount,
                size = Neo.type.title.fontSize,
                color = colors.onDarkInflow,
                decimalsColor = colors.onDarkMuted,
                prefix = state.currencyPrefix,
            )
            Spacer(Modifier.weight(1f))
            RatioDots(owed = state.owedToYouAmount, owe = state.youOweAmount)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X3),
        ) {
            SmallTile(stringResource(R.string.people_you_owe), state.youOweAmount, state.currencyPrefix, colors.outflow)
            SmallTile(
                label = stringResource(R.string.people_net),
                amount = state.netAmount,
                prefix = state.currencyPrefix,
                color = if (state.netAmount.signum() < 0) colors.outflow else colors.inflow,
                signed = true,
            )
        }
    }
}

/** 12 dots: the share of open money that is owed to you (inflow) vs owed by you (outflow). */
@Composable
private fun RatioDots(owed: BigDecimal, owe: BigDecimal) {
    val total = owed + owe
    val lit = if (total.signum() == 0) 0 else (owed.toFloat() / total.toFloat() * RatioDotCount).roundToInt()
    val colors = Neo.colors
    val description = stringResource(R.string.people_ratio, lit)
    Canvas(
        Modifier
            .size(width = RatioDotStep * RatioDotCount, height = RatioDot)
            .semantics { contentDescription = description }
    ) {
        val dot = RatioDot.toPx()
        val step = RatioDotStep.toPx()
        repeat(RatioDotCount) { i ->
            val color = when {
                total.signum() == 0 -> colors.dotOff
                i < lit -> colors.onDarkInflow
                else -> colors.onDarkOutflow
            }
            drawCircle(color, dot / 2, Offset(i * step + dot / 2, dot / 2))
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun SmallTile(
    label: String,
    amount: BigDecimal,
    prefix: String,
    color: Color,
    modifier: Modifier = Modifier,
    signed: Boolean = false,
) {
    NeoCard(modifier = modifier, contentPadding = NeoSpace.X4) {
        NeoLabel(label)
        StepAmount(amount = amount, size = Neo.type.section.fontSize, color = color, prefix = prefix, signed = signed)
    }
}

@Suppress("LongMethod")
@Composable
private fun PersonCard(
    person: PersonUi,
    prefix: String,
    onEvent: (PeopleEvent) -> Unit,
    onOpenLoan: (UUID) -> Unit,
) {
    val colors = Neo.colors
    val statusColor = when (person.status) {
        PersonStatus.OWES_YOU -> colors.inflow
        PersonStatus.YOU_OWE -> colors.outflow
        PersonStatus.SETTLED -> colors.muted
    }
    NeoCard(
        modifier = Modifier.animateContentSize(),
        borderColor = if (person.expanded) colors.hairlineStrong else colors.hairline,
        contentPadding = NeoSpace.X4,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = NeoStroke.MinTouch)
                .clip(NeoShapes.Row)
                .clickable(
                    role = Role.Button,
                    onClick = hapticOnClick(HapticKind.CLICK) {
                        onEvent(PeopleEvent.TogglePerson(person.key))
                    }
                )
                .semantics { stateDescription = if (person.expanded) "expanded" else "collapsed" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3),
        ) {
            Box(
                modifier = Modifier
                    .size(AvatarSize)
                    .background(colors.surface2, CircleShape)
                    .border(NeoStroke.Hairline, colors.hairline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(person.name.take(1).uppercase(), style = Neo.type.bodyMedium.copy(color = colors.text))
            }
            Column(Modifier.weight(1f)) {
                Text(person.name, style = Neo.type.bodyMedium.copy(color = colors.text), maxLines = 1)
                Text(
                    text = when (person.status) {
                        PersonStatus.OWES_YOU -> stringResource(R.string.people_lend)
                        PersonStatus.YOU_OWE -> stringResource(R.string.people_borrow)
                        PersonStatus.SETTLED -> stringResource(R.string.people_settled)
                    },
                    style = Neo.type.caption.copy(color = statusColor),
                )
            }
            if (person.status != PersonStatus.SETTLED) {
                StepAmount(amount = person.netAmount, color = statusColor, prefix = prefix)
            }
        }

        if (person.expanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
                StatCell(stringResource(R.string.people_total), person.total, prefix, Modifier.weight(1f))
                StatCell(stringResource(R.string.people_paid), person.paid, prefix, Modifier.weight(1f))
                StatCell(stringResource(R.string.people_remaining), person.remaining, prefix, Modifier.weight(1f))
            }
            NeoLabel(stringResource(R.string.people_repaid))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)
            ) {
                DotMatrixBar(fraction = person.repaidFraction, columns = RepaidDots, rows = 1)
                Text(
                    text = "${(person.repaidFraction * PercentFactor).roundToInt()}%",
                    style = Neo.type.dotNumeral.copy(color = colors.text),
                )
            }
            person.loans.forEach { loan -> LoanHistory(loan, onOpenLoan) }
            if (person.status != PersonStatus.SETTLED) {
                SlideToSettle(
                    label = stringResource(
                        R.string.people_slide_settle,
                        maskedIfPrivate(prefix + NeoMath.splitAmount(person.netAmount).whole),
                        person.name,
                    ),
                    onSettle = { onEvent(PeopleEvent.SettlePerson(person.key)) },
                )
            }
        }
    }
}

@Composable
private fun StatCell(label: String, amount: BigDecimal, prefix: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Neo.colors.surface2, NeoShapes.Field)
            .border(NeoStroke.Hairline, Neo.colors.hairline, NeoShapes.Field)
            .padding(NeoSpace.X3),
    ) {
        NeoLabel(label)
        StepAmount(amount = amount, prefix = prefix)
    }
}

@Composable
private fun LoanHistory(loan: PersonLoanUi, onOpenLoan: (UUID) -> Unit) {
    val colors = Neo.colors
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NeoLabel(
                text = listOfNotNull(
                    stringResource(if (loan.type == LoanType.LEND) R.string.people_lend else R.string.people_borrow),
                    loan.note,
                ).joinToString(" · "),
                modifier = Modifier.weight(1f),
            )
            NeoChipButton(text = stringResource(R.string.people_open_loan_short), onClick = { onOpenLoan(loan.loanId) })
        }
        loan.history.forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = NeoSpace.X1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = entry.note ?: entry.dateTime,
                        style = Neo.type.body.copy(color = colors.text),
                        maxLines = 1,
                    )
                    Text(
                        text = if (entry.isInterest) {
                            "${entry.dateTime} · ${stringResource(R.string.people_interest)}"
                        } else {
                            entry.dateTime
                        },
                        style = Neo.type.caption.copy(color = colors.muted),
                    )
                }
                Text(
                    text = (if (entry.isIncrease) "+" else "−") + maskedIfPrivate(entry.amount),
                    style = Neo.type.bodyMedium.copy(color = if (entry.isIncrease) colors.text else colors.muted),
                )
            }
        }
    }
}

@Composable
private fun AllSquareCard(name: String, onUndo: () -> Unit) {
    NeoCard(borderColor = Neo.colors.hairlineStrong) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = neoHeading(stringResource(R.string.people_all_square, name)),
                    style = Neo.type.section.copy(color = Neo.colors.text),
                )
                Text(
                    text = stringResource(R.string.people_all_square_hint),
                    style = Neo.type.caption.copy(color = Neo.colors.muted),
                )
            }
            NeoChipButton(text = stringResource(R.string.people_undo), onClick = onUndo, haptic = HapticKind.WARNING)
        }
    }
}

private val DockClearance = 140.dp
private val AvatarSize = 40.dp
private val RatioDot = 8.dp
private val RatioDotStep = 12.dp
private const val RatioDotCount = 12
private const val RepaidDots = 24
private const val PercentFactor = 100
