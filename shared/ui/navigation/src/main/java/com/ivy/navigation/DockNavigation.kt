package com.ivy.navigation

import com.ivy.ui.neo.components.DockTab

/** The screen behind each tab of the floating dock. */
fun DockTab.screen(): Screen = when (this) {
    DockTab.HOME -> MainScreen
    DockTab.CARDS -> CreditCardsScreen(focusCardId = null)
    DockTab.PEOPLE -> PeopleScreen
    DockTab.REPORTS -> ReportScreen
}

/**
 * Switches top-level destinations: the back stack becomes Home → [tab], so Back from any tab returns Home and
 * tabs never pile up. Selecting the current tab does nothing.
 */
fun Navigation.openDockTab(tab: DockTab) {
    val target = tab.screen()
    if (currentScreen == target) return
    resetBackStack()
    navigateTo(MainScreen)
    if (target != MainScreen) navigateTo(target)
}
