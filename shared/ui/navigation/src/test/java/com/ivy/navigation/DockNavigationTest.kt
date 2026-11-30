package com.ivy.navigation

import com.ivy.ui.neo.components.DockTab
import io.kotest.matchers.shouldBe
import org.junit.Test

class DockNavigationTest {

    @Test
    fun `switching tabs keeps only Home underneath`() {
        val nav = Navigation()
        nav.navigateTo(MainScreen)
        nav.navigateTo(AiPasteScreen)

        nav.openDockTab(DockTab.PEOPLE)
        nav.currentScreen shouldBe PeopleScreen

        nav.openDockTab(DockTab.REPORTS)
        nav.currentScreen shouldBe ReportScreen

        nav.back() shouldBe true
        nav.currentScreen shouldBe MainScreen
        nav.back() shouldBe false
    }

    @Test
    fun `home tab clears the stack`() {
        val nav = Navigation()
        nav.navigateTo(MainScreen)
        nav.openDockTab(DockTab.CARDS)
        nav.currentScreen shouldBe CreditCardsScreen(focusCardId = null)

        nav.openDockTab(DockTab.HOME)

        nav.currentScreen shouldBe MainScreen
        nav.back() shouldBe false
    }
}
