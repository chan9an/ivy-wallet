package com.ivy.creditcards.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.creditcards.edit.AccountOptionUi
import com.ivy.creditcards.rememberNotificationPermission
import com.ivy.data.model.CreditCardId
import com.ivy.domain.usecase.creditcard.BillPaymentError
import com.ivy.navigation.CreditCardsScreen
import com.ivy.navigation.EditCreditCardScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.openDockTab
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.components.AnalogDialSelector
import com.ivy.ui.neo.components.CardDeck
import com.ivy.ui.neo.components.DialMode
import com.ivy.ui.neo.components.DockTab
import com.ivy.ui.neo.components.DotMatrixBar
import com.ivy.ui.neo.components.DuePill
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoEmptyState
import com.ivy.ui.neo.components.NeoIconButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoSelectField
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.PillDock
import com.ivy.ui.neo.components.RockerSwitch
import com.ivy.ui.neo.components.SegmentedPill
import com.ivy.ui.neo.components.SlideToSettle
import com.ivy.ui.neo.components.StepAmount
import com.ivy.ui.neo.neoHeading
import com.ivy.ui.privacy.maskedIfPrivate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import kotlin.math.roundToInt

@Composable
fun CreditCardsScreen(
    screen: CreditCardsScreen,
    modifier: Modifier = Modifier,
) {
    val viewModel: CreditCardsViewModel = viewModel()
    SideEffect { if (screen.focusCardId != null) viewModel.focusCardId = screen.focusCardId }
    val state = viewModel.uiState()
    val nav = navigation()
    Box(modifier.fillMaxSize()) {
        CreditCardsUi(
            state = state,
            onEvent = viewModel::onEvent,
            onAddCard = { nav.navigateTo(EditCreditCardScreen(cardId = null)) },
            onEditCard = { nav.navigateTo(EditCreditCardScreen(cardId = it)) },
            notificationsAllowed = rememberNotificationPermission(
                enabled = state.selected?.let { it.remindersEnabled || it.nudgeEnabled } == true
            ),
        )
        PillDock(
            selected = DockTab.CARDS,
            onSelect = { nav.openDockTab(it) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** Deck, statement, guardrail (cap / due-day dial), reminder rockers and slide-to-pay for the selected card. */
@Composable
fun CreditCardsUi(
    state: CreditCardsState,
    onEvent: (CreditCardsEvent) -> Unit,
    onAddCard: () -> Unit,
    onEditCard: (CreditCardId) -> Unit,
    modifier: Modifier = Modifier,
    notificationsAllowed: Boolean = true,
) {
    val selected = state.selected
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = NeoSpace.Screen, end = NeoSpace.Screen, bottom = DockClearance),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
    ) {
        item {
            NeoTopBar(title = stringResource(R.string.cards_title)) {
                NeoIconButton(
                    contentDescription = stringResource(R.string.cards_add),
                    onClick = onAddCard,
                    glyph = "+",
                )
            }
        }
        if (!state.loading && selected == null) {
            item {
                NeoEmptyState(
                    title = stringResource(R.string.credit_cards_empty_title),
                    text = stringResource(R.string.credit_cards_empty),
                )
            }
            item {
                NeoButton(stringResource(R.string.cards_add), onClick = onAddCard, modifier = Modifier.fillMaxWidth())
            }
        }
        if (selected != null) {
            item {
                CardDeck(
                    cards = state.deck,
                    selected = state.selectedIndex,
                    onSelect = { onEvent(CreditCardsEvent.SelectCard(it)) },
                )
            }
            item { StatementCard(selected, onEdit = { onEditCard(selected.id) }) }
            item { GuardrailCard(selected, state.guardrailTab, onEvent) }
            item { SettingsCard(selected, notificationsAllowed, onEvent) }
            item { PaySection(state, selected, onEvent) }
        }
    }
}

@Composable
private fun StatementCard(card: SelectedCardUi, onEdit: () -> Unit) {
    val colors = Neo.colors
    NeoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NeoLabel(stringResource(R.string.cards_statement, card.dueDate), modifier = Modifier.weight(1f))
            NeoChipButton(text = stringResource(R.string.cards_edit), onClick = onEdit)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                StepAmount(amount = card.billed, size = Neo.type.title.fontSize, prefix = card.currencyPrefix)
                Text(
                    text = stringResource(
                        R.string.cards_min_due,
                        maskedIfPrivate(card.currencyPrefix + whole(card.minDue))
                    ),
                    style = Neo.type.caption.copy(color = colors.muted),
                )
            }
            if (card.isOverdue) {
                NeoLabel(stringResource(R.string.credit_card_overdue), color = colors.outflow)
            } else {
                DuePill(days = card.daysUntilDue.toInt())
            }
        }
        card.limitFraction?.let { fraction ->
            NeoLabel(stringResource(R.string.cards_utilization))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)
            ) {
                DotMatrixBar(fraction = fraction, columns = UtilizationColumns, rows = 2, dot = UtilDot, gap = UtilGap)
                Text(
                    text = "${(fraction * Percent).roundToInt()}%",
                    style = Neo.type.dotNumeral.copy(color = colors.text),
                )
            }
        }
        Text(
            text = stringResource(
                R.string.cards_outstanding_line,
                maskedIfPrivate(card.currencyPrefix + whole(card.outstanding)),
                maskedIfPrivate(card.currencyPrefix + whole(card.unbilled)),
                maskedIfPrivate(card.currencyPrefix + whole(card.available)),
            ),
            style = Neo.type.caption.copy(color = colors.muted),
        )
        card.statementToUpdate?.let {
            Text(
                text = stringResource(R.string.credit_card_update_statement, it),
                style = Neo.type.caption.copy(color = colors.signalInk),
            )
        }
    }
}

