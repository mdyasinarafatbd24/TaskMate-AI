package com.taskmate.ai.reminder

import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.model.ReminderKind
import com.taskmate.ai.domain.model.TaskStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderSchedulePolicyTest {

    @Test
    fun rejectsPastTriggerTimeUnlessImmediateAllowed() {
        val now = 1_700_000_000_000L
        assertFalse(ReminderSchedulePolicy.validateTriggerTime(now - 10_000L, now).isValid)
        assertTrue(ReminderSchedulePolicy.validateTriggerTime(now + 60_000L, now).isValid)
        assertTrue(ReminderSchedulePolicy.validateTriggerTime(now - 1_000L, now, allowImmediate = true).isValid)
    }

    @Test
    fun producesStablePositiveRequestCodes() {
        val c1 = ReminderSchedulePolicy.stableRequestCode("rem-abc-123")
        val c2 = ReminderSchedulePolicy.stableRequestCode("rem-abc-123")
        assertEquals(c1, c2)
        assertTrue(c1 > 0)
    }

    @Test
    fun blocksDeliveryWhenTaskCompletedOrReminderPaused() {
        val base = ReminderEntity(
            id = "r1",
            taskId = "t1",
            title = "Test",
            triggerAtMillis = 1_800_000_000_000L,
            alarmRequestCode = 101,
            alarmStatus = AlarmStatus.SCHEDULED_EXACT,
            reminderKind = ReminderKind.TASK_PRIMARY,
            createdAtMillis = 1_700_000_000_000L
        )
        assertFalse(ReminderSchedulePolicy.evaluateDeliveryEligibility(base, TaskStatus.COMPLETED).eligible)
        assertFalse(ReminderSchedulePolicy.evaluateDeliveryEligibility(base.copy(isPaused = true), TaskStatus.PLANNED).eligible)
        assertTrue(ReminderSchedulePolicy.evaluateDeliveryEligibility(base, TaskStatus.PLANNED).eligible)
    }

    @Test
    fun capsFollowUpRemindersAtMaxAttempts() {
        assertTrue(ReminderSchedulePolicy.canScheduleNextFollowUp(0, 3, TaskStatus.PLANNED))
        assertTrue(ReminderSchedulePolicy.canScheduleNextFollowUp(2, 3, TaskStatus.PLANNED))
        assertFalse(ReminderSchedulePolicy.canScheduleNextFollowUp(3, 3, TaskStatus.PLANNED))
        assertFalse(ReminderSchedulePolicy.canScheduleNextFollowUp(1, 3, TaskStatus.COMPLETED))
    }
}
