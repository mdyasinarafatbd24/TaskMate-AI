package com.taskmate.ai.data.repository

import com.taskmate.ai.data.datastore.SettingsRepository
import com.taskmate.ai.data.local.TaskMateDatabase
import com.taskmate.ai.data.local.entity.CategoryEntity
import com.taskmate.ai.data.local.entity.ProjectEntity
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.data.local.entity.SubtaskEntity
import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.data.local.entity.TaskSessionEntity
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.model.ReminderKind
import com.taskmate.ai.domain.model.ReminderMode
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.model.TaskStatus
import com.taskmate.ai.reminder.AlarmScheduleResult
import com.taskmate.ai.reminder.AndroidReminderScheduler
import com.taskmate.ai.reminder.ReminderSchedulePolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class TaskSaveOutcome(
    val task: TaskEntity,
    val reminder: ReminderEntity?,
    val scheduleResult: AlarmScheduleResult?
)

@Serializable
data class TaskBackupSnapshot(
    val exportedAtMillis: Long,
    val tasks: List<TaskBackupItem>
)

@Serializable
data class TaskBackupItem(
    val id: String,
    val title: String,
    val description: String,
    val scheduledAtMillis: Long?,
    val deadlineAtMillis: Long?,
    val estimatedMinutes: Int,
    val actualMinutesSpent: Int,
    val priority: String,
    val status: String,
    val repeatRule: String,
    val notes: String
)

