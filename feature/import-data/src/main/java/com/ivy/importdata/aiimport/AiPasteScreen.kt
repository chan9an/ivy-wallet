package com.ivy.importdata.aiimport

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.domain.usecase.aiimport.AiImportIssue
import com.ivy.domain.usecase.aiimport.AiTransactionType
import com.ivy.navigation.AiPasteScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.haptics.perform
import com.ivy.ui.neo.Neo
import com.ivy.ui.neo.NeoShapes
import com.ivy.ui.neo.NeoSpace
import com.ivy.ui.neo.NeoStroke
import com.ivy.ui.neo.components.BalanceChip
import com.ivy.ui.neo.components.NeoButton
import com.ivy.ui.neo.components.NeoCard
import com.ivy.ui.neo.components.NeoChipButton
import com.ivy.ui.neo.components.NeoLabel
import com.ivy.ui.neo.components.NeoSelectField
import com.ivy.ui.neo.components.NeoTextField
import com.ivy.ui.neo.components.NeoTopBar
import com.ivy.ui.neo.components.TypeBadge
import com.ivy.ui.neo.neoHeading
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val NEUTRAL_ACCOUNT_LABEL_TYPES = setOf(
    AiTransactionType.TRANSFER,
    AiTransactionType.INCOME,
    AiTransactionType.REPAYMENT,
)

@Composable
fun AiPasteScreen(@Suppress("UNUSED_PARAMETER") screen: AiPasteScreen) {
    val viewModel: AiPasteViewModel = viewModel()
    val state = viewModel.uiState()
    AiPasteUi(state = state, onEvent = viewModel::onEvent)
}

@Composable
fun AiPasteUi(
    state: AiPasteState,
    onEvent: (AiPasteEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nav = navigation()
    val clipboard = LocalClipboardManager.current
    val haptics = LocalAppHaptics.current

    // Every user event plays its haptic first (see [aiPasteHaptic]).
    val dispatch: (AiPasteEvent) -> Unit = remember(onEvent, haptics) {
        fun(event: AiPasteEvent) {
            haptics.perform(aiPasteHaptic(event))
            onEvent(event)
        }
    }

    // The ViewModel hands over the finished prompt, we put it on the clipboard and confirm.
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(state.prompt.textToCopy) {
        state.prompt.textToCopy?.let {
            clipboard.setText(AnnotatedString(it))
            currentOnEvent(AiPasteEvent.PromptCopied)
        }
    }
    // Validation problems feel like a warning, a finished save like a success.
    LaunchedEffect(state.parseError) { if (state.parseError != null) haptics.warning() }
    LaunchedEffect(state.saveError) { if (state.saveError != null) haptics.warning() }
    LaunchedEffect(state.step) { if (state.step == AiPasteStep.SAVED) haptics.success() }
    BackHandler(enabled = state.step == AiPasteStep.PREVIEW) { dispatch(AiPasteEvent.BackToInput) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Neo.colors.canvas)
            .systemBarsPadding()
            .imePadding()
    ) {
        when (state.step) {
            AiPasteStep.INPUT -> InputStep(
                state = state,
                onEvent = dispatch,
                onPasteFromClipboard = {
                    haptics.click()
                    clipboard.getText()?.text?.let { onEvent(AiPasteEvent.InputChanged(it)) }
                },
                onClose = {
                    haptics.click()
                    nav.back()
                },
            )

            AiPasteStep.PREVIEW -> PreviewStep(state = state, onEvent = dispatch)
            AiPasteStep.SAVED -> SavedStep(
                saved = state.saved,
                onBackHome = {
                    haptics.click()
                    nav.back()
                },
                onPasteAnother = { dispatch(AiPasteEvent.PasteAnother) },
            )
        }
    }
}

/**
 * The haptic for each user event: light ticks for choosing and adding, clicks for buttons,
 * a warning for deleting. Saving plays its success when the save actually finished.
 */
