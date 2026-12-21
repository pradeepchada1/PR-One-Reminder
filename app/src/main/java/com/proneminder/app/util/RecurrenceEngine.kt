package com.proneminder.app.util

import com.proneminder.app.data.Reminder
import java.util.Calendar

/**
 * Calculates the next occurrence without changing the stored reminder.
 * Returns null when the recurrence has reached its configured end.
 */
object RecurrenceEngine {
    fun next(reminder: Reminder): Long? {
        if (reminder.repeatRule == "Never") return null
        if (reminder.repeatCount != null && reminder.completedOccurrences + 1 >= reminder.repeatCount) return null

        val calendar = Calendar.getInstance().apply { timeInMillis = reminder.scheduledAt }
        val interval = reminder.repeatInterval.coerceAtLeast(1)

        when (reminder.repeatRule) {
            "Daily" -> calendar.add(Calendar.DAY_OF_YEAR, interval)
            "Weekdays" -> {
                var remaining = interval
                while (remaining > 0) {
                    calendar.add(Calendar.DAY_OF_YEAR, 1)
                    val day = calendar.get(Calendar.DAY_OF_WEEK)
                    if (day != Calendar.SATURDAY && day != Calendar.SUNDAY) remaining--
                }
            }
            "Weekly" -> calendar.add(Calendar.WEEK_OF_YEAR, interval)
            "Selected weekdays" -> {
                val selected = reminder.repeatWeekdays.split(",").mapNotNull { it.toIntOrNull() }.toSet()
                if (selected.isEmpty()) return null
                var attempts = 0
                do {
                    calendar.add(Calendar.DAY_OF_YEAR, 1)
                    attempts++
                } while (calendar.get(Calendar.DAY_OF_WEEK) !in selected && attempts <= 14 * interval)
                if (calendar.get(Calendar.DAY_OF_WEEK) !in selected) return null
            }
            "Monthly" -> {
                val day = calendar.get(Calendar.DAY_OF_MONTH)
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.add(Calendar.MONTH, interval)
                calendar.set(Calendar.DAY_OF_MONTH, minOf(day, calendar.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            "Yearly" -> {
                val month = calendar.get(Calendar.MONTH)
                val day = calendar.get(Calendar.DAY_OF_MONTH)
                calendar.add(Calendar.YEAR, interval)
                calendar.set(Calendar.MONTH, month)
                calendar.set(Calendar.DAY_OF_MONTH, minOf(day, calendar.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            "Custom" -> calendar.add(Calendar.DAY_OF_YEAR, interval)
            else -> return null
        }

        val next = calendar.timeInMillis
        if (reminder.repeatUntil != null && next > reminder.repeatUntil) return null
        return next
    }
}
