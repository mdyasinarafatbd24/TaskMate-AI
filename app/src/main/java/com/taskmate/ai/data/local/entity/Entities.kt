package com.taskmate.ai.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.model.ReminderKind
import com.taskmate.ai.domain.model.ReminderMode
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.model.TaskStatus

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["status"]),
        Index(value = ["scheduledAtMillis"]),
        Index(value = ["categoryId"]),
        Index(value = ["projectId"])
    ]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String = "",
    val createdAtMillis: Long,
    val scheduledAtMillis: Long? = null,
    val deadlineAtMillis: Long? = null,
    val estimatedMinutes: Int = 30,
    val actualMinutesSpent: Int = 0,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val categoryId: String? = null,
    val projectId: String? = null,
    val tagsCsv: String = "",
    val status: TaskStatus = TaskStatus.PLANNED,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val repeatIntervalDays: Int = 1,
    val repeatDaysOfWeekCsv: String = "",
    val repeatDayOfMonth: Int? = null,
    val reminderMode: ReminderMode = ReminderMode.SMART_FOLLOW_UP,
    val reminderOffsetMinutes: Int = 0,
    val timezoneId: String = "Asia/Dhaka",
    val completedAtMillis: Long? = null,
    val postponeCount: Int = 0,
    val notes: String = "",
    val updatedAtMillis: Long = createdAtMillis
)

@Entity(
    tableName = "subtasks",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskId"])]
)
data class SubtaskEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val title: String,
    val isCompleted: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["taskId"]),
        Index(value = ["triggerAtMillis"]),
        Index(value = ["alarmStatus"]),
        Index(value = ["alarmRequestCode"], unique = true)
    ]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val taskId: String? = null,
    val title: String,
    val description: String = "",
    val triggerAtMillis: Long,
    val timezoneId: String = "Asia/Dhaka",
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val repeatIntervalDays: Int = 1,
    val repeatDaysOfWeekCsv: String = "",
    val repeatDayOfMonth: Int? = null,
    val alarmRequestCode: Int,
    val alarmStatus: AlarmStatus = AlarmStatus.PENDING,
    val reminderKind: ReminderKind = ReminderKind.TASK_PRIMARY,
    val followUpAttempt: Int = 0,
    val maxFollowUpAttempts: Int = 3,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val isPaused: Boolean = false,
    val createdAtMillis: Long,
    val lastDeliveryResult: String = "অপেক্ষমাণ",
    val lastError: String? = null,
    val lastTriggeredAtMillis: Long? = null
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorHex: Long,
    val iconName: String,
    val isDefault: Boolean = false
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val colorHex: Long,
    val createdAtMillis: Long
)

@Entity(
    tableName = "task_sessions",
    indices = [Index(value = ["taskId"]), Index(value = ["startedAtMillis"])]
)
data class TaskSessionEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val startedAtMillis: Long,
    val endedAtMillis: Long? = null,
    val durationMinutes: Int = 0,
    val completedTask: Boolean = false
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val content: String,
    val createdAtMillis: Long,
    val linkedTaskId: String? = null,
    val linkedReminderId: String? = null,
    val cardTitle: String? = null,
    val cardDateLabel: String? = null,
    val cardTimeLabel: String? = null,
    val cardAlarmStatus: String? = null,
    val isError: Boolean = false,
    val needsPermissionFix: Boolean = false
)
