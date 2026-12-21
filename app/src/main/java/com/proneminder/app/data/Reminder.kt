package com.proneminder.app.data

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
    val createdAt: Long = System.currentTimeMillis()
)
