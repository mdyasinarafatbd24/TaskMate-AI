package com.taskmate.ai.reminder.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.taskmate.ai.TaskMateApplication

class ReminderRescheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as TaskMateApplication
        return try {
            app.notificationManager.ensureChannelsCreated()
            app.reminderScheduler.rescheduleAllActiveReminders()
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}
