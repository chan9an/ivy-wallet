package com.ivy.importdata.aiimport

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.design.l0_system.Green
import com.ivy.design.l0_system.Orange
import com.ivy.design.l0_system.Red
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.domain.usecase.aiimport.AiImportIssue
import com.ivy.domain.usecase.aiimport.AiTransactionType
import com.ivy.navigation.AiPasteScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.haptics.HapticKind
import com.ivy.ui.haptics.LocalAppHaptics
import com.ivy.ui.haptics.hapticOnClick
import com.ivy.ui.haptics.perform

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
) {
    val nav = navigation()
    val clipboard = LocalClipboardManager.current
    val haptics = LocalAppHaptics.current

    // Every user event plays its haptic first (see [aiPasteHaptic]).
    val dispatch: (AiPasteEvent) -> Unit = remember(onEvent, haptics) {
        { event ->
            haptics.perform(aiPasteHaptic(event))
            onEvent(event)
        }
    }

    // The ViewModel hands over the finished prompt, we put it on the clipboard and confirm.
    LaunchedEffect(state.prompt.textToCopy) {
        state.prompt.textToCopy?.let {
            clipboard.setText(AnnotatedString(it))
            onEvent(AiPasteEvent.PromptCopied)
        }
    }
    // Validation problems feel like a warning, a finished save like a success.
    LaunchedEffect(state.parseError) { if (state.parseError != null) haptics.warning() }
    LaunchedEffect(state.saveError) { if (state.saveError != null) haptics.warning() }
    LaunchedEffect(state.step) { if (state.step == AiPasteStep.SAVED) haptics.success() }
    BackHandler(enabled = state.step == AiPasteStep.PREVIEW) { dispatch(AiPasteEvent.BackToInput) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(UI.colors.pure)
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

// region Step 1
@Composable
private fun InputStep(
    state: AiPasteState,
    onEvent: (AiPasteEvent) -> Unit,
    onPasteFromClipboard: () -> Unit,
    onClose: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.ai_import),
                    style = UI.typo.h2.style(fontWeight = FontWeight.ExtraBold)
                )
                TextButton(onClick = onClose) { Text(stringResource(R.string.ai_import_back)) }
            }
            Text(
                text = stringResource(R.string.ai_import_subtitle),
                style = UI.typo.b2.style(color = UI.colors.gray)
            )
        }

        item {
            Section(title = stringResource(R.string.ai_import_step_copy)) {
                Text(
                    text = stringResource(R.string.ai_import_step_copy_hint),
                    style = UI.typo.c.style(color = UI.colors.gray)
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.prompt.loading,
                    onClick = { onEvent(AiPasteEvent.CopyPrompt) },
                ) {
                    Text(
                        when {
                            state.prompt.loading -> stringResource(R.string.ai_import_copying)
                            state.prompt.copied -> stringResource(R.string.ai_import_prompt_copied)
                            else -> stringResource(R.string.ai_import_copy_prompt)
                        }
                    )
                }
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
            Section(title = stringResource(R.string.ai_import_step_paste)) {
                OutlinedTextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp),
                    value = state.input,
                    onValueChange = { onEvent(AiPasteEvent.InputChanged(it)) },
                    placeholder = { Text(stringResource(R.string.ai_import_paste_hint)) },
                    isError = state.parseError != null,
                    minLines = 6,
                    maxLines = 12,
                )
                state.parseError?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = parseErrorText(it),
                        style = UI.typo.c.style(color = Red, fontWeight = FontWeight.SemiBold)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onPasteFromClipboard
                    ) { Text(stringResource(R.string.ai_import_paste_from_clipboard)) }
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = state.input.isNotBlank() && !state.parsing,
                        onClick = { onEvent(AiPasteEvent.Parse) }
                    ) {
                        Text(
                            if (state.parsing) {
                                stringResource(R.string.ai_import_copying)
                            } else {
                                stringResource(R.string.ai_import_parse)
                            }
                        )
                    }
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = hapticOnClick(HapticKind.CLICK) { expanded = !expanded })
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.ai_import_customize_prompt),
                style = UI.typo.b1.style(fontWeight = FontWeight.ExtraBold)
            )
            Text(
                text = if (expanded) "▴" else "▾",
                style = UI.typo.b2.style(color = UI.colors.gray)
            )
        }
        if (expanded) {
            Column(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.ai_import_customize_prompt_hint),
                    style = UI.typo.c.style(color = UI.colors.gray)
                )
                OutlinedTextField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp),
                    value = text,
                    onValueChange = onChange,
                    placeholder = { Text(stringResource(R.string.ai_import_customize_prompt_placeholder)) },
                    minLines = 4,
                    maxLines = 10,
                )
                TextButton(enabled = text.isNotEmpty(), onClick = onReset) {
                    Text(stringResource(R.string.ai_import_customize_prompt_reset))
                }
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
@Composable
private fun PreviewStep(
    state: AiPasteState,
    onEvent: (AiPasteEvent) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.ai_import_review),
                    style = UI.typo.h2.style(fontWeight = FontWeight.ExtraBold)
                )
                Text(
                    text = stringResource(R.string.ai_import_review_hint),
                    style = UI.typo.b2.style(color = UI.colors.gray)
                )
            }

            if (state.cards.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.ai_import_no_cards),
                        style = UI.typo.b1.style(color = UI.colors.gray)
                    )
                }
            }

            items(state.cards, key = { it.key }) { card ->
                PreviewCard(
                    card = card,
                    accounts = state.accounts,
                    categories = state.categories,
                    onEvent = onEvent,
                )
            }

            if (state.balances.isNotEmpty()) {
                item { BalancesSection(state.balances) }
            }

            items(state.planWarnings) {
                Text(text = it, style = UI.typo.c.style(color = Orange, fontWeight = FontWeight.SemiBold))
            }

            (state.planError ?: state.saveError)?.let {
                item {
                    Text(text = it, style = UI.typo.c.style(color = Red, fontWeight = FontWeight.SemiBold))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = { onEvent(AiPasteEvent.BackToInput) }) {
                Text(stringResource(R.string.ai_import_back))
            }
            Button(
                modifier = Modifier.weight(1f),
                enabled = state.canSave,
                onClick = { onEvent(AiPasteEvent.Save) }
            ) {
                Text(
                    if (state.saving) {
                        stringResource(R.string.ai_import_saving)
                    } else {
                        stringResource(R.string.ai_import_save_all, state.cards.size)
                    }
                )
            }
        }
    }
}

