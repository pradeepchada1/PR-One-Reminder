package com.pronereminder.app.alarms

import android.content.Context
import com.pronereminder.app.data.ReminderDatabase
import com.pronereminder.app.util.RecurrenceEngine

/**
 * Repairs pending schedules after the app starts or Android broadcasts a recovery event.
 * Missed repeating occurrences are advanced without creating duplicate reminder rows.
 */
object ReminderRecovery {
    suspend fun restore(context: Context) {
        val dao = ReminderDatabase.get(context).reminderDao()
        val now = System.currentTimeMillis()

        dao.pendingAll().forEach { original ->
            if (original.snoozedUntil != null && original.snoozedUntil > 0L) {
                // A snooze is a temporary alert time; never use it to advance the recurrence anchor.
                ReminderScheduler.schedule(context, original)
                return@forEach
            }
            if (original.scheduledAt > now) {
                ReminderScheduler.schedule(context, original)
                return@forEach
            }

            if (original.repeatRule == "Never") {
                val changed = dao.markOneTimeOverdueIfCurrent(original.id, original.scheduledAt)
                if (changed == 1) ReminderScheduler.cancel(context, original.id)
                return@forEach
            }

            // The original due occurrence is missed too. Count it once, then count
            // each additional past occurrence while searching for the next future one.
            // Keep one stable anchor throughout the entire catch-up loop so a short
            // month (or a non-leap year) cannot permanently shift the recurrence date.
            var cursor = original.copy(
                recurrenceAnchorAt = original.recurrenceAnchorAt ?: original.scheduledAt
            )
            var missedOccurrences = 1
            var candidate = RecurrenceEngine.next(cursor)

            while (candidate != null && candidate <= now && missedOccurrences < MAX_CATCH_UP_OCCURRENCES) {
                cursor = cursor.copy(
                    scheduledAt = candidate,
                    completedOccurrences = cursor.completedOccurrences + 1
                )
                missedOccurrences++
                candidate = RecurrenceEngine.next(cursor)
            }

            when {
                candidate != null && candidate > now -> {
                    val changed = dao.recoverToNextOccurrenceIfCurrent(
                        original.id, original.scheduledAt, candidate, missedOccurrences
                    )
                    if (changed == 1) {
                        val recovered = dao.getById(original.id)
                        if (recovered != null) ReminderScheduler.schedule(context, recovered)
                    }
                }
                candidate == null -> {
                    val changed = dao.completeRecoveredOccurrencesIfCurrent(
                        original.id, original.scheduledAt, missedOccurrences
                    )
                    if (changed == 1) ReminderScheduler.cancel(context, original.id)
                }
                else -> {
                    // The catch-up safety cap was reached while occurrences were still past.
                    // Keep the last missed occurrence visible for review, without racing user actions.
                    val changed = dao.keepRecoveryOverdueIfCurrent(
                        original.id, original.scheduledAt, cursor.scheduledAt, missedOccurrences
                    )
                    if (changed == 1) ReminderScheduler.cancel(context, original.id)
                }
            }
        }
    }

    private const val MAX_CATCH_UP_OCCURRENCES = 1000
}