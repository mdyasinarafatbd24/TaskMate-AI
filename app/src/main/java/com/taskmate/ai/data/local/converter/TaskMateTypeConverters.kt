package com.taskmate.ai.data.local.converter

import androidx.room.TypeConverter
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.model.ReminderKind
import com.taskmate.ai.domain.model.ReminderMode
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.model.TaskStatus

class TaskMateTypeConverters {
    @TypeConverter
    fun fromTaskPriority(value: TaskPriority): String = value.name

    @TypeConverter
    fun toTaskPriority(value: String): TaskPriority =
        runCatching { TaskPriority.valueOf(value) }.getOrDefault(TaskPriority.MEDIUM)

    @TypeConverter
    fun fromTaskStatus(value: TaskStatus): String = value.name

    @TypeConverter
    fun toTaskStatus(value: String): TaskStatus =
        runCatching { TaskStatus.valueOf(value) }.getOrDefault(TaskStatus.PLANNED)

    @TypeConverter
    fun fromRepeatRule(value: RepeatRule): String = value.name

    @TypeConverter
    fun toRepeatRule(value: String): RepeatRule =
        runCatching { RepeatRule.valueOf(value) }.getOrDefault(RepeatRule.NONE)

    @TypeConverter
    fun fromReminderMode(value: ReminderMode): String = value.name

    @TypeConverter
    fun toReminderMode(value: String): ReminderMode =
        runCatching { ReminderMode.valueOf(value) }.getOrDefault(ReminderMode.SMART_FOLLOW_UP)

    @TypeConverter
    fun fromAlarmStatus(value: AlarmStatus): String = value.name

    @TypeConverter
    fun toAlarmStatus(value: String): AlarmStatus =
        runCatching { AlarmStatus.valueOf(value) }.getOrDefault(AlarmStatus.PENDING)

    @TypeConverter
    fun fromReminderKind(value: ReminderKind): String = value.name

    @TypeConverter
    fun toReminderKind(value: String): ReminderKind =
        runCatching { ReminderKind.valueOf(value) }.getOrDefault(ReminderKind.TASK_PRIMARY)
}