private fun aiPasteHaptic(event: AiPasteEvent): HapticKind? = when (event) {
    AiPasteEvent.CopyPrompt,
    AiPasteEvent.Parse,
    AiPasteEvent.Save,
    AiPasteEvent.BackToInput,
    AiPasteEvent.PasteAnother,
    AiPasteEvent.ResetCustomInstructions -> HapticKind.CLICK

    is AiPasteEvent.AddSplit,
    is AiPasteEvent.RemoveSplit -> HapticKind.TICK

    is AiPasteEvent.Edit -> when (event.field) {
        AiPasteEvent.Field.ACCOUNT,
        AiPasteEvent.Field.TO_ACCOUNT,
        AiPasteEvent.Field.CATEGORY -> HapticKind.TICK

        else -> null
    }

    is AiPasteEvent.DeleteCard -> HapticKind.WARNING

    is AiPasteEvent.InputChanged,
    AiPasteEvent.PromptCopied,
    is AiPasteEvent.CustomInstructionsChanged,
    is AiPasteEvent.EditSplit -> null
}

// region Step indicator
/** Which of the three steps is active: copy the prompt, paste the answer, review and save. */
private fun activeStep(state: AiPasteState): Int = when (state.step) {
    AiPasteStep.INPUT -> if (state.prompt.copied || state.input.isNotBlank()) StepPaste else StepCopy
    AiPasteStep.PREVIEW -> StepReview
    AiPasteStep.SAVED -> StepDone
}

@Composable
private fun StepIndicator(active: Int, modifier: Modifier = Modifier) {
    val labels = listOf(
        stringResource(R.string.ai_import_step_label_copy),
        stringResource(R.string.ai_import_step_label_paste),
        stringResource(R.string.ai_import_step_label_review),
    )
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
        labels.forEachIndexed { index, label ->
            val number = index + 1
            val current = number == active
            val done = number < active
            val colors = Neo.colors
            Row(
                modifier = Modifier
                    .weight(1f)
                    .background(if (current) colors.surface else colors.field, NeoShapes.Pill)
                    .border(NeoStroke.Hairline, if (current) colors.hairlineStrong else colors.hairline, NeoShapes.Pill)
                    .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X2),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
            ) {
                Text(
                    text = if (done) "✓" else number.toString(),
                    style = Neo.type.label.copy(color = if (current || done) colors.text else colors.muted),
                )
                NeoLabel(label, color = if (current) colors.text else colors.muted)
            }
        }
    }
}
// endregion

// region Step 1
@Composable
private fun InputStep(
    state: AiPasteState,
    onEvent: (AiPasteEvent) -> Unit,
    onPasteFromClipboard: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = Neo.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = NeoSpace.Screen, vertical = NeoSpace.X2),
        verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
    ) {
        item {
            NeoTopBar(
                title = stringResource(R.string.ai_import_title),
                overline = stringResource(R.string.ai_import_step_of, activeStep(state)),
                onBack = onClose,
                backHaptic = null,
            )
            Text(
                text = stringResource(R.string.ai_import_subtitle),
                style = Neo.type.body.copy(color = colors.muted),
            )
        }
        item { StepIndicator(activeStep(state)) }

        item {
            NeoCard {
                NeoLabel(stringResource(R.string.ai_import_step_copy))
                Text(
                    text = stringResource(R.string.ai_import_step_copy_hint),
                    style = Neo.type.caption.copy(color = colors.muted),
                )
                NeoButton(
                    text = when {
                        state.prompt.loading -> stringResource(R.string.ai_import_copying)
                        state.prompt.copied -> "✓ " + stringResource(R.string.ai_import_prompt_copied)
                        else -> stringResource(R.string.ai_import_copy_prompt)
                    },
                    onClick = { onEvent(AiPasteEvent.CopyPrompt) },
                    primary = !state.prompt.copied,
                    enabled = !state.prompt.loading,
                    height = PrimaryButtonHeight,
                    modifier = Modifier.fillMaxWidth(),
                    haptic = null,
                )
            }
        }

        item {
            PromptCustomizer(
                text = state.customInstructions,
                onChange = { onEvent(AiPasteEvent.CustomInstructionsChanged(it)) },
                onReset = { onEvent(AiPasteEvent.ResetCustomInstructions) },
            )
        }

        item {
            NeoCard {
                NeoLabel(stringResource(R.string.ai_import_step_paste))
                NeoTextField(
                    value = state.input,
                    onValueChange = { onEvent(AiPasteEvent.InputChanged(it)) },
                    placeholder = stringResource(R.string.ai_import_paste_hint),
                    isError = state.parseError != null,
                    singleLine = false,
                    minLines = PasteMinLines,
                )
                state.parseError?.let {
                    Text(text = parseErrorText(it), style = Neo.type.caption.copy(color = colors.outflow))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
                    NeoButton(
                        text = stringResource(R.string.ai_import_paste_from_clipboard),
                        onClick = onPasteFromClipboard,
                        primary = false,
                        modifier = Modifier.weight(1f),
                        haptic = null,
                    )
                    NeoButton(
                        text = if (state.parsing) {
                            stringResource(R.string.ai_import_copying)
                        } else {
                            stringResource(R.string.ai_import_parse)
                        },
                        onClick = { onEvent(AiPasteEvent.Parse) },
                        enabled = state.input.isNotBlank() && !state.parsing,
                        modifier = Modifier.weight(1f),
                        haptic = null,
                    )
                }
            }
        }
    }
}

