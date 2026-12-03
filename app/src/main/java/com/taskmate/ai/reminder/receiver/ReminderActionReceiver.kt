package com.taskmate.ai.reminder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.taskmate.ai.MainActivity
import com.taskmate.ai.TaskMateApplication
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.reminder.ReminderSoundPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_START_TASK = "com.taskmate.ai.ACTION_START_TASK"
        const val ACTION_SNOOZE_5 = "com.taskmate.ai.ACTION_SNOOZE_5"
        const val ACTION_SNOOZE_10 = "com.taskmate.ai.ACTION_SNOOZE_10"
        const val ACTION_SNOOZE_15 = "com.taskmate.ai.ACTION_SNOOZE_15"
        const val ACTION_COMPLETE_TASK = "com.taskmate.ai.ACTION_COMPLETE_TASK"
        const val ACTION_DISMISS = "com.taskmate.ai.ACTION_DISMISS"

        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)

        ReminderSoundPlayer.stop()
        val app = context.applicationContext as TaskMateApplication
        if (notificationId != -1) {
            app.notificationManager.cancelNotification(notificationId)
        }

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val now = System.currentTimeMillis()
                when (intent.action) {
                    ACTION_START_TASK -> {
                        if (!taskId.isNullOrBlank()) {
                            app.taskRepository.startTask(taskId)
                            app.reminderScheduler.cancelRemindersForTask(taskId, "কাজ শুরু করা হয়েছে")
                        }
                        app.database.reminderDao().updateDeliveryOutcome(
                            reminderId,
                            AlarmStatus.COMPLETED,
                            "ব্যবহারকারী কাজ শুরু করেছেন",
                            null,
                            now
                        )
                        val openIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra("extra_focus_task_id", taskId)
                        }
                        runCatching { context.startActivity(openIntent) }
                    }

                    ACTION_SNOOZE_5 -> app.reminderScheduler.snoozeReminder(reminderId, 5)
                    ACTION_SNOOZE_10 -> app.reminderScheduler.snoozeReminder(reminderId, 10)
                    ACTION_SNOOZE_15 -> app.reminderScheduler.snoozeReminder(reminderId, 15)

                    ACTION_COMPLETE_TASK -> {
                        if (!taskId.isNullOrBlank()) {
                            app.taskRepository.completeTask(taskId)
                        } else {
                            app.database.reminderDao().updateDeliveryOutcome(
                                reminderId,
                                AlarmStatus.COMPLETED,
                                "ব্যবহারকারী সম্পন্ন করেছেন",
                                null,
                                now
                            )
                        }
                    }

                    ACTION_DISMISS -> {
                        app.database.reminderDao().updateDeliveryOutcome(
                            reminderId,
                            AlarmStatus.TRIGGERED,
                            "ব্যবহারকারী অ্যালার্ম বন্ধ করেছেন",
                            null,
                            now
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
