package com.pronereminder.app.util

import com.pronereminder.app.data.Reminder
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
                val selected = reminder.repeatWeekdays.split(",")
                    .mapNotNull { it.toIntOrNull() }
                    .filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
                    .toSet()
                if (selected.isEmpty()) return null

                // Anchor the interval to the Monday-starting week containing the
                // original occurrence. Selected days repeat only in every Nth week.
                val anchor = Calendar.getInstance().apply {
                    firstDayOfWeek = Calendar.MONDAY
                    timeInMillis = reminder.scheduledAt
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                }
                val anchorDay = anchor.timeInMillis
                var found: Long? = null
                val candidate = Calendar.getInstance().apply {
                    timeInMillis = reminder.scheduledAt
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val maxDays = 7 * interval + 7
                for (offset in 1..maxDays) {
                    candidate.timeInMillis = reminder.scheduledAt
                    candidate.add(Calendar.DAY_OF_YEAR, offset)
                    val candidateWeek = Calendar.getInstance().apply {
                        firstDayOfWeek = Calendar.MONDAY
                        timeInMillis = candidate.timeInMillis
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    }.timeInMillis
                    val weekCursor = Calendar.getInstance().apply {
                        firstDayOfWeek = Calendar.MONDAY
                        timeInMillis = anchorDay
                    }
                    var weeksFromAnchor = 0
                    while (weekCursor.timeInMillis < candidateWeek && weeksFromAnchor <= interval) {
                        weekCursor.add(Calendar.WEEK_OF_YEAR, 1)
                        weeksFromAnchor++
                    }
                    if (weekCursor.timeInMillis == candidateWeek &&
                        weeksFromAnchor % interval == 0 &&
                        candidate.get(Calendar.DAY_OF_WEEK) in selected) {
                        found = candidate.timeInMillis
                        break
                    }
                }
                if (found == null) return null
                calendar.timeInMillis = found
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