/** Collapsible editor for the extra instructions that are appended to the copied prompt. */
@Composable
private fun PromptCustomizer(
    text: String,
    onChange: (String) -> Unit,
    onReset: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    NeoCard(modifier = Modifier.animateContentSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = NeoStroke.MinTouch)
                .clip(NeoShapes.Row)
                .clickable(role = Role.Button, onClick = hapticOnClick(HapticKind.CLICK) { expanded = !expanded }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = neoHeading(stringResource(R.string.ai_import_customize_prompt)),
                style = Neo.type.section.copy(color = Neo.colors.text),
            )
            Text(text = if (expanded) "▴" else "▾", style = Neo.type.body.copy(color = Neo.colors.muted))
        }
        if (expanded) {
            Text(
                text = stringResource(R.string.ai_import_customize_prompt_hint),
                style = Neo.type.caption.copy(color = Neo.colors.muted),
            )
            NeoTextField(
                value = text,
                onValueChange = onChange,
                placeholder = stringResource(R.string.ai_import_customize_prompt_placeholder),
                singleLine = false,
                minLines = CustomizerMinLines,
            )
            if (text.isNotEmpty()) {
                NeoChipButton(
                    text = stringResource(R.string.ai_import_customize_prompt_reset),
                    onClick = onReset,
                    haptic = null
                )
            }
        }
    }
}

@Composable
private fun parseErrorText(error: AiParseErrorUi): String = when (error) {
    AiParseErrorUi.NoJson -> stringResource(R.string.ai_import_error_no_json)
    is AiParseErrorUi.Malformed -> stringResource(R.string.ai_import_error_malformed, error.detail)
    AiParseErrorUi.NoTransactions -> stringResource(R.string.ai_import_error_no_transactions)
    AiParseErrorUi.LoadingDataFailed -> stringResource(R.string.ai_import_error_loading)
}
// endregion

