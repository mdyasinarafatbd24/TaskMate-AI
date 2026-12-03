package com.taskmate.ai

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.taskmate.ai.domain.model.ThemeModeOption
import com.taskmate.ai.ui.MainViewModel
import com.taskmate.ai.ui.screens.AiAssistantScreen
import com.taskmate.ai.ui.screens.BackupPrivacyScreen
import com.taskmate.ai.ui.screens.CalendarScreen
import com.taskmate.ai.ui.screens.CategoriesProjectsScreen
import com.taskmate.ai.ui.screens.DailyPlannerScreen
import com.taskmate.ai.ui.screens.FocusTimerScreen
import com.taskmate.ai.ui.screens.HomeDashboardScreen
import com.taskmate.ai.ui.screens.OnboardingScreen
import com.taskmate.ai.ui.screens.PermissionSetupScreen
import com.taskmate.ai.ui.screens.ProfileSettingsScreen
import com.taskmate.ai.ui.screens.ReminderSettingsScreen
import com.taskmate.ai.ui.screens.SettingsHubScreen
import com.taskmate.ai.ui.screens.SplashScreen
import com.taskmate.ai.ui.screens.StatisticsScreen
import com.taskmate.ai.ui.screens.TaskDetailScreen
import com.taskmate.ai.ui.screens.TaskEditorScreen
import com.taskmate.ai.ui.screens.TaskListScreen
import com.taskmate.ai.ui.theme.PrimaryBlue
import com.taskmate.ai.ui.theme.TaskMateTheme
import java.time.ZoneId

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val PERMISSIONS = "permissions"
    const val HOME = "home"
    const val TASKS = "tasks"
    const val CALENDAR = "calendar"
    const val AI_ASSISTANT = "ai_assistant"
    const val SETTINGS_HUB = "settings_hub"
    const val TASK_EDITOR = "task_editor?taskId={taskId}&dateMillis={dateMillis}"
    const val TASK_DETAIL = "task_detail/{taskId}"
    const val FOCUS_TIMER = "focus_timer"
    const val DAILY_PLANNER = "daily_planner"
    const val STATISTICS = "statistics"
    const val REMINDER_SETTINGS = "reminder_settings"
    const val CATEGORIES_PROJECTS = "categories_projects"
    const val PROFILE_SETTINGS = "profile_settings"
    const val BACKUP_PRIVACY = "backup_privacy"

    fun editor(taskId: String? = null, dateMillis: Long? = null): String {
        return "task_editor?taskId=${taskId.orEmpty()}&dateMillis=${dateMillis ?: -1L}"
    }

    fun detail(taskId: String): String = "task_detail/$taskId"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsState()
            val darkTheme = when (settings.themeMode) {
                ThemeModeOption.SYSTEM -> isSystemInDarkTheme()
                ThemeModeOption.LIGHT -> false
                ThemeModeOption.DARK -> true
            }

            TaskMateTheme(darkTheme = darkTheme) {
                TaskMateAppShell(
                    viewModel = viewModel,
                    launchIntent = intent
                )
            }
        }
    }
}

