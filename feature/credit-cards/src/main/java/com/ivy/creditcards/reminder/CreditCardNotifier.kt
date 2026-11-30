package com.ivy.creditcards.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ivy.base.time.TimeProvider
import com.ivy.creditcards.money
import com.ivy.creditcards.short
import com.ivy.domain.AppStarter
import com.ivy.domain.usecase.creditcard.CreditCardOverview
import com.ivy.domain.usecase.creditcard.CreditCardOverviewLoader
import com.ivy.domain.usecase.creditcard.CreditCardReminders
import com.ivy.ui.R
import com.ivy.ui.privacy.PrivacyModeController
import com.ivy.wallet.android.notification.IvyNotificationChannel
import com.ivy.wallet.android.notification.NotificationService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Posts credit card notifications: due-date reminders and the once-per-cycle safe-cap nudge. Checks the
 * POST_NOTIFICATIONS permission (Android 13+) and that notifications are enabled; leaves amounts out while
 * privacy mode is on. Tapping opens the card.
 */
@Singleton
class CreditCardNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val overviewLoader: CreditCardOverviewLoader,
    private val reminderLog: ReminderLog,
    private val notificationService: NotificationService,
    private val appStarter: AppStarter,
    private val privacyMode: PrivacyModeController,
    private val timeProvider: TimeProvider,
) {
    /** Shows today's due reminder for [overview] if one is due and not shown yet. */
    fun remindDueToday(overview: CreditCardOverview) {
        if (!overview.card.remindersEnabled) return
        val cardId = overview.card.id
        val today = timeProvider.localDateNow()
        val dueToday = CreditCardReminders.upcoming(overview.status.cycle, today, overview.card.remindDaysBefore)
            .filter { it.date == today && !reminderLog.isShown(cardId, it) }
        dueToday.minByOrNull { it.daysBefore }?.let { reminder ->
            // Linked cards whose billed dues are paid don't need it; standalone cards can't know, so remind.
            if (overview.accountName == null || overview.status.billedRemaining.signum() > 0) {
                notifyDue(overview, reminder)
            }
            dueToday.forEach { reminderLog.markShown(cardId, it, today) }
        }
    }

    /** Checks every card's safe-cap nudge (called on app start and by the reminder jobs). */
    suspend fun checkNudges() {
        overviewLoader.loadAll().forEach(::nudgeIfNeeded)
    }

    fun nudgeIfNeeded(overview: CreditCardOverview) {
        val key = CreditCardReminders.nudgeKey(overview.status.cycle)
        val percent = overview.status.safeCapUtilizationPercent
        val due = CreditCardReminders.shouldNudge(overview.status, overview.card.capNudgeAt) &&
            percent != null && !reminderLog.isShown(overview.card.id, key)
        if (!due) return
        reminderLog.markShown(overview.card.id, key, timeProvider.localDateNow())
        post(
            overview = overview,
            title = context.getString(R.string.credit_card_nudge_title, overview.card.name),
            text = context.getString(R.string.credit_card_nudge_text, percent),
            idOffset = NUDGE_ID_OFFSET,
        )
    }

    private fun notifyDue(overview: CreditCardOverview, reminder: CreditCardReminders.Reminder) {
        val amount = money(overview.status.billedRemaining, overview.currency)
        val text = when {
            privacyMode.enabled.value || overview.status.billedRemaining.signum() == 0 ->
                context.getString(R.string.credit_card_notification_check)
            reminder.daysBefore == 0L -> context.getString(R.string.credit_card_notification_due_today, amount)
            else -> context.getString(
                R.string.credit_card_notification_due_in,
                amount,
                reminder.daysBefore.toInt(),
                reminder.dueDate.short(),
            )
        }
        post(overview, context.getString(R.string.credit_card_notification_title, overview.card.name), text, 0)
    }

    private fun post(overview: CreditCardOverview, title: String, text: String, idOffset: Int) {
        if (!canPostNotifications()) return
        val card = overview.card
        val notification = notificationService
            .defaultIvyNotification(channel = IvyNotificationChannel.CREDIT_CARD_DUE)
            .setContentTitle(title)
            .setContentText(text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    card.id.hashCode(),
                    appStarter.creditCardIntent(card.id),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            )
        notificationService.showNotification(notification, NOTIFICATION_ID_BASE + idOffset + card.id.hashCode())
    }

    private fun canPostNotifications(): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private companion object {
        /** Keeps clear of the daily transaction reminder (id 1). */
        const val NOTIFICATION_ID_BASE = 10_000
        const val NUDGE_ID_OFFSET = 1
    }
}
