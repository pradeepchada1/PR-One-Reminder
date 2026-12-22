package com.pronereminder.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Reminder::class], version = 6, exportSchema = true)
abstract class ReminderDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN entryType TEXT NOT NULL DEFAULT 'Reminder'")
                db.execSQL("ALTER TABLE reminders ADD COLUMN repeatInterval INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE reminders ADD COLUMN repeatWeekdays TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE reminders ADD COLUMN repeatUntil INTEGER DEFAULT 0")
                db.execSQL("ALTER TABLE reminders ADD COLUMN repeatCount INTEGER DEFAULT 0")
                db.execSQL("ALTER TABLE reminders ADD COLUMN completedOccurrences INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN alarmSoundUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE reminders ADD COLUMN alarmVibration INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE reminders ADD COLUMN alarmVolume REAL NOT NULL DEFAULT 1.0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN snoozedUntil INTEGER DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Earlier builds added this nullable field with DEFAULT 0.
                // Normalize legacy rows so zero is never mistaken for an active snooze.
                db.execSQL("UPDATE reminders SET snoozedUntil = NULL WHERE snoozedUntil <= 0")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN recurrenceAnchorAt INTEGER DEFAULT 0")
                // Existing schedules use their current occurrence as the safest available anchor.
                db.execSQL("UPDATE reminders SET recurrenceAnchorAt = scheduledAt WHERE recurrenceAnchorAt IS NULL OR recurrenceAnchorAt <= 0")
            }
        }

        @Volatile private var INSTANCE: ReminderDatabase? = null

        fun get(context: Context): ReminderDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                ReminderDatabase::class.java,
                "one_reminder.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build().also { INSTANCE = it }
        }
    }
}
