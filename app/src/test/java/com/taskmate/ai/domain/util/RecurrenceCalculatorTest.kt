package com.taskmate.ai.domain.util

import com.taskmate.ai.domain.model.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class RecurrenceCalculatorTest {

    private val dhaka = ZoneId.of("Asia/Dhaka")

    @Test
    fun monthlyRecurrenceClampsShortMonthsCorrectly() {
        val jan31 = ZonedDateTime.of(2026, 1, 31, 9, 0, 0, 0, dhaka).toInstant().toEpochMilli()
        val next = RecurrenceCalculator.calculateNextOccurrenceMillis(
            currentTriggerMillis = jan31,
            repeatRule = RepeatRule.MONTHLY,
            repeatIntervalDays = 1,
            repeatDaysOfWeekCsv = "",
            repeatDayOfMonth = 31,
            zoneId = dhaka,
            referenceNowMillis = jan31
        )
        assertNotNull(next)
        val nextZdt = Instant.ofEpochMilli(next!!).atZone(dhaka)
        assertEquals(2, nextZdt.monthValue)
        assertEquals(28, nextZdt.dayOfMonth)
    }

    @Test
    fun selectedWeekdayFindsNextFriday() {
        val thursday = ZonedDateTime.of(2026, 12, 3, 20, 0, 0, 0, dhaka).toInstant().toEpochMilli()
        val next = RecurrenceCalculator.calculateNextOccurrenceMillis(
            currentTriggerMillis = thursday,
            repeatRule = RepeatRule.SELECTED_WEEKDAYS,
            repeatIntervalDays = 1,
            repeatDaysOfWeekCsv = "FRIDAY",
            repeatDayOfMonth = null,
            zoneId = dhaka,
            referenceNowMillis = thursday
        )
        val nextZdt = Instant.ofEpochMilli(next!!).atZone(dhaka)
        assertEquals(4, nextZdt.dayOfMonth)
    }

    @Test
    fun quietHoursDetectionAndDeferralWorksAcrossMidnight() {
        val midnight = ZonedDateTime.of(2026, 12, 4, 1, 30, 0, 0, dhaka).toInstant().toEpochMilli()
        assertTrue(RecurrenceCalculator.isInQuietHours(midnight, dhaka, true, 23, 6))

        val noon = ZonedDateTime.of(2026, 12, 4, 12, 0, 0, 0, dhaka).toInstant().toEpochMilli()
        assertFalse(RecurrenceCalculator.isInQuietHours(noon, dhaka, true, 23, 6))

        val deferred = RecurrenceCalculator.adjustOutOfQuietHours(midnight, dhaka, true, 23, 6)
        val deferredZdt = Instant.ofEpochMilli(deferred).atZone(dhaka)
        assertEquals(6, deferredZdt.hour)
        assertEquals(0, deferredZdt.minute)
    }
}
