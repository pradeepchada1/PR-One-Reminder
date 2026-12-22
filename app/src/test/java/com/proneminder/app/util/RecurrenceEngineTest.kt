package com.pronereminder.app.util

import com.pronereminder.app.data.Reminder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RecurrenceEngineTest {
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun useUtc() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun dailyIntervalAdvancesByConfiguredDays() {
        val start = date(2026, Calendar.DECEMBER, 20, 9, 30)
        assertEquals(date(2026, Calendar.DECEMBER, 23, 9, 30), RecurrenceEngine.next(reminder(start, "Daily", repeatInterval = 3)))
    }

    @Test
    fun monthlyOccurrenceClampsAtEndOfShortMonth() {
        val start = date(2027, Calendar.JANUARY, 31, 8, 0)
        assertEquals(date(2027, Calendar.FEBRUARY, 28, 8, 0), RecurrenceEngine.next(reminder(start, "Monthly")))
    }

    @Test
    fun monthlyOccurrenceReturnsToAnchorDayAfterShortMonth() {
        val start = date(2027, Calendar.JANUARY, 31, 8, 0)
        val first = RecurrenceEngine.next(reminder(start, "Monthly"))!!
        assertEquals(date(2027, Calendar.FEBRUARY, 28, 8, 0), first)
        assertEquals(
            date(2027, Calendar.MARCH, 31, 8, 0),
            RecurrenceEngine.next(reminder(first, "Monthly", completedOccurrences = 1, recurrenceAnchorAt = start))
        )
    }

    @Test
    fun yearlyLeapDayReturnsToFebruaryTwentyNinthInLeapYear() {
        val start = date(2024, Calendar.FEBRUARY, 29, 7, 15)
        assertEquals(
            date(2028, Calendar.FEBRUARY, 29, 7, 15),
            RecurrenceEngine.next(reminder(start, "Yearly", completedOccurrences = 3, recurrenceAnchorAt = start))
        )
    }

    @Test
    fun selectedWeekdaysFindsNextSelectedDay() {
        val monday = date(2026, Calendar.DECEMBER, 21, 10, 0)
        assertEquals(
            date(2026, Calendar.DECEMBER, 23, 10, 0),
            RecurrenceEngine.next(reminder(monday, "Selected weekdays", repeatWeekdays = Calendar.WEDNESDAY.toString()))
        )
    }

    @Test
    fun recurrenceStopsWhenCurrentOccurrenceIsFinalConfiguredCount() {
        val start = date(2026, Calendar.DECEMBER, 21, 10, 0)
        assertNull(RecurrenceEngine.next(reminder(start, "Daily", repeatCount = 2, completedOccurrences = 1)))
    }

    @Test
    fun recurrenceStopsBeyondRepeatUntil() {
        val start = date(2026, Calendar.DECEMBER, 21, 10, 0)
        assertNull(RecurrenceEngine.next(reminder(start, "Daily", repeatUntil = date(2026, Calendar.DECEMBER, 21, 9, 59))))
    }

    private fun reminder(
        scheduledAt: Long,
        rule: String,
        repeatInterval: Int = 1,
        repeatWeekdays: String = "",
        repeatUntil: Long? = null,
        repeatCount: Int? = null,
        completedOccurrences: Int = 0,
        recurrenceAnchorAt: Long? = null
    ) = Reminder(
        title = "Test",
        scheduledAt = scheduledAt,
        repeatRule = rule,
        repeatInterval = repeatInterval,
        repeatWeekdays = repeatWeekdays,
        repeatUntil = repeatUntil,
        repeatCount = repeatCount,
        completedOccurrences = completedOccurrences,
        recurrenceAnchorAt = recurrenceAnchorAt
    )

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis
}
