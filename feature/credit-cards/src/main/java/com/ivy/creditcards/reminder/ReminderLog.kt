package com.ivy.creditcards.reminder

import android.content.Context
import com.ivy.domain.usecase.creditcard.CreditCardReminders
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remembers which reminders were already shown, so rescheduling (on every app start) never repeats one.
 * On-device only, in its own SharedPreferences file; not part of the backup.
 */
@Singleton
class ReminderLog @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isShown(cardId: UUID, reminder: CreditCardReminders.Reminder): Boolean = isShown(cardId, reminder.key)

    fun markShown(cardId: UUID, reminder: CreditCardReminders.Reminder, today: LocalDate): Unit =
        markShown(cardId, reminder.key, today)

    /** [itemKey] starts with the date it is about (`yyyy-MM-dd…` or `nudge_yyyy-MM-dd`), used for pruning. */
    fun isShown(cardId: UUID, itemKey: String): Boolean = prefs.getBoolean("$cardId$SEPARATOR$itemKey", false)

    fun markShown(cardId: UUID, itemKey: String, today: LocalDate) {
        val editor = prefs.edit().putBoolean("$cardId$SEPARATOR$itemKey", true)
        // Drop entries for due dates long gone so the file doesn't grow forever.
        prefs.all.keys
            .filter { dueDateOf(it)?.isBefore(today.minusDays(KEEP_DAYS)) == true }
            .forEach(editor::remove)
        editor.apply()
    }

    fun clear(cardId: UUID) {
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("$cardId$SEPARATOR") }.forEach(editor::remove)
        editor.apply()
    }

    private fun dueDateOf(key: String): LocalDate? = runCatching {
        LocalDate.parse(key.substringAfter(SEPARATOR).removePrefix(NUDGE_PREFIX).substringBefore("_"))
    }.getOrNull()

    private companion object {
        const val PREFS_NAME = "ivy_credit_card_reminders"
        const val SEPARATOR = "|"
        const val KEEP_DAYS = 90L
        const val NUDGE_PREFIX = "nudge_"
    }
}
