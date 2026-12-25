package com.pronereminder.app.alarms

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationHelper {
    const val CHANNEL_ID = "one_reminder_alerts"
    fun canUseFullScreenIntent(context: Context): Boolean {
        return Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "One Reminder alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Scheduled reminders and alarm alerts"
                enableVibration(true)
            })
        }
    }
}
