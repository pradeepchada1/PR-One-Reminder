package com.pronereminder.app.util

import com.pronereminder.app.data.Reminder
import java.util.Calendar
import java.util.Locale

object QuickAddParser {
    // Understands simple local phrases such as "tomorrow 9 am bank visit" and "today at 18:30 dentist".
    // Ambiguous phrases are deliberately not guessed; callers should ask the user to review the result.
    fun parse(input: String): Reminder? {
        val raw = input.trim()
        if (raw.isBlank()) return null
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, 10); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val lower = raw.lowercase(Locale.ROOT)
        if (Regex("\\btomorrow\\b").containsMatchIn(lower)) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, 9); cal.set(Calendar.MINUTE, 0)
        } else if (Regex("\\btoday\\b").containsMatchIn(lower)) {
            cal.set(Calendar.HOUR_OF_DAY, 18); cal.set(Calendar.MINUTE, 0)
        }
        val time = Regex("\\b(?:at\\s*)?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\b", RegexOption.IGNORE_CASE)
            .findAll(raw).lastOrNull()
        if (time != null) {
            var hour = time.groupValues[1].toIntOrNull() ?: 9
            val minute = time.groupValues[2].toIntOrNull() ?: 0
            val meridiem = time.groupValues[3].lowercase(Locale.ROOT)
            if (meridiem == "pm" && hour < 12) hour += 12
            if (meridiem == "am" && hour == 12) hour = 0
            if (hour in 0..23 && minute in 0..59) {
                cal.set(Calendar.HOUR_OF_DAY, hour); cal.set(Calendar.MINUTE, minute)
            }
        }
        var title = raw
            .replace(Regex("\\btomorrow\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\btoday\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\bat\\s*\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ").trim(' ', ',', '-')
        if (title.isBlank()) title = raw
        return Reminder(title = title, scheduledAt = cal.timeInMillis)
    }
}
