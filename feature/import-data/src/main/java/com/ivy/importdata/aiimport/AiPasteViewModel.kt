package com.ivy.importdata.aiimport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import arrow.core.Either
import com.ivy.domain.usecase.aiimport.AiImportContext
import com.ivy.domain.usecase.aiimport.AiImportContextProvider
import com.ivy.domain.usecase.aiimport.AiImportIssue
import com.ivy.domain.usecase.aiimport.AiImportItem
import com.ivy.domain.usecase.aiimport.AiImportParseError
import com.ivy.domain.usecase.aiimport.AiImportParser
import com.ivy.domain.usecase.aiimport.AiImportPlan
import com.ivy.domain.usecase.aiimport.AiImportSaveError
import com.ivy.domain.usecase.aiimport.AiImportSaver
import com.ivy.domain.usecase.aiimport.AiNameMatch
import com.ivy.domain.usecase.aiimport.AiPlanError
import com.ivy.domain.usecase.aiimport.AiPromptBuilder
import com.ivy.domain.usecase.aiimport.AiPromptSettings
import com.ivy.domain.usecase.aiimport.AiTransactionType
import com.ivy.domain.usecase.aiimport.PersonBalanceChange
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigDecimal
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * Paste → preview/edit → save. The cards the user edits are plain-text [Draft]s. After every edit the
 * drafts are re-validated by running them through [AiImportParser] again, so editing follows exactly the
 * same rules as pasting (case-insensitive names, `BigDecimal` split math, ...).
 */
