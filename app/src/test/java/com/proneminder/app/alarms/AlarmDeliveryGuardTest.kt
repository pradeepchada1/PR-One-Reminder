package com.pronereminder.app.alarms

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmDeliveryGuardTest {
    @Test
    fun duplicateDeliveryForSameAlertIsRejectedButSnoozeIsAllowed() {
        val reminderId = 910001L
        val scheduledAt = 1_800_000_000_000L
        val firstSnooze = scheduledAt + 10 * 60_000L
        val secondSnooze = firstSnooze + 10 * 60_000L

        assertTrue(AlarmDeliveryGuard.claim(reminderId, scheduledAt, null))
        assertFalse(AlarmDeliveryGuard.claim(reminderId, scheduledAt, null))

        assertTrue(AlarmDeliveryGuard.claim(reminderId, scheduledAt, firstSnooze))
        assertFalse(AlarmDeliveryGuard.claim(reminderId, scheduledAt, firstSnooze))

        assertTrue(AlarmDeliveryGuard.claim(reminderId, scheduledAt, secondSnooze))
        assertFalse(AlarmDeliveryGuard.claim(reminderId, scheduledAt, secondSnooze))
    }

    @Test
    fun nextRecurringOccurrenceIsNotTreatedAsDuplicate() {
        val reminderId = 910002L
        val firstOccurrence = 1_800_000_000_000L
        val nextOccurrence = firstOccurrence + 24 * 60 * 60_000L

        assertTrue(AlarmDeliveryGuard.claim(reminderId, firstOccurrence, null))
        assertTrue(AlarmDeliveryGuard.claim(reminderId, nextOccurrence, null))
        assertFalse(AlarmDeliveryGuard.claim(reminderId, nextOccurrence, null))
    }
}