@Composable
private fun GuardrailCard(card: SelectedCardUi, tab: Int, onEvent: (CreditCardsEvent) -> Unit) {
    NeoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = neoHeading(stringResource(R.string.cards_guardrail)),
                style = Neo.type.section.copy(color = Neo.colors.text),
                modifier = Modifier.weight(1f),
            )
            SegmentedPill(
                options = persistentListOf(
                    stringResource(R.string.cards_tab_cap),
                    stringResource(R.string.cards_tab_due),
                    stringResource(R.string.cards_tab_statement),
                ),
                selected = tab,
                onSelect = { onEvent(CreditCardsEvent.SelectGuardrailTab(it)) },
                modifier = Modifier.padding(start = NeoSpace.X3).fillMaxWidth(SegmentWidthFraction),
            )
        }
        if (tab == 0) {
            AnalogDialSelector(
                value = card.cap,
                onValueChange = { onEvent(CreditCardsEvent.SetCap(it)) },
                range = card.capRange,
                step = card.capStep,
                mode = DialMode.CAP,
                spent = card.cycleSpend.toInt(),
                currencyPrefix = card.currencyPrefix,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        } else if (tab == 2) {
            AnalogDialSelector(
                value = card.statementDay,
                onValueChange = { onEvent(CreditCardsEvent.SetStatementDay(it)) },
                range = 1..DaysInMonth,
                step = 1,
                mode = DialMode.DUE_DAY,
                caption = stringResource(R.string.cards_statement_closes, card.statementDateLabel),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        } else {
            AnalogDialSelector(
                value = card.dueDay,
                onValueChange = { onEvent(CreditCardsEvent.SetDueDay(it)) },
                range = 1..DaysInMonth,
                step = 1,
                mode = DialMode.DUE_DAY,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
            StatCell(stringResource(R.string.cards_spent), card.cycleSpend, card.currencyPrefix, Modifier.weight(1f))
            StatCell(
                label = stringResource(if (card.capLeft.signum() < 0) R.string.cards_over else R.string.cards_left),
                amount = card.capLeft.abs(),
                prefix = card.currencyPrefix,
                modifier = Modifier.weight(1f),
                color = if (card.capLeft.signum() < 0) Neo.colors.outflow else Neo.colors.text,
            )
            StatCell(stringResource(R.string.cards_per_day), card.perDay, card.currencyPrefix, Modifier.weight(1f))
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun StatCell(
    label: String,
    amount: BigDecimal,
    prefix: String,
    modifier: Modifier = Modifier,
    color: Color = Neo.colors.text,
) {
    Column(
        modifier = modifier
            .background(Neo.colors.surface2, NeoShapes.Field)
            .padding(NeoSpace.X3),
    ) {
        NeoLabel(label)
        StepAmount(amount = amount, prefix = prefix, color = color, size = Neo.type.caption.fontSize * CellScale)
    }
}

@Composable
private fun SettingsCard(card: SelectedCardUi, notificationsAllowed: Boolean, onEvent: (CreditCardsEvent) -> Unit) {
    NeoCard {
        RockerRow(
            title = stringResource(R.string.cards_reminders),
            hint = if (card.remindDaysBefore == 0) {
                stringResource(R.string.cards_reminders_hint_same_day)
            } else {
                stringResource(R.string.cards_reminders_hint, card.remindDaysBefore)
            },
            checked = card.remindersEnabled,
            onChange = { onEvent(CreditCardsEvent.SetReminders(it)) },
        )
        RockerRow(
            title = stringResource(R.string.cards_nudge),
            hint = stringResource(R.string.cards_nudge_hint, card.nudgePercent),
            checked = card.nudgeEnabled,
            onChange = { onEvent(CreditCardsEvent.SetCapNudge(it)) },
        )
        if ((card.remindersEnabled || card.nudgeEnabled) && !notificationsAllowed) {
            Text(
                text = stringResource(R.string.credit_card_notifications_denied),
                style = Neo.type.caption.copy(color = Neo.colors.signalInk),
            )
        }
    }
}

@Composable
private fun RockerRow(title: String, hint: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Neo.type.bodyMedium.copy(color = Neo.colors.text))
            Text(hint, style = Neo.type.caption.copy(color = Neo.colors.muted))
        }
        RockerSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PaySection(state: CreditCardsState, card: SelectedCardUi, onEvent: (CreditCardsEvent) -> Unit) {
    val colors = Neo.colors
    val paid = state.lastPayment
    if (paid != null) {
        NeoCard(borderColor = colors.hairlineStrong) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = neoHeading(
                            stringResource(R.string.cards_paid, maskedIfPrivate(card.currencyPrefix + whole(paid)))
                        ),
                        style = Neo.type.section.copy(color = colors.text),
                    )
                    Text(
                        text = stringResource(
                            if (card.isLinked) R.string.cards_paid_hint else R.string.cards_paid_hint_standalone
                        ),
                        style = Neo.type.caption.copy(color = colors.muted),
                    )
                }
                NeoChipButton(
                    text = stringResource(R.string.cards_undo),
                    onClick = { onEvent(CreditCardsEvent.UndoPayment) },
                    haptic = HapticKind.WARNING,
                )
            }
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
        if (card.isLinked && card.billed.signum() > 0) {
            NeoSelectField(
                label = stringResource(R.string.cards_pay_from),
                value = state.payFromOptions.firstOrNull { it.id == state.payFrom }?.let(::accountLabel).orEmpty(),
                options = state.payFromOptions.map(::accountLabel).toImmutableList(),
                onSelect = { label ->
                    state.payFromOptions.firstOrNull { accountLabel(it) == label }
                        ?.let { onEvent(CreditCardsEvent.SelectPayFrom(it.id)) }
                },
            )
        }
        SlideToSettle(
            label = if (card.billed.signum() > 0) {
                stringResource(R.string.cards_slide_pay, maskedIfPrivate(card.currencyPrefix + whole(card.billed)))
            } else {
                stringResource(R.string.cards_nothing_due)
            },
            onSettle = { onEvent(CreditCardsEvent.PayBill) },
            enabled = card.billed.signum() > 0 && (!card.isLinked || state.payFrom != null),
        )
        state.payError?.let { error ->
            Text(
                text = stringResource(
                    when (error) {
                        BillPaymentError.NO_SOURCE_ACCOUNT -> R.string.cards_error_no_source
                        BillPaymentError.SAME_ACCOUNT -> R.string.cards_error_same_account
                        BillPaymentError.CURRENCY_MISMATCH -> R.string.cards_error_currency
                        BillPaymentError.NOTHING_DUE,
                        BillPaymentError.CARD_NOT_FOUND -> R.string.cards_error_nothing_due
                    }
                ),
                style = Neo.type.caption.copy(color = colors.outflow),
            )
        }
    }
}

private fun accountLabel(account: AccountOptionUi): String = "${account.name} · ${account.currency}"

private fun whole(amount: BigDecimal): String = NeoMath.splitAmount(amount, decimals = 0).whole

private val DockClearance = 140.dp
private val UtilDot = 6.dp
private val UtilGap = 3.dp
private const val UtilizationColumns = 32
private const val Percent = 100
private const val DaysInMonth = 31
private const val SegmentWidthFraction = 0.6f
private const val CellScale = 1.15f
