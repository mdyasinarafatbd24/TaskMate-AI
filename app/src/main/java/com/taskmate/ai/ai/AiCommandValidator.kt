package com.taskmate.ai.ai

import com.taskmate.ai.ai.model.AssistantIntentType
import com.taskmate.ai.ai.model.GeminiStructuredAction
import com.taskmate.ai.ai.model.ParsedReminderDraft
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskPriority
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

sealed class ValidatedAiCommand {
    data class ReadyDraft(val draft: ParsedReminderDraft) : ValidatedAiCommand()
    data class Rejected(val reasonBn: String) : ValidatedAiCommand()
}

object AiCommandValidator {

    fun validateGeminiAction(
        action: GeminiStructuredAction,
        zoneId: ZoneId,
        nowZdt: ZonedDateTime = ZonedDateTime.now(zoneId)
    ): ValidatedAiCommand {
        if (action.needsClarification) {
            val q = action.clarificationQuestionBn?.takeIf { it.isNotBlank() }
                ?: "অনুগ্রহ করে তারিখ ও নির্দিষ্ট সময়টি পরিষ্কার করে বলুন।"
            return ValidatedAiCommand.ReadyDraft(
                ParsedReminderDraft(
                    intentType = AssistantIntentType.CLARIFICATION_NEEDED,
                    title = action.title.trim(),
                    timezoneId = zoneId.id,
                    ambiguityQuestionBn = q
                )
            )
        }

        val intent = when (action.action.lowercase()) {
            "create_reminder" -> AssistantIntentType.CREATE_REMINDER
            "create_task" -> AssistantIntentType.CREATE_TASK
            "list_today_tasks", "list_reminders" -> AssistantIntentType.QUERY_TODAY_TASKS
            "list_incomplete_tasks" -> AssistantIntentType.QUERY_INCOMPLETE_TASKS
            "query_most_urgent" -> AssistantIntentType.QUERY_MOST_URGENT
            "create_tomorrow_schedule" -> AssistantIntentType.CREATE_TOMORROW_SCHEDULE
            "snooze_reminder", "reschedule_reminder" -> AssistantIntentType.SNOOZE_OR_RESCHEDULE
            "complete_task" -> AssistantIntentType.COMPLETE_TASK
            "cancel_reminder" -> AssistantIntentType.CANCEL_REMINDER
            else -> AssistantIntentType.GENERAL_CHAT
        }

        if (intent == AssistantIntentType.CREATE_REMINDER) {
            val cleanTitle = action.title.trim()
            if (cleanTitle.isBlank()) {
                return ValidatedAiCommand.Rejected("কাজের নাম স্পষ্ট পাওয়া যায়নি। কাজের নামসহ আবার বলুন।")
            }

            val triggerMillis: Long? = when {
                action.relativeMinutes != null && action.relativeMinutes in 1..10_080 -> {
                    nowZdt.plusMinutes(action.relativeMinutes.toLong()).withSecond(0).withNano(0)
                        .toInstant().toEpochMilli()
                }
                !action.isoDateTime.isNullOrBlank() -> {
                    runCatching {
                        ZonedDateTime.parse(action.isoDateTime).toInstant().toEpochMilli()
                    }.getOrNull() ?: runCatching {
                        Instant.parse(action.isoDateTime).toEpochMilli()
                    }.getOrNull()
                }
                else -> null
            }

            if (triggerMillis == null) {
                return ValidatedAiCommand.ReadyDraft(
                    ParsedReminderDraft(
                        intentType = AssistantIntentType.CLARIFICATION_NEEDED,
                        title = cleanTitle,
                        timezoneId = zoneId.id,
                        ambiguityQuestionBn = "'$cleanTitle' কাজটির জন্য সঠিক তারিখ বা সময় বুঝতে পারিনি। অনুগ্রহ করে সময়টি লিখুন।"
                    )
                )
            }

            if (triggerMillis <= nowZdt.toInstant().toEpochMilli()) {
                return ValidatedAiCommand.Rejected("AI অতীতের একটি সময় দিয়েছে। অনুগ্রহ করে ভবিষ্যতের সময় নিশ্চিত করুন।")
            }

            val repeat = runCatching { RepeatRule.valueOf(action.repeatRule.uppercase()) }
                .getOrDefault(RepeatRule.NONE)
            val priority = runCatching { TaskPriority.valueOf(action.priority.uppercase()) }
                .getOrDefault(TaskPriority.MEDIUM)

            return ValidatedAiCommand.ReadyDraft(
                ParsedReminderDraft(
                    intentType = AssistantIntentType.CREATE_REMINDER,
                    title = cleanTitle,
                    description = action.description.trim(),
                    triggerAtMillis = triggerMillis,
                    timezoneId = zoneId.id,
                    repeatRule = repeat,
                    repeatDaysOfWeekCsv = action.repeatDaysOfWeek.trim(),
                    repeatDayOfMonth = action.repeatDayOfMonth?.takeIf { it in 1..31 },
                    priority = priority,
                    isExplicitDateTime = true,
                    requiresConfirmation = action.requiresConfirmation,
                    subtasks = action.subtasks.map { it.trim() }.filter { it.isNotEmpty() }.take(8)
                )
            )
        }

        if (intent == AssistantIntentType.CANCEL_REMINDER) {
            return ValidatedAiCommand.ReadyDraft(
                ParsedReminderDraft(
                    intentType = AssistantIntentType.CANCEL_REMINDER,
                    title = action.title.trim(),
                    timezoneId = zoneId.id,
                    targetTaskQuery = action.targetTaskQuery?.trim(),
                    requiresConfirmation = true,
                    directReplyBn = action.replyBn
                )
            )
        }

        return ValidatedAiCommand.ReadyDraft(
            ParsedReminderDraft(
                intentType = intent,
                title = action.title.trim(),
                description = action.description.trim(),
                timezoneId = zoneId.id,
                snoozeMinutes = action.snoozeMinutes?.coerceIn(1, 1440),
                targetTaskQuery = action.targetTaskQuery?.trim(),
                directReplyBn = action.replyBn.takeIf { it.isNotBlank() },
                subtasks = action.subtasks.map { it.trim() }.filter { it.isNotEmpty() }.take(8)
            )
        )
    }
}
