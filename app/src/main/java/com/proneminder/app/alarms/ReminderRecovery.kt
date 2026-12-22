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
            val hasSnooze = original.snoozedUntil?.let { it > 0L } == true
            if (hasSnooze && original.snoozedUntil!! > now) {
                // A future snooze is a temporary alert time; never use it to advance the recurrence anchor.
                ReminderScheduler.schedule(context, original)
                return@forEach
            }

            val current = if (hasSnooze) {
                // An expired snooze must not bypass overdue/recurrence recovery. Clear it
                // with a compare-and-set so a concurrent new snooze is never overwritten.
                val cleared = dao.clearExpiredSnoozeIfCurrent(original.id, original.scheduledAt, now)
                if (cleared != 1) return@forEach
                original.copy(snoozedUntil = null)
            } else original

            if (current.scheduledAt > now) {
                ReminderScheduler.schedule(context, current)
                return@forEach
            }

            if (current.repeatRule == "Never") {
                val changed = dao.markOneTimeOverdueIfCurrent(current.id, current.scheduledAt)
                if (changed == 1) ReminderScheduler.cancel(context, current.id)
                return@forEach
            }

            // The original due occurrence is missed too. Count it once, then count
            // each additional past occurrence while searching for the next future one.
            // Keep one stable anchor throughout the entire catch-up loop so a short
            // month (or a non-leap year) cannot permanently shift the recurrence date.
            var cursor = current.copy(
                recurrenceAnchorAt = current.recurrenceAnchorAt ?: current.scheduledAt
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
                        current.id, current.scheduledAt, candidate, missedOccurrences
                    )
                    if (changed == 1) {
                        val recovered = dao.getById(current.id)
                        if (recovered != null) ReminderScheduler.schedule(context, recovered)
                    }
                }
                candidate == null -> {
                    val changed = dao.completeRecoveredOccurrencesIfCurrent(
                        current.id, current.scheduledAt, missedOccurrences
                    )
                    if (changed == 1) ReminderScheduler.cancel(context, current.id)
                }
                else -> {
                    // The catch-up safety cap was reached while occurrences were still past.
                    // Keep the last missed occurrence visible for review, without racing user actions.
                    val changed = dao.keepRecoveryOverdueIfCurrent(
                        current.id, current.scheduledAt, cursor.scheduledAt, missedOccurrences
                    )
                    if (changed == 1) ReminderScheduler.cancel(context, current.id)
                }
            }
        }
    }

    private const val MAX_CATCH_UP_OCCURRENCES = 1000
}
