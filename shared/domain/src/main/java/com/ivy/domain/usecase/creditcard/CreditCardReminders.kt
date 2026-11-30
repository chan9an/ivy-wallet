package com.ivy.domain.usecase.creditcard

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When to remind about a due date: `remindDaysBefore` days before (per card, default 3) and on the day itself,
 * at [REMIND_AT]. Also the once-per-cycle safe-cap nudge rule.
 */
object CreditCardReminders {
    const val DEFAULT_DAYS_BEFORE = 3
    const val MAX_DAYS_BEFORE = 14
    const val DEFAULT_NUDGE_PERCENT = 80
    val REMIND_AT: LocalTime = LocalTime.of(9, 0)

    fun daysBefore(remindDaysBefore: Int): List<Long> =
        listOf(remindDaysBefore.coerceIn(0, MAX_DAYS_BEFORE).toLong(), 0L).distinct()

    data class Reminder(val date: LocalDate, val daysBefore: Long, val dueDate: LocalDate) {
        /** Stable id used to show each reminder only once. */
        val key: String get() = "${dueDate}_$daysBefore"
    }

    data class Scheduled(val reminder: Reminder, val at: LocalDateTime)

    /** Reminders for [cycle]'s next due date that are on or after [today], soonest first. */
    fun upcoming(
        cycle: BillingCycle,
        today: LocalDate,
        remindDaysBefore: Int = DEFAULT_DAYS_BEFORE,
    ): List<Reminder> =
        daysBefore(remindDaysBefore)
            .map { Reminder(cycle.nextDueDate.minusDays(it), it, cycle.nextDueDate) }
            .filter { it.date >= today }
            .sortedBy { it.date }

    /**
     * The next reminder to schedule and when, skipping ones already shown ([isShown]). Looks at the current
     * and the following due date, so there is always something scheduled after the due-day reminder fires.
     * A reminder for today whose time has passed is due immediately (`at` = [now]).
     */
    fun nextToSchedule(
        statementDay: Int,
        dueDay: Int,
        now: LocalDateTime,
        remindDaysBefore: Int = DEFAULT_DAYS_BEFORE,
        isShown: (Reminder) -> Boolean,
    ): Scheduled? {
        val today = now.toLocalDate()
        val cycle = BillingCycle.of(statementDay, dueDay, today)
        val following = BillingCycle.of(statementDay, dueDay, cycle.nextDueDate.plusDays(1))
        return (upcoming(cycle, today, remindDaysBefore) + upcoming(following, today, remindDaysBefore))
            .distinctBy { it.key }
            .filterNot(isShown)
            .minByOrNull { it.date }
            ?.let { reminder ->
                val at = reminder.date.atTime(REMIND_AT)
                Scheduled(reminder, if (at < now) now else at)
            }
    }

    /** True when this cycle's spend reached [capNudgeAt] % of the safe cap (`null` = nudge off, or no cap). */
    fun shouldNudge(status: CreditCardStatus, capNudgeAt: Int?): Boolean {
        val used = status.safeCapUtilizationPercent
        return capNudgeAt != null && used != null && used >= capNudgeAt
    }

    /** Stable id of the nudge for one cycle, so it is shown once per cycle. */
    fun nudgeKey(cycle: BillingCycle): String = "nudge_${cycle.cycleStart}"
}
