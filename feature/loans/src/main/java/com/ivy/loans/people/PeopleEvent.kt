package com.ivy.loans.people

import androidx.compose.runtime.Immutable

@Immutable
sealed interface PeopleEvent {
    data object ToggleShowSettled : PeopleEvent
    data class TogglePerson(val key: String) : PeopleEvent
}
