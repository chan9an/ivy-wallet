package com.ivy.creditcards.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.domain.usecase.creditcard.CreditCardOverviewLoader
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.UUID

/**
 * Shows today's due-date reminder (and, if reached, the safe-cap nudge) for one card, then schedules the next
 * reminder. A plain [CoroutineWorker] that gets its dependencies through a Hilt [EntryPoint]: WorkManager can
 * always create it with its default (Context, WorkerParameters) constructor, no `@HiltWorker` codegen needed.
 */
class CreditCardReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun overviewLoader(): CreditCardOverviewLoader
        fun scheduler(): CreditCardReminderScheduler
        fun notifier(): CreditCardNotifier
    }

    override suspend fun doWork(): Result {
        val cardId = inputData.getString(KEY_CARD_ID)?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        if (cardId != null) {
            val deps = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
            deps.overviewLoader().load(cardId)?.let { overview ->
                deps.notifier().remindDueToday(overview)
                deps.notifier().nudgeIfNeeded(overview)
            }
            // Always: also cancels the job of a deleted card or one with reminders turned off.
            deps.scheduler().reschedule(cardId, fromWorker = true)
        }
        return Result.success()
    }

    companion object {
        const val KEY_CARD_ID = "card_id"
    }
}