class TaskRepository(
    private val database: TaskMateDatabase,
    private val reminderScheduler: AndroidReminderScheduler,
    private val settingsRepository: SettingsRepository
) {
    private val taskDao = database.taskDao()
    private val reminderDao = database.reminderDao()
    private val metadataDao = database.metadataDao()

    fun observeAllTasks(): Flow<List<TaskEntity>> = taskDao.observeAllTasks()
    fun observeTaskById(taskId: String): Flow<TaskEntity?> = taskDao.observeTaskById(taskId)
    fun observeSubtasks(taskId: String): Flow<List<SubtaskEntity>> = taskDao.observeSubtasks(taskId)
    fun observeAllReminders(): Flow<List<ReminderEntity>> = reminderDao.observeAllReminders()
    fun observeUpcomingReminders(): Flow<List<ReminderEntity>> = reminderDao.observeUpcomingReminders()
    fun observeRemindersForTask(taskId: String): Flow<List<ReminderEntity>> = reminderDao.observeRemindersForTask(taskId)
    fun observeCategories(): Flow<List<CategoryEntity>> = metadataDao.observeCategories()
    fun observeProjects(): Flow<List<ProjectEntity>> = metadataDao.observeProjects()
    fun observeSessions(): Flow<List<TaskSessionEntity>> = metadataDao.observeAllSessions()

    suspend fun getActiveTasks(): List<TaskEntity> = taskDao.getActiveTasks()
    suspend fun getTaskById(taskId: String): TaskEntity? = taskDao.getTaskById(taskId)
    suspend fun searchTasks(query: String): List<TaskEntity> = taskDao.searchTasks(query)

    suspend fun createOrUpdateTaskWithReminder(
        existingTaskId: String? = null,
        title: String,
        description: String = "",
        scheduledAtMillis: Long? = null,
        deadlineAtMillis: Long? = null,
        estimatedMinutes: Int = 30,
        priority: TaskPriority = TaskPriority.MEDIUM,
        categoryId: String? = "cat_personal",
        projectId: String? = null,
        tagsCsv: String = "",
        status: TaskStatus? = null,
        repeatRule: RepeatRule = RepeatRule.NONE,
        repeatIntervalDays: Int = 1,
        repeatDaysOfWeekCsv: String = "",
        repeatDayOfMonth: Int? = null,
        reminderMode: ReminderMode? = null,
        reminderOffsetMinutes: Int? = null,
        timezoneId: String? = null,
        notes: String = "",
        subtaskTitles: List<String> = emptyList(),
        scheduleReminder: Boolean = scheduledAtMillis != null
    ): TaskSaveOutcome {
        val now = System.currentTimeMillis()
        val settings = settingsRepository.settingsFlow.first()
        val existing = existingTaskId?.let { taskDao.getTaskById(it) }

        val taskId = existing?.id ?: UUID.randomUUID().toString()
        val resolvedMode = reminderMode ?: existing?.reminderMode ?: settings.defaultReminderMode
        val resolvedOffset = reminderOffsetMinutes ?: existing?.reminderOffsetMinutes ?: settings.defaultReminderOffsetMinutes
        val resolvedZone = timezoneId ?: existing?.timezoneId ?: settings.timezoneId
        val resolvedStatus = status ?: existing?.status ?: if (scheduledAtMillis != null) TaskStatus.PLANNED else TaskStatus.INBOX

        val entity = TaskEntity(
            id = taskId,
            title = title.trim(),
            description = description.trim(),
            createdAtMillis = existing?.createdAtMillis ?: now,
            scheduledAtMillis = scheduledAtMillis,
            deadlineAtMillis = deadlineAtMillis,
            estimatedMinutes = estimatedMinutes.coerceAtLeast(1),
            actualMinutesSpent = existing?.actualMinutesSpent ?: 0,
            priority = priority,
            categoryId = categoryId,
            projectId = projectId,
            tagsCsv = tagsCsv.trim(),
            status = resolvedStatus,
            repeatRule = repeatRule,
            repeatIntervalDays = repeatIntervalDays.coerceAtLeast(1),
            repeatDaysOfWeekCsv = repeatDaysOfWeekCsv,
            repeatDayOfMonth = repeatDayOfMonth,
            reminderMode = resolvedMode,
            reminderOffsetMinutes = resolvedOffset,
            timezoneId = resolvedZone,
            completedAtMillis = existing?.completedAtMillis,
            postponeCount = existing?.postponeCount ?: 0,
            notes = notes.trim(),
            updatedAtMillis = now
        )

        taskDao.upsertTask(entity)

        if (subtaskTitles.isNotEmpty() && existing == null) {
            val subtasks = subtaskTitles
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapIndexed { idx, sub ->
                    SubtaskEntity(
                        id = UUID.randomUUID().toString(),
                        taskId = taskId,
                        title = sub,
                        isCompleted = false,
                        sortOrder = idx
                    )
                }
            taskDao.upsertSubtasks(subtasks)
        }

        // Cancel existing pending reminders on edit before rescheduling
        if (existing != null) {
            reminderScheduler.cancelRemindersForTask(taskId, "কাজের সময় পরিবর্তন হওয়ায় পূর্বের অ্যালার্ম বাতিল")
        }

        if (!scheduleReminder || scheduledAtMillis == null || resolvedStatus == TaskStatus.COMPLETED || resolvedStatus == TaskStatus.CANCELLED) {
            return TaskSaveOutcome(entity, null, null)
        }

        val triggerAt = (scheduledAtMillis - resolvedOffset * 60_000L).let { candidate ->
            if (candidate <= now && scheduledAtMillis > now) scheduledAtMillis else candidate
        }

        val reminderId = reminderScheduler.newReminderId()
        val reminder = ReminderEntity(
            id = reminderId,
            taskId = taskId,
            title = entity.title,
            description = entity.description,
            triggerAtMillis = triggerAt,
            timezoneId = resolvedZone,
            repeatRule = repeatRule,
            repeatIntervalDays = repeatIntervalDays.coerceAtLeast(1),
            repeatDaysOfWeekCsv = repeatDaysOfWeekCsv,
            repeatDayOfMonth = repeatDayOfMonth,
            alarmRequestCode = ReminderSchedulePolicy.stableRequestCode(reminderId),
            alarmStatus = AlarmStatus.PENDING,
            reminderKind = ReminderKind.TASK_PRIMARY,
            followUpAttempt = 0,
            maxFollowUpAttempts = settings.maxFollowUpCount,
            soundEnabled = settings.soundEnabled,
            vibrationEnabled = settings.vibrationEnabled,
            createdAtMillis = now,
            lastDeliveryResult = "শিডিউল করা হচ্ছে..."
        )

        val result = reminderScheduler.scheduleReminder(reminder)
        val persistedReminder = reminderDao.getReminderById(reminderId) ?: reminder
        return TaskSaveOutcome(entity, persistedReminder, result)
    }

    suspend fun startTask(taskId: String) {
        val now = System.currentTimeMillis()
        taskDao.updateTaskStatus(taskId, TaskStatus.IN_PROGRESS, null, now)
    }

    suspend fun pauseTask(taskId: String) {
        val now = System.currentTimeMillis()
        taskDao.updateTaskStatus(taskId, TaskStatus.WAITING, null, now)
    }

    suspend fun completeTask(taskId: String) {
        val now = System.currentTimeMillis()
        taskDao.updateTaskStatus(taskId, TaskStatus.COMPLETED, now, now)
        reminderScheduler.cancelRemindersForTask(taskId, "কাজ সম্পন্ন হওয়ায় পরবর্তী রিমাইন্ডার বন্ধ")
    }

    suspend fun reopenTask(taskId: String) {
        val now = System.currentTimeMillis()
        val task = taskDao.getTaskById(taskId) ?: return
        val status = if (task.scheduledAtMillis != null) TaskStatus.PLANNED else TaskStatus.INBOX
        taskDao.updateTaskStatus(taskId, status, null, now)
    }

    suspend fun rescheduleTask(taskId: String, newTriggerMillis: Long): AlarmScheduleResult {
        val now = System.currentTimeMillis()
        val task = taskDao.getTaskById(taskId)
            ?: return AlarmScheduleResult.Failed(null, "কাজটি পাওয়া যায়নি।")

        taskDao.rescheduleTask(taskId, newTriggerMillis, now)
        reminderScheduler.cancelRemindersForTask(taskId, "নতুন সময়ে পুনঃনির্ধারণ করা হয়েছে")

        val settings = settingsRepository.settingsFlow.first()
        val reminderId = reminderScheduler.newReminderId()
        val reminder = ReminderEntity(
            id = reminderId,
            taskId = taskId,
            title = task.title,
            description = task.description,
            triggerAtMillis = newTriggerMillis,
            timezoneId = task.timezoneId,
            repeatRule = task.repeatRule,
            repeatIntervalDays = task.repeatIntervalDays,
            repeatDaysOfWeekCsv = task.repeatDaysOfWeekCsv,
            repeatDayOfMonth = task.repeatDayOfMonth,
            alarmRequestCode = ReminderSchedulePolicy.stableRequestCode(reminderId),
            alarmStatus = AlarmStatus.PENDING,
            reminderKind = ReminderKind.TASK_PRIMARY,
            soundEnabled = settings.soundEnabled,
            vibrationEnabled = settings.vibrationEnabled,
            createdAtMillis = now
        )
        return reminderScheduler.scheduleReminder(reminder)
    }

    suspend fun deleteTask(taskId: String) {
        reminderScheduler.cancelRemindersForTask(taskId, "কাজ মুছে ফেলা হয়েছে")
        taskDao.deleteTaskById(taskId)
    }

    suspend fun addSubtask(taskId: String, title: String) {
        if (title.isBlank()) return
        val existing = taskDao.getSubtasks(taskId)
        taskDao.upsertSubtask(
            SubtaskEntity(
                id = UUID.randomUUID().toString(),
                taskId = taskId,
                title = title.trim(),
                isCompleted = false,
                sortOrder = existing.size
            )
        )
    }

    suspend fun toggleSubtask(subtaskId: String, completed: Boolean) {
        taskDao.setSubtaskCompleted(subtaskId, completed)
    }

    suspend fun deleteSubtask(subtaskId: String) {
        taskDao.deleteSubtask(subtaskId)
    }

    suspend fun recordFocusSession(taskId: String?, startedAtMillis: Long, durationMinutes: Int, completedTask: Boolean) {
        val now = System.currentTimeMillis()
        val safeMinutes = durationMinutes.coerceAtLeast(1)
        if (!taskId.isNullOrBlank()) {
            taskDao.addActualMinutes(taskId, safeMinutes, now)
            metadataDao.upsertSession(
                TaskSessionEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    startedAtMillis = startedAtMillis,
                    endedAtMillis = now,
                    durationMinutes = safeMinutes,
                    completedTask = completedTask
                )
            )
            if (completedTask) {
                completeTask(taskId)
            }
        }
    }

    suspend fun setReminderPaused(reminderId: String, paused: Boolean) {
        val reminder = reminderDao.getReminderById(reminderId) ?: return
        if (paused) {
            reminderScheduler.cancelReminder(reminder, "ব্যবহারকারী রিমাইন্ডার বিরতি দিয়েছেন")
            reminderDao.setReminderPaused(reminderId, true, AlarmStatus.CANCELLED)
        } else {
            val nextTime = if (reminder.triggerAtMillis > System.currentTimeMillis()) {
                reminder.triggerAtMillis
            } else {
                System.currentTimeMillis() + 60_000L
            }
            reminderScheduler.scheduleReminder(
                reminder.copy(isPaused = false, triggerAtMillis = nextTime, alarmStatus = AlarmStatus.PENDING)
            )
        }
    }

    suspend fun createCategory(name: String, colorHex: Long) {
        if (name.isBlank()) return
        metadataDao.upsertCategory(
            CategoryEntity(
                id = "cat_${UUID.randomUUID()}",
                name = name.trim(),
                colorHex = colorHex,
                iconName = "label",
                isDefault = false
            )
        )
    }

    suspend fun deleteCategory(categoryId: String) {
        metadataDao.deleteCustomCategory(categoryId)
    }

    suspend fun createProject(name: String, description: String, colorHex: Long) {
        if (name.isBlank()) return
        metadataDao.upsertProject(
            ProjectEntity(
                id = "proj_${UUID.randomUUID()}",
                name = name.trim(),
                description = description.trim(),
                colorHex = colorHex,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteProject(projectId: String) {
        metadataDao.deleteProject(projectId)
    }

    suspend fun exportBackupJson(): String {
        val tasks = taskDao.observeAllTasks().first()
        val snapshot = TaskBackupSnapshot(
            exportedAtMillis = System.currentTimeMillis(),
            tasks = tasks.map {
                TaskBackupItem(
                    id = it.id,
                    title = it.title,
                    description = it.description,
                    scheduledAtMillis = it.scheduledAtMillis,
                    deadlineAtMillis = it.deadlineAtMillis,
                    estimatedMinutes = it.estimatedMinutes,
                    actualMinutesSpent = it.actualMinutesSpent,
                    priority = it.priority.name,
                    status = it.status.name,
                    repeatRule = it.repeatRule.name,
                    notes = it.notes
                )
            }
        )
        return Json { prettyPrint = true }.encodeToString(snapshot)
    }

    suspend fun deleteAllUserData() {
        val active = reminderDao.getActiveScheduledReminders()
        for (r in active) {
            reminderScheduler.cancelReminder(r, "সব ডাটা মুছে ফেলা হয়েছে")
        }
        taskDao.deleteAllTasks()
        reminderDao.deleteAllReminders()
        metadataDao.deleteAllSessions()
        metadataDao.clearChatMessages()
    }
}
