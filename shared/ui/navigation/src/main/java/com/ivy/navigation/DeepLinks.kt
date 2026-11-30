package com.ivy.navigation

import com.ivy.base.model.TransactionType
import com.ivy.data.model.CreditCardId
import java.util.UUID

/**
 * Intent contract for launcher shortcuts (`app/src/main/res/xml/shortcuts.xml`) and notifications.
 * An intent with [EXTRA_OPEN_SCREEN] opens that screen on top of [MainScreen], so Back returns Home.
 */
object DeepLinks {
    const val ACTION_OPEN_SCREEN = "ivy.wallet.intent.action.open_screen"
    const val EXTRA_OPEN_SCREEN = "open_screen_extra"
    const val EXTRA_CREDIT_CARD_ID = "credit_card_id_extra"

    const val TARGET_AI_PASTE = "ai_paste"
    const val TARGET_ADD_EXPENSE = "add_expense"
    const val TARGET_PEOPLE = "people"
    const val TARGET_REPORTS = "reports"
    const val TARGET_CREDIT_CARDS = "credit_cards"

    /** The screen for [target], or `null` if it's unknown (then the app just opens Home). */
    fun screenFor(target: String?, creditCardId: String? = null): Screen? = when (target?.trim()?.lowercase()) {
        TARGET_AI_PASTE -> AiPasteScreen
        TARGET_ADD_EXPENSE -> EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE)
        TARGET_PEOPLE -> PeopleScreen
        TARGET_REPORTS -> ReportScreen
        TARGET_CREDIT_CARDS -> CreditCardsScreen(focusCardId = creditCardId?.toUuidOrNull()?.let(::CreditCardId))
        else -> null
    }

    private fun String.toUuidOrNull(): UUID? = runCatching { UUID.fromString(this) }.getOrNull()
}
