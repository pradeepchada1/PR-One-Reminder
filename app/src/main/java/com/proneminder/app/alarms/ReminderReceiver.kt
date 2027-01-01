package com.pronereminder.app.alarms

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pronereminder.app.MainActivity
import com.pronereminder.app.R
import com.pronereminder.app.data.Reminder
import com.pronereminder.app.data.ReminderDatabase
import com.pronereminder.app.util.RecurrenceEngine
import com.pronereminder.app.ui.RingingActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Process-wide duplicate-delivery gate. Android may instantiate multiple receiver
 * instances for overlapping broadcasts; this prevents the same occurrence from
 * opening multiple full-screen alarm activities. A later recurrence may claim
 * the same reminder ID with its new scheduledAt value.
 */
internal object AlarmDeliveryGuard {
    // One reminder occurrence may alert more than once because of snoozing.
    // Include the snooze deadline in the delivery key so a later snooze is not
    // mistaken for a duplicate of the original alert.
    private val delivered = java.util.concurrent.ConcurrentHashMap<Long, Pair<Long, Long?>>()

    fun claim(reminderId: Long, scheduledAt: Long, snoozedUntil: Long?): Boolean {
        val deliveryKey = scheduledAt to snoozedUntil
        var claimed = false
        delivered.compute(reminderId) { _, previous ->
            if (previous == deliveryKey) {
                previous
            } else {
                claimed = true
                deliveryKey
            }
        }
        return claimed
    }
}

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
                    // Require an occurrence token on every action. Missing tokens must never
                    // be allowed to act on whichever occurrence happens to be current.
                    val expectedAt = intent.getLongExtra("scheduledAt", -1L)
                    if (expectedAt <= 0L || reminder.scheduledAt != expectedAt) return@launch
                    var actionApplied = false
                    when (action) {
                        ACTION_SNOOZE -> {
                            val now = System.currentTimeMillis()
                            val snoozedUntil = now + SNOOZE_MINUTES * 60_000L
                            val changed = dao.snoozeIfNotAlreadySnoozed(id, reminder.scheduledAt, now, snoozedUntil)
                            if (changed == 1) {
                                actionApplied = true
                                ReminderScheduler.schedule(context, reminder.copy(snoozedUntil = snoozedUntil, status = "Pending"))
                            }
                        }
                        ACTION_DISMISS, ACTION_COMPLETE -> {
                            val nextAt = if (reminder.repeatRule != "Never") RecurrenceEngine.next(reminder) else null
                            val changed = if (nextAt != null) {
                                dao.advanceOccurrenceIfCurrent(id, reminder.scheduledAt, nextAt)
                            } else {
                                dao.completeOccurrenceIfCurrent(id, reminder.scheduledAt)
                            }
                            if (changed == 1) {
                                actionApplied = true
                                ReminderScheduler.cancel(context, id)
                                if (nextAt != null) {
                                    val updated = dao.getById(id)
                                    if (updated != null) ReminderScheduler.schedule(context, updated)
                                }
                            }
                        }
                    }
                    // A stale/duplicate action must not dismiss the notification or stop
                    // the sound for a newer occurrence of this reminder.
                    if (actionApplied) NotificationManagerCompat.from(context).cancel(id.toInt())
                    if (actionApplied && (action == ACTION_SNOOZE || action == ACTION_DISMISS)) {
                        val stop = Intent(context, RingingActivity::class.java)
                            .setAction(RingingActivity.ACTION_STOP_RINGING)
                            .putExtra("id", id)
                            .putExtra("scheduledAt", expectedAt)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        try { context.startActivity(stop) } catch (_: Exception) { }
                    }
                } finally {
                    pending.finish()
                }
            }
            return
        }

        // AlarmManager can deliver an already-queued PendingIntent after a reminder
        // was edited, paused, completed, or deleted. Validate the occurrence against
        // Room before showing a notification or launching the full-screen alarm.
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val id = intent.getLongExtra("id", -1L)
                if (id < 0L) return@launch
                val dao = ReminderDatabase.get(context).reminderDao()
                val reminder = dao.getById(id) ?: return@launch
                val expectedAt = intent.getLongExtra("scheduledAt", -1L)
                val now = System.currentTimeMillis()
                if (expectedAt <= 0L || reminder.scheduledAt != expectedAt) return@launch
                if (reminder.status != "Pending") return@launch
                // A previous occurrence's original alarm must not interrupt an active snooze.
                if (reminder.snoozedUntil?.let { it > now } == true) return@launch

                // Use the latest Room values rather than stale PendingIntent extras. This
                // makes title, alarm mode, sound, vibration and volume edits take effect
                // even if Android delivers an older queued alarm.
                // Multiple broadcasts for one occurrence can race through the Room read.
                // Claim immediately before presentation so only one launches its alert UI.
                if (!AlarmDeliveryGuard.claim(id, expectedAt, reminder.snoozedUntil?.takeIf { it > 0L })) return@launch
                showReminderAlert(context, reminder)
            } finally {
                pending.finish()
            }
        }
    }

    private fun showReminderAlert(context: Context, reminder: Reminder) {
        NotificationHelper.createChannel(context)
        val id = reminder.id
        val title = reminder.title.ifBlank { "Your reminder" }
        val isAlarm = reminder.isAlarm
        val destination = if (isAlarm) Intent(context, RingingActivity::class.java) else Intent(context, MainActivity::class.java)
        destination.putExtra("id", id)
            .putExtra("scheduledAt", reminder.scheduledAt)
            .putExtra("title", title)
            .putExtra("soundUri", reminder.alarmSoundUri)
            .putExtra("vibration", reminder.alarmVibration)
            .putExtra("volume", reminder.alarmVolume)
        // PendingIntent identity does not include extras. Bind the notification's
        // open/full-screen action to this exact occurrence so an old notification
        // cannot be silently retargeted when the same reminder advances.
        destination.data = Uri.parse("onereminder://open/" + id + "/" + reminder.scheduledAt)
        val open = PendingIntent.getActivity(
            context,
            id.toInt(),
            destination,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canPresentFullScreen = isAlarm && NotificationHelper.canUseFullScreenIntent(context)
        val builder = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(if (isAlarm) "Alarm is ringing" else "It's time. Never miss what matters.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (isAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(!isAlarm)
            .setContentIntent(open)
            .setFullScreenIntent(if (canPresentFullScreen) open else null, canPresentFullScreen)

        if (isAlarm) {
            builder.addAction(R.drawable.ic_notification, "Snooze 10 min",
                actionPendingIntent(context, id, reminder.scheduledAt, ACTION_SNOOZE, 1))
            builder.addAction(R.drawable.ic_notification, "Dismiss",
                actionPendingIntent(context, id, reminder.scheduledAt, ACTION_DISMISS, 2))
        } else {
            builder.addAction(R.drawable.ic_notification, "Complete",
                actionPendingIntent(context, id, reminder.scheduledAt, ACTION_COMPLETE, 3))
        }
        try { NotificationManagerCompat.from(context).notify(id.toInt(), builder.build()) } catch (_: SecurityException) { }
    }

    private fun actionPendingIntent(context: Context, id: Long, scheduledAt: Long, action: String, offset: Int): PendingIntent {
        val actionIntent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            // PendingIntent identity ignores extras. Include the occurrence in its data URI
            // so an old notification action can never be retargeted to a newer occurrence.
            .setData(Uri.parse("onereminder://reminder/" + id + "/" + scheduledAt + "/" + action))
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
