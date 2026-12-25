package com.pronereminder.app.util

import com.pronereminder.app.data.Reminder
import java.util.Calendar
import java.util.Locale

/**
 * Offline-first natural language parser for common reminder phrases.
 * Parsed reminders are previewed before they are saved.
 */
object QuickAddParser {
    private val weekdays = listOf(
        "monday" to Calendar.MONDAY,
        "tuesday" to Calendar.TUESDAY,
        "wednesday" to Calendar.WEDNESDAY,
        "thursday" to Calendar.THURSDAY,
        "friday" to Calendar.FRIDAY,
        "saturday" to Calendar.SATURDAY,
        "sunday" to Calendar.SUNDAY
    )

    fun parse(input: String): Reminder? {
        val raw = input.trim()
        if (raw.isBlank()) return null
        val cal = Calendar.getInstance().apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        var title = raw
        var repeatRule = "Never"
        var repeatWeekdays = ""
        var relativeTimeApplied = false

        // Relative durations are handled before calendar-day phrases.
        val relativeDuration = Regex(
            "\\b(?:in|after)\\s+(\\d{1,3})\\s+(minutes?|mins?|hours?|hrs?|days?)\\b",
            RegexOption.IGNORE_CASE
        ).find(raw)
        if (relativeDuration != null) {
            val amount = relativeDuration.groupValues[1].toIntOrNull()?.coerceIn(1, 1000) ?: 1
            when (relativeDuration.groupValues[2].lowercase(Locale.ROOT)) {
                "minute", "minutes", "min", "mins" -> cal.add(Calendar.MINUTE, amount)
                "hour", "hours", "hr", "hrs" -> cal.add(Calendar.HOUR_OF_DAY, amount)
                else -> {
                    cal.add(Calendar.DAY_OF_YEAR, amount.coerceAtMost(365))
                    cal.set(Calendar.HOUR_OF_DAY, 9)
                    cal.set(Calendar.MINUTE, 0)
                }
            }
            title = title.replace(relativeDuration.value, "", ignoreCase = true)
            relativeTimeApplied = true
        } else {
            // Preserve the familiar 10-minute default, but do not add it to
            // explicit relative phrases such as "in 30 minutes".
            cal.add(Calendar.MINUTE, 10)
        }

        if (!relativeTimeApplied) {
            when {
                Regex("\\btomorrow\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 9)
                    cal.set(Calendar.MINUTE, 0)
                    title = title.replace(Regex("\\btomorrow\\b", RegexOption.IGNORE_CASE), "")
                }
                Regex("\\btoday\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                    cal.set(Calendar.HOUR_OF_DAY, 18)
                    cal.set(Calendar.MINUTE, 0)
                    title = title.replace(Regex("\\btoday\\b", RegexOption.IGNORE_CASE), "")
                }
                else -> {
                    val dayMatch = weekdays.firstOrNull { (name, _) ->
                        Regex("\\b(?:next|on)\\s+$name\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw)
                    }
                    if (dayMatch != null) {
                        val target = dayMatch.second
                        var daysAhead = (target - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7
                        val isNext = Regex("\\bnext\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw)
                        if (daysAhead == 0) daysAhead = 7
                        if (isNext && daysAhead < 7) daysAhead += 7
                        cal.add(Calendar.DAY_OF_YEAR, daysAhead)
                        cal.set(Calendar.HOUR_OF_DAY, 9)
                        cal.set(Calendar.MINUTE, 0)
                        title = title.replace(
                            Regex("\\b(?:next|on)\\s+${dayMatch.first}\\b", RegexOption.IGNORE_CASE), ""
                        )
                    }
                }
            }
        }

        when {
            Regex("\\b(?:every day|daily)\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                repeatRule = "Daily"
                title = title.replace(Regex("\\b(?:every day|daily)\\b", RegexOption.IGNORE_CASE), "")
            }
            Regex("\\b(?:every weekday|weekdays)\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                repeatRule = "Weekdays"
                title = title.replace(Regex("\\b(?:every weekday|weekdays)\\b", RegexOption.IGNORE_CASE), "")
            }
            Regex("\\b(?:every week|weekly)\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                repeatRule = "Weekly"
                title = title.replace(Regex("\\b(?:every week|weekly)\\b", RegexOption.IGNORE_CASE), "")
            }
            else -> {
                val recurringDays = weekdays.filter { (name, _) ->
                    Regex("\\bevery\\s+$name\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw)
                }
                if (recurringDays.isNotEmpty()) {
                    repeatRule = "Selected weekdays"
                    repeatWeekdays = recurringDays.map { it.second }.sorted().joinToString(",")
                    recurringDays.forEach { (name, _) ->
                        title = title.replace(Regex("\\bevery\\s+$name\\b", RegexOption.IGNORE_CASE), "")
                    }
                }
            }
        }

        val twelveHour = Regex("\\b(?:at\\s*)?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)\\b", RegexOption.IGNORE_CASE).find(raw)
        val twentyFourHour = Regex("\\b(?:at\\s*)?([01]?\\d|2[0-3]):([0-5]\\d)\\b").find(raw)
        when {
            twelveHour != null -> {
                var hour = twelveHour.groupValues[1].toIntOrNull() ?: 9
                val minute = twelveHour.groupValues[2].toIntOrNull() ?: 0
                val suffix = twelveHour.groupValues[3].lowercase(Locale.ROOT)
                if (suffix == "pm" && hour < 12) hour += 12
                if (suffix == "am" && hour == 12) hour = 0
                if (hour in 0..23 && minute in 0..59) {
                    cal.set(Calendar.HOUR_OF_DAY, hour)
                    cal.set(Calendar.MINUTE, minute)
                }
                title = title.replace(twelveHour.value, "", ignoreCase = true)
            }
            twentyFourHour != null -> {
                cal.set(Calendar.HOUR_OF_DAY, twentyFourHour.groupValues[1].toInt())
                cal.set(Calendar.MINUTE, twentyFourHour.groupValues[2].toInt())
                title = title.replace(twentyFourHour.value, "", ignoreCase = true)
            }
            Regex("\\bnoon\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                cal.set(Calendar.HOUR_OF_DAY, 12)
                cal.set(Calendar.MINUTE, 0)
                title = title.replace(Regex("\\bnoon\\b", RegexOption.IGNORE_CASE), "")
            }
            Regex("\\bmidnight\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                cal.add(Calendar.DAY_OF_YEAR, if (cal.get(Calendar.HOUR_OF_DAY) >= 12) 1 else 0)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                title = title.replace(Regex("\\bmidnight\\b", RegexOption.IGNORE_CASE), "")
            }
            Regex("\\btonight\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                cal.set(Calendar.HOUR_OF_DAY, 20)
                cal.set(Calendar.MINUTE, 0)
                title = title.replace(Regex("\\btonight\\b", RegexOption.IGNORE_CASE), "")
            }
            Regex("\\bthis afternoon\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                cal.set(Calendar.HOUR_OF_DAY, 15)
                cal.set(Calendar.MINUTE, 0)
                title = title.replace(Regex("\\bthis afternoon\\b", RegexOption.IGNORE_CASE), "")
            }
            Regex("\\bthis evening\\b", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
                cal.set(Calendar.HOUR_OF_DAY, 18)
                cal.set(Calendar.MINUTE, 0)
                title = title.replace(Regex("\\bthis evening\\b", RegexOption.IGNORE_CASE), "")
            }
        }

        // Recurring schedules must begin at a future occurrence that matches
        // their rule. Setting a clock time can otherwise move today's default
        // date into the past, or leave a weekday rule starting on a weekend.
        if (repeatRule != "Never") {
            val now = System.currentTimeMillis()
            when (repeatRule) {
                "Daily" -> {
                    if (cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                "Weekdays" -> {
                    while (cal.timeInMillis <= now ||
                        cal.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY ||
                        cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
                "Weekly" -> {
                    if (cal.timeInMillis <= now) cal.add(Calendar.WEEK_OF_YEAR, 1)
                }
                "Selected weekdays" -> {
                    val selected = repeatWeekdays.split(",").mapNotNull { it.toIntOrNull() }.toSet()
                    var attempts = 0
                    while (attempts < 14 &&
                        (cal.timeInMillis <= now || cal.get(Calendar.DAY_OF_WEEK) !in selected)) {
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                        attempts++
                    }
                    if (selected.isEmpty() || cal.timeInMillis <= now || cal.get(Calendar.DAY_OF_WEEK) !in selected) return null
                }
            }
        }

        title = title
            .replace(Regex("\\b(?:remind me to|remind me|please)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '-', '.', ':')
        if (title.isBlank()) title = raw

        return Reminder(
            title = title,
            scheduledAt = cal.timeInMillis,
            repeatRule = repeatRule,
            repeatWeekdays = repeatWeekdays
        )
    }
}
