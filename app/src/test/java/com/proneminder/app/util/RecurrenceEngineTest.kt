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
    fun dailyRecurrencePreservesLocalTimeAcrossSpringDstChange() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val start = localDate(2027, Calendar.MARCH, 13, 9, 0)
        val expected = localDate(2027, Calendar.MARCH, 14, 9, 0)

        assertEquals(expected, RecurrenceEngine.next(reminder(start, "Daily")))
        assertEquals(23L * 60L * 60L * 1000L, expected - start)
    }

    @Test
    fun dailyRecurrencePreservesLocalTimeAcrossAutumnDstChange() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val start = localDate(2027, Calendar.NOVEMBER, 6, 9, 0)
        val expected = localDate(2027, Calendar.NOVEMBER, 7, 9, 0)

        assertEquals(expected, RecurrenceEngine.next(reminder(start, "Daily")))
        assertEquals(25L * 60L * 60L * 1000L, expected - start)
    }

    @Test
    fun weeklyRecurrencePreservesLocalTimeAcrossSpringDstChange() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val start = localDate(2027, Calendar.MARCH, 7, 9, 0)
        val expected = localDate(2027, Calendar.MARCH, 14, 9, 0)

        assertEquals(expected, RecurrenceEngine.next(reminder(start, "Weekly")))
        assertEquals(167L * 60L * 60L * 1000L, expected - start)
    }

    @Test
    fun customMultiDayRecurrencePreservesLocalTimeAcrossSpringDstChange() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val start = localDate(2027, Calendar.MARCH, 12, 9, 0)
        val expected = localDate(2027, Calendar.MARCH, 15, 9, 0)

        assertEquals(expected, RecurrenceEngine.next(reminder(start, "Custom", repeatInterval = 3)))
        assertEquals(71L * 60L * 60L * 1000L, expected - start)
    }

    @Test
    fun selectedWeekdayRecurrencePreservesLocalTimeAcrossSpringDstChange() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val start = localDate(2027, Calendar.MARCH, 12, 9, 0)
        val expected = localDate(2027, Calendar.MARCH, 15, 9, 0)

        assertEquals(
            expected,
            RecurrenceEngine.next(reminder(start, "Selected weekdays", repeatWeekdays = Calendar.MONDAY.toString()))
        )
        assertEquals(71L * 60L * 60L * 1000L, expected - start)
    }

    @Test
    fun weekdaysRecurrenceSkipsWeekendAndPreservesLocalTimeAcrossDst() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val start = localDate(2027, Calendar.MARCH, 12, 9, 0)
        val expected = localDate(2027, Calendar.MARCH, 15, 9, 0)

        assertEquals(expected, RecurrenceEngine.next(reminder(start, "Weekdays")))
        assertEquals(71L * 60L * 60L * 1000L, expected - start)
    }

    @Test
    fun twoWeekIntervalPreservesLocalTimeAcrossSpringDstChange() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        val start = localDate(2027, Calendar.MARCH, 7, 9, 0)
        val expected = localDate(2027, Calendar.MARCH, 21, 9, 0)

        assertEquals(expected, RecurrenceEngine.next(reminder(start, "Weekly", repeatInterval = 2)))
        assertEquals(335L * 60L * 60L * 1000L, expected - start)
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
    fun monthlyCatchUpKeepsAnchorAcrossMultipleMissedOccurrences() {
        val anchor = date(2027, Calendar.JANUARY, 31, 8, 0)
        var cursor = reminder(anchor, "Monthly").copy(recurrenceAnchorAt = anchor)
        val expected = listOf(
            date(2027, Calendar.FEBRUARY, 28, 8, 0),
            date(2027, Calendar.MARCH, 31, 8, 0),
            date(2027, Calendar.APRIL, 30, 8, 0),
            date(2027, Calendar.MAY, 31, 8, 0)
        )
        expected.forEach { next ->
            assertEquals(next, RecurrenceEngine.next(cursor))
            cursor = cursor.copy(scheduledAt = next, completedOccurrences = cursor.completedOccurrences + 1)
        }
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
    fun yearlyCatchUpReturnsToLeapDayAfterNonLeapYears() {
        val anchor = date(2024, Calendar.FEBRUARY, 29, 7, 15)
        var cursor = reminder(anchor, "Yearly").copy(recurrenceAnchorAt = anchor)
        val expected = listOf(
            date(2025, Calendar.FEBRUARY, 28, 7, 15),
            date(2026, Calendar.FEBRUARY, 28, 7, 15),
            date(2027, Calendar.FEBRUARY, 28, 7, 15),
            date(2028, Calendar.FEBRUARY, 29, 7, 15)
        )
        expected.forEach { next ->
            assertEquals(next, RecurrenceEngine.next(cursor))
            cursor = cursor.copy(scheduledAt = next, completedOccurrences = cursor.completedOccurrences + 1)
        }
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

    private fun localDate(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis
}
