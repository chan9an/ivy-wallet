package com.ivy.loans.people

import androidx.compose.runtime.Immutable

@Immutable
sealed interface PeopleEvent {
    data object ToggleShowSettled : PeopleEvent
    data class TogglePerson(val key: String) : PeopleEvent

    /** Records repayments for everything still open with this person (see [PersonSettler]). */
    data class SettlePerson(val key: String) : PeopleEvent

    /** Reverts the last [SettlePerson]. */
    data object UndoSettle : PeopleEvent
}
