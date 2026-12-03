package com.taskmate.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taskmate.ai.TaskMateApplication
import com.taskmate.ai.ai.model.PendingReminderConfirmation
import com.taskmate.ai.data.datastore.UserSettings
import com.taskmate.ai.data.local.entity.CategoryEntity
import com.taskmate.ai.data.local.entity.ChatMessageEntity
import com.taskmate.ai.data.local.entity.ProjectEntity
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.data.local.entity.SubtaskEntity
import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.data.local.entity.TaskSessionEntity
import com.taskmate.ai.domain.model.ReminderMode
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.model.TaskStatus
import com.taskmate.ai.domain.model.ThemeModeOption
import com.taskmate.ai.domain.planner.DailyPlanSummary
import com.taskmate.ai.domain.planner.DailyPlannerEngine
import com.taskmate.ai.domain.planner.ProductivityStats
import com.taskmate.ai.domain.planner.ProductivityStatsCalculator
import com.taskmate.ai.reminder.AlarmScheduleResult
import com.taskmate.ai.reminder.AndroidReminderScheduler
import com.taskmate.ai.reminder.NotificationPostResult
import com.taskmate.ai.reminder.ReminderPermissionStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

data class TestAlarmUiState(
    val isRunning: Boolean = false,
    val countdownSeconds: Int = 0,
    val statusMessage: String? = null,
    val isSuccess: Boolean? = null
)

