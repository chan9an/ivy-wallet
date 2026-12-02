package com.ivy.creditcards.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.creditcards.rememberNotificationPermission
import com.ivy.domain.usecase.creditcard.CreditCardNetwork
import com.ivy.navigation.EditCreditCardScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.openDockTab
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoCardFace
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.AnalogDialSelector
import com.ivy.ui.neo.components.DialMode
import com.ivy.ui.neo.components.DockTab
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoMath
import com.ivy.ui.neo.components.NeoSelectField
import com.ivy.ui.neo.components.NeoTextField
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.RockerSwitch
import com.ivy.ui.neo.components.SegmentedPill
import com.ivy.ui.neo.neoHeading
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Composable
fun EditCreditCardScreen(
    screen: EditCreditCardScreen,
    modifier: Modifier = Modifier,
) {
    val viewModel: EditCreditCardViewModel = viewModel()
    LaunchedEffect(screen.cardId) { viewModel.start(screen.cardId) }
    val state = viewModel.uiState()
    val nav = navigation()
    LaunchedEffect(state.done) {
        // Back to wherever the editor was opened from; with nothing to go back to (deep link, process restore)
        // land on the Cards tab instead of an empty screen.
        if (state.done && !nav.back()) nav.openDockTab(DockTab.CARDS)
    }
    EditCreditCardUi(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        notificationsAllowed = rememberNotificationPermission(enabled = state.remindersEnabled),
        modifier = modifier,
    )
}

