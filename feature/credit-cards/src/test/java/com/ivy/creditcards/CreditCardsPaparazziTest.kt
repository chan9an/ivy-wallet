package com.ivy.creditcards

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.creditcards.edit.AccountOptionUi
import com.ivy.creditcards.edit.EditCreditCardState
import com.ivy.creditcards.edit.EditCreditCardUi
import com.ivy.creditcards.list.CreditCardsState
import com.ivy.creditcards.list.CreditCardsUi
import com.ivy.creditcards.list.SelectedCardUi
import com.ivy.data.model.AccountId
import com.ivy.data.model.CreditCardId
import com.ivy.design.system.IvyMaterial3Theme
import com.ivy.domain.usecase.creditcard.CreditCardNetwork
import com.ivy.navigation.Navigation
import com.ivy.navigation.NavigationRoot
import com.ivy.ui.neo.NeoCardFace
import com.ivy.ui.neo.NeoTheme
import com.ivy.ui.neo.components.DeckCard
import com.ivy.ui.testing.PaparazziTheme
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.util.UUID

@RunWith(TestParameterInjector::class)
class CreditCardsPaparazziTest(
    @TestParameter private val theme: PaparazziTheme,
) {
    /** Tall canvas so everything below the fold (dial, stats, rockers, slide) is rendered too. */
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6_PRO.copy(screenHeight = 4200))

    private fun snapshot(theme: PaparazziTheme, content: @Composable () -> Unit) {
        paparazzi.snapshot { IvyMaterial3Theme(dark = theme == PaparazziTheme.Dark, isTrueBlack = false) { content() } }
    }

    private val bank = AccountOptionUi(AccountId(UUID.randomUUID()), "Bank", "INR")

    private val selected = SelectedCardUi(
        id = CreditCardId(UUID.randomUUID()),
        name = "Millennia",
        currencyPrefix = "₹",
        isLinked = true,
        billed = BigDecimal("18400"),
        minDue = BigDecimal("920"),
        daysUntilDue = 6,
        isOverdue = false,
        dueDate = "6 Dec",
        outstanding = BigDecimal("31200"),
        unbilled = BigDecimal("12800"),
        available = BigDecimal("168800"),
        limitFraction = 0.156f,
        cycleSpend = BigDecimal("26000"),
        cap = 40_000,
        capRange = 10_000..200_000,
        capStep = 1_000,
        hasCap = true,
        capLeft = BigDecimal("14000"),
        perDay = BigDecimal("1166"),
        daysLeftInCycle = 12,
        dueDay = 6,
        statementDay = 15,
        statementDateLabel = "15 Mar",
        remindersEnabled = true,
        remindDaysBefore = 3,
        nudgeEnabled = false,
        nudgePercent = 80,
        statementToUpdate = null,
    )

    @Test
    fun `cards screen`() {
        snapshot(theme) {
            NeoTheme(darkTheme = theme == PaparazziTheme.Dark) {
                CreditCardsUi(
                    state = CreditCardsState(
                        loading = false,
                        deck = persistentListOf(
                            DeckCard("Millennia", "4821", "₹2,00,000", NeoCardFace.OBSIDIAN),
                            DeckCard("Travel Amex", "1009", "₹3,50,000", NeoCardFace.TITANIUM),
                        ),
                        selectedIndex = 0,
                        selected = selected,
                        payFromOptions = persistentListOf(bank),
                        payFrom = bank.id,
                        guardrailTab = 0,
                        lastPayment = null,
                        payError = null,
                    ),
                    onEvent = {},
                    onAddCard = {},
                    onEditCard = {},
                )
            }
        }
    }

    @Test
    fun `card editor`() {
        snapshot(theme) {
            NavigationRoot(Navigation()) {
                NeoTheme(darkTheme = theme == PaparazziTheme.Dark) {
                    EditCreditCardUi(
                        state = EditCreditCardState(
                            loading = false,
                            isNew = false,
                            name = "Millennia",
                            network = CreditCardNetwork.VISA,
                            accounts = persistentListOf(bank),
                            accountId = bank.id,
                            currency = "INR",
                            limitText = "200000",
                            capEnabled = true,
                            cap = 40_000,
                            capMax = 200_000,
                            capStep = 2_000,
                            statementBalanceText = "18400",
                            statementDateLabel = "20 Nov",
                            statementDay = 20,
                            dueDay = 6,
                            remindersEnabled = true,
                            lastDigits = "4821",
                            face = NeoCardFace.OBSIDIAN,
                            remindDaysBefore = 3,
                            errors = persistentListOf(),
                            showDeleteConfirm = false,
                            done = false,
                        ),
                        onEvent = {},
                        onBack = {},
                    )
                }
            }
        }
    }
}
