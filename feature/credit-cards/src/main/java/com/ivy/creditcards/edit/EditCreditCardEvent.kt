package com.ivy.creditcards.edit

import com.ivy.data.model.AccountId
import com.ivy.domain.usecase.creditcard.CreditCardNetwork
import com.ivy.ui.neo.NeoCardFace

sealed interface EditCreditCardEvent {
    data class NameChanged(val name: String) : EditCreditCardEvent
    data class NetworkChanged(val network: CreditCardNetwork) : EditCreditCardEvent

    @Suppress("DataClassTypedIDs") // already typed ids; detekt-explicit 0.0.8 flags every `*Id` name
    data class AccountChanged(val accountId: AccountId?) : EditCreditCardEvent
    data class LimitChanged(val text: String) : EditCreditCardEvent
    data class CapEnabledChanged(val enabled: Boolean) : EditCreditCardEvent
    data class CapChanged(val cap: Int) : EditCreditCardEvent
    data class StatementBalanceChanged(val text: String) : EditCreditCardEvent
    data class StatementDayChanged(val day: Int) : EditCreditCardEvent
    data class DueDayChanged(val day: Int) : EditCreditCardEvent
    data class RemindersChanged(val enabled: Boolean) : EditCreditCardEvent
    data class LastDigitsChanged(val digits: String) : EditCreditCardEvent
    data class FaceChanged(val face: NeoCardFace) : EditCreditCardEvent
    data class RemindDaysBeforeChanged(val days: Int) : EditCreditCardEvent
    data object Save : EditCreditCardEvent
    data object Delete : EditCreditCardEvent
    data class ShowDeleteConfirm(val show: Boolean) : EditCreditCardEvent
}