@Composable
private fun PreviewCard(
    card: PreviewCardUi,
    accounts: List<OptionUi>,
    categories: List<OptionUi>,
    onEvent: (AiPasteEvent) -> Unit,
) {
    fun edit(field: AiPasteEvent.Field, value: String) = onEvent(AiPasteEvent.Edit(card.key, field, value))
    fun hasError(vararg fields: AiImportIssue.Field) =
        card.issues.any { it.isError && it.field in fields }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeBadge(card.type)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onEvent(AiPasteEvent.DeleteCard(card.key)) }) {
                Text(stringResource(R.string.ai_import_remove), color = Red)
            }
        }

        if (card.type != null) {
            Field(
                label = stringResource(R.string.ai_import_field_title),
                value = card.title,
                onChange = { edit(AiPasteEvent.Field.TITLE, it) },
            )
            Field(
                label = stringResource(R.string.ai_import_field_amount),
                value = card.amount,
                keyboardType = KeyboardType.Decimal,
                isError = hasError(AiImportIssue.Field.AMOUNT, AiImportIssue.Field.SPLITS),
                onChange = { edit(AiPasteEvent.Field.AMOUNT, it) },
            )
            Field(
                label = stringResource(R.string.ai_import_field_date_time),
                value = card.dateTime,
                isError = card.issues.any { it.field == AiImportIssue.Field.DATE_TIME },
                onChange = { edit(AiPasteEvent.Field.DATE_TIME, it) },
            )
            SelectField(
                label = if (card.type in NEUTRAL_ACCOUNT_LABEL_TYPES) {
                    stringResource(R.string.ai_import_field_account)
                } else {
                    stringResource(R.string.ai_import_field_paid_from)
                },
                selection = card.account,
                options = accounts,
                isError = hasError(AiImportIssue.Field.ACCOUNT),
                onSelect = { edit(AiPasteEvent.Field.ACCOUNT, it) },
            )
            card.toAccount?.let {
                SelectField(
                    label = stringResource(R.string.ai_import_field_to_account),
                    selection = it,
                    options = accounts,
                    isError = hasError(AiImportIssue.Field.TO_ACCOUNT),
                    onSelect = { name -> edit(AiPasteEvent.Field.TO_ACCOUNT, name) },
                )
            }
            card.category?.let {
                SelectField(
                    label = stringResource(R.string.ai_import_field_category),
                    selection = it,
                    options = categories,
                    isError = hasError(AiImportIssue.Field.CATEGORY),
                    allowNone = true,
                    onSelect = { name -> edit(AiPasteEvent.Field.CATEGORY, name) },
                )
            }
            card.person?.let {
                Field(
                    label = if (card.type == AiTransactionType.REPAYMENT) {
                        stringResource(R.string.ai_import_field_settle_with)
                    } else {
                        stringResource(R.string.ai_import_field_paid_by)
                    },
                    value = it,
                    isError = hasError(AiImportIssue.Field.PERSON),
                    onChange = { value -> edit(AiPasteEvent.Field.PERSON, value) },
                )
            }
            card.splits?.let { splits ->
                SplitsEditor(card = card, splits = splits, onEvent = onEvent)
            }
            Field(
                label = stringResource(R.string.ai_import_field_note),
                value = card.note,
                onChange = { edit(AiPasteEvent.Field.NOTE, it) },
            )
        }

        card.issues.forEach { issue ->
            Text(
                text = issue.message,
                style = UI.typo.c.style(
                    color = if (issue.isError) Red else Orange,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun SplitsEditor(
    card: PreviewCardUi,
    splits: List<SplitUi>,
    onEvent: (AiPasteEvent) -> Unit,
) {
    val splitsHaveError = card.issues.any {
        it.isError && (it.field == AiImportIssue.Field.SPLITS || it.field == AiImportIssue.Field.PERSON)
    }
    splits.forEach { split ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                modifier = Modifier.weight(1.4f),
                value = split.person,
                onValueChange = { onEvent(AiPasteEvent.EditSplit(card.key, split.id, person = it, amount = null)) },
                label = { Text(stringResource(R.string.ai_import_friend)) },
                singleLine = true,
                isError = splitsHaveError && split.person.isBlank(),
            )
            OutlinedTextField(
                modifier = Modifier.weight(1f),
                value = split.amount,
                onValueChange = { onEvent(AiPasteEvent.EditSplit(card.key, split.id, person = null, amount = it)) },
                label = { Text(stringResource(R.string.ai_import_share)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = splitsHaveError,
            )
            TextButton(onClick = { onEvent(AiPasteEvent.RemoveSplit(card.key, split.id)) }) {
                Text("✕", color = Red)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onEvent(AiPasteEvent.AddSplit(card.key)) }) {
            Text(stringResource(R.string.ai_import_add_friend))
        }
        Spacer(Modifier.weight(1f))
        card.personalShare?.let {
            Text(
                text = stringResource(R.string.ai_import_your_share, it),
                style = UI.typo.b2.style(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun BalancesSection(balances: List<BalanceChangeUi>) {
    Section(title = stringResource(R.string.ai_import_balances)) {
        balances.forEach { change ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = change.person,
                    style = UI.typo.b1.style(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = balanceText(change.before) + "  →  " + balanceText(change.after),
                    style = UI.typo.b2.style(color = directionColor(change.after.direction))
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
private fun directionColor(direction: BalanceDirection) = when (direction) {
    BalanceDirection.THEY_OWE_YOU -> Green
    BalanceDirection.YOU_OWE_THEM -> Orange
    BalanceDirection.SETTLED -> UI.colors.gray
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
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("✓", style = UI.typo.h1.style(color = Green, fontWeight = FontWeight.ExtraBold))
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.ai_import_saved, saved?.transactions ?: 0),
            style = UI.typo.h2.style(fontWeight = FontWeight.ExtraBold)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.ai_import_saved_hint, saved?.items ?: 0),
            style = UI.typo.b2.style(color = UI.colors.gray)
        )
        Spacer(Modifier.height(32.dp))
        Button(modifier = Modifier.fillMaxWidth(), onClick = onBackHome) {
            Text(stringResource(R.string.ai_import_back_home))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = onPasteAnother) {
            Text(stringResource(R.string.ai_import_paste_another))
        }
    }
}
// endregion

// region Components
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(UI.shapes.r4)
            .background(UI.colors.medium)
            .padding(16.dp)
    ) {
        Text(text = title, style = UI.typo.b1.style(fontWeight = FontWeight.ExtraBold))
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun TypeBadge(type: AiTransactionType?) {
    val (label, color) = when (type) {
        AiTransactionType.EXPENSE -> stringResource(R.string.ai_import_type_expense) to Red
        AiTransactionType.INCOME -> stringResource(R.string.ai_import_type_income) to Green
        AiTransactionType.TRANSFER -> stringResource(R.string.ai_import_type_transfer) to UI.colors.primary
        AiTransactionType.SPLIT -> stringResource(R.string.ai_import_type_split) to Orange
        AiTransactionType.BORROWED -> stringResource(R.string.ai_import_type_borrowed) to Orange
        AiTransactionType.REPAYMENT -> stringResource(R.string.ai_import_type_repayment) to Green
        null -> stringResource(R.string.ai_import_type_unknown) to Red
    }
    Text(
        modifier = Modifier
            .clip(UI.shapes.rFull)
            .background(color)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        text = label,
        style = UI.typo.c.style(color = UI.colors.pure, fontWeight = FontWeight.ExtraBold)
    )
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

/** A read-only field that opens a menu of [options]; picking one reports its name. */
@Composable
private fun SelectField(
    label: String,
    selection: SelectionUi,
    options: List<OptionUi>,
    onSelect: (String) -> Unit,
    isError: Boolean = false,
    allowNone: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = selection.text.ifEmpty { if (allowNone) stringResource(R.string.ai_import_none) else "" },
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Text("▾", modifier = Modifier.padding(end = 12.dp)) },
            singleLine = true,
            isError = isError,
        )
        // A read-only text field swallows taps, so the tap target is a transparent layer on top.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(onClick = hapticOnClick(HapticKind.TICK) { expanded = true })
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (allowNone) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.ai_import_none)) },
                    onClick = {
                        onSelect("")
                        expanded = false
                    }
                )
            }
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.name) },
                    onClick = {
                        onSelect(option.name)
                        expanded = false
                    }
                )
            }
        }
    }
}
// endregion
