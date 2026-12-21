package com.proneminder.app.alarms

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.proneminder.app.MainActivity
import com.proneminder.app.R

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationHelper.createChannel(context)
        val id = intent.getLongExtra("id", System.currentTimeMillis())
        val title = intent.getStringExtra("title") ?: "Your reminder"
        val open = PendingIntent.getActivity(context, id.toInt(), Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_one_reminder).setContentTitle(title)
            .setContentText("It's time. Never miss what matters.")
            .setPriority(NotificationCompat.PRIORITY_MAX).setAutoCancel(true).setContentIntent(open).build()
        try { NotificationManagerCompat.from(context).notify(id.toInt(), notification) } catch (_: SecurityException) { }
    }
}
