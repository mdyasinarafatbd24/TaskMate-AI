package com.taskmate.ai.reminder

import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.model.ReminderKind
import com.taskmate.ai.domain.model.TaskStatus
import kotlin.math.abs

data class ScheduleValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null
)

sealed class AlarmScheduleResult {
    data class Scheduled(
        val reminderId: String,
        val triggerAtMillis: Long,
        val isExact: Boolean,
        val status: AlarmStatus,
        val messageBn: String
    ) : AlarmScheduleResult()

    data class Failed(
        val reminderId: String?,
        val reasonBn: String,
        val requiresPermissionFix: Boolean = false
    ) : AlarmScheduleResult()
}

data class ReminderEligibilityResult(
    val eligible: Boolean,
    val reason: String
)

object ReminderSchedulePolicy {

    fun stableRequestCode(reminderId: String): Int {
        val hash = reminderId.hashCode()
        return if (hash == Int.MIN_VALUE) 1 else abs(hash).coerceAtLeast(1)
    }

    fun validateTriggerTime(
        triggerAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        allowImmediate: Boolean = false
    ): ScheduleValidationResult {
        if (triggerAtMillis <= 0L) {
            return ScheduleValidationResult(false, "রিমাইন্ডারের সময় সঠিক নয়।")
        }
        val minAllowed = if (allowImmediate) nowMillis - 5_000L else nowMillis + 1_000L
        if (triggerAtMillis < minAllowed) {
            return ScheduleValidationResult(
                false,
                "অতীত সময়ের জন্য রিমাইন্ডার শিডিউল করা যায় না। দয়া করে ভবিষ্যতের সময় দিন।"
            )
        }
        return ScheduleValidationResult(true)
    }

    fun evaluateDeliveryEligibility(
        reminder: ReminderEntity,
        taskStatus: TaskStatus?
    ): ReminderEligibilityResult {
        if (reminder.isPaused) {
            return ReminderEligibilityResult(false, "রিমাইন্ডারটি বিরতি (Paused) অবস্থায় আছে")
        }
        if (reminder.alarmStatus == AlarmStatus.CANCELLED || reminder.alarmStatus == AlarmStatus.COMPLETED) {
            return ReminderEligibilityResult(false, "রিমাইন্ডারটি আগেই বাতিল বা সম্পন্ন হয়েছে")
        }
        if (reminder.reminderKind != ReminderKind.TEST_ALARM &&
            reminder.reminderKind != ReminderKind.DAILY_PLANNER &&
            taskStatus != null
        ) {
            if (taskStatus == TaskStatus.COMPLETED) {
                return ReminderEligibilityResult(false, "সংশ্লিষ্ট কাজটি ইতিমধ্যে সম্পন্ন হয়েছে")
            }
            if (taskStatus == TaskStatus.CANCELLED) {
                return ReminderEligibilityResult(false, "সংশ্লিষ্ট কাজটি বাতিল করা হয়েছে")
            }
        }
        return ReminderEligibilityResult(true, "রিমাইন্ডার দেখানোর জন্য উপযুক্ত")
    }

    fun canScheduleNextFollowUp(
        currentAttempt: Int,
        maxAttempts: Int,
        taskStatus: TaskStatus?
    ): Boolean {
        if (taskStatus == TaskStatus.COMPLETED || taskStatus == TaskStatus.CANCELLED || taskStatus == TaskStatus.IN_PROGRESS) {
            return false
        }
        return currentAttempt < maxAttempts.coerceIn(1, 5)
    }
}
