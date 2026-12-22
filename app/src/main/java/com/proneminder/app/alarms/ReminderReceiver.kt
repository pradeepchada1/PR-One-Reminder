package com.pronereminder.app.alarms

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pronereminder.app.MainActivity
import com.pronereminder.app.R
import com.pronereminder.app.data.ReminderDatabase
import com.pronereminder.app.util.RecurrenceEngine
import com.pronereminder.app.ui.RingingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == ACTION_SNOOZE || action == ACTION_DISMISS || action == ACTION_COMPLETE) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val id = intent.getLongExtra("id", -1L)
                    if (id < 0L) return@launch
                    val dao = ReminderDatabase.get(context).reminderDao()
                    val reminder = dao.getById(id) ?: return@launch
                    // Ignore stale/repeated taps once this occurrence has advanced.
                    val expectedAt = intent.getLongExtra("scheduledAt", -1L)
                    if (expectedAt > 0L && reminder.scheduledAt != expectedAt) return@launch
                    when (action) {
                        ACTION_SNOOZE -> {
                            // Accept only the first snooze action for this occurrence.
                            if ((reminder.status == "Pending" || reminder.status == "Overdue") && reminder.snoozedUntil == null) {
                                val snoozed = reminder.copy(
                                    snoozedUntil = System.currentTimeMillis() + SNOOZE_MINUTES * 60_000L + reminder.leadMinutes * 60_000L,
                                    status = "Pending"
                                )
                                dao.update(snoozed)
                                ReminderScheduler.schedule(context, snoozed)
                            }
                        }
                        ACTION_DISMISS, ACTION_COMPLETE -> {
                            ReminderScheduler.cancel(context, id)
                            if (reminder.repeatRule != "Never") {
                                val nextAt = RecurrenceEngine.next(reminder)
                                if (nextAt != null) {
                                    val nextReminder = reminder.copy(
                                        scheduledAt = nextAt,
                                        snoozedUntil = null,
                                        completedOccurrences = reminder.completedOccurrences + 1,
                                        status = "Pending"
                                    )
                                    dao.update(nextReminder)
                                    ReminderScheduler.schedule(context, nextReminder)
                                } else {
                                    dao.setStatus(id, "Completed")
                                }
                            } else {
                                dao.setStatus(id, "Completed")
                            }
                        }
                    }
                    NotificationManagerCompat.from(context).cancel(id.toInt())
                    if (action == ACTION_SNOOZE || action == ACTION_DISMISS) {
                        val stop = Intent(context, RingingActivity::class.java)
                            .setAction(RingingActivity.ACTION_STOP_RINGING)
                            .putExtra("id", id)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        try { context.startActivity(stop) } catch (_: Exception) { }
                    }
                } finally {
                    pending.finish()
                }
            }
            return
        }

        NotificationHelper.createChannel(context)
        val id = intent.getLongExtra("id", System.currentTimeMillis())
        val title = intent.getStringExtra("title") ?: "Your reminder"
        val isAlarm = intent.getBooleanExtra("alarm", false)
        val destination = if (isAlarm) Intent(context, RingingActivity::class.java) else Intent(context, MainActivity::class.java)
        destination.putExtra("id", id).putExtra("scheduledAt", intent.getLongExtra("scheduledAt", -1L)).putExtra("title", title).putExtra("soundUri", intent.getStringExtra("soundUri")).putExtra("vibration", intent.getBooleanExtra("vibration", true)).putExtra("volume", intent.getFloatExtra("volume", 1.0f))
        val open = PendingIntent.getActivity(context, id.toInt(), destination, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_one_reminder)
            .setContentTitle(title)
            .setContentText(if (isAlarm) "Alarm is ringing" else "It's time. Never miss what matters.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (isAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(!isAlarm)
            .setContentIntent(open)
            .setFullScreenIntent(if (isAlarm) open else null, isAlarm)

        if (isAlarm) {
            builder.addAction(
                R.drawable.ic_one_reminder,
                "Snooze 10 min",
                actionPendingIntent(context, id, intent.getLongExtra("scheduledAt", -1L), ACTION_SNOOZE, 1)
            )
            builder.addAction(
                R.drawable.ic_one_reminder,
                "Dismiss",
                actionPendingIntent(context, id, intent.getLongExtra("scheduledAt", -1L), ACTION_DISMISS, 2)
            )
        } else {
            builder.addAction(
                R.drawable.ic_one_reminder,
                "Complete",
                actionPendingIntent(context, id, intent.getLongExtra("scheduledAt", -1L), ACTION_COMPLETE, 3)
            )
        }
        try { NotificationManagerCompat.from(context).notify(id.toInt(), builder.build()) } catch (_: SecurityException) { }
        if (isAlarm) {
            try { context.startActivity(destination.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) } catch (_: Exception) { }
        }
    }

    private fun actionPendingIntent(context: Context, id: Long, scheduledAt: Long, action: String, offset: Int): PendingIntent {
        val actionIntent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra("id", id)
            .putExtra("scheduledAt", scheduledAt)
        return PendingIntent.getBroadcast(
            context,
            id.toInt() xor (0x4100 + offset),
            actionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_SNOOZE = "com.pronereminder.app.action.SNOOZE"
        const val ACTION_DISMISS = "com.pronereminder.app.action.DISMISS"
        const val ACTION_COMPLETE = "com.pronereminder.app.action.COMPLETE"
        private const val SNOOZE_MINUTES = 10L
    }
}