// region Step 2
@Suppress("LongMethod")
@Composable
private fun PreviewStep(
    state: AiPasteState,
    onEvent: (AiPasteEvent) -> Unit,
) {
    val colors = Neo.colors
    val accountNames = remember(state.accounts) { state.accounts.map { it.name }.toImmutableList() }
    val categoryNames = remember(state.categories) { state.categories.map { it.name }.toImmutableList() }
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = NeoSpace.Screen, vertical = NeoSpace.X2),
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X4),
        ) {
            item {
                NeoTopBar(
                    title = stringResource(R.string.ai_import_review),
                    overline = stringResource(R.string.ai_import_step_of, StepReview),
                    onBack = { onEvent(AiPasteEvent.BackToInput) },
                    backHaptic = null,
                )
                Text(
                    text = stringResource(R.string.ai_import_review_hint),
                    style = Neo.type.body.copy(color = colors.muted),
                )
            }
            item { StepIndicator(StepReview) }

            if (state.cards.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.ai_import_no_cards),
                        style = Neo.type.body.copy(color = colors.muted),
                    )
                }
            }

            items(state.cards, key = { it.key }) { card ->
                PreviewCard(card = card, accounts = accountNames, categories = categoryNames, onEvent = onEvent)
            }

            if (state.balances.isNotEmpty()) {
                item { BalancesSection(state.balances) }
            }

            items(state.planWarnings) {
                Text(text = it, style = Neo.type.caption.copy(color = colors.signalInk))
            }

            (state.planError ?: state.saveError)?.let {
                item { Text(text = it, style = Neo.type.caption.copy(color = colors.outflow)) }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(NeoStroke.Hairline, colors.hairline)
                .padding(horizontal = NeoSpace.Screen, vertical = NeoSpace.X3),
            verticalArrangement = Arrangement.spacedBy(NeoSpace.X2),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2)) {
                NeoButton(
                    text = stringResource(R.string.ai_import_back),
                    onClick = { onEvent(AiPasteEvent.BackToInput) },
                    primary = false,
                    haptic = null,
                )
                NeoButton(
                    text = if (state.saving) {
                        stringResource(R.string.ai_import_saving)
                    } else {
                        stringResource(R.string.ai_import_save_all, state.cards.size)
                    },
                    onClick = { onEvent(AiPasteEvent.Save) },
                    enabled = state.canSave,
                    height = PrimaryButtonHeight,
                    modifier = Modifier.weight(1f),
                    haptic = null,
                )
            }
            Text(
                text = stringResource(R.string.ai_import_atomic, state.cards.size),
                style = Neo.type.caption.copy(color = colors.muted, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
private fun PreviewCard(
    card: PreviewCardUi,
    accounts: ImmutableList<String>,
    categories: ImmutableList<String>,
    onEvent: (AiPasteEvent) -> Unit,
) {
    val colors = Neo.colors
    fun edit(field: AiPasteEvent.Field, value: String) = onEvent(AiPasteEvent.Edit(card.key, field, value))
    fun hasError(vararg fields: AiImportIssue.Field) = card.issues.any { it.isError && it.field in fields }

    NeoCard(borderColor = if (card.hasErrors) colors.outflow else colors.hairline) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeBadge(text = typeLabel(card.type), color = if (card.type == null) colors.outflow else colors.muted)
            Spacer(Modifier.weight(1f))
            NeoChipButton(
                text = stringResource(R.string.ai_import_remove),
                onClick = { onEvent(AiPasteEvent.DeleteCard(card.key)) },
                color = colors.outflow,
                haptic = null,
            )
        }

        if (card.type != null) {
            FieldRow {
                NeoTextField(
                    label = stringResource(R.string.ai_import_field_title),
                    value = card.title,
                    onValueChange = { edit(AiPasteEvent.Field.TITLE, it) },
                    modifier = Modifier.weight(1f),
                )
                NeoTextField(
                    label = stringResource(R.string.ai_import_field_amount),
                    value = card.amount,
                    keyboardType = KeyboardType.Decimal,
                    isError = hasError(AiImportIssue.Field.AMOUNT, AiImportIssue.Field.SPLITS),
                    onValueChange = { edit(AiPasteEvent.Field.AMOUNT, it) },
                    modifier = Modifier.weight(1f),
                )
            }
            NeoTextField(
                label = stringResource(R.string.ai_import_field_date_time),
                value = card.dateTime,
                isError = card.issues.any { it.field == AiImportIssue.Field.DATE_TIME },
                onValueChange = { edit(AiPasteEvent.Field.DATE_TIME, it) },
            )
            FieldRow {
                NeoSelectField(
                    label = if (card.type in NEUTRAL_ACCOUNT_LABEL_TYPES) {
                        stringResource(R.string.ai_import_field_account)
                    } else {
                        stringResource(R.string.ai_import_field_paid_from)
                    },
                    value = card.account.text,
                    options = accounts,
                    isError = hasError(AiImportIssue.Field.ACCOUNT),
                    onSelect = { edit(AiPasteEvent.Field.ACCOUNT, it) },
                    modifier = Modifier.weight(1f),
                )
                card.toAccount?.let {
                    NeoSelectField(
                        label = stringResource(R.string.ai_import_field_to_account),
                        value = it.text,
                        options = accounts,
                        isError = hasError(AiImportIssue.Field.TO_ACCOUNT),
                        onSelect = { name -> edit(AiPasteEvent.Field.TO_ACCOUNT, name) },
                        modifier = Modifier.weight(1f),
                    )
                }
                card.category?.let {
                    NeoSelectField(
                        label = stringResource(R.string.ai_import_field_category),
                        value = it.text,
                        options = categories,
                        isError = hasError(AiImportIssue.Field.CATEGORY),
                        noneLabel = stringResource(R.string.ai_import_none),
                        onSelect = { name -> edit(AiPasteEvent.Field.CATEGORY, name) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            card.person?.let {
                NeoTextField(
                    label = if (card.type == AiTransactionType.REPAYMENT) {
                        stringResource(R.string.ai_import_field_settle_with)
                    } else {
                        stringResource(R.string.ai_import_field_paid_by)
                    },
                    value = it,
                    isError = hasError(AiImportIssue.Field.PERSON),
                    onValueChange = { value -> edit(AiPasteEvent.Field.PERSON, value) },
                )
            }
            card.splits?.let { splits -> SplitsEditor(card = card, splits = splits, onEvent = onEvent) }
            NeoTextField(
                label = stringResource(R.string.ai_import_field_note),
                value = card.note,
                onValueChange = { edit(AiPasteEvent.Field.NOTE, it) },
            )
        }

        card.issues.forEach { issue ->
            Text(
                text = issue.message,
                style = Neo.type.caption.copy(color = if (issue.isError) colors.outflow else colors.signalInk),
            )
        }
    }
}

@Composable
private fun FieldRow(content: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(NeoSpace.X3), content = content)
}

@Composable
private fun SplitsEditor(
    card: PreviewCardUi,
    splits: ImmutableList<SplitUi>,
    onEvent: (AiPasteEvent) -> Unit,
) {
    val colors = Neo.colors
    val splitsHaveError = card.issues.any {
        it.isError && (it.field == AiImportIssue.Field.SPLITS || it.field == AiImportIssue.Field.PERSON)
    }
    splits.forEach { split ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(NeoSpace.X2),
            verticalAlignment = Alignment.Bottom,
        ) {
            NeoTextField(
                label = stringResource(R.string.ai_import_friend),
                value = split.person,
                onValueChange = { onEvent(AiPasteEvent.EditSplit(card.key, split.id, person = it, amount = null)) },
                isError = splitsHaveError && split.person.isBlank(),
                modifier = Modifier.weight(FriendFieldWeight),
            )
            NeoTextField(
                label = stringResource(R.string.ai_import_share),
                value = split.amount,
                onValueChange = { onEvent(AiPasteEvent.EditSplit(card.key, split.id, person = null, amount = it)) },
                keyboardType = KeyboardType.Decimal,
                isError = splitsHaveError,
                modifier = Modifier.weight(1f),
            )
            val removeLabel = stringResource(R.string.ai_import_remove_friend)
            Box(
                modifier = Modifier
                    .size(NeoStroke.MinTouch)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = { onEvent(AiPasteEvent.RemoveSplit(card.key, split.id)) })
                    .semantics { contentDescription = removeLabel },
                contentAlignment = Alignment.Center,
            ) {
                Text("✕", style = Neo.type.body.copy(color = colors.outflow))
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        NeoChipButton(
            text = stringResource(R.string.ai_import_add_friend),
            onClick = { onEvent(AiPasteEvent.AddSplit(card.key)) },
            haptic = null,
        )
        Spacer(Modifier.weight(1f))
        card.personalShare?.let {
            Text(
                text = stringResource(R.string.ai_import_your_share, it),
                style = Neo.type.bodyMedium.copy(color = colors.text),
                modifier = Modifier
                    .background(colors.field, NeoShapes.Field)
                    .padding(horizontal = NeoSpace.X3, vertical = NeoSpace.X2),
            )
        }
    }
}

@Composable
private fun BalancesSection(balances: ImmutableList<BalanceChangeUi>) {
    NeoCard {
        Text(
            text = neoHeading(stringResource(R.string.ai_import_balances)),
            style = Neo.type.section.copy(color = Neo.colors.text),
        )
        balances.forEach { change ->
            Column(verticalArrangement = Arrangement.spacedBy(NeoSpace.X1)) {
                Text(text = change.person, style = Neo.type.bodyMedium.copy(color = Neo.colors.text))
                BalanceChip(
                    before = balanceText(change.before),
                    after = balanceText(change.after),
                    tint = directionColor(change.after.direction),
                )
            }
        }
    }
}

@Composable
private fun balanceText(balance: BalanceUi): String = when (balance.direction) {
    BalanceDirection.THEY_OWE_YOU -> stringResource(R.string.ai_import_they_owe_you, balance.amount)
    BalanceDirection.YOU_OWE_THEM -> stringResource(R.string.ai_import_you_owe_them, balance.amount)
    BalanceDirection.SETTLED -> stringResource(R.string.ai_import_settled)
}

@Composable
private fun directionColor(direction: BalanceDirection): Color = when (direction) {
    BalanceDirection.THEY_OWE_YOU -> Neo.colors.inflow
    BalanceDirection.YOU_OWE_THEM -> Neo.colors.outflow
    BalanceDirection.SETTLED -> Neo.colors.muted
}

@Composable
private fun typeLabel(type: AiTransactionType?): String = when (type) {
    AiTransactionType.EXPENSE -> stringResource(R.string.ai_import_type_expense)
    AiTransactionType.INCOME -> stringResource(R.string.ai_import_type_income)
    AiTransactionType.TRANSFER -> stringResource(R.string.ai_import_type_transfer)
    AiTransactionType.SPLIT -> stringResource(R.string.ai_import_type_split)
    AiTransactionType.BORROWED -> stringResource(R.string.ai_import_type_borrowed)
    AiTransactionType.REPAYMENT -> stringResource(R.string.ai_import_type_repayment)
    null -> stringResource(R.string.ai_import_type_unknown)
}
// endregion

// region Step 3
@Composable
private fun SavedStep(
    saved: SavedUi?,
    onBackHome: () -> Unit,
    onPasteAnother: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(NeoSpace.Screen),
        verticalArrangement = Arrangement.Center,
    ) {
        StepIndicator(StepDone)
        Spacer(Modifier.size(NeoSpace.X6))
        NeoCard {
            Text("✓", style = Neo.type.display.copy(color = Neo.colors.inflow))
            Text(
                text = neoHeading(stringResource(R.string.ai_import_saved, saved?.transactions ?: 0)),
                style = Neo.type.title.copy(color = Neo.colors.text),
            )
            Text(
                text = stringResource(R.string.ai_import_saved_hint, saved?.items ?: 0),
                style = Neo.type.body.copy(color = Neo.colors.muted),
            )
            NeoButton(
                text = stringResource(R.string.ai_import_back_home),
                onClick = onBackHome,
                height = PrimaryButtonHeight,
                modifier = Modifier.fillMaxWidth(),
                haptic = null,
            )
            NeoButton(
                text = stringResource(R.string.ai_import_paste_another),
                onClick = onPasteAnother,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
                haptic = null,
            )
        }
    }
}
// endregion

private const val StepCopy = 1
private const val StepPaste = 2
private const val StepReview = 3
private const val StepDone = 4
private const val PasteMinLines = 6
private const val CustomizerMinLines = 4
private const val FriendFieldWeight = 1.4f
private val PrimaryButtonHeight = 56.dp
