package com.pronereminder.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE status != 'Cancelled' ORDER BY scheduledAt ASC")
    fun observeAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Reminder?

    @Insert
    suspend fun insert(reminder: Reminder): Long

    @Insert
    suspend fun insertAll(reminders: List<Reminder>): List<Long>

    @Update
    suspend fun update(reminder: Reminder)

    // Atomic compare-and-set: notification and full-screen actions cannot snooze the same occurrence twice.
    @Query("UPDATE reminders SET snoozedUntil = :snoozedUntil, status = 'Pending' WHERE id = :id AND scheduledAt = :expectedAt AND (snoozedUntil IS NULL OR snoozedUntil <= 0) AND status IN ('Pending', 'Overdue')")
    suspend fun snoozeIfNotAlreadySnoozed(id: Long, expectedAt: Long, snoozedUntil: Long): Int

    @Query("UPDATE reminders SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String)

    @Query("UPDATE reminders SET status = 'Overdue' WHERE status = 'Pending' AND scheduledAt < :now AND repeatRule = 'Never'")
    suspend fun markOneTimeOverdue(now: Long)

    @Query("SELECT * FROM reminders WHERE status = 'Completed' ORDER BY scheduledAt DESC")
    fun observeCompleted(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE status = 'Overdue' ORDER BY scheduledAt DESC")
    fun observeOverdue(): Flow<List<Reminder>>

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM reminders WHERE status = 'Pending' ORDER BY scheduledAt ASC")
    suspend fun pendingAll(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE status = 'Pending' AND scheduledAt > :now")
    suspend fun pendingAfter(now: Long): List<Reminder>
}
