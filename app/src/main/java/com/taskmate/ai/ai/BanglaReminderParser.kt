package com.taskmate.ai.ai

import com.taskmate.ai.ai.model.AssistantIntentType
import com.taskmate.ai.ai.model.ParsedReminderDraft
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

class BanglaReminderParser {

    private val banglaWordNumbers = mapOf(
        "এক" to 1, "একটি" to 1, "দুই" to 2, "দু" to 2, "তিন" to 3, "চার" to 4,
        "পাঁচ" to 5, "পাঁচটি" to 5, "ছয়" to 6, "ছয়" to 6, "সাত" to 7, "আট" to 8,
        "নয়" to 9, "নয়" to 9, "দশ" to 10, "পনের" to 15, "পনেরো" to 15,
        "বিশ" to 20, "পঁচিশ" to 25, "ত্রিশ" to 30, "চল্লিশ" to 40, "পঁয়তাল্লিশ" to 45,
        "পঞ্চাশ" to 50, "ষাট" to 60
    )

    private val weekdayPatterns = listOf(
        DayOfWeek.SATURDAY to listOf("শনিবার", "শনি", "saturday"),
        DayOfWeek.SUNDAY to listOf("রবিবার", "রবি", "sunday"),
        DayOfWeek.MONDAY to listOf("সোমবার", "সোম", "monday"),
        DayOfWeek.TUESDAY to listOf("মঙ্গলবার", "মঙ্গল", "tuesday"),
        DayOfWeek.WEDNESDAY to listOf("বুধবার", "বুধ", "wednesday"),
        DayOfWeek.THURSDAY to listOf("বৃহস্পতিবার", "বৃহস্পতি", "thursday"),
        DayOfWeek.FRIDAY to listOf("শুক্রবার", "শুক্র", "friday")
    )

