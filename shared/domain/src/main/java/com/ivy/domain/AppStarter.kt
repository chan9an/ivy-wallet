package com.ivy.domain

import android.content.Intent
import com.ivy.base.model.TransactionType
import java.util.UUID

/**
 * A component used to start the **RootActivity** without knowing about it.
 */
interface AppStarter {
    fun getRootIntent(): Intent
    fun defaultStartIntent(): Intent
    fun addTransactionStartIntent(type: TransactionType): Intent

    /** Opens the credit cards screen focused on [cardId] (used by due-date reminders). */
    fun creditCardIntent(cardId: UUID): Intent
}
