package com.ivy.creditcards.edit

import androidx.compose.runtime.Immutable
import com.ivy.data.model.AccountId
import com.ivy.domain.usecase.creditcard.CreditCardNetwork
import com.ivy.ui.neo.NeoCardFace
import kotlinx.collections.immutable.ImmutableList

enum class EditCreditCardError { NAME, LIMIT, STATEMENT_BALANCE }

@Immutable
@Suppress("DataClassTypedIDs") // already typed ids; detekt-explicit 0.0.8 flags every `*Id` name
data class AccountOptionUi(val id: AccountId, val name: String, val currency: String)

@Immutable
@Suppress("DataClassTypedIDs") // already typed ids; detekt-explicit 0.0.8 flags every `*Id` name
data class EditCreditCardState(
    val loading: Boolean,
    val isNew: Boolean,
    val name: String,
    val network: CreditCardNetwork,
    val accounts: ImmutableList<AccountOptionUi>,
    /** `null` = standalone. */
    val accountId: AccountId?,
    val currency: String,
    val limitText: String,
    val capEnabled: Boolean,
    /** Whole currency units; the dial is disabled while the limit isn't set. */
    val cap: Int,
    val capMax: Int,
    val capStep: Int,
    val statementBalanceText: String,
    /** The statement the entered balance belongs to, e.g. "5 Nov". */
    val statementDateLabel: String,
    val statementDay: Int,
    val dueDay: Int,
    val remindersEnabled: Boolean,
    /** Up to 4 digits for the card face. */
    val lastDigits: String,
    val face: NeoCardFace,
    val remindDaysBefore: Int,
    val errors: ImmutableList<EditCreditCardError>,
    val showDeleteConfirm: Boolean,
    /** Saved or deleted: the screen goes back. */
    val done: Boolean,
)
