package com.ivy.creditcards.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.CreditCardDao
import com.ivy.data.db.entity.CreditCardEntity
import com.ivy.domain.usecase.creditcard.CreditCardReminders
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.Duration
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps exactly one pending WorkManager job per card: the next reminder from
 * [CreditCardReminders.nextToSchedule] (3 days before and on the due date, 09:00 local). WorkManager persists
 * jobs across reboots; the app also reschedules everything on start, so edits and time-zone changes are picked up.
 */
@Singleton
class CreditCardReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val creditCardDao: CreditCardDao,
    private val reminderLog: ReminderLog,
    private val notifier: Lazy<CreditCardNotifier>,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) {
    private val workManager: WorkManager get() = WorkManager.getInstance(context)

    /** On app start: every card's next reminder, plus any safe-cap nudge that became due. */
    suspend fun rescheduleAll() {
        runSafely {
            withContext(dispatchers.io) { creditCardDao.findAll() }.forEach { schedule(it, fromWorker = false) }
            notifier.get().checkNudges()
        }
    }

    /** Call after a card was saved. [fromWorker] = called by the card's own running reminder job. */
    suspend fun reschedule(cardId: UUID, fromWorker: Boolean = false) {
        runSafely {
            val card = withContext(dispatchers.io) { creditCardDao.findById(cardId) }
            if (card == null) cancel(cardId) else schedule(card, fromWorker)
        }
    }

    fun cancel(cardId: UUID) {
        runCatching {
            workManager.cancelUniqueWork(workName(cardId))
            reminderLog.clear(cardId)
        }
    }

    private fun schedule(card: CreditCardEntity, fromWorker: Boolean) {
        if (!card.remindersEnabled) {
            workManager.cancelUniqueWork(workName(card.id))
            return
        }
        val now = timeProvider.localNow()
        val next = CreditCardReminders.nextToSchedule(
            statementDay = card.statementDay,
            dueDay = card.dueDay,
            now = now,
            remindDaysBefore = card.remindDaysBefore,
        ) {
            reminderLog.isShown(card.id, it)
        }
        if (next == null) {
            workManager.cancelUniqueWork(workName(card.id))
            return
        }
        val request = OneTimeWorkRequestBuilder<CreditCardReminderWorker>()
            .setInitialDelay(Duration.between(now, next.at).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(CreditCardReminderWorker.KEY_CARD_ID to card.id.toString()))
            .addTag(TAG)
            .build()
        // REPLACE from inside the running job would cancel that job, so it chains the next one instead.
        val policy = if (fromWorker) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
        workManager.enqueueUniqueWork(workName(card.id), policy, request)
    }

    private inline fun runSafely(block: () -> Unit) {
        // Reminders must never crash the app, e.g. when WorkManager isn't initialized in tests.
        @Suppress("TooGenericExceptionCaught")
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Couldn't schedule credit card reminders")
        }
    }

    companion object {
        const val TAG = "credit_card_reminder"
        fun workName(cardId: UUID): String = "credit_card_reminder_$cardId"
    }
}
