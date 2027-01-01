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

    // Atomic compare-and-set: allow another snooze only after the previous snooze time has elapsed.
    @Query("UPDATE reminders SET snoozedUntil = :snoozedUntil, status = 'Pending' WHERE id = :id AND scheduledAt = :expectedAt AND (snoozedUntil IS NULL OR snoozedUntil <= :now) AND status IN ('Pending', 'Overdue')")
    suspend fun snoozeIfNotAlreadySnoozed(id: Long, expectedAt: Long, now: Long, snoozedUntil: Long): Int

    // Clear an expired snooze only if this exact occurrence is still pending.
    // Recovery can then correctly catch up recurrence or mark a one-time reminder overdue.
    @Query("UPDATE reminders SET snoozedUntil = NULL WHERE id = :id AND scheduledAt = :expectedAt AND snoozedUntil IS NOT NULL AND snoozedUntil > 0 AND snoozedUntil <= :now AND status = 'Pending'")
    suspend fun clearExpiredSnoozeIfCurrent(id: Long, expectedAt: Long, now: Long): Int

    // Atomic occurrence transitions prevent concurrent notification/full-screen actions
    // from advancing the same repeating reminder more than once.
    @Query("UPDATE reminders SET scheduledAt = :nextAt, recurrenceAnchorAt = COALESCE(recurrenceAnchorAt, scheduledAt), completedOccurrences = completedOccurrences + 1, snoozedUntil = NULL, status = 'Pending' WHERE id = :id AND scheduledAt = :expectedAt AND status IN ('Pending', 'Overdue')")
    suspend fun advanceOccurrenceIfCurrent(id: Long, expectedAt: Long, nextAt: Long): Int

    @Query("UPDATE reminders SET status = 'Completed', completedOccurrences = completedOccurrences + CASE WHEN repeatRule != 'Never' THEN 1 ELSE 0 END, snoozedUntil = NULL WHERE id = :id AND scheduledAt = :expectedAt AND status IN ('Pending', 'Overdue')")
    suspend fun completeOccurrenceIfCurrent(id: Long, expectedAt: Long): Int

    // Recovery is a compare-and-set too: a concurrent user action must not be overwritten.
    @Query("UPDATE reminders SET scheduledAt = :nextAt, recurrenceAnchorAt = COALESCE(recurrenceAnchorAt, scheduledAt), completedOccurrences = completedOccurrences + :missedOccurrences, status = 'Pending', snoozedUntil = NULL WHERE id = :id AND scheduledAt = :expectedAt AND status = 'Pending'")
    suspend fun recoverToNextOccurrenceIfCurrent(id: Long, expectedAt: Long, nextAt: Long, missedOccurrences: Int): Int

    @Query("UPDATE reminders SET status = 'Completed', completedOccurrences = completedOccurrences + :missedOccurrences, snoozedUntil = NULL WHERE id = :id AND scheduledAt = :expectedAt AND status = 'Pending'")
    suspend fun completeRecoveredOccurrencesIfCurrent(id: Long, expectedAt: Long, missedOccurrences: Int): Int

    @Query("UPDATE reminders SET scheduledAt = :overdueAt, recurrenceAnchorAt = COALESCE(recurrenceAnchorAt, scheduledAt), completedOccurrences = completedOccurrences + :missedOccurrences, status = 'Overdue', snoozedUntil = NULL WHERE id = :id AND scheduledAt = :expectedAt AND status = 'Pending'")
    suspend fun keepRecoveryOverdueIfCurrent(id: Long, expectedAt: Long, overdueAt: Long, missedOccurrences: Int): Int

    // Pause/resume are compare-and-set transitions tied to the occurrence the UI displayed.
    // A queued notification action or concurrent edit cannot silently overwrite a newer state.
    @Query("UPDATE reminders SET status = 'Paused' WHERE id = :id AND scheduledAt = :expectedAt AND status IN ('Pending', 'Overdue')")
    suspend fun pauseIfCurrent(id: Long, expectedAt: Long): Int

    @Query("UPDATE reminders SET status = 'Pending', snoozedUntil = CASE WHEN snoozedUntil IS NOT NULL AND snoozedUntil > :now THEN snoozedUntil ELSE NULL END WHERE id = :id AND scheduledAt = :expectedAt AND status = 'Paused'")
    suspend fun resumeIfCurrent(id: Long, expectedAt: Long, now: Long): Int

    // Recovery must not overwrite a completion or snooze made after its initial read.
    @Query("UPDATE reminders SET status = 'Overdue', snoozedUntil = NULL WHERE id = :id AND scheduledAt = :expectedAt AND status = 'Pending' AND repeatRule = 'Never'")
    suspend fun markOneTimeOverdueIfCurrent(id: Long, expectedAt: Long): Int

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
