package com.taskmate.ai.domain.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

object BanglaDateTimeFormatter {

    private val banglaDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun toBanglaDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(banglaDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toBanglaNumber(value: Int): String = toBanglaDigits(value.toString())

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = banglaDigits.indexOf(ch)
            if (idx >= 0) {
                sb.append(('0'.code + idx).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun monthNameBn(month: Int): String = when (month) {
        1 -> "জানুয়ারি"
        2 -> "ফেব্রুয়ারি"
        3 -> "মার্চ"
        4 -> "এপ্রিল"
        5 -> "মে"
        6 -> "জুন"
        7 -> "জুলাই"
        8 -> "আগস্ট"
        9 -> "সেপ্টেম্বর"
        10 -> "অক্টোবর"
        11 -> "নভেম্বর"
        12 -> "ডিসেম্বর"
        else -> ""
    }

    fun dayOfWeekBn(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.SATURDAY -> "শনিবার"
        DayOfWeek.SUNDAY -> "রবিবার"
        DayOfWeek.MONDAY -> "সোমবার"
        DayOfWeek.TUESDAY -> "মঙ্গলবার"
        DayOfWeek.WEDNESDAY -> "বুধবার"
        DayOfWeek.THURSDAY -> "বৃহস্পতিবার"
        DayOfWeek.FRIDAY -> "শুক্রবার"
    }

    fun formatDateBn(date: LocalDate): String {
        return "${toBanglaNumber(date.dayOfMonth)} ${monthNameBn(date.monthValue)} ${toBanglaNumber(date.year)}"
    }

    fun formatFullDateWithDayBn(date: LocalDate): String {
        return "${dayOfWeekBn(date.dayOfWeek)}, ${formatDateBn(date)}"
    }

    fun formatRelativeDateBn(epochMillis: Long, zoneId: ZoneId, nowMillis: Long = System.currentTimeMillis()): String {
        val targetDate = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return when (targetDate) {
            today -> "আজ"
            today.plusDays(1) -> "আগামীকাল"
            today.minusDays(1) -> "গতকাল"
            else -> formatDateBn(targetDate)
        }
    }

    fun formatTimeBn(epochMillis: Long, zoneId: ZoneId): String {
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val hour24 = zdt.hour
        val minute = zdt.minute
        val period = when (hour24) {
            in 4..5 -> "ভোর"
            in 6..11 -> "সকাল"
            in 12..14 -> "দুপুর"
            in 15..17 -> "বিকেল"
            in 18..19 -> "সন্ধ্যা"
            else -> "রাত"
        }
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val minPadded = minute.toString().padStart(2, '0')
        return "$period ${toBanglaNumber(hour12)}:${toBanglaDigits(minPadded)}"
    }

    fun formatDateTimeBn(epochMillis: Long, zoneId: ZoneId, nowMillis: Long = System.currentTimeMillis()): String {
        return "${formatRelativeDateBn(epochMillis, zoneId, nowMillis)}, ${formatTimeBn(epochMillis, zoneId)}"
    }

    fun greetingBn(zdt: ZonedDateTime = ZonedDateTime.now()): String {
        return when (zdt.hour) {
            in 5..11 -> "আসসালামু আলাইকুম! শুভ সকাল।"
            in 12..15 -> "আসসালামু আলাইকুম! শুভ দুপুর।"
            in 16..18 -> "আসসালামু আলাইকুম! শুভ বিকেল।"
            else -> "আসসালামু আলাইকুম! শুভ সন্ধ্যা।"
        }
    }
}
