package com.pronereminder.app.ui

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pronereminder.app.alarms.ReminderReceiver
import java.util.Calendar

class RingingActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = intent.getStringExtra("title") ?: "One Reminder"
        val id = intent.getLongExtra("id", System.currentTimeMillis())
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val configuredSound = intent.getStringExtra("soundUri").orEmpty()
        val uri = configuredSound.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ringtone = RingtoneManager.getRingtone(this, uri)
        ringtone?.let { tone ->
            if (Build.VERSION.SDK_INT >= 28) tone.volume = intent.getFloatExtra("volume", 1.0f).coerceIn(0f, 1f)
            tone.play()
        }
        if (intent.getBooleanExtra("vibration", true)) {
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 500), 0))
                else vibrator.vibrate(longArrayOf(0, 500, 500), 0)
            }
        }
        setContent {
            var snooze by remember { mutableIntStateOf(5) }
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF258BEA))) {
                Column(Modifier.fillMaxSize().background(Color(0xFFF2F8FF)).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text("ONE REMINDER", color = Color(0xFF258BEA), fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.height(34.dp))
                    Text("It's time for", color = Color(0xFF7890A6), fontSize = 16.sp)
                    Text(title, color = Color(0xFF17324D), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(44.dp))
                    Text("Snooze for", color = Color(0xFF7890A6))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5,10,15).forEach { n ->
                            FilterChip(selected = snooze == n, onClick = { snooze = n }, label = { Text("$n min") })
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = { scheduleSnooze(id, title, snooze); finishRinging() }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("Snooze", fontSize = 17.sp) }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { finishRinging() }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) { Text("Dismiss", color = Color(0xFF258BEA), fontSize = 17.sp) }
                }
            }
        }
    }
    private fun scheduleSnooze(id: Long, title: String, minutes: Int) {
        val intent = Intent(this, ReminderReceiver::class.java).putExtra("id", id).putExtra("title", title).putExtra("alarm", true).putExtra("soundUri", this.intent.getStringExtra("soundUri")).putExtra("vibration", this.intent.getBooleanExtra("vibration", true)).putExtra("volume", this.intent.getFloatExtra("volume", 1.0f))
        val pending = PendingIntent.getBroadcast(this, id.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val at = System.currentTimeMillis() + minutes * 60_000L
        val manager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (android.os.Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        else manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }
    private fun finishRinging() { ringtone?.stop(); (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel(); NotificationManagerCompat.from(this).cancel(intent.getLongExtra("id", 0L).toInt()); finish() }
    override fun onDestroy() { ringtone?.stop(); super.onDestroy() }
}
