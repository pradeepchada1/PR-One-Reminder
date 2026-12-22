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
                dao.setStatus(original.id, "Overdue")
                ReminderScheduler.cancel(context, original.id)
                return@forEach
            }

            var cursor = original
            var candidate = RecurrenceEngine.next(cursor)
            var skipped = 0

            while (candidate != null && candidate <= now && skipped < MAX_CATCH_UP_OCCURRENCES) {
                cursor = cursor.copy(
                    scheduledAt = candidate,
                    completedOccurrences = cursor.completedOccurrences + 1
                )
                skipped++
                candidate = RecurrenceEngine.next(cursor)
            }

            if (candidate != null && candidate > now) {
                val recovered = cursor.copy(
                    scheduledAt = candidate,
                    completedOccurrences = cursor.completedOccurrences + 1,
                    status = "Pending"
                )
                dao.update(recovered)
                ReminderScheduler.schedule(context, recovered)
            } else if (candidate != null) {
                // The catch-up safety cap was reached while occurrences were still past.
                // Keep the reminder visible for review instead of leaving it unschedulable.
                dao.update(cursor.copy(status = "Overdue"))
                ReminderScheduler.cancel(context, original.id)
            } else {
                dao.setStatus(original.id, "Completed")
                ReminderScheduler.cancel(context, original.id)
            }
        }
    }

    private const val MAX_CATCH_UP_OCCURRENCES = 1000
}
