package com.pronereminder.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.pronereminder.app.data.ReminderDatabase
import com.pronereminder.app.ui.OneReminderApp
import com.pronereminder.app.alarms.NotificationHelper
import com.pronereminder.app.alarms.ReminderRecovery
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.util.Log

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                ReminderRecovery.restore(applicationContext)
            } catch (error: Exception) {
                Log.e("OneReminder", "Could not restore reminder schedules", error)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.createChannel(this)
        val database = ReminderDatabase.get(this)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Color(0xFF258BEA), onPrimary = Color.White,
                secondary = Color(0xFF61B4F4), background = Color(0xFFF7FBFF),
                surface = Color.White, onSurface = Color(0xFF17324D)
            )) { OneReminderApp(database) }
        }
    }
}
