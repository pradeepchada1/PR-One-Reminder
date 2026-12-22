package com.pronereminder.app.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pronereminder.app.data.ReminderDatabase
import com.pronereminder.app.util.RecurrenceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = ReminderDatabase.get(context).reminderDao()
                val now = System.currentTimeMillis()
                dao.pendingAll().forEach { original ->
                    if (original.scheduledAt > now) {
                        ReminderScheduler.schedule(context, original)
                    } else if (original.repeatRule != "Never") {
                        var current = original
                        var nextAt = RecurrenceEngine.next(current)
                        var skipped = 0
                        while (nextAt != null && nextAt <= now && skipped < 1000) {
                            current = current.copy(
                                scheduledAt = nextAt,
                                completedOccurrences = current.completedOccurrences + 1
                            )
                            skipped++
                            nextAt = RecurrenceEngine.next(current)
                        }
                        if (nextAt != null) {
                            val recovered = current.copy(scheduledAt = nextAt, status = "Pending")
                            dao.update(recovered)
                            ReminderScheduler.schedule(context, recovered)
                        } else {
                            dao.setStatus(original.id, "Completed")
                            ReminderScheduler.cancel(context, original.id)
                        }
                    } else {
                        dao.setStatus(original.id, "Overdue")
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