data class FocusTimerUiState(
    val taskId: String? = null,
    val taskTitle: String = "ফোকাস সেশন",
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val sessionStartedMillis: Long? = null,
    val completedSessionNotice: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TaskMateApplication
    private val taskRepo = app.taskRepository
    private val settingsRepo = app.settingsRepository
    private val scheduler = app.reminderScheduler
    val permissionChecker = app.permissionChecker
    private val notificationManager = app.notificationManager
    private val assistant = app.assistantOrchestrator

    val settings: StateFlow<UserSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    val allTasks: StateFlow<List<TaskEntity>> = taskRepo.observeAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allReminders: StateFlow<List<ReminderEntity>> = taskRepo.observeAllReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val upcomingReminders: StateFlow<List<ReminderEntity>> = taskRepo.observeUpcomingReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = taskRepo.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val projects: StateFlow<List<ProjectEntity>> = taskRepo.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val sessions: StateFlow<List<TaskSessionEntity>> = taskRepo.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = assistant.observeMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _permissionStatus = MutableStateFlow(permissionChecker.checkStatus())
    val permissionStatus: StateFlow<ReminderPermissionStatus> = _permissionStatus.asStateFlow()

    private val _dashboardSummary = MutableStateFlow("আজকের কাজের সারসংক্ষেপ তৈরি হচ্ছে...")
    val dashboardSummary: StateFlow<String> = _dashboardSummary.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingReminderConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingReminderConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _aiNotice = MutableStateFlow<String?>(null)
    val aiNotice: StateFlow<String?> = _aiNotice.asStateFlow()

    private val _testAlarmState = MutableStateFlow(TestAlarmUiState())
    val testAlarmState: StateFlow<TestAlarmUiState> = _testAlarmState.asStateFlow()

    private val _focusState = MutableStateFlow(FocusTimerUiState())
    val focusState: StateFlow<FocusTimerUiState> = _focusState.asStateFlow()

    private val _uiFeedback = MutableStateFlow<String?>(null)
    val uiFeedback: StateFlow<String?> = _uiFeedback.asStateFlow()

    private var testCountdownJob: Job? = null
    private var focusTimerJob: Job? = null

    val stats: StateFlow<ProductivityStats> = combine(allTasks, settings) { tasks, s ->
        val zone = runCatching { ZoneId.of(s.timezoneId) }.getOrDefault(ZoneId.systemDefault())
        ProductivityStatsCalculator.calculate(tasks, zone)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ProductivityStatsCalculator.calculate(emptyList())
    )

    val dailyPlan: StateFlow<DailyPlanSummary> = combine(allTasks, settings) { tasks, s ->
        val zone = runCatching { ZoneId.of(s.timezoneId) }.getOrDefault(ZoneId.systemDefault())
        DailyPlannerEngine.buildPlan(tasks, zone)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        DailyPlannerEngine.buildPlan(emptyList(), ZoneId.systemDefault())
    )

    init {
        viewModelScope.launch {
            combine(allTasks, settings) { tasks, s -> tasks to s }.collect { (tasks, s) ->
                val zone = runCatching { ZoneId.of(s.timezoneId) }.getOrDefault(ZoneId.systemDefault())
                _dashboardSummary.value = assistant.buildDashboardSummary(tasks, zone)
            }
        }
    }

    fun refreshPermissions() {
        _permissionStatus.value = permissionChecker.checkStatus()
    }

    fun clearUiFeedback() {
        _uiFeedback.value = null
    }

    fun observeTask(taskId: String): Flow<TaskEntity?> = taskRepo.observeTaskById(taskId)
    fun observeSubtasks(taskId: String): Flow<List<SubtaskEntity>> = taskRepo.observeSubtasks(taskId)
    fun observeTaskReminders(taskId: String): Flow<List<ReminderEntity>> = taskRepo.observeRemindersForTask(taskId)

    fun isOnline(): Boolean = assistant.isOnline()
    fun isGeminiReady(): Boolean = assistant.isGeminiReady()

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingCompleted(true) }
    }

    fun markPermissionSetupSeen() {
        viewModelScope.launch { settingsRepo.setPermissionSetupSeen(true) }
    }

    fun quickAddTask(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val outcome = taskRepo.createOrUpdateTaskWithReminder(
                title = title,
                scheduleReminder = false
            )
            _uiFeedback.value = "'${outcome.task.title}' কাজটি ইনবক্সে যোগ হয়েছে।"
        }
    }

    fun saveTaskAndReminder(
        existingTaskId: String?,
        title: String,
        description: String,
        scheduledAtMillis: Long?,
        deadlineAtMillis: Long?,
        estimatedMinutes: Int,
        priority: TaskPriority,
        categoryId: String?,
        projectId: String?,
        tagsCsv: String,
        status: TaskStatus,
        repeatRule: RepeatRule,
        repeatIntervalDays: Int,
        repeatDaysOfWeekCsv: String,
        repeatDayOfMonth: Int?,
        reminderMode: ReminderMode,
        reminderOffsetMinutes: Int,
        notes: String,
        subtaskTitles: List<String>,
        enableReminder: Boolean,
        onSaved: (Boolean, String) -> Unit
    ) {
        if (title.isBlank()) {
            onSaved(false, "কাজের শিরোনাম খালি রাখা যাবে না।")
            return
        }
        viewModelScope.launch {
            val outcome = taskRepo.createOrUpdateTaskWithReminder(
                existingTaskId = existingTaskId,
                title = title,
                description = description,
                scheduledAtMillis = scheduledAtMillis,
                deadlineAtMillis = deadlineAtMillis,
                estimatedMinutes = estimatedMinutes,
                priority = priority,
                categoryId = categoryId,
                projectId = projectId,
                tagsCsv = tagsCsv,
                status = status,
                repeatRule = repeatRule,
                repeatIntervalDays = repeatIntervalDays,
                repeatDaysOfWeekCsv = repeatDaysOfWeekCsv,
                repeatDayOfMonth = repeatDayOfMonth,
                reminderMode = reminderMode,
                reminderOffsetMinutes = reminderOffsetMinutes,
                notes = notes,
                subtaskTitles = subtaskTitles,
                scheduleReminder = enableReminder && scheduledAtMillis != null
            )

            val (ok, msg) = when (val sched = outcome.scheduleResult) {
                is AlarmScheduleResult.Scheduled -> true to "কাজ সংরক্ষিত এবং ${sched.messageBn}"
                is AlarmScheduleResult.Failed -> false to "কাজ সংরক্ষিত হয়েছে, কিন্তু অ্যালার্ম শিডিউল হয়নি: ${sched.reasonBn}"
                null -> true to "কাজটি সংরক্ষণ করা হয়েছে।"
            }
            _uiFeedback.value = msg
            onSaved(ok, msg)
        }
    }

    fun toggleTaskCompletion(task: TaskEntity) {
        viewModelScope.launch {
            if (task.status == TaskStatus.COMPLETED) {
                taskRepo.reopenTask(task.id)
                _uiFeedback.value = "'${task.title}' পুনরায় সক্রিয় করা হয়েছে।"
            } else {
                taskRepo.completeTask(task.id)
                _uiFeedback.value = "'${task.title}' সম্পন্ন হয়েছে এবং ভবিষ্যৎ রিমাইন্ডার বন্ধ করা হয়েছে।"
            }
        }
    }

    fun startTask(taskId: String) {
        viewModelScope.launch {
            taskRepo.startTask(taskId)
            val task = taskRepo.getTaskById(taskId)
            if (task != null) {
                loadTaskIntoFocusTimer(task)
            }
        }
    }

    fun pauseTask(taskId: String) {
        viewModelScope.launch { taskRepo.pauseTask(taskId) }
    }

    fun snoozeTaskByMinutes(taskId: String, minutes: Int) {
        viewModelScope.launch {
            val task = taskRepo.getTaskById(taskId) ?: return@launch
            val base = (task.scheduledAtMillis ?: System.currentTimeMillis()).coerceAtLeast(System.currentTimeMillis())
            val newTime = base + minutes * 60_000L
            when (val res = taskRepo.rescheduleTask(taskId, newTime)) {
                is AlarmScheduleResult.Scheduled -> _uiFeedback.value = "${minutes} মিনিটের জন্য স্নুজ ও নতুন অ্যালার্ম সেট হয়েছে।"
                is AlarmScheduleResult.Failed -> _uiFeedback.value = "স্নুজ অ্যালার্ম ব্যর্থ: ${res.reasonBn}"
            }
        }
    }

    fun rescheduleTask(taskId: String, newTriggerMillis: Long) {
        viewModelScope.launch {
            when (val res = taskRepo.rescheduleTask(taskId, newTriggerMillis)) {
                is AlarmScheduleResult.Scheduled -> _uiFeedback.value = "নতুন সময়ে অ্যালার্ম শিডিউল হয়েছে।"
                is AlarmScheduleResult.Failed -> _uiFeedback.value = res.reasonBn
            }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            taskRepo.deleteTask(taskId)
            _uiFeedback.value = "কাজ ও সংশ্লিষ্ট অ্যালার্ম মুছে ফেলা হয়েছে।"
        }
    }

    fun addSubtask(taskId: String, title: String) {
        viewModelScope.launch { taskRepo.addSubtask(taskId, title) }
    }

    fun toggleSubtask(subtaskId: String, completed: Boolean) {
        viewModelScope.launch { taskRepo.toggleSubtask(subtaskId, completed) }
    }

    fun deleteSubtask(subtaskId: String) {
        viewModelScope.launch { taskRepo.deleteSubtask(subtaskId) }
    }

    fun toggleReminderPaused(reminderId: String, paused: Boolean) {
        viewModelScope.launch { taskRepo.setReminderPaused(reminderId, paused) }
    }

    // AI Chat
    fun sendChatMessage(message: String) {
        if (message.isBlank() || _aiLoading.value) return
        viewModelScope.launch {
            _aiLoading.value = true
            _aiNotice.value = null
            try {
                val turn = assistant.handleUserMessage(message)
                _pendingConfirmation.value = turn.pendingConfirmation
                _aiNotice.value = turn.statusNoticeBn
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun confirmPendingChatReminder() {
        val pending = _pendingConfirmation.value ?: return
        viewModelScope.launch {
            _aiLoading.value = true
            _pendingConfirmation.value = null
            try {
                assistant.confirmPendingReminder(pending)
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun cancelPendingChatReminder() {
        _pendingConfirmation.value = null
        viewModelScope.launch { assistant.cancelPendingConfirmation() }
    }

    fun clearChatHistory() {
        viewModelScope.launch { assistant.clearChat() }
    }

    // Test Alarm & Immediate Notification
    fun start10SecondTestAlarm() {
        testCountdownJob?.cancel()
        viewModelScope.launch {
            refreshPermissions()
            when (val res = scheduler.scheduleTestAlarm(10)) {
                is AlarmScheduleResult.Failed -> {
                    _testAlarmState.value = TestAlarmUiState(
                        isRunning = false,
                        countdownSeconds = 0,
                        statusMessage = "টেস্ট অ্যালার্ম শিডিউল ব্যর্থ: ${res.reasonBn}",
                        isSuccess = false
                    )
                }
                is AlarmScheduleResult.Scheduled -> {
                    testCountdownJob = viewModelScope.launch {
                        for (sec in 10 downTo 1) {
                            _testAlarmState.value = TestAlarmUiState(
                                isRunning = true,
                                countdownSeconds = sec,
                                statusMessage = "${sec} সেকেন্ড পর আসল অ্যালার্ম ট্রিগার হবে...",
                                isSuccess = null
                            )
                            delay(1_000L)
                        }
                        // Allow BroadcastReceiver 1.5s to record delivery outcome
                        delay(1_500L)
                        val reminder = app.database.reminderDao()
                            .getReminderById(AndroidReminderScheduler.TEST_ALARM_REMINDER_ID)
                        val passed = reminder?.lastTriggeredAtMillis != null &&
                            reminder.lastError == null &&
                            reminder.alarmStatus.name == "TRIGGERED"
                        val outcomeMsg = if (reminder?.lastTriggeredAtMillis != null) {
                            reminder.lastDeliveryResult + (reminder.lastError?.let { " ($it)" } ?: "")
                        } else {
                            "রিসিভারের ফলাফল এখনো পাওয়া যায়নি—ব্যাটারি অপটিমাইজেশন বা নোটিফিকেশন পারমিশন পরীক্ষা করুন।"
                        }
                        _testAlarmState.value = TestAlarmUiState(
                            isRunning = false,
                            countdownSeconds = 0,
                            statusMessage = outcomeMsg,
                            isSuccess = passed
                        )
                    }
                }
            }
        }
    }

    fun cancelTestAlarm() {
        testCountdownJob?.cancel()
        viewModelScope.launch {
            scheduler.cancelTestAlarm()
            _testAlarmState.value = TestAlarmUiState(
                isRunning = false,
                countdownSeconds = 0,
                statusMessage = "টেস্ট অ্যালার্ম বাতিল করা হয়েছে।",
                isSuccess = null
            )
        }
    }

    fun sendImmediateTestNotification(): NotificationPostResult {
        refreshPermissions()
        val result = notificationManager.postImmediateTestNotification()
        _uiFeedback.value = if (result.posted) {
            "তাৎক্ষণিক টেস্ট নোটিফিকেশন পাঠানো হয়েছে।"
        } else {
            result.errorMessage ?: "তাৎক্ষণিক নোটিফিকেশন পাঠানো যায়নি।"
        }
        return result
    }

    // Focus Timer
    fun loadTaskIntoFocusTimer(task: TaskEntity) {
        focusTimerJob?.cancel()
        val secs = (task.estimatedMinutes.coerceAtLeast(1)) * 60
        _focusState.value = FocusTimerUiState(
            taskId = task.id,
            taskTitle = task.title,
            totalSeconds = secs,
            remainingSeconds = secs,
            isRunning = false
        )
    }

    fun setFocusDurationMinutes(minutes: Int) {
        focusTimerJob?.cancel()
        val secs = minutes.coerceIn(1, 180) * 60
        _focusState.value = _focusState.value.copy(
            totalSeconds = secs,
            remainingSeconds = secs,
            isRunning = false,
            completedSessionNotice = null
        )
    }

    fun toggleFocusTimer() {
        val current = _focusState.value
        if (current.isRunning) {
            focusTimerJob?.cancel()
            _focusState.value = current.copy(isRunning = false)
            return
        }

        val startedAt = current.sessionStartedMillis ?: System.currentTimeMillis()
        _focusState.value = current.copy(
            isRunning = true,
            sessionStartedMillis = startedAt,
            completedSessionNotice = null
        )

        focusTimerJob = viewModelScope.launch {
            while (_focusState.value.remainingSeconds > 0 && _focusState.value.isRunning) {
                delay(1_000L)
                val next = _focusState.value.remainingSeconds - 1
                _focusState.value = _focusState.value.copy(remainingSeconds = next)
            }
            if (_focusState.value.remainingSeconds == 0 && _focusState.value.isRunning) {
                val elapsedMinutes = (_focusState.value.totalSeconds / 60).coerceAtLeast(1)
                taskRepo.recordFocusSession(
                    taskId = _focusState.value.taskId,
                    startedAtMillis = startedAt,
                    durationMinutes = elapsedMinutes,
                    completedTask = false
                )
                _focusState.value = _focusState.value.copy(
                    isRunning = false,
                    completedSessionNotice = "নির্ধারিত ফোকাস সময় শেষ হয়েছে! কাজটি সম্পন্ন হয়েছে নাকি অতিরিক্ত সময় প্রয়োজন?"
                )
            }
        }
    }

    fun completeFocusTaskNow() {
        val current = _focusState.value
        focusTimerJob?.cancel()
        val elapsedMins = ((current.totalSeconds - current.remainingSeconds) / 60).coerceAtLeast(1)
        viewModelScope.launch {
            taskRepo.recordFocusSession(
                taskId = current.taskId,
                startedAtMillis = current.sessionStartedMillis ?: System.currentTimeMillis(),
                durationMinutes = elapsedMins,
                completedTask = true
            )
            _focusState.value = current.copy(
                isRunning = false,
                completedSessionNotice = "দারুণ! সেশন সংরক্ষিত হয়েছে এবং কাজটি সম্পন্ন হয়েছে।"
            )
        }
    }

    fun addExtraFocusMinutes(extraMinutes: Int) {
        val current = _focusState.value
        _focusState.value = current.copy(
            totalSeconds = current.totalSeconds + extraMinutes * 60,
            remainingSeconds = current.remainingSeconds + extraMinutes * 60,
            completedSessionNotice = null
        )
    }

    // Settings & Metadata
    fun updateReminderSettings(
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        defaultMode: ReminderMode,
        defaultOffsetMinutes: Int,
        autoScheduleExplicit: Boolean
    ) {
        viewModelScope.launch {
            settingsRepo.updateReminderPreferences(
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled,
                defaultMode = defaultMode,
                defaultOffsetMinutes = defaultOffsetMinutes,
                autoScheduleExplicit = autoScheduleExplicit
            )
        }
    }

    fun updateTimezone(timezoneId: String) {
        viewModelScope.launch {
            settingsRepo.updateTimezone(timezoneId)
            scheduler.rescheduleAllActiveReminders()
            _uiFeedback.value = "টাইমজোন '$timezoneId'-এ পরিবর্তন করে অ্যালার্ম আপডেট করা হয়েছে।"
        }
    }

    fun updateNightlyPlanner(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepo.updateNightlyPlanner(enabled, hour, minute)
            scheduler.syncNightlyPlannerAlarm()
        }
    }

    fun updateQuietHours(enabled: Boolean, startHour: Int, endHour: Int) {
        viewModelScope.launch {
            settingsRepo.updateQuietHours(enabled, startHour, endHour)
        }
    }

    fun updateProfile(name: String, languageCode: String, themeMode: ThemeModeOption) {
        viewModelScope.launch {
            settingsRepo.updateProfile(name, languageCode, themeMode)
            _uiFeedback.value = "প্রোফাইল ও পছন্দ সংরক্ষিত হয়েছে।"
        }
    }

    fun createCategory(name: String, colorHex: Long) {
        viewModelScope.launch { taskRepo.createCategory(name, colorHex) }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch { taskRepo.deleteCategory(categoryId) }
    }

    fun createProject(name: String, description: String, colorHex: Long) {
        viewModelScope.launch { taskRepo.createProject(name, description, colorHex) }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch { taskRepo.deleteProject(projectId) }
    }

    fun exportBackupJson(onResult: (String) -> Unit) {
        viewModelScope.launch {
            onResult(taskRepo.exportBackupJson())
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            taskRepo.deleteAllUserData()
            settingsRepo.resetDiagnostics()
            _uiFeedback.value = "সব কাজ, রিমাইন্ডার এবং চ্যাট ইতিহাস মুছে ফেলা হয়েছে।"
        }
    }
}