/** Neo-Hardware card editor: identity, account, limits + safe cap dial, billing cycle dial, reminders. */
@Suppress("LongMethod")
@Composable
fun EditCreditCardUi(
    state: EditCreditCardState,
    onEvent: (EditCreditCardEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    notificationsAllowed: Boolean = true,
) {
    val colors = Neo.colors
    var cycleTab by rememberSaveable { mutableIntStateOf(0) }
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .systemBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = NeoSpace.Screen, vertical = NeoSpace.X2),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
    ) {
        item {
            NeoTopBar(
                title = stringResource(if (state.isNew) R.string.credit_card_new else R.string.credit_card_edit),
                onBack = onBack,
            )
        }

        item {
            NeoCard {
                SectionTitle(stringResource(R.string.credit_card_section_card))
                Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
                    NeoTextField(
                        label = stringResource(R.string.credit_card_name),
                        value = state.name,
                        onValueChange = { onEvent(EditCreditCardEvent.NameChanged(it)) },
                        isError = EditCreditCardError.NAME in state.errors,
                        modifier = Modifier.weight(2f),
                    )
                    NeoTextField(
                        label = stringResource(R.string.credit_card_last_digits),
                        value = state.lastDigits,
                        onValueChange = { onEvent(EditCreditCardEvent.LastDigitsChanged(it)) },
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (EditCreditCardError.NAME in state.errors) {
                    ErrorText(stringResource(R.string.credit_card_error_name))
                }
                NeoLabel(stringResource(R.string.credit_card_network))
                val networks = CreditCardNetwork.entries.filter { it != CreditCardNetwork.OTHER }
                SegmentedPill(
                    options = networks.map { it.displayName }.toImmutableList(),
                    selected = networks.indexOf(state.network).coerceAtLeast(0),
                    onSelect = { onEvent(EditCreditCardEvent.NetworkChanged(networks[it])) },
                    modifier = Modifier.fillMaxWidth(),
                )
                NeoLabel(stringResource(R.string.credit_card_face))
                FacePicker(selected = state.face, onSelect = { onEvent(EditCreditCardEvent.FaceChanged(it)) })
            }
        }

        item {
            NeoCard {
                val standalone = stringResource(R.string.credit_card_standalone)
                NeoSelectField(
                    label = stringResource(R.string.credit_card_linked_account),
                    value = state.accounts.firstOrNull { it.id == state.accountId }?.let { accountLabel(it) }.orEmpty(),
                    options = state.accounts.map(::accountLabel).toImmutableList(),
                    noneLabel = standalone,
                    onSelect = { label ->
                        onEvent(
                            EditCreditCardEvent.AccountChanged(
                                state.accounts.firstOrNull { accountLabel(it) == label }?.id
                            )
                        )
                    },
                )
                Text(
                    text = stringResource(R.string.credit_card_linked_account_hint),
                    style = Neo.type.caption.copy(color = colors.muted),
                )
            }
        }

        item {
            NeoCard {
                SectionTitle(stringResource(R.string.credit_card_section_limits))
                NeoTextField(
                    label = stringResource(R.string.credit_card_limit) + currencySuffix(state.currency),
                    value = state.limitText,
                    onValueChange = { onEvent(EditCreditCardEvent.LimitChanged(it)) },
                    keyboardType = KeyboardType.Decimal,
                    isError = EditCreditCardError.LIMIT in state.errors,
                )
                if (EditCreditCardError.LIMIT in state.errors) {
                    ErrorText(
                        stringResource(R.string.credit_card_error_limit)
                    )
                }
                NeoTextField(
                    label = stringResource(R.string.credit_card_statement_balance) + currencySuffix(state.currency),
                    value = state.statementBalanceText,
                    onValueChange = { onEvent(EditCreditCardEvent.StatementBalanceChanged(it)) },
                    keyboardType = KeyboardType.Decimal,
                    isError = EditCreditCardError.STATEMENT_BALANCE in state.errors,
                )
                Text(
                    text = if (EditCreditCardError.STATEMENT_BALANCE in state.errors) {
                        stringResource(R.string.credit_card_error_amount)
                    } else {
                        stringResource(R.string.credit_card_statement_balance_hint, state.statementDateLabel)
                    },
                    style = Neo.type.caption.copy(
                        color = if (EditCreditCardError.STATEMENT_BALANCE in state.errors) {
                            colors.outflow
                        } else {
                            colors.muted
                        }
                    ),
                )
                RockerRow(
                    title = stringResource(R.string.credit_card_safe_cap),
                    hint = stringResource(R.string.credit_card_safe_cap_hint),
                    checked = state.capEnabled,
                    enabled = state.capMax > 0,
                    onChange = { onEvent(EditCreditCardEvent.CapEnabledChanged(it)) },
                )
                if (state.capEnabled && state.capMax > 0) {
                    AnalogDialSelector(
                        value = state.cap,
                        onValueChange = { onEvent(EditCreditCardEvent.CapChanged(it)) },
                        range = 0..state.capMax,
                        step = state.capStep,
                        mode = DialMode.CAP,
                        currencyPrefix = NeoMath.currencySymbol(state.currency),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }

        item {
            NeoCard {
                SectionTitle(stringResource(R.string.credit_card_section_cycle))
                val statementLabel = stringResource(R.string.credit_card_statement_day)
                val dueLabel = stringResource(R.string.credit_card_due_day)
                SegmentedPill(
                    options = persistentListOf(statementLabel, dueLabel),
                    selected = cycleTab,
                    onSelect = { cycleTab = it },
                    modifier = Modifier.fillMaxWidth(),
                )
                AnalogDialSelector(
                    value = if (cycleTab == 0) state.statementDay else state.dueDay,
                    onValueChange = {
                        onEvent(
                            if (cycleTab == 0) {
                                EditCreditCardEvent.StatementDayChanged(it)
                            } else {
                                EditCreditCardEvent.DueDayChanged(it)
                            }
                        )
                    },
                    range = 1..DaysInMonth,
                    step = 1,
                    mode = DialMode.DUE_DAY,
                    caption = if (cycleTab == 0) statementLabel else dueLabel,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }

        item {
            NeoCard {
                RockerRow(
                    title = stringResource(R.string.credit_card_reminders),
                    hint = stringResource(R.string.credit_card_reminders_description),
                    checked = state.remindersEnabled,
                    onChange = { onEvent(EditCreditCardEvent.RemindersChanged(it)) },
                )
                if (state.remindersEnabled) {
                    NeoLabel(stringResource(R.string.credit_card_remind_lead))
                    val sameDay = stringResource(R.string.credit_card_lead_same_day)
                    val labels = LeadOptions.map {
                        if (it == 0) {
                            sameDay
                        } else {
                            stringResource(
                                R.string.credit_card_lead_days,
                                it
                            )
                        }
                    }
                    SegmentedPill(
                        options = labels.toImmutableList(),
                        selected = LeadOptions.indexOf(state.remindDaysBefore).coerceAtLeast(0),
                        onSelect = { onEvent(EditCreditCardEvent.RemindDaysBeforeChanged(LeadOptions[it])) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!notificationsAllowed) {
                        Text(
                            text = stringResource(R.string.credit_card_notifications_denied),
                            style = Neo.type.caption.copy(color = colors.signalInk),
                        )
                    }
                }
            }
        }

        item {
            NeoButton(
                text = stringResource(R.string.credit_card_save),
                onClick = { onEvent(EditCreditCardEvent.Save) },
                enabled = !state.loading,
                height = PrimaryHeight,
                haptic = if (state.errors.isEmpty()) HapticKind.SUCCESS else HapticKind.WARNING,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!state.isNew) {
            item {
                NeoButton(
                    text = stringResource(R.string.credit_card_delete),
                    onClick = { onEvent(EditCreditCardEvent.ShowDeleteConfirm(true)) },
                    primary = false,
                    haptic = HapticKind.WARNING,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (state.showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { onEvent(EditCreditCardEvent.ShowDeleteConfirm(false)) },
            containerColor = colors.surface,
            text = { Text(stringResource(R.string.credit_card_delete_confirm), color = colors.text) },
            confirmButton = {
                TextButton(onClick = hapticOnClick(HapticKind.WARNING) { onEvent(EditCreditCardEvent.Delete) }) {
                    Text(stringResource(R.string.credit_card_delete), color = colors.outflow)
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(EditCreditCardEvent.ShowDeleteConfirm(false)) }) {
                    Text(stringResource(R.string.credit_card_cancel), color = colors.text)
                }
            },
        )
    }
}

/** Three small card-face swatches; the selected one gets a strong outline. */
@Composable
private fun FacePicker(selected: NeoCardFace, onSelect: (NeoCardFace) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3)) {
        NeoCardFace.entries.forEach { face ->
            val active = face == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(NeoShapes.Field)
                    .selectable(
                        selected = active,
                        role = Role.RadioButton,
                        onClick = hapticOnClick(HapticKind.TICK) { onSelect(face) }
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(NeoSpace.X1),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(CardAspect)
                        .background(Brush.linearGradient(face.stops), NeoShapes.Field)
                        .border(
                            width = if (active) SelectedBorder else NeoStroke.Hairline,
                            color = if (active) Neo.colors.signal else face.edge,
                            shape = NeoShapes.Field,
                        ),
                )
                Text(
                    text = stringResource(
                        when (face) {
                            NeoCardFace.OBSIDIAN -> R.string.credit_card_face_obsidian
                            NeoCardFace.TITANIUM -> R.string.credit_card_face_titanium
                            NeoCardFace.GRAPHITE -> R.string.credit_card_face_graphite
                        }
                    ),
                    style = Neo.type.caption.copy(color = if (active) Neo.colors.text else Neo.colors.muted),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = neoHeading(text), style = Neo.type.section.copy(color = Neo.colors.text))
}

@Composable
private fun ErrorText(text: String) {
    Text(text = text, style = Neo.type.caption.copy(color = Neo.colors.outflow))
}

@Composable
private fun RockerRow(
    title: String,
    hint: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = NeoSpace.X2)) {
            Text(title, style = Neo.type.bodyMedium.copy(color = Neo.colors.text))
            Text(hint, style = Neo.type.caption.copy(color = Neo.colors.muted))
        }
        RockerSwitch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

private fun accountLabel(account: AccountOptionUi): String =
    listOf(account.name, account.currency).filter { it.isNotBlank() }.joinToString(" · ")

private fun currencySuffix(currency: String): String = if (currency.isBlank()) "" else " ($currency)"

private val LeadOptions = listOf(0, 1, 3, 7)
private const val DaysInMonth = 31
private const val CardAspect = 350f / 220f
private val PrimaryHeight = 56.dp
private val SelectedBorder = 2.dp
