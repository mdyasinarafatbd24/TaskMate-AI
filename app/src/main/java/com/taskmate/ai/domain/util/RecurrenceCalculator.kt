package com.taskmate.ai.domain.util

import com.taskmate.ai.domain.model.RepeatRule
import java.time.DayOfWeek
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

object RecurrenceCalculator {

    fun calculateNextOccurrenceMillis(
        currentTriggerMillis: Long,
        repeatRule: RepeatRule,
        repeatIntervalDays: Int,
        repeatDaysOfWeekCsv: String,
        repeatDayOfMonth: Int?,
        zoneId: ZoneId,
        referenceNowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (repeatRule == RepeatRule.NONE) return null

        val base = Instant.ofEpochMilli(currentTriggerMillis).atZone(zoneId)
        val nowZdt = Instant.ofEpochMilli(referenceNowMillis).atZone(zoneId)

        var candidate = stepOnce(base, repeatRule, repeatIntervalDays, repeatDaysOfWeekCsv, repeatDayOfMonth)
            ?: return null

        // Advance safely into the future if the phone was off for multiple cycles
        var guard = 0
        while (!candidate.isAfter(nowZdt) && guard < 400) {
            candidate = stepOnce(candidate, repeatRule, repeatIntervalDays, repeatDaysOfWeekCsv, repeatDayOfMonth)
                ?: return null
            guard++
        }
        return candidate.toInstant().toEpochMilli()
    }

    private fun stepOnce(
        current: ZonedDateTime,
        repeatRule: RepeatRule,
        repeatIntervalDays: Int,
        repeatDaysOfWeekCsv: String,
        repeatDayOfMonth: Int?
    ): ZonedDateTime? {
        return when (repeatRule) {
            RepeatRule.NONE -> null
            RepeatRule.DAILY -> current.plusDays(1)
            RepeatRule.WEEKLY -> current.plusWeeks(1)
            RepeatRule.CUSTOM_INTERVAL -> current.plusDays(repeatIntervalDays.coerceAtLeast(1).toLong())
            RepeatRule.MONTHLY -> {
                val targetDay = (repeatDayOfMonth ?: current.dayOfMonth).coerceIn(1, 31)
                val nextMonth = YearMonth.from(current).plusMonths(1)
                val safeDay = targetDay.coerceAtMost(nextMonth.lengthOfMonth())
                current.withYear(nextMonth.year)
                    .withMonth(nextMonth.monthValue)
                    .withDayOfMonth(safeDay)
            }
            RepeatRule.SELECTED_WEEKDAYS -> {
                val allowedDays = parseDaysOfWeek(repeatDaysOfWeekCsv)
                if (allowedDays.isEmpty()) {
                    current.plusWeeks(1)
                } else {
                    for (offset in 1..7) {
                        val next = current.plusDays(offset.toLong())
                        if (next.dayOfWeek in allowedDays) {
                            return next
                        }
                    }
                    current.plusWeeks(1)
                }
            }
        }
    }

    fun parseDaysOfWeek(csv: String): Set<DayOfWeek> {
        if (csv.isBlank()) return emptySet()
        return csv.split(",")
            .mapNotNull { token ->
                val clean = token.trim().uppercase()
                runCatching { DayOfWeek.valueOf(clean) }.getOrNull()
                    ?: clean.toIntOrNull()?.takeIf { it in 1..7 }?.let { DayOfWeek.of(it) }
            }
            .toSet()
    }

    fun isInQuietHours(
        triggerMillis: Long,
        zoneId: ZoneId,
        quietHoursEnabled: Boolean,
        quietStartHour: Int,
        quietEndHour: Int
    ): Boolean {
        if (!quietHoursEnabled) return false
        val hour = Instant.ofEpochMilli(triggerMillis).atZone(zoneId).hour
        return if (quietStartHour <= quietEndHour) {
            hour in quietStartHour until quietEndHour
        } else {
            hour >= quietStartHour || hour < quietEndHour
        }
    }

    fun adjustOutOfQuietHours(
        triggerMillis: Long,
        zoneId: ZoneId,
        quietHoursEnabled: Boolean,
        quietStartHour: Int,
        quietEndHour: Int
    ): Long {
        if (!isInQuietHours(triggerMillis, zoneId, quietHoursEnabled, quietStartHour, quietEndHour)) {
            return triggerMillis
        }
        val zdt = Instant.ofEpochMilli(triggerMillis).atZone(zoneId)
        var adjusted = zdt.withHour(quietEndHour.coerceIn(0, 23)).withMinute(0).withSecond(0).withNano(0)
        if (!adjusted.isAfter(zdt)) {
            adjusted = adjusted.plusDays(1)
        }
        return adjusted.toInstant().toEpochMilli()
    }
}
