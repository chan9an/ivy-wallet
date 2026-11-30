package com.ivy.loans.people

import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.data.model.LoanType
import com.ivy.ui.neo.NeoTheme
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.util.UUID

@RunWith(TestParameterInjector::class)
class PeopleScreenPaparazziTest(
    @TestParameter private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    private val asha = PersonUi(
        key = "asha",
        name = "Asha",
        status = PersonStatus.OWES_YOU,
        amount = "1,200.00 INR",
        expanded = true,
        loans = persistentListOf(
            PersonLoanUi(
                loanId = UUID.randomUUID(),
                type = LoanType.LEND,
                note = "Goa trip",
                remaining = "1,200.00 INR",
                total = "2,000.00 INR",
                paid = "800.00 INR",
                settled = false,
                history = persistentListOf(
                    HistoryEntryUi(
                        "2026-11-20 18:10",
                        "Part payment",
                        "800.00 INR",
                        isIncrease = false,
                        isInterest = false
                    ),
                    HistoryEntryUi(
                        "2026-11-02 21:30",
                        "Goa trip",
                        "2,000.00 INR",
                        isIncrease = true,
                        isInterest = false
                    ),
                ),
            )
        ),
        netAmount = BigDecimal("1200"),
        total = BigDecimal("2000"),
        paid = BigDecimal("800"),
        remaining = BigDecimal("1200"),
        repaidFraction = 0.4f,
    )
    private val ravi = asha.copy(
        key = "ravi",
        name = "Ravi",
        status = PersonStatus.YOU_OWE,
        expanded = false,
        netAmount = BigDecimal("650"),
    )

    @Test
    fun `people bento and an expanded person`() {
        snapshot(theme) {
            NeoTheme(darkTheme = theme == PaparazziTheme.Dark) {
                PeopleUi(
                    state = PeopleState(
                        loading = false,
                        currency = "INR",
                        owedToYou = "",
                        youOwe = "",
                        people = persistentListOf(asha, ravi),
                        showSettled = false,
                        settledCount = 2,
                        totalPeople = 4,
                        currencyPrefix = "₹",
                        owedToYouAmount = BigDecimal("1200"),
                        youOweAmount = BigDecimal("650"),
                        netAmount = BigDecimal("550"),
                        justSettled = null,
                    ),
                    onEvent = {},
                    onOpenLoan = {},
                )
            }
        }
    }
}
