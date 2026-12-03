package com.taskmate.ai.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.taskmate.ai.data.local.entity.CategoryEntity
import com.taskmate.ai.data.local.entity.ChatMessageEntity
import com.taskmate.ai.data.local.entity.ProjectEntity
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.data.local.entity.SubtaskEntity
import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.data.local.entity.TaskSessionEntity
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY CASE WHEN scheduledAtMillis IS NULL THEN 1 ELSE 0 END, scheduledAtMillis ASC, createdAtMillis DESC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    fun observeTaskById(taskId: String): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE status NOT IN ('COMPLETED', 'CANCELLED') ORDER BY scheduledAtMillis ASC")
    suspend fun getActiveTasks(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%' ORDER BY updatedAtMillis DESC")
    suspend fun searchTasks(query: String): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(task: TaskEntity)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("UPDATE tasks SET status = :status, completedAtMillis = :completedAtMillis, updatedAtMillis = :updatedAtMillis WHERE id = :taskId")
    suspend fun updateTaskStatus(taskId: String, status: TaskStatus, completedAtMillis: Long?, updatedAtMillis: Long)

    @Query("UPDATE tasks SET scheduledAtMillis = :newTimeMillis, postponeCount = postponeCount + 1, updatedAtMillis = :updatedAtMillis WHERE id = :taskId")
    suspend fun rescheduleTask(taskId: String, newTimeMillis: Long, updatedAtMillis: Long)

    @Query("UPDATE tasks SET actualMinutesSpent = actualMinutesSpent + :minutes, updatedAtMillis = :updatedAtMillis WHERE id = :taskId")
    suspend fun addActualMinutes(taskId: String, minutes: Int, updatedAtMillis: Long)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: String)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY sortOrder ASC")
    fun observeSubtasks(taskId: String): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtasks WHERE taskId = :taskId ORDER BY sortOrder ASC")
    suspend fun getSubtasks(taskId: String): List<SubtaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtask(subtask: SubtaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubtasks(subtasks: List<SubtaskEntity>)

    @Query("UPDATE subtasks SET isCompleted = :completed WHERE id = :subtaskId")
    suspend fun setSubtaskCompleted(subtaskId: String, completed: Boolean)

    @Query("DELETE FROM subtasks WHERE id = :subtaskId")
    suspend fun deleteSubtask(subtaskId: String)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY triggerAtMillis ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE alarmStatus IN ('PENDING', 'SCHEDULED_EXACT', 'SCHEDULED_INEXACT', 'SNOOZED') AND isPaused = 0 ORDER BY triggerAtMillis ASC")
    fun observeUpcomingReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE taskId = :taskId ORDER BY triggerAtMillis ASC")
    fun observeRemindersForTask(taskId: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :reminderId LIMIT 1")
    suspend fun getReminderById(reminderId: String): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE taskId = :taskId")
    suspend fun getRemindersForTask(taskId: String): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE alarmStatus IN ('PENDING', 'SCHEDULED_EXACT', 'SCHEDULED_INEXACT', 'SNOOZED') AND isPaused = 0 ORDER BY triggerAtMillis ASC")
    suspend fun getActiveScheduledReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE taskId = :taskId AND triggerAtMillis = :triggerAtMillis AND alarmStatus IN ('PENDING', 'SCHEDULED_EXACT', 'SCHEDULED_INEXACT', 'SNOOZED') LIMIT 1")
    suspend fun findDuplicateActiveReminder(taskId: String, triggerAtMillis: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity)

    @Query("UPDATE reminders SET alarmStatus = :status, lastDeliveryResult = :result, lastError = :error, lastTriggeredAtMillis = :triggeredAt WHERE id = :reminderId")
    suspend fun updateDeliveryOutcome(
        reminderId: String,
        status: AlarmStatus,
        result: String,
        error: String?,
        triggeredAt: Long?
    )

    @Query("UPDATE reminders SET triggerAtMillis = :newTriggerMillis, alarmStatus = :status, lastDeliveryResult = :result, lastError = NULL WHERE id = :reminderId")
    suspend fun updateReminderTrigger(
        reminderId: String,
        newTriggerMillis: Long,
        status: AlarmStatus,
        result: String
    )

    @Query("UPDATE reminders SET isPaused = :paused, alarmStatus = :status WHERE id = :reminderId")
    suspend fun setReminderPaused(reminderId: String, paused: Boolean, status: AlarmStatus)

    @Query("UPDATE reminders SET alarmStatus = 'CANCELLED', lastDeliveryResult = :reason WHERE taskId = :taskId AND alarmStatus IN ('PENDING', 'SCHEDULED_EXACT', 'SCHEDULED_INEXACT', 'SNOOZED')")
    suspend fun cancelRemindersForTask(taskId: String, reason: String)

    @Query("DELETE FROM reminders WHERE id = :reminderId")
    suspend fun deleteReminderById(reminderId: String)

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()
}

@Dao
interface MetadataDao {
    @Query("SELECT * FROM categories ORDER BY isDefault DESC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoriesIgnore(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :categoryId AND isDefault = 0")
    suspend fun deleteCustomCategory(categoryId: String)

    @Query("SELECT * FROM projects ORDER BY createdAtMillis DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: String)

    @Query("SELECT * FROM task_sessions ORDER BY startedAtMillis DESC")
    fun observeAllSessions(): Flow<List<TaskSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: TaskSessionEntity)

    @Query("DELETE FROM task_sessions")
    suspend fun deleteAllSessions()

    @Query("SELECT * FROM chat_messages ORDER BY createdAtMillis ASC")
    fun observeChatMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearChatMessages()
}