@HiltViewModel
class AiPasteViewModel @Inject constructor(
    private val contextProvider: AiImportContextProvider,
    private val promptBuilder: AiPromptBuilder,
    private val parser: AiImportParser,
    private val saver: AiImportSaver,
    private val promptSettings: AiPromptSettings,
) : ComposeViewModel<AiPasteState, AiPasteEvent>() {

    @Suppress("DataClassTypedIDs") // local list key, never leaves this class
    private data class DraftSplit(val id: Int, val person: String, val amount: String)

    private data class Draft(
        val key: Int,
        val type: AiTransactionType?,
        val rawType: String?,
        val title: String,
        val note: String,
        val amount: String,
        val dateTime: String,
        val account: String,
        val toAccount: String,
        val category: String,
        val person: String,
        val splits: List<DraftSplit>,
    )

    private var step by mutableStateOf(AiPasteStep.INPUT)
    private var input by mutableStateOf("")
    private var parsing by mutableStateOf(false)
    private var parseError by mutableStateOf<AiParseErrorUi?>(null)
    private var prompt by mutableStateOf(PromptUi.Idle)
    private var customInstructions by mutableStateOf(promptSettings.customInstructions)

    private var context by mutableStateOf<AiImportContext?>(null)
    private var drafts by mutableStateOf<List<Draft>>(emptyList())
    private var items by mutableStateOf<List<AiImportItem>>(emptyList())
    private var plan by mutableStateOf<Either<AiPlanError, AiImportPlan>?>(null)

    private var saving by mutableStateOf(false)
    private var saveError by mutableStateOf<String?>(null)
    private var saved by mutableStateOf<SavedUi?>(null)

    private var nextKey = 0
    private var previewJob: Job? = null

    @Composable
    override fun uiState(): AiPasteState {
        val ctx = context
        val allValid = items.isNotEmpty() && items.all { it.isValid }
        val currentPlan = plan?.getOrNull()
        return AiPasteState(
            step = step,
            input = input,
            parsing = parsing,
            parseError = parseError,
            prompt = prompt,
            customInstructions = customInstructions,
            cards = if (items.size == drafts.size) {
                drafts.zip(items) { draft, item -> toCard(draft, item) }.toImmutableList()
            } else {
                persistentListOf()
            },
            accounts = ctx?.accounts.orEmpty().map { OptionUi(it.id, it.name) }.toImmutableList(),
            categories = ctx?.categories.orEmpty().map { OptionUi(it.id, it.name) }.toImmutableList(),
            balances = currentPlan?.balanceChanges.orEmpty().map(::toBalanceUi).toImmutableList(),
            planWarnings = currentPlan?.warnings.orEmpty()
                .map { "Item ${it.itemIndex + 1}: ${it.message}" }.toImmutableList(),
            planError = (plan?.leftOrNull() as? AiPlanError.Unsupported)?.let { "Item ${it.index + 1}: ${it.reason}" },
            canSave = step == AiPasteStep.PREVIEW && allValid && currentPlan != null && !saving,
            saving = saving,
            saveError = saveError,
            saved = saved,
        )
    }

    override fun onEvent(event: AiPasteEvent) {
        when (event) {
            is AiPasteEvent.InputChanged -> {
                input = event.text
                parseError = null
                prompt = prompt.copy(copied = false)
            }

            AiPasteEvent.CopyPrompt -> copyPrompt()
            is AiPasteEvent.CustomInstructionsChanged -> updateCustomInstructions(event.text)
            AiPasteEvent.ResetCustomInstructions -> updateCustomInstructions("")
            AiPasteEvent.PromptCopied -> prompt = PromptUi.Idle.copy(copied = true)
            AiPasteEvent.Parse -> parse()
            is AiPasteEvent.Edit -> edit(event)
            is AiPasteEvent.AddSplit -> updateDraft(event.key) {
                it.copy(splits = it.splits + DraftSplit(nextKey++, person = "", amount = ""))
            }

            is AiPasteEvent.EditSplit -> updateDraft(event.key) { draft ->
                draft.copy(
                    splits = draft.splits.map { split ->
                        if (split.id != event.splitId) {
                            split
                        } else {
                            split.copy(
                                person = event.person ?: split.person,
                                amount = event.amount ?: split.amount,
                            )
                        }
                    }
                )
            }

            is AiPasteEvent.RemoveSplit -> updateDraft(event.key) { draft ->
                draft.copy(splits = draft.splits.filterNot { it.id == event.splitId })
            }

            is AiPasteEvent.DeleteCard -> {
                drafts = drafts.filterNot { it.key == event.key }
                revalidate()
            }

            AiPasteEvent.BackToInput -> {
                previewJob?.cancel()
                step = AiPasteStep.INPUT
                saveError = null
            }

            AiPasteEvent.Save -> save()
            AiPasteEvent.PasteAnother -> reset()
        }
    }

    // region Step 1
    private fun copyPrompt() {
        if (prompt.loading) return
        viewModelScope.launch {
            prompt = PromptUi.Idle.copy(loading = true)
            prompt = try {
                PromptUi.Idle.copy(textToCopy = promptBuilder.build(contextProvider.load(), customInstructions))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                parseError = AiParseErrorUi.LoadingDataFailed
                PromptUi.Idle
            }
        }
    }

    private fun updateCustomInstructions(text: String) {
        customInstructions = text
        promptSettings.customInstructions = text
        prompt = prompt.copy(copied = false)
    }

    private fun parse() {
        if (parsing) return
        if (input.isBlank()) {
            parseError = AiParseErrorUi.NoJson
            return
        }
        viewModelScope.launch {
            parsing = true
            parseError = null
            try {
                val loaded = try {
                    contextProvider.load()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    parseError = AiParseErrorUi.LoadingDataFailed
                    return@launch
                }
                when (val result = parser.parse(input, loaded)) {
                    is Either.Left -> parseError = result.value.toUi()
                    is Either.Right -> {
                        context = loaded
                        drafts = result.value.map { toDraft(it, loaded) }
                        saveError = null
                        step = AiPasteStep.PREVIEW
                        revalidate()
                    }
                }
            } finally {
                parsing = false
            }
        }
    }
    // endregion

    // region Step 2
    private fun edit(event: AiPasteEvent.Edit): Unit = updateDraft(event.key) { draft ->
        val value = event.value
        when (event.field) {
            AiPasteEvent.Field.TITLE -> draft.copy(title = value)
            AiPasteEvent.Field.NOTE -> draft.copy(note = value)
            AiPasteEvent.Field.AMOUNT -> draft.copy(amount = value)
            AiPasteEvent.Field.DATE_TIME -> draft.copy(dateTime = value)
            AiPasteEvent.Field.ACCOUNT -> draft.copy(account = value)
            AiPasteEvent.Field.TO_ACCOUNT -> draft.copy(toAccount = value)
            AiPasteEvent.Field.CATEGORY -> draft.copy(category = value)
            AiPasteEvent.Field.PERSON -> draft.copy(person = value)
        }
    }

    private fun updateDraft(key: Int, transform: (Draft) -> Draft) {
        drafts = drafts.map { if (it.key == key) transform(it) else it }
        revalidate()
    }

    /** Re-runs validation over the drafts and, if everything is valid, plans the batch for the balances preview. */
    private fun revalidate() {
        previewJob?.cancel()
        plan = null
        val ctx = context
        if (ctx == null || drafts.isEmpty()) {
            items = emptyList()
            return
        }
        val parsed = parser.parse(JsonArray(drafts.map(::toJson)).toString(), ctx).getOrNull().orEmpty()
        items = parsed
        if (parsed.size == drafts.size && parsed.all { it.isValid }) {
            previewJob = viewModelScope.launch { plan = saver.preview(parsed, ctx) }
        }
    }
    // endregion

    // region Step 3
    private fun save() {
        val ctx = context ?: return
        if (saving || !items.all { it.isValid } || items.isEmpty()) return
        viewModelScope.launch {
            saving = true
            saveError = null
            try {
                when (val result = saver.save(items, ctx)) {
                    is Either.Left -> saveError = result.value.message()
                    is Either.Right -> {
                        saved = SavedUi(items = items.size, transactions = result.value.transactions.size)
                        step = AiPasteStep.SAVED
                    }
                }
            } finally {
                saving = false
            }
        }
    }

    private fun reset() {
        previewJob?.cancel()
        step = AiPasteStep.INPUT
        input = ""
        parseError = null
        drafts = emptyList()
        items = emptyList()
        plan = null
        saved = null
        saveError = null
        prompt = PromptUi.Idle
    }
    // endregion

    // region Mapping
    private fun toDraft(item: AiImportItem, ctx: AiImportContext): Draft {
        val dateTime = item.dateTime?.format(DATE_TIME_FORMAT)
            ?: item.raw.dateTime
            ?: ctx.now.format(DATE_TIME_FORMAT)
        return Draft(
            key = nextKey++,
            type = item.type,
            rawType = item.raw.type,
            title = item.title.orEmpty(),
            note = item.note.orEmpty(),
            amount = item.raw.amount.orEmpty(),
            dateTime = dateTime,
            account = item.account.raw.orEmpty(),
            toAccount = item.toAccount.raw.orEmpty(),
            category = item.category.raw.orEmpty(),
            person = item.raw.person.orEmpty(),
            splits = item.raw.splits.map { DraftSplit(nextKey++, it.person.orEmpty(), it.amount.orEmpty()) },
        )
    }

    private fun toJson(draft: Draft): JsonObject = buildJsonObject {
        put("type", draft.type?.jsonName ?: draft.rawType.orEmpty())
        put("account", draft.account)
        put("amount", draft.amount)
        put("title", draft.title)
        put("note", draft.note)
        put("dateTime", draft.dateTime)
        put("category", draft.category)
        when (draft.type) {
            AiTransactionType.TRANSFER -> put("toAccount", draft.toAccount)
            AiTransactionType.BORROWED, AiTransactionType.REPAYMENT -> put("person", draft.person)
            AiTransactionType.SPLIT -> put(
                "splits",
                JsonArray(
                    draft.splits.map {
                        buildJsonObject {
                            put("person", it.person)
                            put("amount", it.amount)
                        }
                    }
                )
            )

            else -> Unit
        }
    }

    private fun toCard(draft: Draft, item: AiImportItem): PreviewCardUi {
        val type = item.type
        val hasPerson = type == AiTransactionType.BORROWED || type == AiTransactionType.REPAYMENT
        val hasCategory = type != null && type != AiTransactionType.TRANSFER && type != AiTransactionType.REPAYMENT
        return PreviewCardUi(
            key = draft.key,
            type = type,
            title = draft.title,
            note = draft.note,
            amount = draft.amount,
            dateTime = draft.dateTime,
            account = selection(item.account, draft.account),
            toAccount = if (type == AiTransactionType.TRANSFER) selection(item.toAccount, draft.toAccount) else null,
            category = if (hasCategory) {
                selection(item.category, draft.category)
            } else {
                null
            },
            person = if (hasPerson) draft.person else null,
            splits = if (type == AiTransactionType.SPLIT) {
                draft.splits.map { SplitUi(it.id, it.person, it.amount) }.toImmutableList()
            } else {
                null
            },
            personalShare = item.personalShare?.let(::plain),
            issues = item.issues.map {
                IssueUi(it.field, it.message, isError = it.severity == AiImportIssue.Severity.ERROR)
            }.toImmutableList(),
        )
    }

    private fun selection(match: AiNameMatch, draftText: String): SelectionUi =
        SelectionUi(selectedId = match.ref?.id, text = match.ref?.name ?: draftText)

    private fun toBalanceUi(change: PersonBalanceChange): BalanceChangeUi = BalanceChangeUi(
        person = change.person,
        before = balance(change.before),
        after = balance(change.after),
    )

    private fun balance(value: BigDecimal): BalanceUi = BalanceUi(
        amount = plain(value.abs()),
        direction = when (value.signum()) {
            1 -> BalanceDirection.THEY_OWE_YOU
            -1 -> BalanceDirection.YOU_OWE_THEM
            else -> BalanceDirection.SETTLED
        },
    )

    private fun plain(value: BigDecimal): String =
        value.stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString()

    private fun AiImportParseError.toUi(): AiParseErrorUi = when (this) {
        AiImportParseError.NoJsonFound -> AiParseErrorUi.NoJson
        is AiImportParseError.MalformedJson -> AiParseErrorUi.Malformed(detail.orEmpty())
        AiImportParseError.NoTransactions -> AiParseErrorUi.NoTransactions
    }

    private fun AiImportSaveError.message(): String = when (this) {
        is AiImportSaveError.Plan -> when (val e = error) {
            is AiPlanError.Unsupported -> "Item ${e.index + 1}: ${e.reason}"
            is AiPlanError.InvalidItems -> "Fix the highlighted items first."
            AiPlanError.NothingToImport -> "Nothing to save."
        }

        is AiImportSaveError.WriteFailed -> "Couldn't save, nothing was changed. ${message.orEmpty()}".trim()
    }
    // endregion

    private companion object {
        val DATE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    }
}
