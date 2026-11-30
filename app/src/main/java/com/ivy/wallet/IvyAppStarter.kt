package com.ivy.wallet

import android.content.Context
import android.content.Intent
import com.ivy.base.model.TransactionType
import com.ivy.domain.AppStarter
import com.ivy.navigation.DeepLinks
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject

class IvyAppStarter @Inject constructor(
    @ApplicationContext
    private val context: Context
) : AppStarter {

    override fun getRootIntent(): Intent {
        return Intent(context, RootActivity::class.java)
    }

    override fun defaultStartIntent(): Intent {
        return getRootIntent().apply {
            applyWidgetStartFlags()
        }
    }

    override fun addTransactionStartIntent(type: TransactionType): Intent {
        return getRootIntent().apply {
            // A distinct action per type keeps the widgets' PendingIntents apart,
            // because Intent.filterEquals() ignores extras.
            action = "$ACTION_ADD_TRANSACTION_PREFIX${type.name}"
            putExtra(RootViewModel.EXTRA_ADD_TRANSACTION_TYPE, type)
            applyWidgetStartFlags()
        }
    }

    override fun creditCardIntent(cardId: UUID): Intent {
        return getRootIntent().apply {
            // Unique per card so each card's notification keeps its own PendingIntent.
            action = "$ACTION_OPEN_CREDIT_CARD_PREFIX$cardId"
            putExtra(DeepLinks.EXTRA_OPEN_SCREEN, DeepLinks.TARGET_CREDIT_CARDS)
            putExtra(DeepLinks.EXTRA_CREDIT_CARD_ID, cardId.toString())
            applyWidgetStartFlags()
        }
    }

    private fun Intent.applyWidgetStartFlags() {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }

    private companion object {
        const val ACTION_ADD_TRANSACTION_PREFIX = "com.ivy.wallet.ACTION_ADD_TRANSACTION_"
        const val ACTION_OPEN_CREDIT_CARD_PREFIX = "com.ivy.wallet.ACTION_OPEN_CREDIT_CARD_"
    }
}
