package com.taskmate.ai.ai

import com.taskmate.ai.ai.model.AssistantIntentType
import com.taskmate.ai.domain.model.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class BanglaReminderParserTest {

    private val parser = BanglaReminderParser()
    private val dhaka = ZoneId.of("Asia/Dhaka")
    private val fixedNow = ZonedDateTime.of(2026, 12, 3, 14, 0, 0, 0, dhaka) // Thursday 2:00 PM

    @Test
    fun parsesTodayNightBanglaReminder() {
        val draft = parser.parse("আজ রাত ১০টায় আমাকে পানি খাওয়ার কথা মনে করিয়ে দিও।", dhaka, fixedNow)
        assertEquals(AssistantIntentType.CREATE_REMINDER, draft.intentType)
        assertTrue(draft.title.contains("পানি খাওয়া"))
        val scheduled = Instant.ofEpochMilli(draft.triggerAtMillis!!).atZone(dhaka)
        assertEquals(2026, scheduled.year)
        assertEquals(12, scheduled.monthValue)
        assertEquals(3, scheduled.dayOfMonth)
        assertEquals(22, scheduled.hour)
        assertEquals(0, scheduled.minute)
    }

    @Test
    fun parsesTomorrowMorningBanglaReminder() {
        val draft = parser.parse("আগামীকাল সকাল ৮টায় আমাকে ইংরেজি পড়তে মনে করিয়ে দিও।", dhaka, fixedNow)
        assertEquals(AssistantIntentType.CREATE_REMINDER, draft.intentType)
        val scheduled = Instant.ofEpochMilli(draft.triggerAtMillis!!).atZone(dhaka)
        assertEquals(4, scheduled.dayOfMonth)
        assertEquals(8, scheduled.hour)
        assertEquals(0, scheduled.minute)
    }

    @Test
    fun parsesRelativeBanglaMinutesAndWords() {
        val draft = parser.parse("৩০ মিনিট পর আমাকে কাজ শুরু করতে মনে করিয়ে দিও।", dhaka, fixedNow)
        assertEquals(AssistantIntentType.CREATE_REMINDER, draft.intentType)
        val scheduled = Instant.ofEpochMilli(draft.triggerAtMillis!!).atZone(dhaka)
        assertEquals(14, scheduled.hour)
        assertEquals(30, scheduled.minute)

        val hourDraft = parser.parse("এক ঘণ্টা পরে আমাকে ফাইল পাঠাতে মনে করিয়ে দিও।", dhaka, fixedNow)
        val hourScheduled = Instant.ofEpochMilli(hourDraft.triggerAtMillis!!).atZone(dhaka)
        assertEquals(15, hourScheduled.hour)
    }

    @Test
    fun parsesRecurringDailyWeeklyMonthly() {
        val daily = parser.parse("প্রতিদিন রাত ৯টায় আগামীকালের পরিকল্পনা করার কথা মনে করিয়ে দিও।", dhaka, fixedNow)
        assertEquals(RepeatRule.DAILY, daily.repeatRule)
        assertEquals(21, Instant.ofEpochMilli(daily.triggerAtMillis!!).atZone(dhaka).hour)

        val friday = parser.parse("প্রতি শুক্রবার রাত ৮টায় সাপ্তাহিক পরিকল্পনা করতে মনে করিয়ে দিও।", dhaka, fixedNow)
        assertEquals(RepeatRule.SELECTED_WEEKDAYS, friday.repeatRule)
        assertTrue(friday.repeatDaysOfWeekCsv.contains("FRIDAY"))

        val monthly = parser.parse("প্রতি মাসের ৫ তারিখে সকাল ১০টায় হিসাব পরীক্ষা করতে মনে করিয়ে দিও।", dhaka, fixedNow)
        assertEquals(RepeatRule.MONTHLY, monthly.repeatRule)
        assertEquals(5, monthly.repeatDayOfMonth)
    }

    @Test
    fun asksClarificationForAmbiguousPeriodWithoutHour() {
        val draft = parser.parse("সন্ধ্যায় আমাকে পড়ার কথা মনে করিয়ে দিও", dhaka, fixedNow)
        assertEquals(AssistantIntentType.CLARIFICATION_NEEDED, draft.intentType)
        assertNull(draft.triggerAtMillis)
        assertNotNull(draft.ambiguityQuestionBn)
    }

    @Test
    fun detectsQueriesAndPlannerCommands() {
        assertEquals(
            AssistantIntentType.QUERY_TODAY_TASKS,
            parser.parse("আজকের সব কাজ দেখাও", dhaka, fixedNow).intentType
        )
        assertEquals(
            AssistantIntentType.QUERY_MOST_URGENT,
            parser.parse("আমার সবচেয়ে জরুরি কাজ কোনটি?", dhaka, fixedNow).intentType
        )
        assertEquals(
            AssistantIntentType.CREATE_TOMORROW_SCHEDULE,
            parser.parse("আগামীকালের জন্য একটি সময়সূচি তৈরি করো", dhaka, fixedNow).intentType
        )
    }
}
