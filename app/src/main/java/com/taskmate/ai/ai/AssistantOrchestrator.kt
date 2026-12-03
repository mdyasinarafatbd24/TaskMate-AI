package com.taskmate.ai.ai

import android.content.Context
import com.taskmate.ai.ai.model.AssistantIntentType
import com.taskmate.ai.ai.model.ParsedReminderDraft
import com.taskmate.ai.ai.model.PendingReminderConfirmation
import com.taskmate.ai.data.datastore.SettingsRepository
import com.taskmate.ai.data.local.TaskMateDatabase
import com.taskmate.ai.data.local.entity.ChatMessageEntity
import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.data.repository.TaskRepository
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskStatus
import com.taskmate.ai.domain.planner.DailyPlannerEngine
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import com.taskmate.ai.reminder.AlarmScheduleResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.ZoneId
import java.util.UUID

data class AssistantTurnResult(
    val pendingConfirmation: PendingReminderConfirmation? = null,
    val statusNoticeBn: String? = null
)

class AssistantOrchestrator(
    private val context: Context,
    private val taskRepository: TaskRepository,
    private val database: TaskMateDatabase,
    private val settingsRepository: SettingsRepository,
    private val parser: BanglaReminderParser,
    private val geminiClient: FirebaseGeminiClient
) {
    private val chatDao = database.metadataDao()

    fun observeMessages(): Flow<List<ChatMessageEntity>> = chatDao.observeChatMessages()

    fun isOnline(): Boolean = geminiClient.isOnline()
    fun isGeminiReady(): Boolean = geminiClient.isOnline() && geminiClient.isFirebaseConfigured()

    suspend fun clearChat() {
        chatDao.clearChatMessages()
    }

    suspend fun handleUserMessage(rawMessage: String): AssistantTurnResult {
        val text = rawMessage.trim()
        if (text.isBlank()) return AssistantTurnResult()

        val now = System.currentTimeMillis()
        chatDao.insertChatMessage(
            ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                role = "user",
                content = text,
                createdAtMillis = now
            )
        )

        val settings = settingsRepository.settingsFlow.first()
        val zoneId = runCatching { ZoneId.of(settings.timezoneId) }.getOrDefault(ZoneId.systemDefault())
        val activeTasks = taskRepository.getActiveTasks()

        // Try Gemini first when online & configured, validate output, and fall back seamlessly to local Bangla parser
        var statusNotice: String? = null
        val draft: ParsedReminderDraft = if (geminiClient.isOnline() && geminiClient.isFirebaseConfigured()) {
            val summaryText = buildActiveTasksContext(activeTasks, zoneId)
            when (val res = geminiClient.interpretUserMessage(text, summaryText, zoneId)) {
                is GeminiCallResult.Success -> {
                    when (val validated = AiCommandValidator.validateGeminiAction(res.action, zoneId)) {
                        is ValidatedAiCommand.ReadyDraft -> validated.draft
                        is ValidatedAiCommand.Rejected -> {
                            insertAssistantText(validated.reasonBn, isError = true)
                            return AssistantTurnResult(statusNoticeBn = validated.reasonBn)
                        }
                    }
                }
                is GeminiCallResult.Unavailable -> {
                    statusNotice = res.reasonBn
                    parser.parse(text, zoneId)
                }
                is GeminiCallResult.Error -> {
                    statusNotice = res.reasonBn
                    parser.parse(text, zoneId)
                }
            }
        } else {
            if (!geminiClient.isOnline()) {
                statusNotice = "অফলাইন মোড: ইন্টারনেট ছাড়াই লোকাল বাংলা AI পার্সার কাজ করছে।"
            }
            parser.parse(text, zoneId)
        }

        return executeDraft(draft, activeTasks, zoneId, settings.autoScheduleExplicitReminders, statusNotice)
    }

    suspend fun confirmPendingReminder(pending: PendingReminderConfirmation): AssistantTurnResult {
        val settings = settingsRepository.settingsFlow.first()
        val zoneId = runCatching { ZoneId.of(settings.timezoneId) }.getOrDefault(ZoneId.systemDefault())
        return saveAndScheduleReminder(pending.draft, zoneId)
    }

    suspend fun cancelPendingConfirmation() {
        insertAssistantText("ঠিক আছে, রিমাইন্ডারটি বাতিল করা হয়েছে। চাইলে সময় পরিবর্তন করে আবার বলতে পারেন।")
    }

    private suspend fun executeDraft(
        draft: ParsedReminderDraft,
        activeTasks: List<TaskEntity>,
        zoneId: ZoneId,
        autoScheduleExplicit: Boolean,
        statusNotice: String?
    ): AssistantTurnResult {
        return when (draft.intentType) {
            AssistantIntentType.CLARIFICATION_NEEDED -> {
                insertAssistantText(
                    draft.ambiguityQuestionBn ?: "অনুগ্রহ করে তারিখ ও সময় আরেকটু স্পষ্ট করে বলুন।"
                )
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.CREATE_REMINDER -> {
                val trigger = draft.triggerAtMillis
                if (trigger == null) {
                    insertAssistantText("নির্দিষ্ট সময় না পাওয়ায় রিমাইন্ডার তৈরি করা যায়নি। অনুগ্রহ করে সময়টি উল্লেখ করুন।")
                    return AssistantTurnResult(statusNoticeBn = statusNotice)
                }

                if (draft.requiresConfirmation || !autoScheduleExplicit) {
                    val preview = PendingReminderConfirmation(
                        draft = draft,
                        dateLabelBn = BanglaDateTimeFormatter.formatRelativeDateBn(trigger, zoneId),
                        timeLabelBn = BanglaDateTimeFormatter.formatTimeBn(trigger, zoneId),
                        repeatLabelBn = draft.repeatRule.labelBn,
                        reminderModeLabelBn = "অ্যালার্ম ও ভাইব্রেশন"
                    )
                    insertAssistantText("রিমাইন্ডারটি নিশ্চিত করার আগে নিচের তথ্য দেখে নিন:")
                    return AssistantTurnResult(pendingConfirmation = preview, statusNoticeBn = statusNotice)
                }

                val result = saveAndScheduleReminder(draft, zoneId)
                result.copy(statusNoticeBn = statusNotice ?: result.statusNoticeBn)
            }

            AssistantIntentType.CREATE_TASK -> {
                val outcome = taskRepository.createOrUpdateTaskWithReminder(
                    title = draft.title.ifBlank { "নতুন কাজ" },
                    description = draft.description,
                    priority = draft.priority,
                    status = TaskStatus.INBOX,
                    scheduleReminder = false
                )
                insertAssistantText("নতুন কাজ সংরক্ষণ করা হয়েছে: '${outcome.task.title}' (ইনবক্সে)।")
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.QUERY_TODAY_TASKS -> {
                val now = System.currentTimeMillis()
                val today = java.time.Instant.ofEpochMilli(now).atZone(zoneId).toLocalDate()
                val todayTasks = activeTasks.filter { t ->
                    val ref = t.scheduledAtMillis ?: t.deadlineAtMillis ?: t.createdAtMillis
                    java.time.Instant.ofEpochMilli(ref).atZone(zoneId).toLocalDate() == today
                }
                val reply = if (todayTasks.isEmpty()) {
                    "আজকের জন্য আপনার কোনো নির্ধারিত কাজ নেই। নতুন রিমাইন্ডার যোগ করতে পারেন।"
                } else {
                    buildString {
                        append("আজ আপনার ${BanglaDateTimeFormatter.toBanglaNumber(todayTasks.size)}টি সক্রিয় কাজ আছে:\n")
                        todayTasks.forEachIndexed { idx, t ->
                            val timeStr = t.scheduledAtMillis?.let { BanglaDateTimeFormatter.formatTimeBn(it, zoneId) } ?: "সময় নির্ধারিত নয়"
                            append("${BanglaDateTimeFormatter.toBanglaNumber(idx + 1)}. ${t.title} — $timeStr\n")
                        }
                    }.trim()
                }
                insertAssistantText(reply)
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.QUERY_INCOMPLETE_TASKS -> {
                val reply = if (activeTasks.isEmpty()) {
                    "দারুণ! আপনার কোনো অসমাপ্ত কাজ বাকি নেই।"
                } else {
                    buildString {
                        append("মোট ${BanglaDateTimeFormatter.toBanglaNumber(activeTasks.size)}টি অসমাপ্ত কাজ রয়েছে:\n")
                        activeTasks.take(8).forEachIndexed { idx, t ->
                            val timeStr = t.scheduledAtMillis?.let { BanglaDateTimeFormatter.formatDateTimeBn(it, zoneId) } ?: "সময় নেই"
                            append("${BanglaDateTimeFormatter.toBanglaNumber(idx + 1)}. ${t.title} ($timeStr)\n")
                        }
                    }.trim()
                }
                insertAssistantText(reply)
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.QUERY_MOST_URGENT -> {
                val top = activeTasks.maxWithOrNull(
                    compareBy<TaskEntity> { it.priority.sortRank }
                        .thenByDescending { -(it.scheduledAtMillis ?: Long.MAX_VALUE) }
                )
                val reply = if (top == null) {
                    "এই মুহূর্তে কোনো জরুরি কাজ তালিকায় নেই।"
                } else {
                    val timeLabel = top.scheduledAtMillis?.let { BanglaDateTimeFormatter.formatDateTimeBn(it, zoneId) } ?: "সময় নির্ধারিত নয়"
                    "সবচেয়ে জরুরি কাজ: '${top.title}' (অগ্রাধিকার: ${top.priority.labelBn}, সময়: $timeLabel)।"
                }
                insertAssistantText(reply)
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.CREATE_TOMORROW_SCHEDULE -> {
                val allTasks = database.taskDao().getActiveTasks()
                val plan = DailyPlannerEngine.buildPlan(allTasks, zoneId)
                val reply = buildString {
                    append("আগামীকালের (${BanglaDateTimeFormatter.formatFullDateWithDayBn(plan.targetDate)}) প্রস্তাবিত পরিকল্পনা:\n\n")
                    if (plan.tomorrowTasks.isNotEmpty()) {
                        append("নির্ধারিত কাজ (${BanglaDateTimeFormatter.toBanglaNumber(plan.tomorrowTasks.size)}টি):\n")
                        plan.tomorrowTasks.forEachIndexed { i, t ->
                            val tm = t.scheduledAtMillis?.let { BanglaDateTimeFormatter.formatTimeBn(it, zoneId) } ?: ""
                            append("${BanglaDateTimeFormatter.toBanglaNumber(i + 1)}. ${t.title} ($tm)\n")
                        }
                        append("\n")
                    }
                    if (plan.incompleteTodayTasks.isNotEmpty()) {
                        append("আজকের বাকি থাকা কাজ: ${BanglaDateTimeFormatter.toBanglaNumber(plan.incompleteTodayTasks.size)}টি। ")
                    }
                    if (plan.freeSlots.isNotEmpty()) {
                        append("ফাঁকা সময়: ${plan.freeSlots.joinToString(", ") { it.labelBn }}।\n")
                    }
                    append(plan.breakSuggestionBn)
                }
                insertAssistantText(reply)
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.SNOOZE_OR_RESCHEDULE -> {
                val mins = draft.snoozeMinutes ?: 30
                val target = findTargetTask(activeTasks, draft.targetTaskQuery)
                if (target == null) {
                    insertAssistantText("কোন কাজটি পেছাতে চান তা খুঁজে পাওয়া যায়নি। কাজের নাম উল্লেখ করে আবার বলুন।")
                } else {
                    val baseTime = (target.scheduledAtMillis ?: System.currentTimeMillis()).coerceAtLeast(System.currentTimeMillis())
                    val newTime = baseTime + mins * 60_000L
                    when (val res = taskRepository.rescheduleTask(target.id, newTime)) {
                        is AlarmScheduleResult.Scheduled -> {
                            val label = BanglaDateTimeFormatter.formatDateTimeBn(newTime, zoneId)
                            insertAssistantText("'${target.title}' কাজটি ${BanglaDateTimeFormatter.toBanglaNumber(mins)} মিনিট পিছিয়ে '$label'-এ নতুন অ্যালার্ম সেট করা হয়েছে।")
                        }
                        is AlarmScheduleResult.Failed -> {
                            insertAssistantText(
                                "কাজ আপডেট হয়েছে, কিন্তু অ্যালার্ম শিডিউল করা যায়নি: ${res.reasonBn}",
                                isError = true,
                                needsPermissionFix = res.requiresPermissionFix
                            )
                        }
                    }
                }
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.COMPLETE_TASK -> {
                val target = findTargetTask(activeTasks, draft.targetTaskQuery)
                if (target == null) {
                    insertAssistantText("সম্পন্ন করার মতো সংশ্লিষ্ট কাজ খুঁজে পাওয়া যায়নি।")
                } else {
                    taskRepository.completeTask(target.id)
                    insertAssistantText("'${target.title}' কাজটি সম্পন্ন হিসেবে চিহ্নিত করা হয়েছে এবং ভবিষ্যৎ রিমাইন্ডার বন্ধ করা হয়েছে।")
                }
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.CANCEL_REMINDER -> {
                insertAssistantText("নিরাপত্তার জন্য একাধিক বা গুরুত্বপূর্ণ রিমাইন্ডার চ্যাট থেকে সরাসরি মুছে ফেলা হয় না। নির্দিষ্ট কাজটি খুললে 'বাতিল/মুছুন' বাটন থেকে নিশ্চিত করে বাতিল করতে পারবেন।")
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }

            AssistantIntentType.GENERAL_CHAT -> {
                insertAssistantText(
                    draft.directReplyBn
                        ?: "আমি আপনার TaskMate AI সহকারী। যেকোনো কাজের সময় লিখলেই আমি ডাটাবেসে সেভ করে আসল Android অ্যালার্ম সেট করে দেব।"
                )
                AssistantTurnResult(statusNoticeBn = statusNotice)
            }
        }
    }

    private suspend fun saveAndScheduleReminder(
        draft: ParsedReminderDraft,
        zoneId: ZoneId
    ): AssistantTurnResult {
        val triggerAt = draft.triggerAtMillis ?: return AssistantTurnResult()
        val outcome = taskRepository.createOrUpdateTaskWithReminder(
            title = draft.title,
            description = draft.description,
            scheduledAtMillis = triggerAt,
            priority = draft.priority,
            repeatRule = draft.repeatRule,
            repeatIntervalDays = draft.repeatIntervalDays,
            repeatDaysOfWeekCsv = draft.repeatDaysOfWeekCsv,
            repeatDayOfMonth = draft.repeatDayOfMonth,
            timezoneId = zoneId.id,
            subtaskTitles = draft.subtasks,
            scheduleReminder = true
        )

        val dateLabel = BanglaDateTimeFormatter.formatRelativeDateBn(triggerAt, zoneId)
        val timeLabel = BanglaDateTimeFormatter.formatTimeBn(triggerAt, zoneId)
        val repeatSuffix = if (draft.repeatRule != RepeatRule.NONE) " (${draft.repeatRule.labelBn})" else ""

        when (val sched = outcome.scheduleResult) {
            is AlarmScheduleResult.Scheduled -> {
                chatDao.insertChatMessage(
                    ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = "রিমাইন্ডার তৈরি হয়েছে",
                        createdAtMillis = System.currentTimeMillis(),
                        linkedTaskId = outcome.task.id,
                        linkedReminderId = outcome.reminder?.id,
                        cardTitle = outcome.task.title,
                        cardDateLabel = dateLabel + repeatSuffix,
                        cardTimeLabel = timeLabel,
                        cardAlarmStatus = sched.messageBn,
                        isError = false,
                        needsPermissionFix = false
                    )
                )
            }
            is AlarmScheduleResult.Failed -> {
                chatDao.insertChatMessage(
                    ChatMessageEntity(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = "রিমাইন্ডার সংরক্ষিত হয়েছে, কিন্তু অ্যালার্ম চালু করা যায়নি।",
                        createdAtMillis = System.currentTimeMillis(),
                        linkedTaskId = outcome.task.id,
                        linkedReminderId = outcome.reminder?.id,
                        cardTitle = outcome.task.title,
                        cardDateLabel = dateLabel,
                        cardTimeLabel = timeLabel,
                        cardAlarmStatus = sched.reasonBn,
                        isError = true,
                        needsPermissionFix = true
                    )
                )
            }
            null -> {
                insertAssistantText("কাজটি সংরক্ষিত হয়েছে, তবে কোনো অ্যালার্ম নির্ধারণ করা হয়নি।")
            }
        }
        return AssistantTurnResult()
    }

    private fun findTargetTask(tasks: List<TaskEntity>, query: String?): TaskEntity? {
        if (tasks.isEmpty()) return null
        if (!query.isNullOrBlank()) {
            val match = tasks.firstOrNull { it.title.contains(query, ignoreCase = true) }
            if (match != null) return match
        }
        return tasks.firstOrNull { it.scheduledAtMillis != null } ?: tasks.firstOrNull()
    }

    private fun buildActiveTasksContext(tasks: List<TaskEntity>, zoneId: ZoneId): String {
        if (tasks.isEmpty()) return "No active tasks."
        return tasks.take(12).joinToString("\n") { t ->
            val time = t.scheduledAtMillis?.let { BanglaDateTimeFormatter.formatDateTimeBn(it, zoneId) } ?: "Unscheduled"
            "- [${t.priority.name}] ${t.title} ($time)"
        }
    }

    suspend fun buildDashboardSummary(tasks: List<TaskEntity>, zoneId: ZoneId): String {
        val active = tasks.filter { it.status != TaskStatus.COMPLETED && it.status != TaskStatus.CANCELLED }
        if (active.isEmpty()) {
            return "আজ আপনার কোনো বাকি কাজ নেই। নতুন একটি রিমাইন্ডার যোগ করে দিনটি শুরু করুন।"
        }
        val nextScheduled = active
            .filter { it.scheduledAtMillis != null && it.scheduledAtMillis >= System.currentTimeMillis() }
            .minByOrNull { it.scheduledAtMillis!! }

        val localSummary = buildString {
            append("আজ ও চলমান মোট ${BanglaDateTimeFormatter.toBanglaNumber(active.size)}টি সক্রিয় কাজ আছে।")
            if (nextScheduled?.scheduledAtMillis != null) {
                append(" পরবর্তী রিমাইন্ডার ${BanglaDateTimeFormatter.formatDateTimeBn(nextScheduled.scheduledAtMillis, zoneId)} (${nextScheduled.title})।")
            }
        }

        if (geminiClient.isOnline() && geminiClient.isFirebaseConfigured()) {
            val aiText = geminiClient.generateDailySummary(buildActiveTasksContext(active, zoneId), zoneId)
            if (!aiText.isNullOrBlank()) return aiText
        }
        return localSummary
    }

    private suspend fun insertAssistantText(
        content: String,
        isError: Boolean = false,
        needsPermissionFix: Boolean = false
    ) {
        chatDao.insertChatMessage(
            ChatMessageEntity(
                id = UUID.randomUUID().toString(),
                role = "assistant",
                content = content,
                createdAtMillis = System.currentTimeMillis(),
                isError = isError,
                needsPermissionFix = needsPermissionFix
            )
        )
    }
}