    fun parse(
        rawInput: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowZdt: ZonedDateTime = ZonedDateTime.now(zoneId)
    ): ParsedReminderDraft {
        val normalized = normalizeInput(rawInput)
        val lower = normalized.lowercase()

        // 1. Query & planner commands
        if (isTodayTasksQuery(lower)) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.QUERY_TODAY_TASKS,
                title = "",
                timezoneId = zoneId.id
            )
        }
        if (isIncompleteTasksQuery(lower)) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.QUERY_INCOMPLETE_TASKS,
                title = "",
                timezoneId = zoneId.id
            )
        }
        if (isUrgentTaskQuery(lower)) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.QUERY_MOST_URGENT,
                title = "",
                timezoneId = zoneId.id
            )
        }
        if (isTomorrowScheduleQuery(lower)) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.CREATE_TOMORROW_SCHEDULE,
                title = "",
                timezoneId = zoneId.id
            )
        }

        // 2. Snooze / Reschedule existing task
        if (isPostponeRequest(lower)) {
            val mins = extractRelativeMinutes(normalized) ?: 30
            return ParsedReminderDraft(
                intentType = AssistantIntentType.SNOOZE_OR_RESCHEDULE,
                title = "",
                timezoneId = zoneId.id,
                snoozeMinutes = mins,
                targetTaskQuery = extractTitle(rawInput)
            )
        }

        // 3. Complete task request
        if (isCompleteRequest(lower)) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.COMPLETE_TASK,
                title = extractTitle(rawInput),
                timezoneId = zoneId.id,
                targetTaskQuery = extractTitle(rawInput)
            )
        }

        // 4. Priority detection
        val priority = when {
            lower.contains("জরুরি") || lower.contains("খুব দরকার") || lower.contains("urgent") -> TaskPriority.URGENT
            lower.contains("গুরুত্বপূর্ণ") || lower.contains("important") -> TaskPriority.HIGH
            else -> TaskPriority.MEDIUM
        }

        // 5. Repeat schedule detection
        val repeatInfo = extractRepeatRule(normalized, nowZdt)

        // 6. Relative time detection ("৩০ মিনিট পর", "১ ঘণ্টা পরে", "in 15 minutes")
        val relativeMinutes = extractRelativeMinutes(normalized)
        if (relativeMinutes != null && repeatInfo.rule == RepeatRule.NONE) {
            val targetZdt = nowZdt.plusMinutes(relativeMinutes.toLong()).withSecond(0).withNano(0)
            val title = extractTitle(rawInput).ifBlank { "নির্ধারিত কাজ" }
            return ParsedReminderDraft(
                intentType = AssistantIntentType.CREATE_REMINDER,
                title = title,
                triggerAtMillis = targetZdt.toInstant().toEpochMilli(),
                timezoneId = zoneId.id,
                priority = priority,
                isExplicitDateTime = true,
                requiresConfirmation = false
            )
        }

        // 7. Explicit date + time detection
        val dateResolution = resolveDate(normalized, nowZdt, repeatInfo)
        val timeResolution = extractTimeOfDay(normalized)

        val looksLikeReminder = isReminderRequest(lower) ||
            dateResolution.hasExplicitDateHint ||
            timeResolution.hasExplicitTimeHint ||
            repeatInfo.rule != RepeatRule.NONE

        if (!looksLikeReminder) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.GENERAL_CHAT,
                title = "",
                timezoneId = zoneId.id,
                directReplyBn = "আমি আপনার কাজ মনে রাখতে ও সঠিক সময়ে অ্যালার্ম দিতে পারি। উদাহরণ: \"আজ রাত ১০টায় ওষুধ খাওয়ার কথা মনে করিয়ে দিও\"।"
            )
        }

        val title = extractTitle(rawInput)
        if (title.isBlank()) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.CLARIFICATION_NEEDED,
                title = "",
                timezoneId = zoneId.id,
                ambiguityQuestionBn = "আপনি কোন কাজের কথা মনে করিয়ে দিতে চান? কাজের নামটি একটু বলুন।"
            )
        }

        if (timeResolution.ambiguousPeriodOnly != null) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.CLARIFICATION_NEEDED,
                title = title,
                timezoneId = zoneId.id,
                repeatRule = repeatInfo.rule,
                repeatDaysOfWeekCsv = repeatInfo.daysCsv,
                repeatDayOfMonth = repeatInfo.dayOfMonth,
                priority = priority,
                ambiguityQuestionBn = "আপনি '${timeResolution.ambiguousPeriodOnly}' বলেছেন, কিন্তু নির্দিষ্ট কয়টায় তা উল্লেখ করেননি। অনুগ্রহ করে সময়টি বলুন (যেমন: ${timeResolution.ambiguousPeriodOnly} ৭টায়)।"
            )
        }

        val extractedTime = timeResolution.localTime
        if (extractedTime == null) {
            if (dateResolution.hasExplicitDateHint || repeatInfo.rule != RepeatRule.NONE) {
                return ParsedReminderDraft(
                    intentType = AssistantIntentType.CLARIFICATION_NEEDED,
                    title = title,
                    timezoneId = zoneId.id,
                    repeatRule = repeatInfo.rule,
                    repeatDaysOfWeekCsv = repeatInfo.daysCsv,
                    repeatDayOfMonth = repeatInfo.dayOfMonth,
                    priority = priority,
                    ambiguityQuestionBn = "'$title' কাজটির জন্য নির্দিষ্ট সময় কতটা? (যেমন: সকাল ৮টায় বা রাত ৯টায়)"
                )
            }
            // Task without time -> offer creating unscheduled task or clarify
            return ParsedReminderDraft(
                intentType = AssistantIntentType.CLARIFICATION_NEEDED,
                title = title,
                timezoneId = zoneId.id,
                ambiguityQuestionBn = "'$title' কখন মনে করিয়ে দেব? অনুগ্রহ করে তারিখ বা সময় বলুন (যেমন: ৩০ মিনিট পর বা আজ রাত ১০টায়)।"
            )
        }

        var targetDate = dateResolution.date
        var candidateZdt = ZonedDateTime.of(targetDate, extractedTime, zoneId)

        // If no explicit date word was given (e.g. "রাত ১০টায়") and that time already passed today, move to tomorrow or clarify
        if (!dateResolution.hasExplicitDateHint && !candidateZdt.isAfter(nowZdt)) {
            if (repeatInfo.rule == RepeatRule.DAILY) {
                candidateZdt = candidateZdt.plusDays(1)
            } else if (repeatInfo.rule == RepeatRule.NONE) {
                candidateZdt = candidateZdt.plusDays(1)
            }
        }

        // Handle recurring weekday / monthly when date has already passed today
        if (repeatInfo.rule == RepeatRule.SELECTED_WEEKDAYS && repeatInfo.targetDayOfWeek != null) {
            val upcoming = nowZdt.toLocalDate().with(TemporalAdjusters.nextOrSame(repeatInfo.targetDayOfWeek))
            var zdt = ZonedDateTime.of(upcoming, extractedTime, zoneId)
            if (!zdt.isAfter(nowZdt)) {
                zdt = zdt.plusWeeks(1)
            }
            candidateZdt = zdt
        } else if (repeatInfo.rule == RepeatRule.MONTHLY && repeatInfo.dayOfMonth != null) {
            val safeDay = repeatInfo.dayOfMonth.coerceIn(1, nowZdt.toLocalDate().lengthOfMonth())
            var zdt = ZonedDateTime.of(nowZdt.toLocalDate().withDayOfMonth(safeDay), extractedTime, zoneId)
            if (!zdt.isAfter(nowZdt)) {
                val nextMonth = nowZdt.toLocalDate().plusMonths(1)
                val nextSafeDay = repeatInfo.dayOfMonth.coerceIn(1, nextMonth.lengthOfMonth())
                zdt = ZonedDateTime.of(nextMonth.withDayOfMonth(nextSafeDay), extractedTime, zoneId)
            }
            candidateZdt = zdt
        }

        if (!candidateZdt.isAfter(nowZdt)) {
            return ParsedReminderDraft(
                intentType = AssistantIntentType.CLARIFICATION_NEEDED,
                title = title,
                timezoneId = zoneId.id,
                ambiguityQuestionBn = "উল্লেখিত সময়টি ইতিমধ্যে পার হয়ে গেছে। অনুগ্রহ করে ভবিষ্যতের একটি সময় বলুন।"
            )
        }

        val needsPreview = !dateResolution.hasExplicitDateHint && dateResolution.inferredWeekday
        return ParsedReminderDraft(
            intentType = AssistantIntentType.CREATE_REMINDER,
            title = title,
            triggerAtMillis = candidateZdt.toInstant().toEpochMilli(),
            timezoneId = zoneId.id,
            repeatRule = repeatInfo.rule,
            repeatIntervalDays = 1,
            repeatDaysOfWeekCsv = repeatInfo.daysCsv,
            repeatDayOfMonth = repeatInfo.dayOfMonth,
            priority = priority,
            isExplicitDateTime = true,
            requiresConfirmation = needsPreview
        )
    }

    private fun normalizeInput(input: String): String {
        var text = BanglaDateTimeFormatter.toEnglishDigits(input.trim())
        // Convert standalone Bangla number words when followed by time units
        banglaWordNumbers.forEach { (word, num) ->
            text = text.replace(Regex("(?<=^|\\s)$word(?=\\s*(?:মিনিট|ঘণ্টা|ঘন্টা|টা|টার|টায়|টায়|দিন|তারিখ))"), num.toString())
        }
        return text
    }

    private data class RepeatExtraction(
        val rule: RepeatRule,
        val daysCsv: String = "",
        val dayOfMonth: Int? = null,
        val targetDayOfWeek: DayOfWeek? = null
    )

    private fun extractRepeatRule(normalized: String, nowZdt: ZonedDateTime): RepeatExtraction {
        val lower = normalized.lowercase()
        if (lower.contains("প্রতিদিন") || lower.contains("প্রতি দিন") ||
            lower.contains("প্রতি রাতে") || lower.contains("প্রতি সকালে") ||
            lower.contains("every day") || lower.contains("daily")
        ) {
            return RepeatExtraction(RepeatRule.DAILY)
        }

        val monthDayRegex = Regex("প্রতি\\s*মাসের\\s*(\\d{1,2})\\s*(?:তারিখ|তারিখে)?")
        monthDayRegex.find(normalized)?.let { match ->
            val day = match.groupValues[1].toIntOrNull()?.coerceIn(1, 31)
            if (day != null) {
                return RepeatExtraction(RepeatRule.MONTHLY, dayOfMonth = day)
            }
        }

        if (lower.contains("প্রতি")) {
            for ((dow, aliases) in weekdayPatterns) {
                if (aliases.any { lower.contains("প্রতি $it") || lower.contains("প্রতি$it") || lower.contains("every $it") }) {
                    return RepeatExtraction(
                        rule = RepeatRule.SELECTED_WEEKDAYS,
                        daysCsv = dow.name,
                        targetDayOfWeek = dow
                    )
                }
            }
            if (lower.contains("প্রতি সপ্তাহে") || lower.contains("weekly")) {
                return RepeatExtraction(RepeatRule.WEEKLY, targetDayOfWeek = nowZdt.dayOfWeek)
            }
        }
        return RepeatExtraction(RepeatRule.NONE)
    }

    private fun extractRelativeMinutes(normalized: String): Int? {
        val lower = normalized.lowercase()
        var totalMinutes = 0
        var matched = false

        val hourRegex = Regex("(\\d+)\\s*(?:ঘণ্টা|ঘন্টা|hours?|hrs?)")
        hourRegex.find(lower)?.let {
            val h = it.groupValues[1].toIntOrNull() ?: 0
            if (h in 1..72) {
                totalMinutes += h * 60
                matched = true
            }
        }

        val minRegex = Regex("(\\d+)\\s*(?:মিনিট|minutes?|mins?)")
        minRegex.find(lower)?.let {
            val m = it.groupValues[1].toIntOrNull() ?: 0
            if (m in 1..600) {
                totalMinutes += m
                matched = true
            }
        }

        if (lower.contains("দেড় ঘণ্টা") || lower.contains("দেড় ঘণ্টা")) {
            totalMinutes = 90
            matched = true
        } else if (lower.contains("আধা ঘণ্টা") || lower.contains("আধ ঘণ্টা")) {
            totalMinutes = 30
            matched = true
        }

        val hasRelativeCue = lower.contains("পর") || lower.contains("পরে") || lower.contains("after") || lower.contains("in ")
        return if (matched && hasRelativeCue && totalMinutes > 0) totalMinutes else null
    }

    private data class DateResolution(
        val date: LocalDate,
        val hasExplicitDateHint: Boolean,
        val inferredWeekday: Boolean = false
    )

    private fun resolveDate(
        normalized: String,
        nowZdt: ZonedDateTime,
        repeatInfo: RepeatExtraction
    ): DateResolution {
        val lower = normalized.lowercase()
        val today = nowZdt.toLocalDate()

        if (repeatInfo.rule == RepeatRule.DAILY) {
            return DateResolution(today, hasExplicitDateHint = true)
        }
        if (lower.contains("পরশু")) {
            return DateResolution(today.plusDays(2), hasExplicitDateHint = true)
        }
        if (Regex("(?<=^|\\s)(?:আগামীকাল|কালকে|কাল)(?=\\s|$)").containsMatchIn(lower) || lower.contains("tomorrow")) {
            return DateResolution(today.plusDays(1), hasExplicitDateHint = true)
        }
        if (lower.contains("আজ") || lower.contains("আজকে") || lower.contains("today")) {
            return DateResolution(today, hasExplicitDateHint = true)
        }

        for ((dow, aliases) in weekdayPatterns) {
            if (aliases.any { lower.contains(it) }) {
                val target = if (lower.contains("আগামী") || lower.contains("next")) {
                    today.with(TemporalAdjusters.next(dow))
                } else {
                    today.with(TemporalAdjusters.nextOrSame(dow))
                }
                return DateResolution(target, hasExplicitDateHint = true, inferredWeekday = true)
            }
        }

        if (repeatInfo.rule == RepeatRule.DAILY) {
            return DateResolution(today, hasExplicitDateHint = true)
        }

        return DateResolution(today, hasExplicitDateHint = false)
    }

    private data class TimeResolution(
        val localTime: LocalTime? = null,
        val hasExplicitTimeHint: Boolean = false,
        val ambiguousPeriodOnly: String? = null
    )

    private fun extractTimeOfDay(normalized: String): TimeResolution {
        val lower = normalized.lowercase()
        val period = when {
            lower.contains("ভোর") -> "ভোর"
            lower.contains("সকাল") -> "সকাল"
            lower.contains("দুপুর") -> "দুপুর"
            lower.contains("বিকেল") || lower.contains("বিকাল") -> "বিকেল"
            lower.contains("সন্ধ্যা") -> "সন্ধ্যা"
            lower.contains("রাত") -> "রাত"
            else -> null
        }

        // Pattern: HH:MM (optionally followed by am/pm or টা)
        val colonRegex = Regex("(\\d{1,2})\\s*:\\s*(\\d{2})\\s*(am|pm)?")
        colonRegex.find(lower)?.let { match ->
            val rawHour = match.groupValues[1].toIntOrNull()
            val min = match.groupValues[2].toIntOrNull()
            val amPm = match.groupValues[3]
            if (rawHour != null && min != null && rawHour in 0..23 && min in 0..59) {
                val h24 = resolve24Hour(rawHour, period, amPm)
                return TimeResolution(LocalTime.of(h24, min), hasExplicitTimeHint = true)
            }
        }

        // Pattern: সাড়ে Xটা / সাড়ে Xটা
        val halfRegex = Regex("(?:সাড়ে|সাড়ে)\\s*(\\d{1,2})\\s*(?:টা|টার|টায়|টায়)?")
        halfRegex.find(lower)?.let { match ->
            val rawHour = match.groupValues[1].toIntOrNull()
            if (rawHour != null && rawHour in 1..12) {
                val h24 = resolve24Hour(rawHour, period, null)
                return TimeResolution(LocalTime.of(h24, 30), hasExplicitTimeHint = true)
            }
        }

        // Pattern: Xটা Y মিনিট / Xটায়
        val banglaHourRegex = Regex("(\\d{1,2})\\s*(?:টার|টায়|টায়|টা)(?:\\s*(\\d{1,2})\\s*(?:মিনিট|মিনিটে|মি\\.?))?")
        banglaHourRegex.find(lower)?.let { match ->
            val rawHour = match.groupValues[1].toIntOrNull()
            val min = match.groupValues[2].toIntOrNull() ?: 0
            if (rawHour != null && rawHour in 0..23 && min in 0..59) {
                val h24 = resolve24Hour(rawHour, period, null)
                return TimeResolution(LocalTime.of(h24, min), hasExplicitTimeHint = true)
            }
        }

        // Pattern: 10 pm / 8 am
        val amPmRegex = Regex("(\\d{1,2})\\s*(am|pm)")
        amPmRegex.find(lower)?.let { match ->
            val rawHour = match.groupValues[1].toIntOrNull()
            val amPm = match.groupValues[2]
            if (rawHour != null && rawHour in 1..12) {
                val h24 = resolve24Hour(rawHour, null, amPm)
                return TimeResolution(LocalTime.of(h24, 0), hasExplicitTimeHint = true)
            }
        }

        if (period != null) {
            return TimeResolution(localTime = null, hasExplicitTimeHint = true, ambiguousPeriodOnly = period)
        }
        return TimeResolution()
    }

    private fun resolve24Hour(rawHour: Int, period: String?, amPm: String?): Int {
        if (amPm == "pm" && rawHour in 1..11) return rawHour + 12
        if (amPm == "am") return if (rawHour == 12) 0 else rawHour
        if (rawHour > 12) return rawHour.coerceIn(0, 23)

        return when (period) {
            "রাত" -> when (rawHour) {
                12 -> 0
                in 1..4 -> rawHour // রাত ২টা = 02:00 AM
                in 6..11 -> rawHour + 12 // রাত ১০টা = 22:00
                else -> rawHour + 12
            }
            "সন্ধ্যা" -> if (rawHour in 1..11) rawHour + 12 else rawHour
            "বিকেল" -> if (rawHour in 1..11) rawHour + 12 else rawHour
            "দুপুর" -> if (rawHour in 1..5) rawHour + 12 else rawHour
            "সকাল", "ভোর" -> if (rawHour == 12) 0 else rawHour
            else -> rawHour
        }
    }

    private fun extractTitle(rawInput: String): String {
        var cleaned = rawInput.trim()
        val removals = listOf(
            Regex("প্রতি\\s*মাসের\\s*[০-৯0-9]{1,2}\\s*(?:তারিখ|তারিখে)?"),
            Regex("প্রতি\\s*(?:দিন|রাতে|সকালে|সপ্তাহে|শনিবার|রবিবার|সোমবার|মঙ্গলবার|বুধবার|বৃহস্পতিবার|শুক্রবার)"),
            Regex("প্রতিদিন"),
            Regex("(?<=^|\\s)(?:আজকে|আজ|আগামীকাল|কালকে|কাল|পরশু)(?=\\s|$)|আগামী\\s*(?:শনিবার|রবিবার|সোমবার|মঙ্গলবার|বুধবার|বৃহস্পতিবার|শুক্রবার)"),
            Regex("[০-৯0-9]+\\s*(?:ঘণ্টা|ঘন্টা|মিনিট|hours?|hrs?|minutes?|mins?)\\s*(?:পর|পরে)"),
            Regex("(?:এক|দুই|তিন|পাঁচ|দশ|পনেরো|বিশ|ত্রিশ|আধা|দেড়|দেড়)\\s*(?:ঘণ্টা|ঘন্টা|মিনিট)\\s*(?:পর|পরে)"),
            Regex("(?:ভোর|সকাল|দুপুর|বিকেল|বিকাল|সন্ধ্যা|সন্ধ্যায়|রাত|রাতে)?\\s*(?:সাড়ে|সাড়ে)?\\s*[০-৯0-9]{1,2}(?::[০-৯0-9]{2})?\\s*(?:টার|টায়|টায়|টা|am|pm)?(?:\\s*[০-৯0-9]{1,2}\\s*(?:মিনিট|মিনিটে))?"),
            Regex("আমাকে"),
            Regex("আমার"),
            Regex("কথা\\s*মনে\\s*করিয়ে\\s*দিও"),
            Regex("কথা\\s*মনে\\s*করিয়ে\\s*দিও"),
            Regex("মনে\\s*করিয়ে\\s*দিও"),
            Regex("মনে\\s*করিয়ে\\s*দিও"),
            Regex("মনে\\s*করিয়ে\\s*দাও"),
            Regex("মনে\\s*করিয়ে\\s*দাও"),
            Regex("রিমাইন্ডার\\s*(?:দাও|করো|তৈরি\\s*করো|সেট\\s*করো)"),
            Regex("remind me to", RegexOption.IGNORE_CASE),
            Regex("remind me", RegexOption.IGNORE_CASE),
            Regex("[।.!?]+$")
        )
        for (regex in removals) {
            cleaned = cleaned.replace(regex, " ")
        }
        cleaned = cleaned.replace(Regex("\\s+"), " ").trim()
        // Polish common Bangla endings like "পানি খাওয়ার" -> "পানি খাওয়া"
        cleaned = when {
            cleaned.endsWith("করার") -> cleaned.removeSuffix("র")
            cleaned.endsWith("খাওয়ার") -> cleaned.removeSuffix("র")
            cleaned.endsWith("খাওয়ার") -> cleaned.removeSuffix("র")
            cleaned.endsWith("দেওয়ার") -> cleaned.removeSuffix("র")
            cleaned.endsWith("দেওয়ার") -> cleaned.removeSuffix("র")
            cleaned.endsWith("পড়ার") -> cleaned.removeSuffix("র")
            cleaned.endsWith("পড়ার") -> cleaned.removeSuffix("র")
            else -> cleaned
        }
        return cleaned.trim()
    }

    private fun isTodayTasksQuery(lower: String): Boolean =
        !isReminderRequest(lower) &&
            (lower.contains("আজকের") || lower.contains("today")) &&
            (lower.contains("কাজ") || lower.contains("দেখাও") || lower.contains("task") || lower.contains("list"))

    private fun isIncompleteTasksQuery(lower: String): Boolean =
        !isReminderRequest(lower) &&
            (lower.contains("অসমাপ্ত") || lower.contains("বাকি") || lower.contains("incomplete") || lower.contains("pending")) &&
            (lower.contains("কাজ") || lower.contains("দেখাও") || lower.contains("task"))

    private fun isUrgentTaskQuery(lower: String): Boolean =
        !isReminderRequest(lower) &&
            (lower.contains("জরুরি") || lower.contains("গুরুত্বপূর্ণ") || lower.contains("urgent") || lower.contains("priority")) &&
            (lower.contains("কোনটি") || lower.contains("কি") || lower.contains("কী") || lower.contains("দেখাও") || lower.contains("which"))

    private fun isTomorrowScheduleQuery(lower: String): Boolean =
        !isReminderRequest(lower) &&
            !lower.contains("প্রতি") &&
            (lower.contains("আগামীকালের") || lower.contains("কালকের") || lower.contains("tomorrow")) &&
            (lower.contains("পরিকল্পনা") || lower.contains("সময়সূচি") || lower.contains("সময়সূচি") || lower.contains("schedule") || lower.contains("plan"))

    private fun isPostponeRequest(lower: String): Boolean =
        lower.contains("পিছিয়ে") || lower.contains("পিছিয়ে") || lower.contains("স্নুজ") || lower.contains("snooze") || lower.contains("reschedule")

    private fun isCompleteRequest(lower: String): Boolean =
        !isReminderRequest(lower) &&
            (lower.contains("সম্পন্ন") || lower.contains("শেষ হয়েছে") || lower.contains("done") || lower.contains("complete")) &&
            (lower.contains("কাজ") || lower.contains("mark") || lower.contains("করো"))

    private fun isReminderRequest(lower: String): Boolean =
        lower.contains("মনে কর") || lower.contains("রিমাইন্ডার") || lower.contains("অ্যালার্ম") ||
            lower.contains("remind") || lower.contains("alarm")
}
