package com.taskmate.ai.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.taskmate.ai.MainActivity
import com.taskmate.ai.data.datastore.SettingsRepository
import com.taskmate.ai.data.local.dao.ReminderDao
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.model.ReminderKind
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.util.RecurrenceCalculator
import com.taskmate.ai.reminder.receiver.ReminderAlarmReceiver
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID

class AndroidReminderScheduler(
    private val context: Context,
    private val reminderDao: ReminderDao,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        private const val TAG = "TaskMateScheduler"
        const val DAILY_PLANNER_REMINDER_ID = "system_nightly_daily_planner"
        const val TEST_ALARM_REMINDER_ID = "system_test_alarm_10s"
    }

    private val alarmManager: AlarmManager? = context.getSystemService(AlarmManager::class.java)
    private val permissionChecker = ReminderPermissionChecker(context)

    suspend fun scheduleReminder(
        reminder: ReminderEntity,
        allowImmediate: Boolean = false
    ): AlarmScheduleResult {
        val validation = ReminderSchedulePolicy.validateTriggerTime(
            triggerAtMillis = reminder.triggerAtMillis,
            allowImmediate = allowImmediate
        )
        if (!validation.isValid) {
            val failed = reminder.copy(
                alarmStatus = AlarmStatus.FAILED,
                lastDeliveryResult = validation.errorMessage ?: "অবৈধ সময়",
                lastError = validation.errorMessage
            )
            reminderDao.upsertReminder(failed)
            return AlarmScheduleResult.Failed(reminder.id, validation.errorMessage ?: "সময় সঠিক নয়")
        }

        // Duplicate prevention for task reminders at identical timestamp
        if (reminder.taskId != null && reminder.reminderKind == ReminderKind.TASK_PRIMARY) {
            val duplicate = reminderDao.findDuplicateActiveReminder(reminder.taskId, reminder.triggerAtMillis)
            if (duplicate != null && duplicate.id != reminder.id) {
                return AlarmScheduleResult.Scheduled(
                    reminderId = duplicate.id,
                    triggerAtMillis = duplicate.triggerAtMillis,
                    isExact = duplicate.alarmStatus == AlarmStatus.SCHEDULED_EXACT,
                    status = duplicate.alarmStatus,
                    messageBn = "এই সময়ের জন্য একটি অ্যালার্ম ইতিমধ্যে শিডিউল করা আছে।"
                )
            }
        }

        val pendingIntent = buildAlarmPendingIntent(reminder)
        val manager = alarmManager ?: return recordScheduleFailure(
            reminder,
            "Android AlarmManager সিস্টেম সার্ভিস পাওয়া যায়নি।"
        )

        val permissions = permissionChecker.checkStatus()
        return try {
            val isExact: Boolean
            val status: AlarmStatus
            val msg: String

            if (permissions.exactAlarmGranted) {
                if (reminder.reminderKind == ReminderKind.TEST_ALARM ||
                    reminder.reminderKind == ReminderKind.TASK_PRIMARY
                ) {
                    val showIntent = PendingIntent.getActivity(
                        context,
                        reminder.alarmRequestCode + 50_000,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    manager.setAlarmClock(
                        AlarmManager.AlarmClockInfo(reminder.triggerAtMillis, showIntent),
                        pendingIntent
                    )
                } else {
                    manager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        reminder.triggerAtMillis,
                        pendingIntent
                    )
                }
                isExact = true
                status = AlarmStatus.SCHEDULED_EXACT
                msg = if (permissions.canDeliverNotification) {
                    "সঠিক সময়ে অ্যালার্ম শিডিউল করা হয়েছে"
                } else {
                    "অ্যালার্ম শিডিউল হয়েছে, তবে নোটিফিকেশন পারমিশন চালু না করলে সতর্কবার্তা দেখাবে না"
                }
            } else {
                // Exact alarm denied on Android 12+; schedule best permitted inexact alarm
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.triggerAtMillis,
                    pendingIntent
                )
                isExact = false
                status = AlarmStatus.SCHEDULED_INEXACT
                msg = "অ্যালার্ম শিডিউল হয়েছে (Exact Alarm পারমিশন না থাকায় সামান্য বিলম্ব হতে পারে)"
            }

            val updated = reminder.copy(
                alarmStatus = status,
                lastDeliveryResult = msg,
                lastError = permissions.primaryMissingReasonBn()
            )
            reminderDao.upsertReminder(updated)
            settingsRepository.recordAlarmOutcome(
                statusMessage = msg,
                errorMessage = permissions.primaryMissingReasonBn(),
                timestampMillis = System.currentTimeMillis()
            )

            AlarmScheduleResult.Scheduled(
                reminderId = updated.id,
                triggerAtMillis = updated.triggerAtMillis,
                isExact = isExact,
                status = status,
                messageBn = msg
            )
        } catch (se: SecurityException) {
            Log.e(TAG, "SecurityException scheduling alarm id=${reminder.id}", se)
            recordScheduleFailure(
                reminder,
                "সিস্টেম অনুমতি না থাকায় অ্যালার্ম শিডিউল করা যায়নি।",
                requiresPermissionFix = true
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed scheduling alarm id=${reminder.id}", t)
            recordScheduleFailure(
                reminder,
                "অ্যালার্ম শিডিউল করতে ত্রুটি হয়েছে: ${t.localizedMessage ?: t::class.java.simpleName}"
            )
        }
    }

    suspend fun cancelReminder(reminder: ReminderEntity, reason: String = "রিমাইন্ডার বাতিল করা হয়েছে") {
        runCatching {
            val pi = buildAlarmPendingIntent(reminder)
            alarmManager?.cancel(pi)
            pi.cancel()
        }
        reminderDao.upsertReminder(
            reminder.copy(
                alarmStatus = AlarmStatus.CANCELLED,
                lastDeliveryResult = reason
            )
        )
    }

    suspend fun cancelRemindersForTask(taskId: String, reason: String = "কাজ সম্পন্ন বা বাতিল হয়েছে") {
        val list = reminderDao.getRemindersForTask(taskId)
        for (reminder in list) {
            runCatching {
                val pi = buildAlarmPendingIntent(reminder)
                alarmManager?.cancel(pi)
                pi.cancel()
            }
        }
        reminderDao.cancelRemindersForTask(taskId, reason)
    }

    suspend fun snoozeReminder(reminderId: String, minutes: Int): AlarmScheduleResult {
        val existing = reminderDao.getReminderById(reminderId)
            ?: return AlarmScheduleResult.Failed(reminderId, "রিমাইন্ডার রেকর্ড পাওয়া যায়নি।")

        val newTrigger = System.currentTimeMillis() + minutes * 60_000L
        val snoozed = existing.copy(
            triggerAtMillis = newTrigger,
            alarmStatus = AlarmStatus.SNOOZED,
            lastDeliveryResult = "$minutes মিনিটের জন্য স্নুজ করা হয়েছে",
            lastError = null
        )
        return scheduleReminder(snoozed, allowImmediate = false)
    }

    suspend fun scheduleTestAlarm(delaySeconds: Int = 10): AlarmScheduleResult {
        val settings = settingsRepository.settingsFlow.first()
        val now = System.currentTimeMillis()
        val triggerAt = now + delaySeconds * 1_000L
        val testReminder = ReminderEntity(
            id = TEST_ALARM_REMINDER_ID,
            taskId = null,
            title = "TaskMate AI টেস্ট অ্যালার্ম",
            description = "এটি আসল AlarmManager এবং Notification রিসিভারের মাধ্যমে পাঠানো টেস্ট অ্যালার্ম।",
            triggerAtMillis = triggerAt,
            timezoneId = settings.timezoneId,
            repeatRule = RepeatRule.NONE,
            alarmRequestCode = ReminderSchedulePolicy.stableRequestCode(TEST_ALARM_REMINDER_ID),
            alarmStatus = AlarmStatus.PENDING,
            reminderKind = ReminderKind.TEST_ALARM,
            soundEnabled = settings.soundEnabled,
            vibrationEnabled = settings.vibrationEnabled,
            createdAtMillis = now,
            lastDeliveryResult = "টেস্ট অ্যালার্ম শিডিউল হচ্ছে..."
        )
        return scheduleReminder(testReminder, allowImmediate = false)
    }

    suspend fun cancelTestAlarm() {
        val existing = reminderDao.getReminderById(TEST_ALARM_REMINDER_ID) ?: return
        cancelReminder(existing, "ব্যবহারকারী টেস্ট অ্যালার্ম বাতিল করেছেন")
    }

    suspend fun syncNightlyPlannerAlarm() {
        val settings = settingsRepository.settingsFlow.first()
        val existing = reminderDao.getReminderById(DAILY_PLANNER_REMINDER_ID)
        if (!settings.nightlyPlannerEnabled) {
            if (existing != null) cancelReminder(existing, "রাতের দৈনিক পরিকল্পনা বন্ধ করা হয়েছে")
            return
        }

        val zone = runCatching { ZoneId.of(settings.timezoneId) }.getOrDefault(ZoneId.systemDefault())
        val nowZdt = ZonedDateTime.now(zone)
        var nextPlanner = nowZdt
            .withHour(settings.nightlyPlannerHour)
            .withMinute(settings.nightlyPlannerMinute)
            .withSecond(0)
            .withNano(0)
        if (!nextPlanner.isAfter(nowZdt.plusSeconds(5))) {
            nextPlanner = nextPlanner.plusDays(1)
        }

        val plannerReminder = ReminderEntity(
            id = DAILY_PLANNER_REMINDER_ID,
            taskId = null,
            title = "আগামীকালের পরিকল্পনা করার সময় হয়েছে",
            description = "আজকের অসমাপ্ত কাজগুলো গুছিয়ে নিন এবং আগামীকালের সময়সূচি সাজান।",
            triggerAtMillis = nextPlanner.toInstant().toEpochMilli(),
            timezoneId = zone.id,
            repeatRule = RepeatRule.DAILY,
            alarmRequestCode = ReminderSchedulePolicy.stableRequestCode(DAILY_PLANNER_REMINDER_ID),
            alarmStatus = AlarmStatus.PENDING,
            reminderKind = ReminderKind.DAILY_PLANNER,
            soundEnabled = settings.soundEnabled,
            vibrationEnabled = settings.vibrationEnabled,
            createdAtMillis = System.currentTimeMillis()
        )
        scheduleReminder(plannerReminder)
    }

    suspend fun rescheduleAllActiveReminders(): Int {
        val now = System.currentTimeMillis()
        val active = reminderDao.getActiveScheduledReminders()
        var rescheduledCount = 0

        for (reminder in active) {
            if (reminder.reminderKind == ReminderKind.TEST_ALARM) continue

            val zone = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
            val targetTrigger = if (reminder.triggerAtMillis > now + 1_000L) {
                reminder.triggerAtMillis
            } else if (reminder.repeatRule != RepeatRule.NONE) {
                RecurrenceCalculator.calculateNextOccurrenceMillis(
                    currentTriggerMillis = reminder.triggerAtMillis,
                    repeatRule = reminder.repeatRule,
                    repeatIntervalDays = reminder.repeatIntervalDays,
                    repeatDaysOfWeekCsv = reminder.repeatDaysOfWeekCsv,
                    repeatDayOfMonth = reminder.repeatDayOfMonth,
                    zoneId = zone,
                    referenceNowMillis = now
                )
            } else {
                // Missed while device was powered off — deliver promptly on recovery
                now + 5_000L
            }

            if (targetTrigger != null) {
                val res = scheduleReminder(
                    reminder.copy(triggerAtMillis = targetTrigger),
                    allowImmediate = true
                )
                if (res is AlarmScheduleResult.Scheduled) rescheduledCount++
            }
        }
        syncNightlyPlannerAlarm()
        return rescheduledCount
    }

    private suspend fun recordScheduleFailure(
        reminder: ReminderEntity,
        reason: String,
        requiresPermissionFix: Boolean = false
    ): AlarmScheduleResult.Failed {
        reminderDao.upsertReminder(
            reminder.copy(
                alarmStatus = AlarmStatus.FAILED,
                lastDeliveryResult = reason,
                lastError = reason
            )
        )
        settingsRepository.recordAlarmOutcome(
            statusMessage = "অ্যালার্ম শিডিউল ব্যর্থ হয়েছে",
            errorMessage = reason,
            timestampMillis = System.currentTimeMillis()
        )
        return AlarmScheduleResult.Failed(reminder.id, reason, requiresPermissionFix)
    }

    private fun buildAlarmPendingIntent(reminder: ReminderEntity): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_TRIGGER_REMINDER
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.alarmRequestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun newReminderId(): String = UUID.randomUUID().toString()
}
