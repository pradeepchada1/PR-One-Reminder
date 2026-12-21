package com.pronereminder.app.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pronereminder.app.data.ReminderDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderDatabase.get(context).reminderDao().pendingAfter(System.currentTimeMillis()).forEach {
                    ReminderScheduler.schedule(context, it)
                }
            } finally { pending.finish() }
        }
    }
}
