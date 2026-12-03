package com.taskmate.ai.reminder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.taskmate.ai.TaskMateApplication
import com.taskmate.ai.reminder.worker.ReminderRescheduleWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootAndTimeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_MY_PACKAGE_REPLACED
            )
        ) {
            return
        }

        // Enqueue WorkManager backup plus immediate coroutine recovery
        val workRequest = OneTimeWorkRequestBuilder<ReminderRescheduleWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "reschedule_reminders_recovery",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )

        val pendingResult = goAsync()
        val app = context.applicationContext as TaskMateApplication
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.notificationManager.ensureChannelsCreated()
                val count = app.reminderScheduler.rescheduleAllActiveReminders()
                app.settingsRepository.recordAlarmOutcome(
                    statusMessage = "সিস্টেম পুনরুদ্ধার: ${count}টি অ্যালার্ম পুনরায় শিডিউল করা হয়েছে",
                    errorMessage = null,
                    timestampMillis = System.currentTimeMillis()
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
