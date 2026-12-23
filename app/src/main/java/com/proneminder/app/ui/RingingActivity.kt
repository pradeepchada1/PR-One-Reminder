package com.pronereminder.app.ui

import android.content.Context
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pronereminder.app.alarms.ReminderScheduler
import com.pronereminder.app.data.ReminderDatabase
import com.pronereminder.app.util.RecurrenceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RingingActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null
    private val ioScope = CoroutineScope(Dispatchers.IO)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_STOP_RINGING) {
            // Only a stop request for the currently ringing occurrence may stop
            // this activity. A delayed action for an older occurrence is ignored.
            val activeId = this.intent.getLongExtra("id", -1L)
            val activeAt = this.intent.getLongExtra("scheduledAt", -1L)
            val stopId = intent.getLongExtra("id", -1L)
            val stopAt = intent.getLongExtra("scheduledAt", -1L)
            if (activeId == stopId && activeAt > 0L && activeAt == stopAt) {
                stopRinging()
            }
            return
        }
        setIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == ACTION_STOP_RINGING) {
            // This is a stop-only launch, not an active ringing screen. Do not
            // cancel notifications or interfere with another occurrence.
            finish()
            return
        }
        val title = intent.getStringExtra("title") ?: "One Reminder"
        val id = intent.getLongExtra("id", -1L)
        val scheduledAt = intent.getLongExtra("scheduledAt", -1L)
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
            var working by remember { mutableStateOf(false) }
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
                            FilterChip(selected = snooze == n, onClick = { snooze = n }, enabled = !working, modifier = Modifier.semantics { contentDescription = "Snooze for $n minutes"; selected = snooze == n }, label = { Text("$n min") })
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = { if (!working && id >= 0L) { working = true; snoozeAlarm(id, scheduledAt, snooze) } },
                        enabled = !working && id >= 0L,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) { Text(if (working) "Please wait…" else "Snooze", fontSize = 17.sp) }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { if (!working && id >= 0L) { working = true; dismissAlarm(id, scheduledAt) } },
                        enabled = !working && id >= 0L,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) { Text("Dismiss", color = Color(0xFF258BEA), fontSize = 17.sp) }
                }
            }
        }
    }

    private fun snoozeAlarm(id: Long, expectedAt: Long, minutes: Int) {
        ioScope.launch {
            val dao = ReminderDatabase.get(this@RingingActivity).reminderDao()
            val reminder = dao.getById(id)
            if (reminder != null && expectedAt > 0L && reminder.scheduledAt == expectedAt) {
                // Atomic update also protects against a notification action arriving at the same time.
                val now = System.currentTimeMillis()
                val snoozedUntil = now + minutes * 60_000L
                val changed = dao.snoozeIfNotAlreadySnoozed(id, reminder.scheduledAt, now, snoozedUntil)
                if (changed == 1) {
                    ReminderScheduler.schedule(this@RingingActivity, reminder.copy(snoozedUntil = snoozedUntil, status = "Pending"))
                }
            }
            runOnUiThread { finishRinging(id, expectedAt) }
        }
    }

    private fun dismissAlarm(id: Long, expectedAt: Long) {
        ioScope.launch {
            val dao = ReminderDatabase.get(this@RingingActivity).reminderDao()
            val reminder = dao.getById(id)
            if (reminder == null || expectedAt <= 0L || reminder.scheduledAt != expectedAt) {
                runOnUiThread { finishRinging(id, expectedAt) }
                return@launch
            }
            if (reminder != null) {
                val nextAt = if (reminder.repeatRule != "Never") RecurrenceEngine.next(reminder) else null
                val changed = if (nextAt != null) {
                    dao.advanceOccurrenceIfCurrent(id, reminder.scheduledAt, nextAt)
                } else {
                    dao.completeOccurrenceIfCurrent(id, reminder.scheduledAt)
                }
                if (changed == 1) {
                    ReminderScheduler.cancel(this@RingingActivity, id)
                    if (nextAt != null) {
                        val updated = dao.getById(id)
                        if (updated != null) ReminderScheduler.schedule(this@RingingActivity, updated)
                    }
                }
            }
            runOnUiThread { finishRinging(id, expectedAt) }
        }
    }

    private fun finishRinging(id: Long, expectedAt: Long) {
        val activeId = intent.getLongExtra("id", -1L)
        val activeAt = intent.getLongExtra("scheduledAt", -1L)
        if (id == activeId && expectedAt > 0L && expectedAt == activeAt) stopRinging()
    }

    private fun stopRinging() {
        ringtone?.stop()
        (getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.cancel()
        val id = intent.getLongExtra("id", -1L)
        if (id >= 0L) NotificationManagerCompat.from(this).cancel(id.toInt())
        finish()
    }

    companion object {
        const val ACTION_STOP_RINGING = "com.pronereminder.app.action.STOP_RINGING"
    }

    override fun onDestroy() {
        // The vibration waveform repeats until explicitly cancelled. Always stop it
        // when Android destroys the ringing screen, including unexpected teardown.
        ringtone?.stop()
        try {
            (getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.cancel()
        } catch (_: Exception) {
            // Cleanup must never prevent the activity from being destroyed.
        }
        super.onDestroy()
    }
}
