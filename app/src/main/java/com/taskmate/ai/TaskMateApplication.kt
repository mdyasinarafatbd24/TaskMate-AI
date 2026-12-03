package com.taskmate.ai

import android.app.Application
import com.taskmate.ai.ai.AssistantOrchestrator
import com.taskmate.ai.ai.BanglaReminderParser
import com.taskmate.ai.ai.FirebaseGeminiClient
import com.taskmate.ai.data.datastore.SettingsRepository
import com.taskmate.ai.data.local.TaskMateDatabase
import com.taskmate.ai.data.repository.TaskRepository
import com.taskmate.ai.reminder.AndroidReminderScheduler
import com.taskmate.ai.reminder.ReminderNotificationManager
import com.taskmate.ai.reminder.ReminderPermissionChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TaskMateApplication : Application() {

    lateinit var database: TaskMateDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var notificationManager: ReminderNotificationManager
        private set
    lateinit var permissionChecker: ReminderPermissionChecker
        private set
    lateinit var reminderScheduler: AndroidReminderScheduler
        private set
    lateinit var taskRepository: TaskRepository
        private set
    lateinit var assistantOrchestrator: AssistantOrchestrator
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = TaskMateDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        notificationManager = ReminderNotificationManager(this)
        permissionChecker = ReminderPermissionChecker(this)
        reminderScheduler = AndroidReminderScheduler(
            context = this,
            reminderDao = database.reminderDao(),
            settingsRepository = settingsRepository
        )
        taskRepository = TaskRepository(
            database = database,
            reminderScheduler = reminderScheduler,
            settingsRepository = settingsRepository
        )
        assistantOrchestrator = AssistantOrchestrator(
            context = this,
            taskRepository = taskRepository,
            database = database,
            settingsRepository = settingsRepository,
            parser = BanglaReminderParser(),
            geminiClient = FirebaseGeminiClient(this)
        )

        notificationManager.ensureChannelsCreated()

        appScope.launch {
            TaskMateDatabase.seedDefaultCategories(database.metadataDao())
            reminderScheduler.syncNightlyPlannerAlarm()
        }
    }
}
