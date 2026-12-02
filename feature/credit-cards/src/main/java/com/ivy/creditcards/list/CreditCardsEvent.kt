package com.ivy.creditcards.list

import com.ivy.data.model.AccountId

sealed interface CreditCardsEvent {
    data object Reload : CreditCardsEvent
    data class SelectCard(val index: Int) : CreditCardsEvent
    data class SelectGuardrailTab(val tab: Int) : CreditCardsEvent
    data class SetCap(val cap: Int) : CreditCardsEvent
    data class SetDueDay(val day: Int) : CreditCardsEvent
    data class SetStatementDay(val day: Int) : CreditCardsEvent
    data class SetReminders(val enabled: Boolean) : CreditCardsEvent
    data class SetCapNudge(val enabled: Boolean) : CreditCardsEvent

    @Suppress("DataClassTypedIDs") // already typed ids; detekt-explicit 0.0.8 flags every `*Id` name
    data class SelectPayFrom(val account: AccountId) : CreditCardsEvent
    data object PayBill : CreditCardsEvent
    data object UndoPayment : CreditCardsEvent
}
