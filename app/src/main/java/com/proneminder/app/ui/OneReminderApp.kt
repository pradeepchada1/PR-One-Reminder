package com.pronereminder.app.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import android.speech.RecognizerIntent
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.os.Bundle
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pronereminder.app.alarms.ReminderScheduler
import com.pronereminder.app.alarms.ReminderRecovery
import com.pronereminder.app.data.Reminder
import com.pronereminder.app.data.ReminderDatabase
import com.pronereminder.app.util.QuickAddParser
import com.pronereminder.app.util.RecurrenceEngine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Blue = Color(0xFF2563C9)
private val Ink = Color(0xFF172B4D)
private val Muted = Color(0xFF718096)
private val Canvas = Color(0xFFF4F7FC)
private val SoftBlue = Color(0xFFEAF1FF)
private val BorderSoft = Color(0xFFE7EDF6)

@Composable
fun OneReminderApp(database: ReminderDatabase) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notificationsAllowed by remember {
        mutableStateOf(Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }
    var exactAlarmsAllowed by remember {
        mutableStateOf(Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
    }
    var fullScreenIntentAllowed by remember {
        mutableStateOf(Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent())
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed = it || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val exactAlarmSettingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        exactAlarmsAllowed = Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        notificationsAllowed = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val fullScreenIntentSettingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        fullScreenIntentAllowed = Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }
    val reminders by database.reminderDao().observeAll().collectAsState(initial = emptyList())
    var page by remember { mutableStateOf("Home") }
    var showCreate by remember { mutableStateOf(false) }
    var newEntryType by remember { mutableStateOf("Reminder") }
    var quickText by remember { mutableStateOf("") }
    var quickPreview by remember { mutableStateOf<Reminder?>(null) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var tripPlannerReminder by remember { mutableStateOf<Reminder?>(null) }
    var showPlanHistory by remember { mutableStateOf(false) }
    var showPlanTrips by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var backupFeedback by remember { mutableStateOf("") }
    var pendingRestoreItems by remember { mutableStateOf<List<Reminder>?>(null) }
    var showNotificationEducation by remember { mutableStateOf(false) }
    var showExactAlarmEducation by remember { mutableStateOf(false) }
    var showSpeechSetup by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var lastBackPressedAt by remember { mutableLongStateOf(0L) }

    BackHandler {
        when {
            showCreate -> showCreate = false
            editingReminder != null -> editingReminder = null
            quickPreview != null -> quickPreview = null
            tripPlannerReminder != null -> tripPlannerReminder = null
            showPlanHistory -> showPlanHistory = false
            showPlanTrips -> showPlanTrips = false
            showNotificationEducation -> showNotificationEducation = false
            showExactAlarmEducation -> showExactAlarmEducation = false
            showSpeechSetup -> showSpeechSetup = false
            page != "Home" -> {
                page = "Home"
                quickText = ""
                searchText = ""
            }
            else -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastBackPressedAt <= 2000L) {
                    lastBackPressedAt = 0L
                    (context as? android.app.Activity)?.finish()
                } else {
                    lastBackPressedAt = now
                    Toast.makeText(context, "Press back again to exit One Reminder", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    var voicePartialText by remember { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf("Ready") }
    val speechRecognizer = remember(context) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) null
        else if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        else SpeechRecognizer.createSpeechRecognizer(context)
    }
    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true; voiceStatus = "Listening" }
            override fun onBeginningOfSpeech() { isListening = true; voiceStatus = "Listening" }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false; voiceStatus = "Processing" }
            override fun onError(error: Int) {
                isListening = false
                voiceStatus = "Ready"
                voicePartialText = ""
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Microphone audio could not be captured. Check microphone access."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Allow microphone access for One Reminder and try again."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service could not connect. Check your internet and try again."
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech was recognized. Please speak clearly and try again."
                    else -> "Voice input stopped. Please try again."
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                voiceStatus = "Ready"
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) { quickText = spoken; voicePartialText = "" }
                else { voicePartialText = ""; Toast.makeText(context, "No speech was recognized. Please try again.", Toast.LENGTH_SHORT).show() }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                voicePartialText = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { isListening = false; voiceStatus = "Ready"; voicePartialText = ""; speechRecognizer?.destroy() }
    }
    val microphonePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            try { speechRecognizer?.startListening(intent); isListening = speechRecognizer != null; voiceStatus = if (speechRecognizer != null) "Listening" else "Ready" }
            catch (_: Exception) { isListening = false; voiceStatus = "Ready"; Toast.makeText(context, "Voice input could not start. Check your speech service and microphone access.", Toast.LENGTH_LONG).show() }
        } else Toast.makeText(context, "Microphone permission is needed for voice input.", Toast.LENGTH_LONG).show()
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val array = JSONArray()
                reminders.forEach { item ->
                    array.put(JSONObject()
                        .put("id", item.id).put("title", item.title).put("scheduledAt", item.scheduledAt)
                        .put("category", item.category).put("repeatRule", item.repeatRule).put("leadMinutes", item.leadMinutes)
                        .put("isAlarm", item.isAlarm).put("notes", item.notes).put("status", item.status).put("createdAt", item.createdAt)
                        .put("entryType", item.entryType).put("repeatInterval", item.repeatInterval).put("repeatWeekdays", item.repeatWeekdays)
                        .put("repeatUntil", item.repeatUntil ?: JSONObject.NULL).put("repeatCount", item.repeatCount ?: JSONObject.NULL)
                        .put("completedOccurrences", item.completedOccurrences).put("alarmSoundUri", item.alarmSoundUri)
                         .put("alarmVibration", item.alarmVibration).put("alarmVolume", item.alarmVolume)
                        .put("snoozedUntil", item.snoozedUntil?.takeIf { it > 0L } ?: JSONObject.NULL)
                        .put("recurrenceAnchorAt", item.recurrenceAnchorAt ?: item.scheduledAt))
                }
                val backup = JSONObject().put("app", "One Reminder").put("schemaVersion", 5)
                    .put("exportedAt", System.currentTimeMillis()).put("reminders", array)
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("The selected file could not be opened.")
                output.bufferedWriter().use { it.write(backup.toString(2)) }
                backupFeedback = "Backup exported successfully (" + reminders.size + " schedules)."
            } catch (error: Exception) {
                backupFeedback = "Backup export failed: " + (error.localizedMessage ?: "Please choose another location.")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("The selected backup file could not be opened.")
                require(raw.length <= 5 * 1024 * 1024) { "This backup is larger than the 5 MB safety limit." }
                val root = JSONObject(raw)
                require(root.optString("app", "") == "One Reminder") { "This file is not a One Reminder backup." }
                val schemaVersion = root.optInt("schemaVersion", 1)
                require(schemaVersion in 1..5) { "This backup version is not supported." }
                val array = root.optJSONArray("reminders")
                    ?: throw IllegalArgumentException("The backup is missing its schedules list.")
                require(array.length() <= 5000) { "This backup contains too many schedules (maximum 5,000)." }
                val restoredItems = ArrayList<Reminder>(array.length())
                val allowedStatuses = setOf("Pending", "Paused", "Overdue", "Completed", "Cancelled")
                val allowedRepeatRules = setOf("Never", "Daily", "Weekdays", "Weekly", "Selected weekdays", "Monthly", "Yearly", "Custom")
                val allowedEntryTypes = setOf("Reminder", "Task", "Trip")
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: throw IllegalArgumentException("Schedule " + (i + 1) + " is not valid.")
                    val title = item.optString("title", "").trim()
                    val scheduledAt = if (item.has("scheduledAt") && !item.isNull("scheduledAt")) item.optLong("scheduledAt", -1L) else -1L
                    val status = item.optString("status", "Pending")
                    val repeatRule = item.optString("repeatRule", "Never")
                    val entryType = item.optString("entryType", "Reminder")
                    val weekdays = item.optString("repeatWeekdays", "")
                    val selectedWeekdays = weekdays.split(",").filter { it.isNotBlank() }.map { it.trim().toIntOrNull() ?: -1 }
                    val leadMinutes = item.optInt("leadMinutes", 0)
                    val repeatInterval = item.optInt("repeatInterval", 1)
                    val repeatCount = if (!item.has("repeatCount") || item.isNull("repeatCount")) null else item.optInt("repeatCount", -1)
                    val repeatUntil = if (!item.has("repeatUntil") || item.isNull("repeatUntil")) null else item.optLong("repeatUntil", -1L)
                    val completedOccurrences = item.optInt("completedOccurrences", 0)
                    val createdAt = item.optLong("createdAt", System.currentTimeMillis())
                    val volume = item.optDouble("alarmVolume", 1.0)
                    val snoozedUntil = if (!item.has("snoozedUntil") || item.isNull("snoozedUntil")) null else item.optLong("snoozedUntil", -1L)
                    require(title.isNotBlank()) { "Schedule " + (i + 1) + " has no title." }
                    require(scheduledAt > 0L) { "Schedule " + (i + 1) + " has an invalid date or time." }
                    require(status in allowedStatuses) { "Schedule " + (i + 1) + " has an unknown status." }
                    require(repeatRule in allowedRepeatRules) { "Schedule " + (i + 1) + " has an unknown repeat pattern." }
                    require(entryType in allowedEntryTypes) { "Schedule " + (i + 1) + " has an unknown schedule type." }
                    require(createdAt > 0L) { "Schedule " + (i + 1) + " has an invalid creation date." }
                    require(completedOccurrences >= 0) { "Schedule " + (i + 1) + " has an invalid completion count." }
                    require(snoozedUntil == null || snoozedUntil > 0L) { "Schedule " + (i + 1) + " has an invalid snooze time." }
                    require(repeatUntil == null || repeatUntil > 0L) { "Schedule " + (i + 1) + " has an invalid repeat end date." }
                    require(repeatRule != "Selected weekdays" || (selectedWeekdays.isNotEmpty() && selectedWeekdays.all { it in 1..7 } && selectedWeekdays.distinct().size == selectedWeekdays.size)) { "Schedule " + (i + 1) + " has invalid selected weekdays." }
                    require(leadMinutes in 0..10080) { "Schedule " + (i + 1) + " has an invalid alert lead time." }
                    require(repeatInterval in 1..365) { "Schedule " + (i + 1) + " has an invalid repeat interval." }
                    require(repeatCount == null || repeatCount > 0) { "Schedule " + (i + 1) + " has an invalid repeat limit." }
                    require(volume.isFinite() && volume in 0.0..1.0) { "Schedule " + (i + 1) + " has an invalid alarm volume." }
                    restoredItems += Reminder(title = title, scheduledAt = scheduledAt, category = item.optString("category", "Personal"),
                        repeatRule = repeatRule, leadMinutes = leadMinutes, isAlarm = item.optBoolean("isAlarm", false),
                        notes = item.optString("notes", ""), status = status, createdAt = createdAt,
                        entryType = entryType, repeatInterval = repeatInterval,
                        repeatWeekdays = weekdays,
                        repeatUntil = repeatUntil,
                        repeatCount = repeatCount, completedOccurrences = completedOccurrences,
                        alarmSoundUri = item.optString("alarmSoundUri", ""), alarmVibration = item.optBoolean("alarmVibration", true),
                        alarmVolume = volume.toFloat(), snoozedUntil = snoozedUntil,
                        recurrenceAnchorAt = item.optLong("recurrenceAnchorAt", scheduledAt).takeIf { it > 0L } ?: scheduledAt)
                }
                if (restoredItems.isEmpty()) {
                    backupFeedback = "The backup is valid but contains no schedules. Existing schedules were left unchanged."
                } else {
                    pendingRestoreItems = restoredItems
                    backupFeedback = "Backup validated. Review the restore summary before continuing."
                }
            } catch (error: Exception) {
                backupFeedback = "Restore cancelled. " + (error.localizedMessage ?: "The backup file could not be read.") + " Your existing schedules were not changed."
            }
        }
    }
    MaterialTheme(colorScheme = lightColorScheme(
        primary = Blue, onPrimary = Color.White, secondary = Color(0xFF4F83D8), onSecondary = Color.White,
        background = Canvas, onBackground = Ink, surface = Color.White, onSurface = Ink,
        surfaceVariant = SoftBlue, onSurfaceVariant = Muted, outline = BorderSoft
    )) {
    Scaffold(containerColor = Canvas, bottomBar = {
        NavigationBar(containerColor = Color.White, tonalElevation = 10.dp) {
            listOf("Home", "Calendar", "Create", "My Plans", "Alarms").forEach { item ->
                val selected = page == item
                NavigationBarItem(
                    selected = selected,
                    onClick = { if (item == "Create") { newEntryType = "Reminder"; showCreate = true } else page = item },
                    icon = {
                        if (item == "Create") {
                            Surface(color = Blue, shape = RoundedCornerShape(14.dp), shadowElevation = 3.dp) {
                                Icon(Icons.Default.Add, contentDescription = "Create schedule", tint = Color.White, modifier = Modifier.padding(8.dp).size(22.dp))
                            }
                        } else Icon(
                            when (item) {
                                "Home" -> Icons.Default.Home
                                "Calendar" -> Icons.Default.CalendarMonth
                                "My Plans" -> Icons.Default.CheckCircle
                                else -> Icons.Default.Notifications
                            }, contentDescription = item
                        )
                    },
                    label = { Text(if (item == "Create") "Add" else item, maxLines = 1, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Blue, selectedTextColor = Blue,
                        unselectedIconColor = Muted, unselectedTextColor = Muted, indicatorColor = SoftBlue
                    )
                )
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp).then(if (page in setOf("Home", "My Plans", "Settings", "Calendar", "Alarms")) Modifier.verticalScroll(rememberScrollState()) else Modifier)) {
            Spacer(Modifier.height(12.dp))
            Surface(modifier = Modifier.fillMaxWidth(), color = Color.White, shape = RoundedCornerShape(22.dp), tonalElevation = 1.dp, shadowElevation = 1.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).background(SoftBlue, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Image(
                            painter = androidx.compose.ui.res.painterResource(id = com.pronereminder.app.R.drawable.ic_one_reminder),
                            contentDescription = "One Reminder logo",
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("One Reminder", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-.35).sp)
                        Text("Make every moment count", color = Muted, fontSize = 11.sp)
                    }
                    IconButton(onClick = { page = "Search" }) { Icon(Icons.Default.Search, contentDescription = "Search schedules", tint = Blue, modifier = Modifier.size(23.dp)) }
                    IconButton(onClick = { page = "Settings" }) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Blue, modifier = Modifier.size(23.dp)) }
                }
            }
            Spacer(Modifier.height(18.dp))
            if (page == "Home") {
                val today = reminders.filter { sameDay(it.scheduledAt) && it.status == "Pending" }.sortedBy { it.scheduledAt }
                val todayCompleted = reminders.count { sameDay(it.scheduledAt) && it.status == "Completed" }
                val todayTotal = today.size + todayCompleted
                val todayProgress = if (todayTotal == 0) 0f else todayCompleted.toFloat() / todayTotal.toFloat()
                val upcoming = reminders.filter { it.status == "Pending" && it.scheduledAt > System.currentTimeMillis() && !sameDay(it.scheduledAt) }.sortedBy { it.scheduledAt }.take(3)
                val overdue = reminders.count { it.status == "Overdue" }
                Text(greeting(), color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text(SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date()), color = Muted, fontSize = 13.sp)
                if (!notificationsAllowed || !exactAlarmsAllowed || !fullScreenIntentAllowed) {
                    Spacer(Modifier.height(10.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7E8)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = Color(0xFF9A641A))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Finish alert setup", color = Color(0xFF805016), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(
                                    when {
                                        !notificationsAllowed && !exactAlarmsAllowed -> "Allow notifications and exact alarms for reliable reminders."
                                        !notificationsAllowed -> "Allow notifications so your reminders can reach you."
                                        !exactAlarmsAllowed -> "Enable exact alarms so scheduled alerts are not delayed."
                                        else -> "Allow full-screen alarm access so alarms can open over the lock screen."
                                    },
                                    color = Color(0xFF8D6A3C), fontSize = 10.sp
                                )
                            }
                            TextButton(onClick = { page = "Settings" }) {
                                Text("Fix", color = Color(0xFF805016), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF205FC5)), shape = RoundedCornerShape(26.dp), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Plan your day", color = Color.White.copy(alpha = .82f), fontSize = 12.sp)
                                Text(if (today.isEmpty()) "A fresh start awaits." else "${today.size} things on your agenda", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                            Surface(color = Color.White.copy(alpha = .18f), shape = RoundedCornerShape(16.dp)) {
                                Icon(Icons.Default.CalendarMonth, null, tint = Color.White, modifier = Modifier.padding(12.dp).size(26.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DashboardMetric("TODAY", today.size.toString(), Modifier.weight(1f))
                            DashboardMetric("UPCOMING", upcoming.size.toString(), Modifier.weight(1f))
                            DashboardMetric("OVERDUE", overdue.toString(), Modifier.weight(1f))
                        }
                        if (todayTotal > 0) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Today's progress", color = Color.White.copy(alpha = .88f), fontSize = 11.sp)
                                    Spacer(Modifier.weight(1f))
                                    Text("$todayCompleted of $todayTotal completed", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                LinearProgressIndicator(
                                    progress = todayProgress,
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
                                    color = Color.White,
                                    trackColor = Color.White.copy(alpha = .22f)
                                )
                            }
                        }
                    }
                }
                if (overdue > 0) {
                    Spacer(Modifier.height(12.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF5E9)),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${overdue} missed reminders", color = Color(0xFF9A5A13), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("Review them and choose what to do next.", color = Color(0xFF9A6B37), fontSize = 11.sp)
                            }
                            TextButton(onClick = { page = "My Plans"; showPlanHistory = true; showPlanTrips = false }) {
                                Text("Review", color = Color(0xFF9A5A13), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Quick Add", color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                                Text("Type naturally or speak your reminder", color = Muted, fontSize = 11.sp)
                            }
                            Icon(Icons.Default.Mic, null, tint = Blue)
                        }
                        OutlinedTextField(
                            value = quickText, onValueChange = { quickText = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("e.g. Tomorrow 9 AM, visit the bank", fontSize = 12.sp) },
                            trailingIcon = {
                                if (quickText.isNotBlank()) {
                                    IconButton(onClick = { quickText = ""; quickPreview = null }) {
                                        Text("×", color = Muted, fontSize = 22.sp)
                                    }
                                }
                            },
                            singleLine = true, shape = RoundedCornerShape(15.dp)
                        )
                        if (quickText.isBlank()) {
                            Text("Try a quick example", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                listOf("Tomorrow 9 AM, call home", "In 30 minutes, take a break", "Today 6 PM, pay the bill", "Every weekday 8 AM, plan my day", "Next Monday 10 AM, team meeting").forEach { example ->
                                    AssistChip(
                                        onClick = { quickText = example },
                                        label = { Text(example.substringAfter(", "), maxLines = 1, fontSize = 10.sp) },
                                        shape = RoundedCornerShape(11.dp),
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = Blue.copy(alpha = .07f),
                                            labelColor = Blue
                                        )
                                    )
                                }
                            }
                        }
                        if (isListening || voicePartialText.isNotBlank()) {
                            Surface(color = Blue.copy(alpha = .06f), shape = RoundedCornerShape(11.dp)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(voiceStatus, color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.width(8.dp))
                                    Text(voicePartialText.ifBlank { "Speak now… tap Stop when finished" }, color = Ink, fontSize = 12.sp, maxLines = 2)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (isListening) {
                                        speechRecognizer?.cancel()
                                        isListening = false
                                        voiceStatus = "Ready"
                                        voicePartialText = ""
                                    } else if (!SpeechRecognizer.isRecognitionAvailable(context) || speechRecognizer == null) {
                                        showSpeechSetup = true
                                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                                        microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                                            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                                            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                                        }
                                        voicePartialText = ""
                                        try { speechRecognizer.startListening(intent); isListening = true }
                                        catch (_: Exception) { isListening = false; showSpeechSetup = true }
                                    }
                                },
                                modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp)
                            ) { Icon(Icons.Default.Mic, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text(if (isListening) "Stop" else "Speak") }
                            Button(
                                onClick = { val parsed = QuickAddParser.parse(quickText); if (parsed == null) Toast.makeText(context, "Enter what you want to remember first.", Toast.LENGTH_SHORT).show() else quickPreview = parsed },
                                enabled = quickText.isNotBlank(), modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(13.dp)
                            ) { Text("Review schedule") }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Quick actions", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        DashboardAction("New reminder", "＋", Modifier.weight(1f)) { newEntryType = "Reminder"; showCreate = true }
                        DashboardAction("Calendar", "▦", Modifier.weight(1f)) { page = "Calendar" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        DashboardAction("My Plans", "✓", Modifier.weight(1f)) { page = "My Plans" }
                        DashboardAction("Alarms", "◷", Modifier.weight(1f)) { page = "Alarms" }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedButton(onClick = { page = "My Plans"; showPlanTrips = true; showPlanHistory = false }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("✈  Open Trip Planner", fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Today's agenda", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                today.isNotEmpty() -> "Your next commitments"
                                todayCompleted > 0 -> "You've completed today's plans"
                                else -> "Nothing planned for today"
                            },
                            color = Muted, fontSize = 11.sp
                        )
                    }
                    Surface(color = Blue.copy(alpha = 0.09f), shape = RoundedCornerShape(20.dp)) {
                        Text("${today.size} left", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                    TextButton(onClick = { page = "Calendar" }) { Text("Calendar") }
                }
                if (today.isEmpty() && todayCompleted == 0) {
                    EmptyAgenda { showCreate = true }
                } else if (today.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFEDF8F2)), shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF23845B), modifier = Modifier.size(24.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("All caught up!", color = Color(0xFF1D704D), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text("$todayCompleted ${if (todayCompleted == 1) "schedule" else "schedules"} completed today.", color = Color(0xFF4C8068), fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    today.take(5).forEach { reminder ->
                        ReminderRow(reminder, onComplete = { scope.launch { completeReminderOccurrence(context, database, reminder) } }, onDelete = { scope.launch { ReminderScheduler.cancel(context, reminder.id); database.reminderDao().delete(reminder.id) } }, onEdit = { editingReminder = reminder })
                    }
                    if (today.size > 5) {
                        TextButton(onClick = { page = "Calendar" }, modifier = Modifier.align(Alignment.End)) {
                            Text("View ${today.size - 5} more today's schedules")
                        }
                    }
                }
                if (upcoming.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Coming up", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("${upcoming.size} shown", color = Muted, fontSize = 11.sp)
                    }
                    upcoming.forEach { item ->
                        ReminderRow(item, onComplete = { scope.launch { completeReminderOccurrence(context, database, item) } }, onDelete = { scope.launch { ReminderScheduler.cancel(context, item.id); database.reminderDao().delete(item.id) } }, onEdit = { editingReminder = item })
                    }
                }
            } else if (page == "Calendar") {
                CalendarPage(reminders = reminders, onAdd = { showCreate = true },
                    onComplete = { item -> scope.launch { completeReminderOccurrence(context, database, item) } },
                    onDelete = { item -> scope.launch { ReminderScheduler.cancel(context, item.id); database.reminderDao().delete(item.id) } }, onEdit = { reminder -> editingReminder = reminder })
            } else if (page == "My Plans") {
                Text("Your plans", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Everything you are working towards, in one place.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                val taskCount = reminders.count { it.entryType == "Task" && it.status == "Pending" }
                val tripCount = reminders.count { it.entryType == "Trip" && it.status != "Cancelled" && it.status != "Completed" }
                val historyCount = reminders.count { it.status == "Completed" || it.status == "Overdue" }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlanOverviewTile("Tasks", taskCount.toString(), Modifier.weight(1f), !showPlanHistory && !showPlanTrips) { showPlanHistory = false; showPlanTrips = false }
                    PlanOverviewTile("Trips", tripCount.toString(), Modifier.weight(1f), showPlanTrips) { showPlanTrips = true; showPlanHistory = false }
                    PlanOverviewTile("History", historyCount.toString(), Modifier.weight(1f), showPlanHistory) { showPlanHistory = true; showPlanTrips = false }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showPlanHistory && !showPlanTrips,
                        onClick = { showPlanHistory = false; showPlanTrips = false },
                        modifier = Modifier.semantics {
                            contentDescription = "Show tasks"
                            stateDescription = if (!showPlanHistory && !showPlanTrips) "Selected" else "Not selected"
                        },
                        label = { Text("Tasks") }
                    )
                    FilterChip(
                        selected = showPlanTrips,
                        onClick = { showPlanTrips = true; showPlanHistory = false },
                        modifier = Modifier.semantics {
                            contentDescription = "Show trips"
                            stateDescription = if (showPlanTrips) "Selected" else "Not selected"
                        },
                        label = { Text("Trips") }
                    )
                    FilterChip(
                        selected = showPlanHistory,
                        onClick = { showPlanHistory = true; showPlanTrips = false },
                        modifier = Modifier.semantics {
                            contentDescription = "Show history"
                            stateDescription = if (showPlanHistory) "Selected" else "Not selected"
                        },
                        label = { Text("History") }
                    )
                }
                val planItems = when {
                    showPlanHistory -> reminders.filter { it.status == "Completed" || it.status == "Overdue" }.sortedByDescending { it.scheduledAt }
                    showPlanTrips -> reminders.filter { it.entryType == "Trip" && it.status != "Cancelled" }.sortedBy { it.scheduledAt }
                    else -> reminders.filter { it.entryType == "Task" && it.status == "Pending" }.sortedBy { it.scheduledAt }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        when {
                            showPlanHistory -> "Your history"
                            showPlanTrips -> "Your trips"
                            else -> "Your tasks"
                        },
                        color = Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${planItems.size} ${if (planItems.size == 1) "item" else "items"}",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
                if (showPlanTrips) {
                    Button(onClick = { newEntryType = "Trip"; showCreate = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("＋  Plan a new trip") }
                }
                if (planItems.isEmpty()) {
                    if (showPlanHistory) Text("Completed and missed items will appear here.", color = Muted)
                    else if (showPlanTrips) Text("No trips yet. Start here to add your destination, travel details, itinerary, packing list and budget.", color = Muted)
                    else EmptyAgenda { showCreate = true }
                } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    planItems.forEach { item ->
                        if (showPlanTrips) {
                            TripPlanCard(
                                reminder = item,
                                onOpen = { tripPlannerReminder = item },
                                onComplete = { scope.launch { completeReminderOccurrence(context, database, item) } },
                                onDelete = { scope.launch { ReminderScheduler.cancel(context, item.id); database.reminderDao().delete(item.id) } }
                            )
                        } else {
                            ReminderRow(item,
                                onComplete = { scope.launch { completeReminderOccurrence(context, database, item) } },
                                onDelete = { scope.launch { ReminderScheduler.cancel(context, item.id); database.reminderDao().delete(item.id) } },
                                onEdit = { editingReminder = item })
                        }
                    }
                }
            } else if (page == "Search") {
                Text("Search everything", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Find reminders, tasks and past plans.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search by title, category or notes") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = {
                        if (searchText.isNotBlank()) {
                            TextButton(onClick = { searchText = "" }) {
                                Text("Clear", color = Blue, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = Muted)
                        }
                    }
                )
                val matches = reminders.filter { item ->
                    searchText.isBlank() ||
                        item.title.contains(searchText, ignoreCase = true) ||
                        item.category.contains(searchText, ignoreCase = true) ||
                        item.notes.contains(searchText, ignoreCase = true)
                }.sortedBy { it.scheduledAt }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (searchText.isBlank()) "All schedules" else "Search results", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("${matches.size} found", color = Muted, fontSize = 11.sp)
                }
                Spacer(Modifier.height(10.dp))
                if (matches.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = Blue, modifier = Modifier.size(30.dp))
                            Text("No matches yet", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Try another keyword, or search by a title, category or note.", color = Muted, fontSize = 12.sp)
                            if (searchText.isNotBlank()) {
                                TextButton(onClick = { searchText = "" }) { Text("Clear search", color = Blue) }
                            }
                        }
                    }
                } else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(matches, key = { it.id }) { item ->
                        ReminderRow(item,
                            onComplete = { scope.launch { completeReminderOccurrence(context, database, item) } },
                            onDelete = { scope.launch { ReminderScheduler.cancel(context, item.id); database.reminderDao().delete(item.id) } },
                            onEdit = { editingReminder = item },
                            onPauseToggle = {
                                scope.launch {
                                    toggleReminderPause(context, database.reminderDao(), item)
                                }
                            })
                    }
                }
            } else if (page == "Settings") {
                SettingsPage(
                    notificationsAllowed = notificationsAllowed,
                    exactAlarmsAllowed = exactAlarmsAllowed,
                    fullScreenIntentAllowed = fullScreenIntentAllowed,
                    onRequestNotifications = {
                        if (Build.VERSION.SDK_INT >= 33) showNotificationEducation = true
                        else notificationsAllowed = true
                    },
                    onOpenNotificationSettings = {
                        exactAlarmSettingsLauncher.launch(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    },
                    onRequestExactAlarms = {
                        if (Build.VERSION.SDK_INT >= 31) showExactAlarmEducation = true
                        else exactAlarmsAllowed = true
                    },
                    onRequestFullScreenIntent = {
                        if (Build.VERSION.SDK_INT >= 34) {
                            try {
                                fullScreenIntentSettingsLauncher.launch(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + context.packageName)))
                            } catch (_: Exception) {
                                Toast.makeText(context, "Could not open full-screen alarm settings. Please check One Reminder in Android app settings.", Toast.LENGTH_LONG).show()
                            }
                        } else fullScreenIntentAllowed = true
                    },
                    onExport = { exportLauncher.launch("one-reminder-backup.json") },
                    onImport = { importLauncher.launch(arrayOf("application/json")) },
                    onOpenDeviceSettings = {
                        try { exactAlarmSettingsLauncher.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))) }
                        catch (_: Exception) { Toast.makeText(context, "Could not open Android app settings. Please open One Reminder from your phone settings.", Toast.LENGTH_LONG).show() }
                    },
                    backupFeedback = backupFeedback,
                    onOpenPrivacyPolicy = {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://pradeepchada1.github.io/PR-One-Reminder/privacy-policy.html"))) }
                        catch (_: Exception) { Toast.makeText(context, "Could not open the privacy policy. Please try again later.", Toast.LENGTH_LONG).show() }
                    }
                )
            } else if (page == "Alarms") {
                val alarms = reminders.filter { it.isAlarm }.sortedBy { it.scheduledAt }
                val now = System.currentTimeMillis()
                val activeAlarms = alarms.filter { it.status == "Pending" && it.scheduledAt >= now }
                val pausedAlarms = alarms.filter { it.status == "Paused" }
                val completedAlarms = alarms.count { it.status == "Completed" }
                val missedAlarms = alarms.count { it.status == "Overdue" || (it.status == "Pending" && it.scheduledAt < now) }
                var alarmFilter by remember { mutableStateOf("Upcoming") }
                val visibleAlarms = when (alarmFilter) {
                    "Paused" -> pausedAlarms
                    "Completed" -> alarms.filter { it.status == "Completed" }
                    "Missed" -> alarms.filter { it.status == "Overdue" || (it.status == "Pending" && it.scheduledAt < now) }
                    "All" -> alarms
                    else -> activeAlarms
                }
                val nextAlarm = activeAlarms.firstOrNull()
                Text("Alarms", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("A calmer start begins with a plan.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Blue), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("YOUR ALARM OVERVIEW", color = Color.White.copy(alpha = .78f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text("${activeAlarms.size} upcoming", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            }
                            Icon(Icons.Default.Notifications, null, tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = Color.White.copy(alpha = .16f), shape = RoundedCornerShape(12.dp)) {
                                Text("${alarms.size} total", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                            }
                            Surface(color = Color.White.copy(alpha = .16f), shape = RoundedCornerShape(12.dp)) {
                                Text("$completedAlarms completed", color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (nextAlarm != null) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(1.dp)) {
                        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).background(Canvas, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Notifications, null, tint = Blue, modifier = Modifier.size(23.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("NEXT ALARM", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(nextAlarm.title, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(SimpleDateFormat("EEE, d MMM • h:mm a", Locale.getDefault()).format(Date(nextAlarm.scheduledAt)), color = Muted, fontSize = 11.sp)
                            }
                            TextButton(onClick = { editingReminder = nextAlarm }) { Text("Edit") }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Your alarms", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Manage sound, vibration and timing.", color = Muted, fontSize = 11.sp)
                    }
                    Button(onClick = { showCreate = true }, shape = RoundedCornerShape(13.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("New alarm", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Upcoming", "Paused", "Missed", "Completed", "All").forEach { filter ->
                        val count = when (filter) {
                            "Upcoming" -> activeAlarms.size
                            "Paused" -> pausedAlarms.size
                            "Missed" -> missedAlarms
                            "Completed" -> completedAlarms
                            else -> alarms.size
                        }
                        FilterChip(
                            selected = alarmFilter == filter,
                            onClick = { alarmFilter = filter },
                            modifier = Modifier.semantics {
                                contentDescription = "Filter alarms by $filter"
                                stateDescription = if (alarmFilter == filter) "Selected" else "Not selected"
                            },
                            label = { Text("$filter ($count)", fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (alarms.isEmpty()) EmptyAgenda { showCreate = true }
                else if (visibleAlarms.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Default.Notifications, null, tint = Blue, modifier = Modifier.size(28.dp))
                            Text(
                                when (alarmFilter) {
                                    "Upcoming" -> "You're all clear"
                                    "Paused" -> "No paused alarms"
                                    "Missed" -> "No missed alarms"
                                    "Completed" -> "No completed alarms yet"
                                    else -> "No alarms found"
                                },
                                color = Ink, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                when (alarmFilter) {
                                    "Upcoming" -> "Create an alarm whenever you need a timely nudge."
                                    "Paused" -> "Alarms you pause will stay here until you resume them."
                                    "Missed" -> "Missed alarms will be collected here."
                                    "Completed" -> "Alarms you complete will appear here."
                                    else -> "Your alarms will appear here."
                                },
                                color = Muted, fontSize = 12.sp
                            )
                            if (alarmFilter == "Upcoming") {
                                Button(onClick = { showCreate = true }, shape = RoundedCornerShape(12.dp)) { Text("Create an alarm") }
                            }
                        }
                    }
                } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleAlarms.forEach { item ->
                        ReminderRow(item,
                            onComplete = { scope.launch { completeReminderOccurrence(context, database, item) } },
                            onDelete = { scope.launch { ReminderScheduler.cancel(context, item.id); database.reminderDao().delete(item.id) } },
                            onEdit = { editingReminder = item },
                            onPauseToggle = {
                                scope.launch {
                                    toggleReminderPause(context, database.reminderDao(), item)
                                }
                            })
                    }
                }
            }
        }
    }
    if (quickPreview != null) {
        val previewItem = quickPreview!!
        AlertDialog(
            onDismissRequest = { quickPreview = null },
            title = { Text("Review your schedule", color = Ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Check what One Reminder understood before saving.", color = Muted, fontSize = 12.sp)
                    Surface(color = Blue.copy(alpha = .07f), shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(previewItem.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Blue, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(SimpleDateFormat("EEEE, d MMM yyyy", Locale.getDefault()).format(Date(previewItem.scheduledAt)), color = Ink, fontSize = 13.sp)
                            }
                            Text(SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(previewItem.scheduledAt)), color = Blue, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Bookmark, contentDescription = null, tint = Blue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(7.dp))
                                Text("${previewItem.entryType} • ${previewItem.category}", color = Ink, fontSize = 12.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Notifications, contentDescription = null, tint = Blue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(if (previewItem.leadMinutes <= 0) "Notification: at scheduled time" else "Notification: ${previewItem.leadMinutes} minutes before", color = Ink, fontSize = 12.sp)
                            }
                            if (previewItem.repeatRule != "Never") {
                                Divider(color = Blue.copy(alpha = .15f))
                                Text("Repeats: ${previewItem.repeatRule}", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Text("You can still go back and change the wording.", color = Muted, fontSize = 11.sp)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val item = previewItem
                    scope.launch {
                        val id = database.reminderDao().insert(item)
                        ReminderScheduler.schedule(context, item.copy(id = id))
                    }
                    quickText = ""
                    quickPreview = null
                }) { Text("Save reminder") }
            },
            dismissButton = { TextButton(onClick = { quickPreview = null }) { Text("Back to edit") } }
        )
    }
    if (tripPlannerReminder != null) TripPlannerDialog(
        reminder = tripPlannerReminder!!,
        onDismiss = { tripPlannerReminder = null },
        onSave = { updatedTrip, returnAt ->
            scope.launch {
                ReminderScheduler.cancel(context, updatedTrip.id)
                database.reminderDao().update(updatedTrip)
                if (updatedTrip.status == "Pending") {
                    ReminderScheduler.schedule(context, updatedTrip)
                }
                val returnMarker = "ONE_REMINDER_RETURN_FOR:" + updatedTrip.id
                val existingReturn = reminders.firstOrNull { it.notes == returnMarker }
                if (returnAt != null) {
                    val returnReminder = Reminder(
                        id = existingReturn?.id ?: 0,
                        title = "Return journey • " + updatedTrip.title,
                        scheduledAt = returnAt,
                        category = "Travel",
                        leadMinutes = 0,
                        notes = returnMarker,
                        entryType = "Reminder"
                    )
                    if (existingReturn == null) {
                        val newId = database.reminderDao().insert(returnReminder)
                        ReminderScheduler.schedule(context, returnReminder.copy(id = newId))
                    } else {
                        ReminderScheduler.cancel(context, existingReturn.id)
                        database.reminderDao().update(returnReminder)
                        ReminderScheduler.schedule(context, returnReminder)
                    }
                } else if (existingReturn != null) {
                    ReminderScheduler.cancel(context, existingReturn.id)
                    database.reminderDao().delete(existingReturn.id)
                }
            }
            tripPlannerReminder = null
        }
    )
    if (editingReminder != null) EditReminderDialog(editingReminder!!, onDismiss = { editingReminder = null }, onSave = { updated ->
        scope.launch {
            ReminderScheduler.cancel(context, updated.id)
            database.reminderDao().update(updated)
            if (updated.status == "Pending") ReminderScheduler.schedule(context, updated)
        }
        editingReminder = null
    })
    if (showCreate) CreateReminderDialog(initialEntryType = newEntryType, onDismiss = { showCreate = false; newEntryType = "Reminder" }, onSave = { reminder ->
        scope.launch {
            val id = database.reminderDao().insert(reminder)
            ReminderScheduler.schedule(context, reminder.copy(id = id))
        }
        showCreate = false
        newEntryType = "Reminder"
    })
    if (showSpeechSetup) AlertDialog(
        onDismissRequest = { showSpeechSetup = false },
        title = { Text("Set up voice input", color = Ink, fontWeight = FontWeight.Bold) },
        text = { Text("Android needs a speech-recognition service to turn your voice into text. One Reminder listens inside the app, but Android still needs an enabled speech-recognition service and microphone access. Install or enable Google speech services, then close and reopen One Reminder so Android can register the service before trying Speak again.", color = Muted) },
        confirmButton = { TextButton(onClick = {
            showSpeechSetup = false
            try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.googlequicksearchbox"))) }
            catch (_: Exception) { try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.googlequicksearchbox"))) } catch (_: Exception) { Toast.makeText(context, "Open Play Store and install or enable the Google app for speech recognition.", Toast.LENGTH_LONG).show() } }
        }) { Text("Install / enable") } },
        dismissButton = { TextButton(onClick = { showSpeechSetup = false }) { Text("Later") } }
    )
    if (showNotificationEducation) AlertDialog(
        onDismissRequest = { showNotificationEducation = false },
        title = { Text("Allow reminder notifications", color = Ink, fontWeight = FontWeight.Bold) },
        text = { Text("One Reminder uses notifications to show scheduled reminders, alarm actions and status updates. If notifications are blocked, alerts may not be visible even when a schedule fires.", color = Muted) },
        confirmButton = { TextButton(onClick = {
            showNotificationEducation = false
            if (Build.VERSION.SDK_INT >= 33) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }) { Text("Continue") } },
        dismissButton = { TextButton(onClick = { showNotificationEducation = false }) { Text("Not now") } }
    )
    if (showExactAlarmEducation) AlertDialog(
        onDismissRequest = { showExactAlarmEducation = false },
        title = { Text("Allow exact alarms", color = Ink, fontWeight = FontWeight.Bold) },
        text = { Text("Exact-alarm access helps Android deliver reminders close to the time you choose. Without it, Android may delay alerts, especially during battery-saving periods. You can change this permission later in system settings.", color = Muted) },
        confirmButton = { TextButton(onClick = {
            showExactAlarmEducation = false
            if (Build.VERSION.SDK_INT >= 31) {
                try { exactAlarmSettingsLauncher.launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))) }
                catch (_: Exception) { Toast.makeText(context, "Could not open exact-alarm settings. Please check this permission in Android settings.", Toast.LENGTH_LONG).show() }
            }
        }) { Text("Open permission settings") } },
        dismissButton = { TextButton(onClick = { showExactAlarmEducation = false }) { Text("Not now") } }
    )
    pendingRestoreItems?.let { restoreItems ->
        AlertDialog(
            onDismissRequest = { pendingRestoreItems = null },
            title = { Text("Review backup restore", color = Ink, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("The backup contains ${restoreItems.size} schedules.", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(
                        restoreItems.count { it.entryType == "Reminder" }.toString() + " reminders · " +
                            restoreItems.count { it.entryType == "Task" }.toString() + " tasks · " +
                            restoreItems.count { it.entryType == "Trip" }.toString() + " trips",
                        color = Muted
                    )
                    Text(
                        restoreItems.count { it.status == "Pending" }.toString() + " pending · " +
                            restoreItems.count { it.status == "Paused" }.toString() + " paused · " +
                            restoreItems.count { it.status == "Completed" }.toString() + " completed",
                        color = Muted
                    )
                    Text("Your current schedules will be kept. Restoring the same backup more than once can create duplicates.", color = Muted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val itemsToRestore = restoreItems
                    pendingRestoreItems = null
                    scope.launch {
                        try {
                            val ids = database.reminderDao().insertAll(itemsToRestore)
                            itemsToRestore.forEachIndexed { index, item ->
                                if (item.status == "Pending") ReminderScheduler.schedule(context, item.copy(id = ids[index]))
                            }
                            backupFeedback = "Backup restored successfully. Added " + itemsToRestore.size + " schedules; existing schedules were kept."
                        } catch (error: Exception) {
                            backupFeedback = "Restore failed. " + (error.localizedMessage ?: "Your existing schedules were kept.")
                        }
                    }
                }) { Text("Restore ${restoreItems.size} schedules") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreItems = null }) { Text("Cancel") }
            }
        )
    }
    }
}


@Composable private fun TripPlannerDialog(
    reminder: Reminder,
    onDismiss: () -> Unit,
    onSave: (Reminder, Long?) -> Unit
) {
    val context = LocalContext.current
    val stored = remember(reminder.id) {
        try { JSONObject(reminder.notes).takeIf { it.optInt("tripPlanVersion") in 1..3 } } catch (_: Exception) { null }
    }
    var destination by remember(reminder.id) { mutableStateOf(stored?.optString("destination", "") ?: "") }
    var origin by remember(reminder.id) { mutableStateOf(stored?.optString("origin", "") ?: "") }
    var companions by remember(reminder.id) { mutableStateOf(stored?.optString("companions", "") ?: "") }
    var transport by remember(reminder.id) { mutableStateOf(stored?.optString("transport", "Train") ?: "Train") }
    var carrier by remember(reminder.id) { mutableStateOf(stored?.optString("carrier", "") ?: "") }
    var bookingReference by remember(reminder.id) { mutableStateOf(stored?.optString("bookingReference", "") ?: "") }
    var ticketLink by remember(reminder.id) { mutableStateOf(stored?.optString("ticketLink", "") ?: "") }
    var stayName by remember(reminder.id) { mutableStateOf(stored?.optString("stayName", "") ?: "") }
    var stayAddress by remember(reminder.id) { mutableStateOf(stored?.optString("stayAddress", "") ?: "") }
    var stayConfirmation by remember(reminder.id) { mutableStateOf(stored?.optString("stayConfirmation", "") ?: "") }
    var budgetCurrency by remember(reminder.id) { mutableStateOf(stored?.optString("budgetCurrency", "INR") ?: "INR") }
    var budgetText by remember(reminder.id) { mutableStateOf(stored?.optString("budget", "") ?: "") }
    var departureAt by remember(reminder.id) { mutableLongStateOf(reminder.scheduledAt) }
    val legacyItinerary = stored?.optString("itinerary", "").orEmpty().ifBlank {
        if (stored == null && reminder.notes.isNotBlank()) reminder.notes else ""
    }
    val days = remember(reminder.id) {
        mutableStateListOf<Pair<String, String>>().apply {
            val array = stored?.optJSONArray("days")
            if (array != null) for (i in 0 until array.length()) {
                val day = array.optJSONObject(i) ?: continue
                add(day.optString("label", "Day " + (i + 1)) to day.optString("details", ""))
            } else if (legacyItinerary.isNotBlank()) add("Day 1" to legacyItinerary)
        }
    }
    val checklist = remember(reminder.id) {
        mutableStateListOf<Pair<String, Boolean>>().apply {
            val array = stored?.optJSONArray("checklist")
            if (array != null) for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(item.optString("label") to item.optBoolean("done", false))
            }
        }
    }
    val expenses = remember(reminder.id) {
        mutableStateListOf<Pair<String, String>>().apply {
            val array = stored?.optJSONArray("expenses")
            if (array != null) for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                add(item.optString("label") to item.optString("amount"))
            }
        }
    }
    var newItem by remember(reminder.id) { mutableStateOf("") }
    var newExpenseName by remember(reminder.id) { mutableStateOf("") }
    var newExpenseAmount by remember(reminder.id) { mutableStateOf("") }
    var expenseError by remember(reminder.id) { mutableStateOf("") }
    var tripFormError by remember(reminder.id) { mutableStateOf("") }
    var returnEnabled by remember(reminder.id) { mutableStateOf(stored?.optLong("returnAt", 0L)?.let { it > 0 } ?: false) }
    var returnAt by remember(reminder.id) { mutableLongStateOf(stored?.optLong("returnAt", 0L)?.takeIf { it > 0 } ?: (reminder.scheduledAt + 24L * 60 * 60 * 1000)) }
    val spent = expenses.sumOf { it.second.replace(",", "").toDoubleOrNull() ?: 0.0 }
    val budget = budgetText.replace(",", "").toDoubleOrNull() ?: 0.0
    fun openExternal(raw: String) {
        try {
            val value = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://" + raw
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(value)))
        } catch (_: Exception) {
            Toast.makeText(context, "No app could open this link. Check the link and try again.", Toast.LENGTH_LONG).show()
        }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.96f).padding(horizontal = 8.dp, vertical = 10.dp),
            shape = RoundedCornerShape(28.dp),
            color = Canvas
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("TRIP PLANNER", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text("Plan your journey", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("All your travel details in one place", color = Muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(1.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("YOUR JOURNEY", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(reminder.title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(if (destination.isBlank()) "Add a destination to get your trip organised." else "Your trip to " + destination, color = Muted, fontSize = 12.sp)
                    }
                }
                TripSectionHeader("1", "Destination & travellers")
                OutlinedTextField(origin, { origin = it }, label = { Text("Starting from") }, placeholder = { Text("City, station or airport") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(destination, { destination = it }, label = { Text("Going to") }, placeholder = { Text("City, place or destination") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(companions, { companions = it }, label = { Text("Who is travelling? (optional)") }, placeholder = { Text("Names separated by commas") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (origin.isNotBlank() && destination.isNotBlank()) {
                    OutlinedButton(onClick = { openExternal("https://www.google.com/maps/dir/?api=1&origin=" + Uri.encode(origin) + "&destination=" + Uri.encode(destination)) }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Open route from $origin to $destination in Maps" }) { Text("Open route in Maps") }
                }
                TripSectionHeader("2", "Travel dates")
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = departureAt }
                    DatePickerDialog(context, { _, y, m, d -> cal.set(y, m, d); departureAt = cal.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Choose departure date" }) { Text("Departure: " + SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(departureAt))) }
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = departureAt }
                    TimePickerDialog(context, { _, h, min -> cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, min); departureAt = cal.timeInMillis }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
                }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Choose departure time" }) { Text("Departure time: " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(departureAt))) }
                Divider()
                TripSectionHeader("3", "Transport & tickets")
                var transportExpanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { transportExpanded = true }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Choose transport type, currently $transport" }) { Text("Transport: " + transport, modifier = Modifier.fillMaxWidth()) }
                    DropdownMenu(expanded = transportExpanded, onDismissRequest = { transportExpanded = false }) {
                        listOf("Train", "Flight", "Bus", "Car", "Ferry", "Other").forEach { option -> DropdownMenuItem(text = { Text(option) }, onClick = { transport = option; transportExpanded = false }) }
                    }
                }
                OutlinedTextField(carrier, { carrier = it }, label = { Text("Operator / train / flight / vehicle") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(bookingReference, { bookingReference = it }, label = { Text("PNR / booking reference") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(ticketLink, { ticketLink = it }, label = { Text("Ticket or booking URL (optional)") }, placeholder = { Text("https://…") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (ticketLink.isNotBlank()) OutlinedButton(onClick = { openExternal(ticketLink) }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Open saved ticket or booking link" }) { Text("Open ticket / booking") }
                Divider()
                TripSectionHeader("4", "Stay details")
                OutlinedTextField(stayName, { stayName = it }, label = { Text("Hotel / accommodation") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(stayAddress, { stayAddress = it }, label = { Text("Address / check-in notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(stayConfirmation, { stayConfirmation = it }, label = { Text("Stay confirmation reference") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                if (stayAddress.isNotBlank()) OutlinedButton(onClick = { openExternal("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(stayAddress)) }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Find accommodation at $stayAddress in Maps" }) { Text("Find accommodation in Maps") }
                Divider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TripSectionHeader("5", "Day-by-day itinerary")
                    Spacer(Modifier.weight(1f))
                    Surface(color = Blue.copy(alpha = 0.09f), shape = RoundedCornerShape(20.dp)) {
                        Text("${days.size} ${if (days.size == 1) "day" else "days"}", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
                if (days.isEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = Canvas), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Your itinerary starts here", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Add a day, then note the places and activities you want to cover. You can keep each day flexible.", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
                days.forEachIndexed { index, day ->
                    Card(colors = CardDefaults.cardColors(containerColor = Canvas), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = Blue, shape = RoundedCornerShape(9.dp)) {
                                    Text("DAY ${(index + 1).toString().padStart(2, '0')}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { days.removeAt(index) }, modifier = Modifier.semantics { contentDescription = "Remove itinerary ${day.first}" }) {
                                    Text("Remove", color = Muted)
                                }
                            }
                            OutlinedTextField(value = day.first, onValueChange = { days[index] = it to day.second }, label = { Text("Day title") }, placeholder = { Text("e.g. Arrival & sightseeing") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = day.second, onValueChange = { days[index] = day.first to it }, label = { Text("Places & activities") }, placeholder = { Text("Morning: …\nAfternoon: …\nEvening: …") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            Text("${day.second.length} characters", color = Muted, fontSize = 10.sp, modifier = Modifier.align(Alignment.End))
                        }
                    }
                }
                OutlinedButton(onClick = { days.add("Day " + (days.size + 1) to "") }, modifier = Modifier.fillMaxWidth()) {
                    Text("+ Add another day")
                }
                Divider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("6  ·  Packing checklist", color = Ink, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(checklist.count { it.second }.toString() + "/" + checklist.size + " packed", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                if (checklist.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { checklist.count { it.second }.toFloat() / checklist.size.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                        color = Blue,
                        trackColor = Canvas
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (checklist.all { it.second }) "Everything is packed!" else "${checklist.count { !it.second }} items left to pack",
                            color = Muted,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            val markPacked = !checklist.all { it.second }
                            for (index in checklist.indices) checklist[index] = checklist[index].first to markPacked
                        }) {
                            Text(if (checklist.all { it.second }) "Unmark all" else "Mark all packed", color = Blue, fontSize = 11.sp)
                        }
                    }
                } else {
                    Text("Your packing list is empty. Add essentials or create your own items below.", color = Muted, fontSize = 12.sp)
                }
                OutlinedButton(onClick = {
                    listOf("ID / documents", "Tickets / bookings", "Wallet", "Phone charger", "Clothes", "Personal essentials").forEach { item ->
                        if (checklist.none { it.first.equals(item, ignoreCase = true) }) checklist.add(item to false)
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("＋ Add essential packing items") }
                checklist.forEachIndexed { index, entry ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = entry.second,
                            onCheckedChange = { checked -> checklist[index] = entry.first to checked },
                            modifier = Modifier.semantics {
                                contentDescription = entry.first
                                stateDescription = if (entry.second) "Packed" else "Not packed"
                            }
                        )
                        Text(entry.first, modifier = Modifier.weight(1f), color = if (entry.second) Muted else Ink)
                        TextButton(onClick = { checklist.removeAt(index) }, modifier = Modifier.semantics { contentDescription = "Remove packing item ${entry.first}" }) { Text("Remove") }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newItem, { newItem = it }, modifier = Modifier.weight(1f), label = { Text("Add packing item") }, singleLine = true)
                    TextButton(onClick = { if (newItem.isNotBlank()) { checklist.add(newItem.trim() to false); newItem = "" } }) { Text("Add") }
                }
                Divider()
                TripSectionHeader("7", "Trip budget & expenses")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(budgetCurrency, { budgetCurrency = it.take(5).uppercase(Locale.ROOT) }, modifier = Modifier.width(92.dp), label = { Text("Currency") }, singleLine = true)
                    OutlinedTextField(budgetText, { budgetText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(14) }, modifier = Modifier.weight(1f), label = { Text("Total budget") }, singleLine = true)
                }
                if (budget > 0) {
                    val budgetProgress = (spent / budget).toFloat().coerceIn(0f, 1f)
                    val overBudget = spent > budget
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (overBudget) Color(0xFFFFF3EF) else Blue.copy(alpha = .06f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (overBudget) "Budget exceeded" else "Budget used", color = if (overBudget) Color(0xFFB4533C) else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(budgetCurrency + " " + String.format(Locale.getDefault(), "%.2f", spent) + " of " + budgetCurrency + " " + String.format(Locale.getDefault(), "%.2f", budget), color = Muted, fontSize = 11.sp)
                                }
                                Text(String.format(Locale.getDefault(), "%.0f%%", spent / budget * 100), color = if (overBudget) Color(0xFFB4533C) else Blue, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { budgetProgress },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(8.dp)),
                                color = if (overBudget) Color(0xFFB4533C) else Blue,
                                trackColor = Color.White
                            )
                            Text(
                                if (overBudget) "Over by " + budgetCurrency + " " + String.format(Locale.getDefault(), "%.2f", spent - budget)
                                else "Remaining: " + budgetCurrency + " " + String.format(Locale.getDefault(), "%.2f", budget - spent),
                                color = if (overBudget) Color(0xFFB4533C) else Color(0xFF23845B),
                                fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    Text("Recorded expenses: " + budgetCurrency + " " + String.format(Locale.getDefault(), "%.2f", spent) + "  ·  Add a total budget to track your trip spending.",
                        color = Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                expenses.forEachIndexed { index, expense ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(expense.first, color = Ink, fontSize = 13.sp)
                            Text(budgetCurrency + " " + expense.second, color = Muted, fontSize = 11.sp)
                        }
                        TextButton(onClick = { expenses.removeAt(index) }, modifier = Modifier.semantics { contentDescription = "Remove expense ${expense.first}" }) { Text("Remove") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(newExpenseName, { newExpenseName = it }, modifier = Modifier.weight(1f), label = { Text("Expense") }, singleLine = true)
                    OutlinedTextField(newExpenseAmount, { newExpenseAmount = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(12) }, modifier = Modifier.width(105.dp), label = { Text("Amount") }, singleLine = true)
                }
                OutlinedButton(onClick = {
                    val amount = newExpenseAmount.replace(",", "").toDoubleOrNull()
                    when {
                        newExpenseName.isBlank() -> expenseError = "Enter an expense name first."
                        amount == null || amount <= 0 -> expenseError = "Enter an amount greater than zero."
                        else -> {
                            expenses.add(newExpenseName.trim() to String.format(Locale.US, "%.2f", amount))
                            newExpenseName = ""; newExpenseAmount = ""; expenseError = ""
                        }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("+ Add expense") }
                if (expenseError.isNotBlank()) Text(expenseError, color = Color(0xFFB4533C), fontSize = 11.sp)
                Divider()
                TripSectionHeader("8", "Return reminder")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        returnEnabled,
                        { returnEnabled = it },
                        modifier = Modifier.semantics {
                            contentDescription = "Remind me when it's time to return"
                            stateDescription = if (returnEnabled) "Enabled" else "Disabled"
                        }
                    )
                    Text("Remind me when it's time to return")
                }
                if (returnEnabled) {
                    OutlinedButton(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = returnAt }
                        DatePickerDialog(context, { _, y, m, d -> cal.set(y, m, d); returnAt = cal.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                    }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Choose return date" }) { Text("Return: " + SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(returnAt))) }
                    OutlinedButton(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = returnAt }
                        TimePickerDialog(context, { _, h, min -> cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, min); returnAt = cal.timeInMillis }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
                    }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Choose return reminder time" }) { Text("Return reminder time: " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(returnAt))) }
                    if (returnAt < departureAt) Text("Return reminder must be after your departure.", color = Color(0xFFB4533C), fontSize = 11.sp)
                }
                if (tripFormError.isNotBlank()) Text(tripFormError, color = Color(0xFFB4533C), fontSize = 11.sp)
                }
                Row(
                    Modifier.fillMaxWidth().background(Color.White).padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Cancel") }
                    Button(
                        onClick = {
                if (returnEnabled && returnAt < departureAt) {
                    tripFormError = "Choose a return date and time after departure."
                } else {
                tripFormError = ""
                val checklistArray = JSONArray()
                checklist.forEach { (label, done) -> checklistArray.put(JSONObject().put("label", label).put("done", done)) }
                val daysArray = JSONArray()
                days.forEach { (label, details) -> daysArray.put(JSONObject().put("label", label).put("details", details)) }
                val expensesArray = JSONArray()
                expenses.forEach { (label, amount) -> expensesArray.put(JSONObject().put("label", label).put("amount", amount)) }
                val notes = JSONObject()
                    .put("tripPlanVersion", 3)
                    .put("destination", destination)
                    .put("origin", origin)
                    .put("companions", companions)
                    .put("transport", transport)
                    .put("carrier", carrier)
                    .put("bookingReference", bookingReference)
                    .put("ticketLink", ticketLink)
                    .put("stayName", stayName)
                    .put("stayAddress", stayAddress)
                    .put("stayConfirmation", stayConfirmation)
                    .put("budgetCurrency", budgetCurrency)
                    .put("budget", budgetText)
                    .put("expenses", expensesArray)
                    .put("days", daysArray)
                    .put("checklist", checklistArray)
                    .put("returnAt", if (returnEnabled) returnAt else 0L)
                    .toString()
                onSave(reminder.copy(scheduledAt = departureAt, snoozedUntil = null, notes = notes), if (returnEnabled) returnAt else null)
                }
                        },
                        enabled = destination.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Save trip") }
                }
            }
        }
    }
}

@Composable private fun TripSectionHeader(number: String, title: String) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(color = Blue.copy(alpha = .10f), shape = RoundedCornerShape(10.dp)) {
            Text(number, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable private fun EditReminderDialog(reminder: Reminder, onDismiss: () -> Unit, onSave: (Reminder) -> Unit) {
    val context = LocalContext.current
    var title by remember(reminder.id) { mutableStateOf(reminder.title) }
    var scheduledAt by remember(reminder.id) { mutableLongStateOf(reminder.scheduledAt) }
    var notes by remember(reminder.id) { mutableStateOf(reminder.notes) }
    var category by remember(reminder.id) { mutableStateOf(reminder.category) }
    var categoryExpanded by remember(reminder.id) { mutableStateOf(false) }
    var isAlarm by remember(reminder.id) { mutableStateOf(reminder.isAlarm) }
    var repeatRule by remember(reminder.id) { mutableStateOf(reminder.repeatRule) }
    var repeatIntervalText by remember(reminder.id) { mutableStateOf(reminder.repeatInterval.coerceAtLeast(1).toString()) }
    var repeatWeekdays by remember(reminder.id) {
        mutableStateOf(reminder.repeatWeekdays.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.toSet())
    }
    var repeatUntilEnabled by remember(reminder.id) { mutableStateOf(reminder.repeatUntil != null && reminder.repeatUntil > 0L) }
    var repeatUntil by remember(reminder.id) { mutableLongStateOf(reminder.repeatUntil?.takeIf { it > 0L } ?: (reminder.scheduledAt + 30L * 24 * 60 * 60 * 1000)) }
    var repeatCountText by remember(reminder.id) { mutableStateOf(reminder.repeatCount?.toString() ?: "") }
    var repeatExpanded by remember(reminder.id) { mutableStateOf(false) }
    var leadMinutes by remember(reminder.id) { mutableIntStateOf(reminder.leadMinutes) }
    var leadExpanded by remember(reminder.id) { mutableStateOf(false) }
    var alarmSoundUri by remember(reminder.id) { mutableStateOf(reminder.alarmSoundUri) }
    var alarmVibration by remember(reminder.id) { mutableStateOf(reminder.alarmVibration) }
    var alarmVolume by remember(reminder.id) { mutableFloatStateOf(reminder.alarmVolume.coerceIn(0.1f, 1f)) }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            alarmSoundUri = uri.toString()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (isAlarm) "Edit alarm" else "Edit schedule", color = Ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("Update the details, timing and alerts.", color = Muted, fontSize = 12.sp)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Title") }, placeholder = { Text("What do you need to remember?") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                Text("DATE & TIME", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = scheduledAt }
                        DatePickerDialog(context, { _, y, m, d -> c.set(y, m, d); scheduledAt = c.timeInMillis }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                    }, modifier = Modifier.weight(1f).heightIn(min = 50.dp), shape = RoundedCornerShape(13.dp)) {
                        Text(SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(scheduledAt)), fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = scheduledAt }
                        TimePickerDialog(context, { _, h, min -> c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, min); scheduledAt = c.timeInMillis }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
                    }, modifier = Modifier.weight(1f).heightIn(min = 50.dp), shape = RoundedCornerShape(13.dp)) {
                        Text(SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(scheduledAt)), fontSize = 12.sp)
                    }
                }
                Text("CATEGORY", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Box {
                    OutlinedButton(onClick = { categoryExpanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Text(category, modifier = Modifier.fillMaxWidth())
                    }
                    DropdownMenu(expanded = categoryExpanded, onDismissRequest = { categoryExpanded = false }) {
                        listOf("Personal", "Work", "Family", "Health", "Finance", "Travel").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { category = option; categoryExpanded = false })
                        }
                    }
                }
                HorizontalDivider(color = Canvas)
                Text("Repeat schedule", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Box {
                    OutlinedButton(onClick = { repeatExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (repeatRule == "Never") "Does not repeat" else repeatRule, modifier = Modifier.fillMaxWidth())
                    }
                    DropdownMenu(expanded = repeatExpanded, onDismissRequest = { repeatExpanded = false }) {
                        listOf("Never", "Daily", "Weekdays", "Weekly", "Selected weekdays", "Monthly", "Yearly", "Custom").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { repeatRule = option; repeatExpanded = false })
                        }
                    }
                }
                if (repeatRule != "Never") {
                    OutlinedTextField(
                        value = repeatIntervalText,
                        onValueChange = { repeatIntervalText = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(when (repeatRule) {
                            "Daily" -> "Repeat every N days"
                            "Weekdays" -> "Repeat every N working days"
                            "Weekly" -> "Repeat every N weeks"
                            "Selected weekdays" -> "Repeat selected days every N weeks"
                            "Monthly" -> "Repeat every N months"
                            "Yearly" -> "Repeat every N years"
                            else -> "Custom interval (days)"
                        }) },
                        singleLine = true
                    )
                    if (repeatRule == "Selected weekdays") {
                        Text("Repeat on", color = Ink, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                        val weekdayOptions = listOf("Sun" to Calendar.SUNDAY, "Mon" to Calendar.MONDAY, "Tue" to Calendar.TUESDAY, "Wed" to Calendar.WEDNESDAY, "Thu" to Calendar.THURSDAY, "Fri" to Calendar.FRIDAY, "Sat" to Calendar.SATURDAY)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            weekdayOptions.forEach { (label, day) ->
                                val fullDay = when (day) {
                                    Calendar.SUNDAY -> "Sunday"
                                    Calendar.MONDAY -> "Monday"
                                    Calendar.TUESDAY -> "Tuesday"
                                    Calendar.WEDNESDAY -> "Wednesday"
                                    Calendar.THURSDAY -> "Thursday"
                                    Calendar.FRIDAY -> "Friday"
                                    else -> "Saturday"
                                }
                                FilterChip(
                                    selected = day in repeatWeekdays,
                                    onClick = { repeatWeekdays = if (day in repeatWeekdays) repeatWeekdays - day else repeatWeekdays + day },
                                    modifier = Modifier.semantics { contentDescription = "Repeat on $fullDay" },
                                    label = { Text(label, fontSize = 10.sp) }
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = repeatUntilEnabled,
                            onCheckedChange = { repeatUntilEnabled = it },
                            modifier = Modifier.semantics {
                                contentDescription = "Set recurrence end date"
                                stateDescription = if (repeatUntilEnabled) "Enabled" else "Disabled"
                            }
                        )
                        Text("Set recurrence end date", color = Ink, fontSize = 12.sp)
                    }
                    if (repeatUntilEnabled) {
                        OutlinedButton(onClick = {
                            val c = Calendar.getInstance().apply { timeInMillis = repeatUntil }
                            DatePickerDialog(context, { _, y, m, d -> c.set(y, m, d); repeatUntil = c.timeInMillis }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("Ends: " + SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(repeatUntil)))
                        }
                    }
                    OutlinedTextField(
                        value = repeatCountText,
                        onValueChange = { repeatCountText = it.filter(Char::isDigit).take(4) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Maximum occurrences (optional)") },
                        singleLine = true
                    )
                }
                var leadSectionExpanded by remember(reminder.id) { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(15.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5EDF6))
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("NOTIFICATION", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                        Text("Choose when the alert should arrive.", color = Muted, fontSize = 10.sp)
                        Box {
                            OutlinedButton(onClick = { leadSectionExpanded = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(when (leadMinutes) { 0 -> "At scheduled time"; 5 -> "5 minutes before"; 10 -> "10 minutes before"; 30 -> "30 minutes before"; 60 -> "1 hour before"; 1440 -> "1 day before"; else -> "At scheduled time" }, modifier = Modifier.weight(1f), color = Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Start, fontSize = 12.sp)
                                    Text("Change ▾", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            DropdownMenu(leadSectionExpanded, { leadSectionExpanded = false }) {
                                listOf(0, 5, 10, 30, 60, 1440).forEach { n ->
                                    DropdownMenuItem(text = { Text(if (n == 0) "At scheduled time" else if (n == 1440) "1 day before" else if (n == 60) "1 hour before" else "$n minutes before") }, onClick = { leadMinutes = n; leadSectionExpanded = false })
                                }
                            }
                        }
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF6FAFF)),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Ringing alarm", color = Ink, fontWeight = FontWeight.SemiBold)
                            Text("Use a ringing alarm instead of a quiet reminder.", color = Muted, fontSize = 10.sp)
                        }
                        Checkbox(checked = isAlarm, onCheckedChange = { isAlarm = it })
                    }
                }
                if (isAlarm) {
                    HorizontalDivider(color = Canvas)
                    Text("Alarm controls", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    OutlinedButton(onClick = { soundPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = if (alarmSoundUri.isBlank()) "Choose custom alarm sound" else "Change custom alarm sound" }) {
                        Text(if (alarmSoundUri.isBlank()) "Choose alarm sound" else "Change alarm sound")
                    }
                    if (alarmSoundUri.isNotBlank()) Text("A custom sound is selected", color = Muted, fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = alarmVibration,
                            onCheckedChange = { alarmVibration = it },
                            modifier = Modifier.semantics {
                                contentDescription = "Vibrate when ringing"
                                stateDescription = if (alarmVibration) "Enabled" else "Disabled"
                            }
                        )
                        Text("Vibrate when ringing", color = Ink)
                    }
                    Text("Alarm volume · ${(alarmVolume * 100).toInt()}%", color = Ink, fontWeight = FontWeight.Medium)
                    Slider(
                        value = alarmVolume,
                        onValueChange = { alarmVolume = it },
                        valueRange = 0.1f..1f,
                        modifier = Modifier.semantics {
                            contentDescription = "Alarm volume"
                            stateDescription = "${(alarmVolume * 100).toInt()} percent"
                        }
                    )
                }
                OutlinedTextField(notes, { notes = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Notes") }, minLines = 2)
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank() && (repeatRule != "Selected weekdays" || repeatWeekdays.isNotEmpty()) && (repeatRule == "Never" || (repeatIntervalText.toIntOrNull() ?: 0) in 1..365), onClick = {
                onSave(reminder.copy(
                    title = title.trim(),
                    scheduledAt = scheduledAt,
                    leadMinutes = leadMinutes,
                    snoozedUntil = null,
                    notes = notes,
                    status = if (reminder.status == "Paused") "Paused" else "Pending",
                    category = category,
                    isAlarm = isAlarm,
                    repeatRule = repeatRule,
                    repeatInterval = repeatIntervalText.toIntOrNull()?.coerceIn(1, 365) ?: 1,
                    repeatWeekdays = if (repeatRule == "Selected weekdays") repeatWeekdays.sorted().joinToString(",") else "",
                    repeatUntil = if (repeatRule != "Never" && repeatUntilEnabled) repeatUntil else null,
                    repeatCount = if (repeatRule != "Never") repeatCountText.toIntOrNull()?.coerceIn(1, 9999) else null,
                    completedOccurrences = if (repeatRule != reminder.repeatRule || scheduledAt != reminder.scheduledAt) 0 else reminder.completedOccurrences,
                    recurrenceAnchorAt = if (repeatRule != reminder.repeatRule || scheduledAt != reminder.scheduledAt) scheduledAt else reminder.recurrenceAnchorAt,
                    alarmSoundUri = alarmSoundUri,
                    alarmVibration = alarmVibration,
                    alarmVolume = alarmVolume
                ))
            }) { Text("Save changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable private fun DashboardMetricLight(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = Blue.copy(alpha = .08f), shape = RoundedCornerShape(13.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(value, color = Blue, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                Text(label, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable private fun PlanOverviewTile(title: String, count: String, modifier: Modifier = Modifier, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier.semantics {
            contentDescription = "$count $title"
            role = Role.Button
            this.selected = selected
        }.clickable(role = Role.Button, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (selected) Blue.copy(alpha = .10f) else Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(count, color = if (selected) Blue else Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(title, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable private fun DashboardMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = Color.White.copy(alpha = .16f), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(label, color = Color.White.copy(alpha = .78f), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable private fun DashboardAction(label: String, symbol: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier.semantics {
            contentDescription = "$label action"
            role = Role.Button
        }.clickable(role = Role.Button, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 15.dp, horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Surface(color = SoftBlue, shape = RoundedCornerShape(13.dp)) {
                Text(symbol, color = Blue, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
            Text(label, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable private fun SummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp)) { Text(value, color = Blue, fontSize = 23.sp, fontWeight = FontWeight.Bold); Text(label, color = Muted, fontSize = 11.sp) }
    }
}
@Composable private fun EmptyAgenda(onAdd: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Nothing scheduled yet", color = Ink, fontWeight = FontWeight.SemiBold)
            Text("Add your first reminder to get started.", color = Muted, fontSize = 13.sp)
            TextButton(onClick = onAdd) { Text("Create schedule", color = Blue) }
        }
    }
}
@Composable private fun TripPlanCard(reminder: Reminder, onOpen: () -> Unit, onComplete: () -> Unit, onDelete: () -> Unit) {
    val plan = remember(reminder.id, reminder.notes) {
        try { JSONObject(reminder.notes).takeIf { it.optInt("tripPlanVersion") in 1..3 } } catch (_: Exception) { null }
    }
    val destination = plan?.optString("destination", "").orEmpty().ifBlank { "Destination not added" }
    val checklist = plan?.optJSONArray("checklist")
    val total = checklist?.length() ?: 0
    val done = if (checklist == null) 0 else (0 until checklist.length()).count { checklist.optJSONObject(it)?.optBoolean("done", false) == true }
    val returnAt = plan?.optLong("returnAt", 0L) ?: 0L
    val hasReturn = returnAt > 0L
    val companions = plan?.optString("companions", "").orEmpty()
    val origin = plan?.optString("origin", "").orEmpty()
    val transport = plan?.optString("transport", "").orEmpty()
    val carrier = plan?.optString("carrier", "").orEmpty()
    val bookingReference = plan?.optString("bookingReference", "").orEmpty()
    val stayName = plan?.optString("stayName", "").orEmpty()
    val budgetCurrency = plan?.optString("budgetCurrency", "INR").orEmpty()
    val budget = plan?.optString("budget", "").orEmpty()
    val expenses = plan?.optJSONArray("expenses")
    val spent = if (expenses == null) 0.0 else (0 until expenses.length()).sumOf { expenses.optJSONObject(it)?.optString("amount", "0")?.replace(",", "")?.toDoubleOrNull() ?: 0.0 }
    val dayCount = plan?.optJSONArray("days")?.length() ?: 0
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(reminder.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { Text("⌖", color = Blue, fontSize = 15.sp); Text(destination, color = Muted, fontSize = 13.sp) }
                }
                Surface(color = Blue.copy(alpha = .10f), shape = RoundedCornerShape(50)) {
                    Text("TRIP", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (hasReturn) SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(reminder.scheduledAt)) + " – " + SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(returnAt))
                    else SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(reminder.scheduledAt)),
                    color = Muted, fontSize = 12.sp
                )
                if (dayCount > 0) Text("$dayCount itinerary days", color = Muted, fontSize = 12.sp)
            }
            if (origin.isNotBlank()) Text("From: $origin", color = Muted, fontSize = 12.sp)
            if (transport.isNotBlank()) Text("By $transport" + if (carrier.isNotBlank()) " · $carrier" else "", color = Muted, fontSize = 12.sp)
            if (bookingReference.isNotBlank()) Text("Booking ref: $bookingReference", color = Muted, fontSize = 12.sp)
            if (stayName.isNotBlank()) Text("Stay: $stayName", color = Muted, fontSize = 12.sp)
            if (companions.isNotBlank()) Text("Travelling with: $companions", color = Muted, fontSize = 12.sp)
            if (budget.isNotBlank()) Text("Budget: $budgetCurrency $budget · Spent: " + String.format(Locale.getDefault(), "%.2f", spent), color = if (budget.replace(",", "").toDoubleOrNull()?.let { spent > it } == true) Color(0xFFB4533C) else Muted, fontSize = 12.sp)
            if (total > 0) Text("$done of $total checklist items", color = Muted, fontSize = 12.sp)
            if (total > 0) {
                LinearProgressIndicator(progress = { done.toFloat() / total.toFloat() }, modifier = Modifier.fillMaxWidth(), color = Blue, trackColor = Canvas)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = if (hasReturn) Color(0xFFEAF7F0) else Canvas,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        if (hasReturn) "Return reminder set" else "No return reminder",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        color = if (hasReturn) Color(0xFF25845D) else Muted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onComplete, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Complete", color = Color(0xFF25845D), fontSize = 11.sp)
                }
                TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("Delete", color = Muted, fontSize = 11.sp)
                }
            }
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(13.dp)) {
                Text("View itinerary & checklist")
            }
        }
    }
}

@Composable private fun ReminderRow(reminder: Reminder, onComplete: () -> Unit, onDelete: () -> Unit, onEdit: () -> Unit, onPauseToggle: (() -> Unit)? = null) {
    var actionsExpanded by remember(reminder.id) { mutableStateOf(false) }
    // Show the temporary snooze time to the user while retaining scheduledAt as the recurrence anchor.
    val activeSnooze = reminder.snoozedUntil?.takeIf { it > 0L }
    val displayAt = activeSnooze ?: reminder.scheduledAt
    val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(displayAt))
    val date = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(displayAt))
    val isDone = reminder.status == "Completed"
    val statusLabel = if (activeSnooze != null) "Snoozed" else reminder.status
    val statusColor = when {
        activeSnooze != null -> Blue
        reminder.status == "Completed" -> Color(0xFF23845B)
        reminder.status == "Overdue" -> Color(0xFFC45A43)
        reminder.status == "Paused" -> Color(0xFF9A741F)
        else -> Blue
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(
            role = Role.Button,
            onClickLabel = "Edit ${reminder.title}",
            onClick = onEdit
        ),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(5.dp).height(100.dp).background(statusColor))
            Column(Modifier.weight(1f).padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(reminder.title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Surface(color = Blue.copy(alpha = .09f), shape = RoundedCornerShape(9.dp)) {
                        Text(time, Modifier.padding(horizontal = 9.dp, vertical = 5.dp), color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(date, color = Muted, fontSize = 11.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Canvas, shape = RoundedCornerShape(7.dp)) {
                        Text(if (reminder.isAlarm) "ALARM" else reminder.entryType.uppercase(), Modifier.padding(horizontal = 7.dp, vertical = 3.dp), color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Surface(color = statusColor.copy(alpha = .09f), shape = RoundedCornerShape(7.dp)) {
                        Text(statusLabel, Modifier.padding(horizontal = 7.dp, vertical = 3.dp), color = statusColor, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(reminder.category, color = Muted, fontSize = 10.sp, maxLines = 1)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(end = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!isDone && reminder.status != "Paused") {
                    TextButton(onClick = onComplete, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF23845B), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Done", color = Color(0xFF23845B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box {
                    TextButton(onClick = { actionsExpanded = true }, contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp)) {
                        Text("More  ▾", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    DropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                        DropdownMenuItem(text = { Text(if (reminder.status == "Overdue") "Reschedule" else "Edit details") }, onClick = { actionsExpanded = false; onEdit() })
                        if (onPauseToggle != null && !isDone) {
                            DropdownMenuItem(text = { Text(if (reminder.status == "Paused") "Resume" else "Pause") }, onClick = { actionsExpanded = false; onPauseToggle() })
                        }
                        DropdownMenuItem(text = { Text("Delete", color = Color(0xFFC45A43)) }, onClick = { actionsExpanded = false; onDelete() })
                    }
                }
            }
        }
    }
}
@Composable private fun CreateReminderDialog(initialEntryType: String = "Reminder", onDismiss: () -> Unit, onSave: (Reminder) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var entryType by remember { mutableStateOf(initialEntryType) }
    var category by remember { mutableStateOf(if (initialEntryType == "Trip") "Travel" else "Personal") }
    var alarm by remember { mutableStateOf(false) }
    var alarmSoundUri by remember { mutableStateOf("") }
    var alarmVibration by remember { mutableStateOf(true) }
    var alarmVolume by remember { mutableFloatStateOf(1f) }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            alarmSoundUri = uri.toString()
        }
    }
    var repeat by remember { mutableStateOf("Never") }
    var repeatIntervalText by remember { mutableStateOf("1") }
    var selectedWeekdays by remember { mutableStateOf(setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)) }
    var repeatUntilEnabled by remember { mutableStateOf(false) }
    var repeatUntil by remember { mutableLongStateOf(System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000) }
    var repeatCountText by remember { mutableStateOf("") }
    var lead by remember { mutableIntStateOf(0) }
    var notes by remember { mutableStateOf("") }
    val cal = remember { Calendar.getInstance().apply { add(Calendar.MINUTE, 10); set(Calendar.SECOND, 0) } }
    var selectedAt by remember { mutableLongStateOf(cal.timeInMillis) }
    val dateText = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(Date(selectedAt))
    val timeText = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(selectedAt))
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.94f).padding(horizontal = 8.dp, vertical = 10.dp),
            shape = RoundedCornerShape(26.dp),
            color = Canvas
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("CREATE NEW", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text("Create your plan", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Set the details, timing and alerts", color = Muted, fontSize = 11.sp)
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
            OutlinedTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(), label = { Text(if (entryType == "Trip") "Trip name" else "What do you need to remember?") }, placeholder = { Text("Give it a clear, memorable title") }, singleLine = true, shape = RoundedCornerShape(14.dp))
            Text("WHAT ARE YOU PLANNING?", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text("Choose the type that best fits your plan.", color = Muted, fontSize = 11.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Reminder", "Task", "Trip").forEach { option ->
                    val selected = entryType == option
                    Surface(
                        modifier = Modifier.weight(1f).height(72.dp).clickable {
                            entryType = option
                            if (option == "Trip") category = "Travel"
                        }.semantics {
                            contentDescription = "Entry type: $option"
                            stateDescription = if (selected) "Selected" else "Not selected"
                            role = Role.RadioButton
                            this.selected = selected
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) Blue.copy(alpha = 0.10f) else Color.White,
                        border = androidx.compose.foundation.BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) Blue else Color(0xFFE3EBF4)
                        )
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                when (option) { "Reminder" -> "◷"; "Task" -> "✓"; else -> "✈" },
                                color = if (selected) Blue else Muted,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(option, color = if (selected) Blue else Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
            Text("DATE & TIME", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val c = Calendar.getInstance().apply { timeInMillis = selectedAt }
                    DatePickerDialog(context, { _, y, m, d -> c.set(y,m,d); selectedAt = c.timeInMillis }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.weight(1f).semantics { contentDescription = "Choose reminder date" }, shape = RoundedCornerShape(14.dp)) { Text("▦  $dateText", fontSize = 11.sp, maxLines = 1) }
                OutlinedButton(onClick = {
                    val c = Calendar.getInstance().apply { timeInMillis = selectedAt }
                    TimePickerDialog(context, { _, h, min -> c.set(Calendar.HOUR_OF_DAY,h); c.set(Calendar.MINUTE,min); selectedAt = c.timeInMillis }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
                }, modifier = Modifier.weight(1f).semantics { contentDescription = "Choose reminder time" }, shape = RoundedCornerShape(14.dp)) { Text("◷  $timeText", fontSize = 11.sp) }
            }
            Text("CATEGORY", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            var categoryExpanded by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick = { categoryExpanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text(category, modifier = Modifier.fillMaxWidth()) }
                DropdownMenu(categoryExpanded, { categoryExpanded = false }) {
                    listOf("Personal","Work","Family","Health","Finance","Travel").forEach { DropdownMenuItem(text = { Text(it) }, onClick = { category = it; categoryExpanded = false }) }
                }
            }
            var repeatExpanded by remember { mutableStateOf(false) }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5EDF6))
            ) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("REPEAT", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                    Text("Choose how often this schedule should repeat.", color = Muted, fontSize = 10.sp)
                    Box {
                        OutlinedButton(
                            onClick = { repeatExpanded = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(repeat, modifier = Modifier.weight(1f), color = Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Start, fontSize = 13.sp)
                                Text("Change  ▾", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        DropdownMenu(repeatExpanded, { repeatExpanded = false }) {
                            listOf("Never","Daily","Weekdays","Weekly","Selected weekdays","Monthly","Yearly","Custom").forEach { DropdownMenuItem(text = { Text(it) }, onClick = { repeat = it; repeatExpanded = false }) }
                        }
                    }
                }
            }
            if (repeat != "Never") {
                if (repeat != "Never") {
                    OutlinedTextField(
                        value = repeatIntervalText,
                        onValueChange = { repeatIntervalText = it.filter(Char::isDigit).take(3) },
                        label = { Text(
                            when (repeat) {
                                "Daily" -> "Repeat every N days"
                                "Weekdays" -> "Repeat every N working days"
                                "Weekly" -> "Repeat every N weeks"
                                "Selected weekdays" -> "Repeat selected days every N weeks"
                                "Monthly" -> "Repeat every N months"
                                "Yearly" -> "Repeat every N years"
                                else -> "Custom interval (days)"
                            }
                        ) },
                        singleLine = true
                    )
                }
                if (repeat == "Selected weekdays") {
                    Text("Repeat on", color = Ink, fontWeight = FontWeight.Medium)
                    val weekdayLabels = listOf("Sun" to Calendar.SUNDAY, "Mon" to Calendar.MONDAY, "Tue" to Calendar.TUESDAY, "Wed" to Calendar.WEDNESDAY, "Thu" to Calendar.THURSDAY, "Fri" to Calendar.FRIDAY, "Sat" to Calendar.SATURDAY)
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        weekdayLabels.forEach { (label, day) ->
                            val fullDay = when (day) {
                                Calendar.SUNDAY -> "Sunday"
                                Calendar.MONDAY -> "Monday"
                                Calendar.TUESDAY -> "Tuesday"
                                Calendar.WEDNESDAY -> "Wednesday"
                                Calendar.THURSDAY -> "Thursday"
                                Calendar.FRIDAY -> "Friday"
                                else -> "Saturday"
                            }
                            FilterChip(
                                selected = day in selectedWeekdays,
                                onClick = { selectedWeekdays = if (day in selectedWeekdays) selectedWeekdays - day else selectedWeekdays + day },
                                modifier = Modifier.semantics { contentDescription = "Repeat on $fullDay" },
                                label = { Text(label, fontSize = 10.sp) }
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = repeatUntilEnabled,
                        onCheckedChange = { repeatUntilEnabled = it },
                        modifier = Modifier.semantics {
                            contentDescription = "Set recurrence end date"
                            stateDescription = if (repeatUntilEnabled) "Enabled" else "Disabled"
                        }
                    )
                    Text("Set recurrence end date")
                }
                if (repeatUntilEnabled) {
                    OutlinedButton(onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = repeatUntil }
                        DatePickerDialog(context, { _, y, m, d -> c.set(y, m, d); repeatUntil = c.timeInMillis }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                    }) { Text("Ends: " + SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(repeatUntil))) }
                }
                OutlinedTextField(
                    value = repeatCountText,
                    onValueChange = { repeatCountText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Maximum occurrences (optional)") },
                    singleLine = true
                )
            }
            var leadExpanded by remember { mutableStateOf(false) }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5EDF6))
            ) {
                Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("NOTIFICATION", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
                    Text("Set when you want to be notified before it starts.", color = Muted, fontSize = 10.sp)
                    Box {
                        OutlinedButton(
                            onClick = { leadExpanded = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(when(lead) { 0 -> "At scheduled time"; 5 -> "5 minutes before"; 10 -> "10 minutes before"; 30 -> "30 minutes before"; 60 -> "1 hour before"; 1440 -> "1 day before"; else -> "At scheduled time" }, modifier = Modifier.weight(1f), color = Ink, textAlign = androidx.compose.ui.text.style.TextAlign.Start, fontSize = 13.sp)
                                Text("Change  ▾", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        DropdownMenu(leadExpanded, { leadExpanded = false }) {
                            listOf(0,5,10,30,60,1440).forEach { n -> DropdownMenuItem(text = { Text(if(n==0) "At scheduled time" else if(n==1440) "1 day before" else if(n==60) "1 hour before" else "$n minutes before") }, onClick = { lead = n; leadExpanded = false }) }
                        }
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF6FAFF)), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = alarm,
                            onCheckedChange = { alarm = it },
                            modifier = Modifier.semantics {
                                contentDescription = "Use a ringing alarm"
                                stateDescription = if (alarm) "Enabled" else "Disabled"
                            }
                        )
                        Column {
                            Text("Ringing alarm", color = Ink, fontWeight = FontWeight.SemiBold)
                            Text("Use a full alarm instead of a quiet reminder", color = Muted, fontSize = 10.sp)
                        }
                    }
            if (alarm) {
                OutlinedButton(onClick = { soundPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.semantics { contentDescription = if (alarmSoundUri.isBlank()) "Choose custom alarm sound" else "Change custom alarm sound" }) {
                    Text(if (alarmSoundUri.isBlank()) "Choose alarm sound" else "Custom sound selected")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = alarmVibration,
                        onCheckedChange = { alarmVibration = it },
                        modifier = Modifier.semantics {
                            contentDescription = "Vibrate when ringing"
                            stateDescription = if (alarmVibration) "Enabled" else "Disabled"
                        }
                    )
                    Text("Vibrate when ringing")
                }
                Text("Alarm volume " + (alarmVolume * 100).toInt() + "%", color = Ink)
                Slider(
                    value = alarmVolume,
                    onValueChange = { alarmVolume = it },
                    valueRange = 0.1f..1f,
                    modifier = Modifier.semantics {
                        contentDescription = "Alarm volume"
                        stateDescription = "${(alarmVolume * 100).toInt()} percent"
                    }
                )
            }
                }
            }
            Text("EXTRA DETAILS", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            OutlinedTextField(value = notes, onValueChange = { notes = it }, modifier = Modifier.fillMaxWidth(), label = { Text(if (entryType == "Trip") "Destination, itinerary & packing checklist" else "Notes (optional)") }, placeholder = { if (entryType == "Trip") Text("Destination: ...\nItinerary: ...\nPacking: ...") else Text("Add helpful details (optional)") }, minLines = if (entryType == "Trip") 4 else 2, shape = RoundedCornerShape(14.dp))
                }
                Row(
                    Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(
                        onClick = { onSave(Reminder(title = title.trim(), scheduledAt = selectedAt, category = category, repeatRule = repeat, leadMinutes = lead, isAlarm = alarm, notes = notes, entryType = entryType, repeatInterval = repeatIntervalText.toIntOrNull()?.coerceIn(1, 365) ?: 1, repeatWeekdays = selectedWeekdays.sorted().joinToString(","), repeatUntil = if (repeatUntilEnabled) repeatUntil else null, repeatCount = repeatCountText.toIntOrNull()?.coerceIn(1, 9999), alarmSoundUri = alarmSoundUri, alarmVibration = alarmVibration, alarmVolume = alarmVolume)) },
                        enabled = title.isNotBlank(),
                        modifier = Modifier.weight(1.5f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Save schedule") }
                }
            }
        }
    }
}
private fun sameDay(millis: Long): Boolean {
    val a = Calendar.getInstance().apply { timeInMillis = millis }
    val b = Calendar.getInstance()
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
private fun greeting() = when(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; else -> "Good evening" }

private suspend fun toggleReminderPause(
    context: android.content.Context,
    dao: com.pronereminder.app.data.ReminderDao,
    reminder: Reminder
) {
    val now = System.currentTimeMillis()
    if (reminder.status == "Paused") {
        val resumed = dao.resumeIfCurrent(reminder.id, reminder.scheduledAt, now)
        if (resumed == 1) {
            // Recovery handles overdue one-time items and catches repeating schedules up
            // before restoring future alarms. This also preserves an unexpired snooze.
            ReminderRecovery.restore(context)
        }
    } else {
        val paused = dao.pauseIfCurrent(reminder.id, reminder.scheduledAt)
        if (paused == 1) ReminderScheduler.cancel(context, reminder.id)
    }
}

private fun nextRepeatTime(reminder: Reminder): Long? = RecurrenceEngine.next(reminder)
private suspend fun completeReminderOccurrence(context: android.content.Context, database: ReminderDatabase, reminder: Reminder) {
    val dao = database.reminderDao()
    val nextAt = if (reminder.repeatRule != "Never") nextRepeatTime(reminder) else null
    val changed = if (nextAt != null) {
        dao.advanceOccurrenceIfCurrent(reminder.id, reminder.scheduledAt, nextAt)
    } else {
        dao.completeOccurrenceIfCurrent(reminder.id, reminder.scheduledAt)
    }
    if (changed == 1) {
        ReminderScheduler.cancel(context, reminder.id)
        if (nextAt != null) {
            val updated = dao.getById(reminder.id)
            if (updated != null) ReminderScheduler.schedule(context, updated)
        }
    }
}


/*
private fun legacyNextRepeatTime(reminder: Reminder): Long {
    val c = Calendar.getInstance().apply { timeInMillis = reminder.scheduledAt }
    when (reminder.repeatRule) {
        "Daily" -> c.add(Calendar.DAY_OF_YEAR, 1)
        "Weekdays" -> { do { c.add(Calendar.DAY_OF_YEAR, 1) } while (c.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY || c.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) }
        "Weekly" -> c.add(Calendar.WEEK_OF_YEAR, 1)
        "Monthly" -> c.add(Calendar.MONTH, 1)
        "Yearly" -> c.add(Calendar.YEAR, 1)
        else -> c.add(Calendar.DAY_OF_YEAR, 1)
    }
    return c.timeInMillis
}
*/

@Composable private fun CalendarPage(reminders: List<Reminder>, onAdd: () -> Unit, onComplete: (Reminder) -> Unit, onDelete: (Reminder) -> Unit, onEdit: (Reminder) -> Unit) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val month = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, monthOffset) }
    var selectedDay by remember(monthOffset) { mutableIntStateOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH).takeIf { monthOffset == 0 } ?: 1) }
    var dayFilter by remember(monthOffset, selectedDay) { mutableStateOf("All") }
    val year = month.get(Calendar.YEAR)
    val monthIndex = month.get(Calendar.MONTH)
    val days = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstOffset = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val cells = List(firstOffset) { 0 } + (1..days).toList()
    val monthItems = reminders.count { r -> val d = Calendar.getInstance().apply { timeInMillis = r.scheduledAt }; d.get(Calendar.YEAR) == year && d.get(Calendar.MONTH) == monthIndex }
    val monthPending = reminders.count { r -> val d = Calendar.getInstance().apply { timeInMillis = r.scheduledAt }; d.get(Calendar.YEAR) == year && d.get(Calendar.MONTH) == monthIndex && r.status == "Pending" }
    Column(Modifier.fillMaxWidth()) {
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Your calendar", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("Plan ahead, one day at a time", color = Muted, fontSize = 11.sp)
                    Text("$monthItems schedules • $monthPending pending", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(onClick = {
                        monthOffset = 0
                        selectedDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
                    }) { Text("Today", fontWeight = FontWeight.SemiBold) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.time), modifier = Modifier.weight(1f), color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { monthOffset-- }, modifier = Modifier.semantics { contentDescription = "Previous month" }) {
                        Text("‹", color = Blue, fontSize = 30.sp, fontWeight = FontWeight.Light)
                    }
                    IconButton(onClick = { monthOffset++ }, modifier = Modifier.semantics { contentDescription = "Next month" }) {
                        Text("›", color = Blue, fontSize = 30.sp, fontWeight = FontWeight.Light)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DashboardMetricLight("SCHEDULES", monthItems.toString(), Modifier.weight(1f))
                    DashboardMetricLight("UPCOMING", monthPending.toString(), Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            listOf("Monday" to "M", "Tuesday" to "T", "Wednesday" to "W", "Thursday" to "T", "Friday" to "F", "Saturday" to "S", "Sunday" to "S").forEach { (dayName, abbreviation) ->
                Text(abbreviation, color = Muted, fontSize = 12.sp, modifier = Modifier.semantics { contentDescription = dayName })
            }
        }
        LazyVerticalGrid(columns = GridCells.Fixed(7), modifier = Modifier.fillMaxWidth().height(320.dp), userScrollEnabled = false) {
            items(cells) { day ->
                if (day == 0) Spacer(Modifier.size(48.dp)) else {
                    val dayItemsCount = reminders.count { r ->
                        val d = Calendar.getInstance().apply { timeInMillis = r.scheduledAt }
                        d.get(Calendar.YEAR) == year && d.get(Calendar.MONTH) == monthIndex && d.get(Calendar.DAY_OF_MONTH) == day
                    }
                    val isToday = monthOffset == 0 && day == Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
                    Box(
                        Modifier.padding(2.dp).size(48.dp)
                            .background(if (day == selectedDay) Blue else Color.Transparent, RoundedCornerShape(13.dp))
                            .semantics {
                                contentDescription = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Calendar.getInstance().apply { set(year, monthIndex, day) }.time)
                                stateDescription = if (dayItemsCount == 0) "No schedules" else "$dayItemsCount schedules"
                                selected = day == selectedDay
                                role = Role.Button
                            }
                            .clickable(role = Role.Button) { selectedDay = day },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                day.toString(),
                                color = if (day == selectedDay) Color.White else Ink,
                                fontWeight = if (day == selectedDay || isToday) FontWeight.Bold else FontWeight.Normal
                            )
                            if (dayItemsCount > 0) {
                                if (dayItemsCount == 1) {
                                    Box(Modifier.size(4.dp).background(if (day == selectedDay) Color.White else Blue, RoundedCornerShape(50)))
                                } else {
                                    Text(
                                        dayItemsCount.toString(),
                                        color = if (day == selectedDay) Color.White else Blue,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else if (isToday && day != selectedDay) {
                                Box(Modifier.size(4.dp).background(Blue.copy(alpha = .35f), RoundedCornerShape(50)))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("SELECTED DAY", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .6.sp, modifier = Modifier.semantics { heading() })
                    Text(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Calendar.getInstance().apply { set(year, monthIndex, selectedDay) }.time), color = Ink, fontWeight = FontWeight.Bold)
                    val selectedCount = reminders.count { r ->
                        val d = Calendar.getInstance().apply { timeInMillis = r.scheduledAt }
                        d.get(Calendar.YEAR) == year && d.get(Calendar.MONTH) == monthIndex && d.get(Calendar.DAY_OF_MONTH) == selectedDay
                    }
                    Text("$selectedCount ${if (selectedCount == 1) "schedule" else "schedules"}", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    val selectedPending = reminders.count { r ->
                        val d = Calendar.getInstance().apply { timeInMillis = r.scheduledAt }
                        d.get(Calendar.YEAR) == year && d.get(Calendar.MONTH) == monthIndex && d.get(Calendar.DAY_OF_MONTH) == selectedDay && r.status == "Pending"
                    }
                    val selectedCompleted = reminders.count { r ->
                        val d = Calendar.getInstance().apply { timeInMillis = r.scheduledAt }
                        d.get(Calendar.YEAR) == year && d.get(Calendar.MONTH) == monthIndex && d.get(Calendar.DAY_OF_MONTH) == selectedDay && r.status == "Completed"
                    }
                    Text("$selectedPending pending • $selectedCompleted completed", color = Muted, fontSize = 10.sp)
                }
                TextButton(onClick = onAdd) { Icon(Icons.Default.Add, null); Text("Add") }
            }
        }
        val selectedAll = reminders.filter { r -> val d = Calendar.getInstance().apply { timeInMillis = r.scheduledAt }; d.get(Calendar.YEAR) == year && d.get(Calendar.MONTH) == monthIndex && d.get(Calendar.DAY_OF_MONTH) == selectedDay }.sortedBy { it.scheduledAt }
        Text(SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Calendar.getInstance().apply { set(year, monthIndex, selectedDay) }.time), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text("${selectedAll.size} schedules on this day", color = Muted, fontSize = 11.sp)
        val filterOptions = listOf("All", "Pending", "Completed", "Overdue", "Paused")
        val selected = selectedAll.filter { item -> dayFilter == "All" || item.status == dayFilter }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            filterOptions.forEach { option ->
                val count = if (option == "All") selectedAll.size else selectedAll.count { it.status == option }
                FilterChip(
                    selected = dayFilter == option,
                    onClick = { dayFilter = option },
                    label = { Text("$option ($count)", fontSize = 11.sp) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
        if (selected.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Blue, modifier = Modifier.size(28.dp))
                    Text(
                        if (selectedAll.isEmpty()) "A clear day ahead" else "No $dayFilter schedules",
                        color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (selectedAll.isEmpty()) "There are no schedules on this date. Add a reminder or plan whenever you're ready."
                        else "Try another status filter to see the schedules for this day.",
                        color = Muted, fontSize = 12.sp
                    )
                    if (selectedAll.isEmpty()) TextButton(onClick = onAdd) { Icon(Icons.Default.Add, null); Text("Add schedule") }
                }
            }
        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            selected.forEach { item ->
                ReminderRow(item, onComplete = { onComplete(item) }, onDelete = { onDelete(item) }, onEdit = { onEdit(item) })
            }
        }
    }
}

@Composable private fun SettingsPage(notificationsAllowed: Boolean, exactAlarmsAllowed: Boolean, fullScreenIntentAllowed: Boolean, onRequestNotifications: () -> Unit, onOpenNotificationSettings: () -> Unit, onRequestExactAlarms: () -> Unit, onRequestFullScreenIntent: () -> Unit, onExport: () -> Unit, onImport: () -> Unit, onOpenDeviceSettings: () -> Unit, backupFeedback: String, onOpenPrivacyPolicy: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text("Keep your reminders reliable and your schedules backed up.", color = Muted, fontSize = 13.sp)

        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Reliable alerts", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Permissions needed for on-time reminders", color = Muted, fontSize = 11.sp)
                    }
                    val ready = notificationsAllowed && exactAlarmsAllowed && fullScreenIntentAllowed
                    Surface(color = (if (ready) Color(0xFF23845B) else Color(0xFFB56A24)).copy(alpha = 0.10f), shape = RoundedCornerShape(20.dp)) {
                        Text(if (ready) "All ready" else "Action needed", color = if (ready) Color(0xFF23845B) else Color(0xFFB56A24), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
                Divider(color = Canvas)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Notifications", color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(if (notificationsAllowed) "Allowed on this device" else "Blocked — reminders may not appear", color = Muted, fontSize = 11.sp)
                    }
                    if (notificationsAllowed) TextButton(onClick = onOpenNotificationSettings) { Text("Manage") }
                    else Button(onClick = onRequestNotifications) { Text("Allow") }
                }
                Divider(color = Canvas)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Exact alarms", color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(if (exactAlarmsAllowed) "Exact scheduling is available" else "Android may delay scheduled alerts", color = Muted, fontSize = 11.sp)
                    }
                    if (exactAlarmsAllowed) {
                        Surface(color = Color(0xFF23845B).copy(alpha = 0.10f), shape = RoundedCornerShape(20.dp)) {
                            Text("Ready", color = Color(0xFF23845B), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                        }
                    } else Button(onClick = onRequestExactAlarms) { Text("Enable") }
                }
                if (Build.VERSION.SDK_INT >= 34) {
                    Divider(color = Canvas)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Full-screen alarms", color = Ink, fontWeight = FontWeight.SemiBold)
                            Text(if (fullScreenIntentAllowed) "Lock-screen alarm presentation is allowed" else "Alarms will remain notifications until access is enabled", color = Muted, fontSize = 11.sp)
                        }
                        if (fullScreenIntentAllowed) {
                            Surface(color = Color(0xFF23845B).copy(alpha = 0.10f), shape = RoundedCornerShape(20.dp)) {
                                Text("Ready", color = Color(0xFF23845B), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                            }
                        } else Button(onClick = onRequestFullScreenIntent) { Text("Enable") }
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Device reliability check", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("A quick test helps confirm alerts work with your phone's current settings.", color = Muted, fontSize = 12.sp)
                listOf(
                    "Create a test reminder 2–3 minutes ahead and confirm it appears.",
                    "Lock your phone and check that the alert is delivered.",
                    "Restart your phone and confirm a future reminder is restored.",
                    "If alerts are delayed, review battery and background restrictions."
                ).forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                        Surface(color = Blue.copy(alpha = 0.10f), shape = RoundedCornerShape(8.dp)) {
                            Text((index + 1).toString(), color = Blue, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                        }
                        Text(step, color = Ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedButton(onClick = onOpenDeviceSettings, modifier = Modifier.fillMaxWidth()) { Text("Open app & battery settings") }
                Text("These checks need to be completed on your phone; this screen cannot verify reboot delivery automatically.", color = Muted, fontSize = 11.sp)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Local backup", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Export a local JSON backup. When importing, review the schedule summary before restoring.", color = Muted, fontSize = 12.sp)
                Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                    Text("Export backup")
                }
                OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                    Text("Import backup")
                }
                if (backupFeedback.isNotBlank()) {
                    Surface(color = Canvas, shape = RoundedCornerShape(10.dp)) {
                        Text(backupFeedback, color = if (backupFeedback.contains("successfully")) Color(0xFF23845B) else if (backupFeedback.startsWith("Restore cancelled") || backupFeedback.startsWith("Backup export failed")) Color(0xFFB4533C) else Ink, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(10.dp))
                    }
                }
                Text("Keep your backup file somewhere safe. It may contain personal schedule details.", color = Muted, fontSize = 11.sp)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Privacy & support", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("Review how One Reminder handles schedules, voice input and backups.", color = Muted, fontSize = 12.sp)
                Text("Read privacy policy", color = Blue, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onOpenPrivacyPolicy))
                Text("Support: prmakers1@gmail.com", color = Muted, fontSize = 12.sp)
            }
        }
        Text("Your schedules are stored locally on this device. Alert delivery also depends on Android permissions and device settings.", color = Muted, fontSize = 12.sp)
    }
}