@Composable
private fun TaskMateAppShell(
    viewModel: MainViewModel,
    launchIntent: Intent?
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val upcomingReminders by viewModel.upcomingReminders.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val projects by viewModel.projects.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val dashboardSummary by viewModel.dashboardSummary.collectAsState()
    val aiLoading by viewModel.aiLoading.collectAsState()
    val aiNotice by viewModel.aiNotice.collectAsState()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsState()
    val testAlarmState by viewModel.testAlarmState.collectAsState()
    val focusState by viewModel.focusState.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val dailyPlan by viewModel.dailyPlan.collectAsState()
    val uiFeedback by viewModel.uiFeedback.collectAsState()

    val zoneId = remember(settings.timezoneId) {
        runCatching { ZoneId.of(settings.timezoneId) }.getOrDefault(ZoneId.systemDefault())
    }

    LaunchedEffect(uiFeedback) {
        val msg = uiFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearUiFeedback()
    }

    LaunchedEffect(launchIntent) {
        val focusTaskId = launchIntent?.getStringExtra("extra_focus_task_id")
        val rescheduleTaskId = launchIntent?.getStringExtra("extra_reschedule_task_id")
        if (!rescheduleTaskId.isNullOrBlank()) {
            navController.navigate(Routes.editor(taskId = rescheduleTaskId))
        } else if (!focusTaskId.isNullOrBlank()) {
            val task = allTasks.firstOrNull { it.id == focusTaskId }
            if (task != null) viewModel.loadTaskIntoFocusTimer(task)
            navController.navigate(Routes.FOCUS_TIMER)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val bottomTabs = listOf(
        BottomTab(Routes.HOME, "হোম", Icons.Rounded.Home),
        BottomTab(Routes.TASKS, "কাজ", Icons.Rounded.TaskAlt),
        BottomTab(Routes.CALENDAR, "ক্যালেন্ডার", Icons.Rounded.CalendarMonth),
        BottomTab(Routes.AI_ASSISTANT, "AI সহকারী", Icons.Rounded.AutoAwesome),
        BottomTab(Routes.SETTINGS_HUB, "সেটিংস", Icons.Rounded.Settings)
    )
    val showBottomBar = currentRoute in bottomTabs.map { it.route }
    val showFab = currentRoute in listOf(Routes.HOME, Routes.TASKS, Routes.CALENDAR)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(Routes.HOME) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate(Routes.editor()) },
                    containerColor = PrimaryBlue,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("নতুন রিমাইন্ডার") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(
                navController = navController,
                startDestination = Routes.SPLASH
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen(
                        onFinished = {
                            val next = when {
                                !settings.onboardingCompleted -> Routes.ONBOARDING
                                !settings.permissionSetupSeen -> Routes.PERMISSIONS
                                else -> Routes.HOME
                            }
                            navController.navigate(next) {
                                popUpTo(Routes.SPLASH) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        onContinue = {
                            viewModel.completeOnboarding()
                            navController.navigate(Routes.PERMISSIONS) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.PERMISSIONS) {
                    PermissionSetupScreen(
                        permissionStatus = permissionStatus,
                        permissionChecker = viewModel.permissionChecker,
                        onRefreshPermissions = { viewModel.refreshPermissions() },
                        onContinue = {
                            viewModel.markPermissionSetupSeen()
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.PERMISSIONS) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.HOME) {
                    HomeDashboardScreen(
                        userName = settings.userName,
                        zoneId = zoneId,
                        tasks = allTasks,
                        upcomingReminders = upcomingReminders,
                        stats = stats,
                        dashboardSummary = dashboardSummary,
                        isOnline = viewModel.isOnline(),
                        permissionStatus = permissionStatus,
                        onQuickAddTask = { viewModel.quickAddTask(it) },
                        onOpenTaskDetail = { navController.navigate(Routes.detail(it)) },
                        onToggleTaskComplete = { viewModel.toggleTaskCompletion(it) },
                        onOpenNewReminder = { navController.navigate(Routes.editor()) },
                        onOpenAiAssistant = { navController.navigate(Routes.AI_ASSISTANT) },
                        onOpenPermissionFix = { navController.navigate(Routes.REMINDER_SETTINGS) },
                        onOpenPlanner = { navController.navigate(Routes.DAILY_PLANNER) },
                        onOpenFocusTimer = { navController.navigate(Routes.FOCUS_TIMER) }
                    )
                }

                composable(Routes.TASKS) {
                    TaskListScreen(
                        tasks = allTasks,
                        zoneId = zoneId,
                        onOpenTaskDetail = { navController.navigate(Routes.detail(it)) },
                        onToggleComplete = { viewModel.toggleTaskCompletion(it) },
                        onCreateTask = { navController.navigate(Routes.editor()) }
                    )
                }

                composable(Routes.CALENDAR) {
                    CalendarScreen(
                        tasks = allTasks,
                        zoneId = zoneId,
                        onOpenTaskDetail = { navController.navigate(Routes.detail(it)) },
                        onToggleComplete = { viewModel.toggleTaskCompletion(it) },
                        onCreateTaskForDate = { millis -> navController.navigate(Routes.editor(dateMillis = millis)) }
                    )
                }

                composable(Routes.AI_ASSISTANT) {
                    AiAssistantScreen(
                        messages = chatMessages,
                        isLoading = aiLoading,
                        isOnline = viewModel.isOnline(),
                        isGeminiReady = viewModel.isGeminiReady(),
                        statusNotice = aiNotice,
                        pendingConfirmation = pendingConfirmation,
                        onSendMessage = { viewModel.sendChatMessage(it) },
                        onConfirmPending = { viewModel.confirmPendingChatReminder() },
                        onEditPending = { viewModel.cancelPendingChatReminder() },
                        onCancelPending = { viewModel.cancelPendingChatReminder() },
                        onClearChat = { viewModel.clearChatHistory() },
                        onOpenPermissionFix = { navController.navigate(Routes.REMINDER_SETTINGS) },
                        onOpenTaskDetail = { navController.navigate(Routes.detail(it)) }
                    )
                }

                composable(Routes.SETTINGS_HUB) {
                    SettingsHubScreen(
                        upcomingCount = upcomingReminders.size,
                        permissionStatus = permissionStatus,
                        onOpenReminderDiagnostics = { navController.navigate(Routes.REMINDER_SETTINGS) },
                        onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                        onOpenPlanner = { navController.navigate(Routes.DAILY_PLANNER) },
                        onOpenFocus = { navController.navigate(Routes.FOCUS_TIMER) },
                        onOpenStatistics = { navController.navigate(Routes.STATISTICS) },
                        onOpenCategoriesProjects = { navController.navigate(Routes.CATEGORIES_PROJECTS) },
                        onOpenProfile = { navController.navigate(Routes.PROFILE_SETTINGS) },
                        onOpenBackupPrivacy = { navController.navigate(Routes.BACKUP_PRIVACY) }
                    )
                }

                composable(
                    route = Routes.TASK_EDITOR,
                    arguments = listOf(
                        navArgument("taskId") { type = NavType.StringType; defaultValue = "" },
                        navArgument("dateMillis") { type = NavType.LongType; defaultValue = -1L }
                    )
                ) { entry ->
                    val taskId = entry.arguments?.getString("taskId")?.takeIf { it.isNotBlank() }
                    val dateMillis = entry.arguments?.getLong("dateMillis")?.takeIf { it > 0L }
                    val existing = taskId?.let { id -> allTasks.firstOrNull { it.id == id } }

                    TaskEditorScreen(
                        existingTask = existing,
                        initialDateMillis = dateMillis,
                        categories = categories,
                        projects = projects,
                        zoneId = zoneId,
                        defaultReminderMode = settings.defaultReminderMode,
                        onBack = { navController.popBackStack() },
                        onSave = { existingId, title, desc, sched, deadline, est, prio, catId, projId, tags, status, repeat, interval, daysCsv, dom, mode, offset, notes, subs, enableRem ->
                            viewModel.saveTaskAndReminder(
                                existingId, title, desc, sched, deadline, est, prio, catId, projId,
                                tags, status, repeat, interval, daysCsv, dom, mode, offset, notes, subs, enableRem
                            ) { _, _ ->
                                navController.popBackStack()
                            }
                        }
                    )
                }

                composable(
                    route = Routes.TASK_DETAIL,
                    arguments = listOf(navArgument("taskId") { type = NavType.StringType })
                ) { entry ->
                    val taskId = entry.arguments?.getString("taskId").orEmpty()
                    val task by viewModel.observeTask(taskId).collectAsState(initial = null)
                    val subtasks by viewModel.observeSubtasks(taskId).collectAsState(initial = emptyList())
                    val reminders by viewModel.observeTaskReminders(taskId).collectAsState(initial = emptyList())

                    TaskDetailScreen(
                        task = task,
                        subtasks = subtasks,
                        reminders = reminders,
                        zoneId = zoneId,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate(Routes.editor(taskId = it)) },
                        onStart = { viewModel.startTask(it) },
                        onPause = { viewModel.pauseTask(it) },
                        onComplete = { viewModel.toggleTaskCompletion(it) },
                        onSnooze = { id, mins -> viewModel.snoozeTaskByMinutes(id, mins) },
                        onDelete = { viewModel.deleteTask(it) },
                        onAddSubtask = { id, t -> viewModel.addSubtask(id, t) },
                        onToggleSubtask = { id, done -> viewModel.toggleSubtask(id, done) },
                        onToggleReminderPaused = { id, paused -> viewModel.toggleReminderPaused(id, paused) },
                        onOpenFocus = {
                            viewModel.loadTaskIntoFocusTimer(it)
                            navController.navigate(Routes.FOCUS_TIMER)
                        }
                    )
                }

                composable(Routes.FOCUS_TIMER) {
                    FocusTimerScreen(
                        state = focusState,
                        onBack = { navController.popBackStack() },
                        onToggleRun = { viewModel.toggleFocusTimer() },
                        onSetMinutes = { viewModel.setFocusDurationMinutes(it) },
                        onAddExtraMinutes = { viewModel.addExtraFocusMinutes(it) },
                        onCompleteTask = { viewModel.completeFocusTaskNow() }
                    )
                }

                composable(Routes.DAILY_PLANNER) {
                    DailyPlannerScreen(
                        plan = dailyPlan,
                        settings = settings,
                        zoneId = zoneId,
                        onBack = { navController.popBackStack() },
                        onUpdateNightlyPlanner = { en, hr, min -> viewModel.updateNightlyPlanner(en, hr, min) },
                        onOpenTaskDetail = { navController.navigate(Routes.detail(it)) },
                        onScheduleSlot = { millis -> navController.navigate(Routes.editor(dateMillis = millis)) }
                    )
                }

                composable(Routes.STATISTICS) {
                    StatisticsScreen(
                        stats = stats,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.REMINDER_SETTINGS) {
                    ReminderSettingsScreen(
                        settings = settings,
                        permissionStatus = permissionStatus,
                        permissionChecker = viewModel.permissionChecker,
                        upcomingCount = upcomingReminders.size,
                        testAlarmState = testAlarmState,
                        onBack = { navController.popBackStack() },
                        onRefreshPermissions = { viewModel.refreshPermissions() },
                        onStart10SecTestAlarm = { viewModel.start10SecondTestAlarm() },
                        onCancelTestAlarm = { viewModel.cancelTestAlarm() },
                        onSendImmediateTestNotification = { viewModel.sendImmediateTestNotification() },
                        onUpdatePreferences = { s, v, m, o, a -> viewModel.updateReminderSettings(s, v, m, o, a) },
                        onUpdateQuietHours = { en, st, end -> viewModel.updateQuietHours(en, st, end) },
                        onUpdateTimezone = { viewModel.updateTimezone(it) }
                    )
                }

                composable(Routes.CATEGORIES_PROJECTS) {
                    CategoriesProjectsScreen(
                        categories = categories,
                        projects = projects,
                        onBack = { navController.popBackStack() },
                        onCreateCategory = { n, c -> viewModel.createCategory(n, c) },
                        onDeleteCategory = { viewModel.deleteCategory(it) },
                        onCreateProject = { n, d, c -> viewModel.createProject(n, d, c) },
                        onDeleteProject = { viewModel.deleteProject(it) }
                    )
                }

                composable(Routes.PROFILE_SETTINGS) {
                    ProfileSettingsScreen(
                        settings = settings,
                        onBack = { navController.popBackStack() },
                        onSaveProfile = { n, l, t -> viewModel.updateProfile(n, l, t) }
                    )
                }

                composable(Routes.BACKUP_PRIVACY) {
                    BackupPrivacyScreen(
                        onBack = { navController.popBackStack() },
                        onExportJson = { cb -> viewModel.exportBackupJson(cb) },
                        onDeleteAllData = { viewModel.deleteAllData() }
                    )
                }
            }
        }
    }
}
