package com.pronereminder.app.alarms

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pronereminder.app.MainActivity
import com.pronereminder.app.R
import com.pronereminder.app.ui.RingingActivity

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationHelper.createChannel(context)
        val id = intent.getLongExtra("id", System.currentTimeMillis())
        val title = intent.getStringExtra("title") ?: "Your reminder"
        val isAlarm = intent.getBooleanExtra("alarm", false)
        val destination = if (isAlarm) Intent(context, RingingActivity::class.java) else Intent(context, MainActivity::class.java)
        destination.putExtra("id", id).putExtra("title", title).putExtra("soundUri", intent.getStringExtra("soundUri")).putExtra("vibration", intent.getBooleanExtra("vibration", true)).putExtra("volume", intent.getFloatExtra("volume", 1.0f))
        val open = PendingIntent.getActivity(context, id.toInt(), destination, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_one_reminder)
            .setContentTitle(title)
            .setContentText(if (isAlarm) "Alarm is ringing" else "It's time. Never miss what matters.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (isAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(!isAlarm)
            .setContentIntent(open)
            .setFullScreenIntent(if (isAlarm) open else null, isAlarm)
            .build()
        try { NotificationManagerCompat.from(context).notify(id.toInt(), notification) } catch (_: SecurityException) { }
        if (isAlarm) {
            try { context.startActivity(destination.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) } catch (_: Exception) { }
        }
    }
}
