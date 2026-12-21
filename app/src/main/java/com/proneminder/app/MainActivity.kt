package com.pronereminder.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.pronereminder.app.data.ReminderDatabase
import com.pronereminder.app.ui.OneReminderApp
import com.pronereminder.app.alarms.NotificationHelper

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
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
