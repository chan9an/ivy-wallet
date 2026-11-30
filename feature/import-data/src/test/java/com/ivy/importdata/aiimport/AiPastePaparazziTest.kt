package com.ivy.importdata.aiimport

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.domain.usecase.aiimport.AiImportIssue
import com.ivy.domain.usecase.aiimport.AiTransactionType
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.ui.neo.NeoTheme
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(TestParameterInjector::class)
class AiPastePaparazziTest(
    @TestParameter private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    private val bank = OptionUi(UUID.randomUUID(), "HDFC Card")
    private val food = OptionUi(UUID.randomUUID(), "Food")

    private fun state(step: AiPasteStep) = AiPasteState(
        step = step,
        input = "",
        parsing = false,
        parseError = null,
        prompt = PromptUi.Idle.copy(copied = true),
        customInstructions = "",
        cards = persistentListOf(
            PreviewCardUi(
                key = 0,
                type = AiTransactionType.SPLIT,
                title = "Dinner at Toit",
                note = "",
                amount = "3600",
                dateTime = "2026-11-29 21:15",
                account = SelectionUi(bank.id, bank.name),
                toAccount = null,
                category = SelectionUi(food.id, food.name),
                person = null,
                splits = persistentListOf(SplitUi(0, "Asha", "1200"), SplitUi(1, "Ravi", "1200")),
                personalShare = "1200",
                issues = persistentListOf(),
            ),
            PreviewCardUi(
                key = 1,
                type = AiTransactionType.EXPENSE,
                title = "Cab",
                note = "",
                amount = "abc",
                dateTime = "2026-11-29 23:40",
                account = SelectionUi(bank.id, bank.name),
                toAccount = null,
                category = SelectionUi(null, ""),
                person = null,
                splits = null,
                personalShare = null,
                issues = persistentListOf(
                    IssueUi(AiImportIssue.Field.AMOUNT, "\"abc\" isn't an amount.", isError = true)
                ),
            ),
        ),
        accounts = persistentListOf(bank),
        categories = persistentListOf(food),
        balances = persistentListOf(
            BalanceChangeUi(
                "Asha",
                BalanceUi("", BalanceDirection.SETTLED),
                BalanceUi("1,200 INR", BalanceDirection.THEY_OWE_YOU)
            )
        ),
        planError = null,
        planWarnings = persistentListOf(),
        canSave = false,
        saving = false,
        saveError = null,
        saved = null,
    )

    @Test
    fun `input step`() {
        snapshot(theme) {
            NavigationRoot(Navigation()) {
                NeoTheme(darkTheme = theme == PaparazziTheme.Dark) { AiPasteUi(state(AiPasteStep.INPUT), onEvent = {}) }
            }
        }
    }

    @Test
    fun `preview step`() {
        snapshot(theme) {
            NavigationRoot(Navigation()) {
                NeoTheme(
                    darkTheme = theme == PaparazziTheme.Dark
                ) { AiPasteUi(state(AiPasteStep.PREVIEW), onEvent = {}) }
            }
        }
    }
}
