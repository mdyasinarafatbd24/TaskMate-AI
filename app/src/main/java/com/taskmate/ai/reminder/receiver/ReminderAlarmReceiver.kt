package com.taskmate.ai.reminder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.taskmate.ai.TaskMateApplication
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.model.ReminderKind
import com.taskmate.ai.domain.model.ReminderMode
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.util.RecurrenceCalculator
import com.taskmate.ai.reminder.ReminderSchedulePolicy
import com.taskmate.ai.reminder.ReminderSoundPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.UUID

class ReminderAlarmReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "ReminderAlarmReceiver"
        const val ACTION_TRIGGER_REMINDER = "com.taskmate.ai.ACTION_TRIGGER_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID)
        if (reminderId.isNullOrBlank()) {
            Log.w(TAG, "Received alarm broadcast without reminder ID")
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as TaskMateApplication
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val now = System.currentTimeMillis()
                val reminderDao = app.database.reminderDao()
                val taskDao = app.database.taskDao()
                val settings = app.settingsRepository.settingsFlow.first()

                val reminder = reminderDao.getReminderById(reminderId)
                if (reminder == null) {
                    app.settingsRepository.recordAlarmOutcome(
                        statusMessage = "অ্যালার্ম রিসিভার চালু হয়েছিল, কিন্তু রিমাইন্ডার পাওয়া যায়নি",
                        errorMessage = "ডাটাবেসে রিমাইন্ডার পাওয়া যায়নি (ID অনুপস্থিত বা মুছে ফেলা হয়েছে)",
                        timestampMillis = now
                    )
                    return@launch
                }

                val task = reminder.taskId?.let { taskDao.getTaskById(it) }
                if (reminder.taskId != null && task == null && reminder.reminderKind != ReminderKind.TEST_ALARM) {
                    reminderDao.updateDeliveryOutcome(
                        reminderId = reminder.id,
                        status = AlarmStatus.CANCELLED,
                        result = "সংশ্লিষ্ট কাজটি মুছে ফেলা হয়েছে",
                        error = "Task not found",
                        triggeredAt = now
                    )
                    return@launch
                }

                val eligibility = ReminderSchedulePolicy.evaluateDeliveryEligibility(reminder, task?.status)
                if (!eligibility.eligible) {
                    reminderDao.updateDeliveryOutcome(
                        reminderId = reminder.id,
                        status = reminder.alarmStatus,
                        result = eligibility.reason,
                        error = null,
                        triggeredAt = now
                    )
                    return@launch
                }

                val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
                val inQuietHours = reminder.reminderKind != ReminderKind.TEST_ALARM &&
                    RecurrenceCalculator.isInQuietHours(
                        triggerMillis = now,
                        zoneId = zone,
                        quietHoursEnabled = settings.quietHoursEnabled,
                        quietStartHour = settings.quietHoursStartHour,
                        quietEndHour = settings.quietHoursEndHour
                    )

                if (inQuietHours) {
                    val deferredMillis = RecurrenceCalculator.adjustOutOfQuietHours(
                        triggerMillis = now,
                        zoneId = zone,
                        quietHoursEnabled = true,
                        quietStartHour = settings.quietHoursStartHour,
                        quietEndHour = settings.quietHoursEndHour
                    )
                    app.reminderScheduler.scheduleReminder(
                        reminder.copy(
                            triggerAtMillis = deferredMillis,
                            lastDeliveryResult = "কোয়ায়েট আওয়ারের কারণে পরবর্তীতে সরানো হয়েছে"
                        )
                    )
                    return@launch
                }

                // Post actual Android notification (with full-screen intent if permitted)
                val postResult = app.notificationManager.showReminderNotification(reminder)
                if (postResult.posted) {
                    if (reminder.reminderKind != ReminderKind.DAILY_PLANNER) {
                        ReminderSoundPlayer.start(
                            context = context,
                            soundEnabled = reminder.soundEnabled && settings.soundEnabled,
                            vibrationEnabled = reminder.vibrationEnabled && settings.vibrationEnabled,
                            customToneUri = settings.alarmToneUri
                        )
                    }

                    val statusMsg = buildString {
                        append("অ্যালার্ম সফলভাবে দেখানো হয়েছে")
                        if (reminder.reminderKind == ReminderKind.TEST_ALARM) {
                            append(" (টেস্ট অ্যালার্ম পাস)")
                        }
                        if (!postResult.usedFullScreenIntent && reminder.reminderKind != ReminderKind.DAILY_PLANNER) {
                            append(" • সাধারণ নোটিফিকেশন হিসেবে")
                        }
                    }

                    reminderDao.updateDeliveryOutcome(
                        reminderId = reminder.id,
                        status = AlarmStatus.TRIGGERED,
                        result = statusMsg,
                        error = postResult.errorMessage,
                        triggeredAt = now
                    )
                    app.settingsRepository.recordAlarmOutcome(
                        statusMessage = statusMsg,
                        errorMessage = postResult.errorMessage,
                        timestampMillis = now
                    )
                } else {
                    val err = postResult.errorMessage ?: "নোটিফিকেশন দেখানো যায়নি"
                    reminderDao.updateDeliveryOutcome(
                        reminderId = reminder.id,
                        status = AlarmStatus.FAILED,
                        result = "রিসিভার চালু হয়েছে, কিন্তু নোটিফিকেশন ব্যর্থ",
                        error = err,
                        triggeredAt = now
                    )
                    app.settingsRepository.recordAlarmOutcome(
                        statusMessage = "অ্যালার্ম ট্রিগার হয়েছিল কিন্তু নোটিফিকেশন ব্যর্থ হয়েছে",
                        errorMessage = err,
                        timestampMillis = now
                    )
                }

                // Schedule next occurrence if recurring
                if (reminder.repeatRule != RepeatRule.NONE && reminder.reminderKind != ReminderKind.TEST_ALARM) {
                    val nextTrigger = RecurrenceCalculator.calculateNextOccurrenceMillis(
                        currentTriggerMillis = reminder.triggerAtMillis,
                        repeatRule = reminder.repeatRule,
                        repeatIntervalDays = reminder.repeatIntervalDays,
                        repeatDaysOfWeekCsv = reminder.repeatDaysOfWeekCsv,
                        repeatDayOfMonth = reminder.repeatDayOfMonth,
                        zoneId = zone,
                        referenceNowMillis = now
                    )
                    if (nextTrigger != null) {
                        if (reminder.reminderKind == ReminderKind.DAILY_PLANNER) {
                            app.reminderScheduler.scheduleReminder(
                                reminder.copy(
                                    triggerAtMillis = nextTrigger,
                                    alarmStatus = AlarmStatus.PENDING,
                                    lastDeliveryResult = "পরবর্তী রাতের পরিকল্পনা শিডিউল্ড"
                                )
                            )
                        } else {
                            val nextId = UUID.randomUUID().toString()
                            val nextReminder = reminder.copy(
                                id = nextId,
                                triggerAtMillis = nextTrigger,
                                alarmRequestCode = ReminderSchedulePolicy.stableRequestCode(nextId),
                                alarmStatus = AlarmStatus.PENDING,
                                followUpAttempt = 0,
                                createdAtMillis = now,
                                lastDeliveryResult = "পুনরাবৃত্তি রিমাইন্ডার শিডিউল্ড",
                                lastError = null,
                                lastTriggeredAtMillis = null
                            )
                            app.reminderScheduler.scheduleReminder(nextReminder)
                            if (task != null) {
                                taskDao.upsertTask(task.copy(scheduledAtMillis = nextTrigger, updatedAtMillis = now))
                            }
                        }
                    }
                }

                // Schedule Smart Follow-up if configured & eligible
                if (task != null &&
                    task.reminderMode != ReminderMode.GENTLE &&
                    reminder.reminderKind in listOf(ReminderKind.TASK_PRIMARY, ReminderKind.SMART_FOLLOW_UP) &&
                    ReminderSchedulePolicy.canScheduleNextFollowUp(
                        currentAttempt = reminder.followUpAttempt,
                        maxAttempts = reminder.maxFollowUpAttempts.coerceAtMost(settings.maxFollowUpCount),
                        taskStatus = task.status
                    )
                ) {
                    val nextAttempt = reminder.followUpAttempt + 1
                    val followUpId = "followup_${task.id}_$nextAttempt"
                    val followUpTrigger = now + 10 * 60_000L
                    val followUpReminder = ReminderEntity(
                        id = followUpId,
                        taskId = task.id,
                        title = task.title,
                        description = "আপনি কি '${task.title}' কাজটি শুরু করেছেন?",
                        triggerAtMillis = followUpTrigger,
                        timezoneId = reminder.timezoneId,
                        repeatRule = RepeatRule.NONE,
                        alarmRequestCode = ReminderSchedulePolicy.stableRequestCode(followUpId),
                        alarmStatus = AlarmStatus.PENDING,
                        reminderKind = ReminderKind.SMART_FOLLOW_UP,
                        followUpAttempt = nextAttempt,
                        maxFollowUpAttempts = reminder.maxFollowUpAttempts,
                        soundEnabled = reminder.soundEnabled,
                        vibrationEnabled = reminder.vibrationEnabled,
                        createdAtMillis = now,
                        lastDeliveryResult = "স্মার্ট ফলো-আপ #$nextAttempt শিডিউল্ড"
                    )
                    app.reminderScheduler.scheduleReminder(followUpReminder)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Unhandled error in ReminderAlarmReceiver", t)
                runCatching {
                    app.settingsRepository.recordAlarmOutcome(
                        statusMessage = "অ্যালার্ম প্রসেস করতে ত্রুটি হয়েছে",
                        errorMessage = t.localizedMessage ?: t::class.java.simpleName,
                        timestampMillis = System.currentTimeMillis()
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
