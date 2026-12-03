package com.taskmate.ai.ai.model

import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskPriority
import kotlinx.serialization.Serializable

enum class AssistantIntentType {
    CREATE_REMINDER,
    CREATE_TASK,
    QUERY_TODAY_TASKS,
    QUERY_INCOMPLETE_TASKS,
    QUERY_MOST_URGENT,
    CREATE_TOMORROW_SCHEDULE,
    SNOOZE_OR_RESCHEDULE,
    COMPLETE_TASK,
    CANCEL_REMINDER,
    CLARIFICATION_NEEDED,
    GENERAL_CHAT
}

data class ParsedReminderDraft(
    val intentType: AssistantIntentType,
    val title: String,
    val description: String = "",
    val triggerAtMillis: Long? = null,
    val timezoneId: String,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val repeatIntervalDays: Int = 1,
    val repeatDaysOfWeekCsv: String = "",
    val repeatDayOfMonth: Int? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val isExplicitDateTime: Boolean = false,
    val requiresConfirmation: Boolean = false,
    val snoozeMinutes: Int? = null,
    val targetTaskQuery: String? = null,
    val ambiguityQuestionBn: String? = null,
    val directReplyBn: String? = null,
    val subtasks: List<String> = emptyList()
)

@Serializable
data class GeminiStructuredAction(
    val action: String = "general_chat",
    val title: String = "",
    val description: String = "",
    val isoDateTime: String? = null,
    val relativeMinutes: Int? = null,
    val repeatRule: String = "NONE",
    val repeatDaysOfWeek: String = "",
    val repeatDayOfMonth: Int? = null,
    val priority: String = "MEDIUM",
    val targetTaskQuery: String? = null,
    val snoozeMinutes: Int? = null,
    val subtasks: List<String> = emptyList(),
    val needsClarification: Boolean = false,
    val clarificationQuestionBn: String? = null,
    val requiresConfirmation: Boolean = false,
    val replyBn: String = ""
)

data class PendingReminderConfirmation(
    val draft: ParsedReminderDraft,
    val dateLabelBn: String,
    val timeLabelBn: String,
    val repeatLabelBn: String,
    val reminderModeLabelBn: String
)
