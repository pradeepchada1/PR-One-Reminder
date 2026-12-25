package com.pronereminder.app.util

import org.junit.Assert.assertTrue
import org.junit.Test

class QuickAddParserTest {
    @Test
    fun relativeMinutesAreMeasuredFromNowWithoutExtraDefaultDelay() {
        val before = System.currentTimeMillis()
        val parsed = QuickAddParser.parse("in 30 minutes call the bank")!!
        val after = System.currentTimeMillis()

        assertTrue(parsed.scheduledAt >= before + 29L * 60_000L)
        assertTrue(parsed.scheduledAt <= after + 31L * 60_000L)
        assertTrue(parsed.title.contains("call the bank", ignoreCase = true))
    }

    @Test
    fun weekdayQuickAddStartsOnFutureWeekdayAtRequestedTime() {
        val before = System.currentTimeMillis()
        val parsed = QuickAddParser.parse("every weekday 8 AM, plan my day")!!
        val after = System.currentTimeMillis()
        val scheduled = java.util.Calendar.getInstance().apply { timeInMillis = parsed.scheduledAt }

        assertTrue(parsed.scheduledAt > after)
        assertTrue(parsed.scheduledAt >= before)
        assertTrue(scheduled.get(java.util.Calendar.DAY_OF_WEEK) !in listOf(java.util.Calendar.SATURDAY, java.util.Calendar.SUNDAY))
        assertTrue(scheduled.get(java.util.Calendar.HOUR_OF_DAY) == 8)
        assertTrue(scheduled.get(java.util.Calendar.MINUTE) == 0)
        assertTrue(parsed.repeatRule == "Weekdays")
    }

    @Test
    fun selectedWeekdayQuickAddStartsOnNextMatchingDay() {
        val parsed = QuickAddParser.parse("every Monday at 9 AM, team meeting")!!
        val scheduled = java.util.Calendar.getInstance().apply { timeInMillis = parsed.scheduledAt }

        assertTrue(parsed.scheduledAt > System.currentTimeMillis())
        assertTrue(scheduled.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.MONDAY)
        assertTrue(scheduled.get(java.util.Calendar.HOUR_OF_DAY) == 9)
        assertTrue(parsed.repeatRule == "Selected weekdays")
    }

    @Test
    fun plainQuickAddKeepsTenMinuteDefault() {
        val before = System.currentTimeMillis()
        val parsed = QuickAddParser.parse("Call the bank")!!
        val after = System.currentTimeMillis()

        assertTrue(parsed.scheduledAt >= before + 9L * 60_000L)
        assertTrue(parsed.scheduledAt <= after + 11L * 60_000L)
    }
}
