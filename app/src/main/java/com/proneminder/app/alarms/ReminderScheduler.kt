package com.pronereminder.app.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.pronereminder.app.data.Reminder

object ReminderScheduler {
    fun schedule(context: Context, reminder: Reminder) {
        val now = System.currentTimeMillis()
        val activeSnooze = reminder.snoozedUntil?.takeIf { it > 0L }
        val effectiveAt = activeSnooze ?: reminder.scheduledAt
        if (effectiveAt <= now && activeSnooze == null) return
        // snoozedUntil is already the exact next alert time; lead time applies only to the original schedule.
        val requestedTrigger = if (activeSnooze != null) effectiveAt
            else effectiveAt - reminder.leadMinutes * 60_000L
        // If the lead-time window elapsed while the device was off, alert as soon as possible.
        val triggerAt = maxOf(requestedTrigger, now + 1_000L)

        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra("id", reminder.id)
            .putExtra("scheduledAt", reminder.scheduledAt)
            .putExtra("title", reminder.title)
            .putExtra("alarm", reminder.isAlarm)
            .putExtra("soundUri", reminder.alarmSoundUri)
            .putExtra("vibration", reminder.alarmVibration)
            .putExtra("volume", reminder.alarmVolume)
        val pending = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= 31 && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            return
        }

        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } catch (_: SecurityException) {
            // Permission can be revoked between the capability check and scheduling.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    fun cancel(context: Context, id: Long) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pending)
        pending.cancel()
    }
}
