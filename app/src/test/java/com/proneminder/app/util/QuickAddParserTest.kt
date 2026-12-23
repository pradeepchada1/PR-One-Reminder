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
    fun plainQuickAddKeepsTenMinuteDefault() {
        val before = System.currentTimeMillis()
        val parsed = QuickAddParser.parse("Call the bank")!!
        val after = System.currentTimeMillis()

        assertTrue(parsed.scheduledAt >= before + 9L * 60_000L)
        assertTrue(parsed.scheduledAt <= after + 11L * 60_000L)
    }
}
