package com.pronereminder.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val scheduledAt: Long,
    val category: String = "Personal",
    val repeatRule: String = "Never",
    val leadMinutes: Int = 0,
    val isAlarm: Boolean = false,
    val notes: String = "",
    val status: String = "Pending",
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'Reminder'") val entryType: String = "Reminder",
    @ColumnInfo(defaultValue = "1") val repeatInterval: Int = 1,
    @ColumnInfo(defaultValue = "''") val repeatWeekdays: String = "",
    @ColumnInfo(defaultValue = "0") val repeatUntil: Long? = null,
    @ColumnInfo(defaultValue = "0") val repeatCount: Int? = null,
    @ColumnInfo(defaultValue = "0") val completedOccurrences: Int = 0,
    @ColumnInfo(defaultValue = "''") val alarmSoundUri: String = "",
    @ColumnInfo(defaultValue = "1") val alarmVibration: Boolean = true,
    @ColumnInfo(defaultValue = "1.0") val alarmVolume: Float = 1.0f,
    @ColumnInfo(defaultValue = "0") val snoozedUntil: Long? = null,
    @ColumnInfo(defaultValue = "0") val recurrenceAnchorAt: Long? = null
)
