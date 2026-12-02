package com.ivy.accounts

sealed interface AccountsEvent {
    data class OnReorder(val reorderedList: List<com.ivy.legacy.data.model.AccountData>) :
        AccountsEvent
    data class OnReorderModalVisible(val reorderVisible: Boolean) : AccountsEvent
    data class OnCardsReorderVisible(val visible: Boolean) : AccountsEvent
    data class OnReorderCards(val reordered: List<AccountCardUi>) : AccountsEvent
}
