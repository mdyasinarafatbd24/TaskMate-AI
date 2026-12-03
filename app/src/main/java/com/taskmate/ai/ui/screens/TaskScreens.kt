package com.taskmate.ai.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taskmate.ai.data.local.entity.CategoryEntity
import com.taskmate.ai.data.local.entity.ProjectEntity
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.data.local.entity.SubtaskEntity
import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.domain.model.ReminderMode
import com.taskmate.ai.domain.model.RepeatRule
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.model.TaskStatus
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import com.taskmate.ai.ui.components.ConfirmActionDialog
import com.taskmate.ai.ui.components.EmptyStateCard
import com.taskmate.ai.ui.components.SectionCard
import com.taskmate.ai.ui.components.StatusPill
import com.taskmate.ai.ui.components.TaskItemCard
import com.taskmate.ai.ui.components.priorityColor
import com.taskmate.ai.ui.theme.ErrorRed
import com.taskmate.ai.ui.theme.PrimaryBlue
import com.taskmate.ai.ui.theme.SuccessGreen
import com.taskmate.ai.ui.theme.WarningAmber
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(
    tasks: List<TaskEntity>,
    zoneId: ZoneId,
    onOpenTaskDetail: (String) -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onCreateTask: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ACTIVE") }

    val filtered = remember(tasks, searchQuery, selectedFilter) {
        tasks.filter { task ->
            val matchesQuery = searchQuery.isBlank() ||
                task.title.contains(searchQuery, ignoreCase = true) ||
                task.description.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedFilter) {
                "ACTIVE" -> task.status != TaskStatus.COMPLETED && task.status != TaskStatus.CANCELLED
                "URGENT" -> (task.priority == TaskPriority.URGENT || task.priority == TaskPriority.HIGH) &&
                    task.status != TaskStatus.COMPLETED
                "REPEAT" -> task.repeatRule != RepeatRule.NONE
                "COMPLETED" -> task.status == TaskStatus.COMPLETED
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("সব কাজ ও রিমাইন্ডার", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = onCreateTask) {
                        Text("+ নতুন", color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("কাজ খুঁজুন...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ACTIVE" to "চলমান",
                    "ALL" to "সব",
                    "URGENT" to "জরুরি",
                    "REPEAT" to "পুনরাবৃত্তি",
                    "COMPLETED" to "সম্পন্ন"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { selectedFilter = key },
                        label = { Text(label) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.TaskAlt,
                        title = "এই তালিকায় কোনো কাজ নেই",
                        subtitle = "ফিল্টার পরিবর্তন করুন অথবা নতুন কাজ তৈরি করুন।"
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { task ->
                        TaskItemCard(
                            task = task,
                            zoneId = zoneId,
                            onClick = { onOpenTaskDetail(task.id) },
                            onToggleComplete = { onToggleComplete(task) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    existingTask: TaskEntity?,
    initialDateMillis: Long?,
    categories: List<CategoryEntity>,
    projects: List<ProjectEntity>,
    zoneId: ZoneId,
    defaultReminderMode: ReminderMode,
    onBack: () -> Unit,
    onSave: (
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
        enableReminder: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var tagsCsv by remember { mutableStateOf("") }
    var estimatedMinutes by remember { mutableIntStateOf(30) }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var status by remember { mutableStateOf(TaskStatus.PLANNED) }
    var categoryId by remember { mutableStateOf<String?>("cat_personal") }
    var projectId by remember { mutableStateOf<String?>(null) }
    var repeatRule by remember { mutableStateOf(RepeatRule.NONE) }
    var reminderMode by remember { mutableStateOf(defaultReminderMode) }
    var reminderOffsetMinutes by remember { mutableIntStateOf(0) }
    var enableReminder by remember { mutableStateOf(true) }

    val initialZdt = remember(existingTask, initialDateMillis) {
        val baseMillis = existingTask?.scheduledAtMillis
            ?: initialDateMillis
            ?: (System.currentTimeMillis() + 60 * 60_000L)
        Instant.ofEpochMilli(baseMillis).atZone(zoneId)
    }

    var selectedDate by remember { mutableStateOf(initialZdt.toLocalDate()) }
    var selectedTime by remember { mutableStateOf(initialZdt.toLocalTime().withSecond(0).withNano(0)) }
    var hasScheduledTime by remember { mutableStateOf(existingTask == null || existingTask.scheduledAtMillis != null || initialDateMillis != null) }

    var subtaskInput by remember { mutableStateOf("") }
    var subtasksList by remember { mutableStateOf(listOf<String>()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    LaunchedEffect(existingTask?.id) {
        if (existingTask != null) {
            title = existingTask.title
            description = existingTask.description
            notes = existingTask.notes
            tagsCsv = existingTask.tagsCsv
            estimatedMinutes = existingTask.estimatedMinutes
            priority = existingTask.priority
            status = existingTask.status
            categoryId = existingTask.categoryId
            projectId = existingTask.projectId
            repeatRule = existingTask.repeatRule
            reminderMode = existingTask.reminderMode
            reminderOffsetMinutes = existingTask.reminderOffsetMinutes
            hasScheduledTime = existingTask.scheduledAtMillis != null
            enableReminder = existingTask.scheduledAtMillis != null
            existingTask.scheduledAtMillis?.let {
                val z = Instant.ofEpochMilli(it).atZone(zoneId)
                selectedDate = z.toLocalDate()
                selectedTime = z.toLocalTime().withSecond(0).withNano(0)
            }
        }
    }

    val scheduledMillis = remember(hasScheduledTime, selectedDate, selectedTime, zoneId) {
        if (!hasScheduledTime) null
        else ZonedDateTime.of(selectedDate, selectedTime, zoneId).toInstant().toEpochMilli()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existingTask == null) "নতুন কাজ ও রিমাইন্ডার" else "কাজ সম্পাদনা") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (validationError != null) {
                Text(validationError!!, color = ErrorRed, style = MaterialTheme.typography.bodyMedium)
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    validationError = null
                },
                label = { Text("কাজের শিরোনাম *") },
                placeholder = { Text("যেমন: ওষুধ খাওয়া বা ইংরেজি পড়া") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("বিবরণ (ঐচ্ছিক)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                shape = RoundedCornerShape(14.dp)
            )

            SectionCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("রিমাইন্ডার ও অ্যালার্ম সেট করুন", style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = enableReminder && hasScheduledTime,
                            onCheckedChange = { checked ->
                                enableReminder = checked
                                hasScheduledTime = checked
                            }
                        )
                    }

                    if (hasScheduledTime) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "১ মি. পর" to 1L,
                                "১০ মি. পর" to 10L,
                                "৩০ মি. পর" to 30L,
                                "১ ঘণ্টা পর" to 60L
                            ).forEach { (label, mins) ->
                                AssistChip(
                                    onClick = {
                                        val future = ZonedDateTime.now(zoneId).plusMinutes(mins)
                                        selectedDate = future.toLocalDate()
                                        selectedTime = future.toLocalTime().withSecond(0).withNano(0)
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("তারিখ: ${BanglaDateTimeFormatter.formatDateBn(selectedDate)}")
                            }
                            OutlinedButton(
                                onClick = { showTimePicker = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                val tempMillis = ZonedDateTime.of(selectedDate, selectedTime, zoneId).toInstant().toEpochMilli()
                                Text("সময়: ${BanglaDateTimeFormatter.formatTimeBn(tempMillis, zoneId)}")
                            }
                        }
                    }
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("অগ্রাধিকার (Priority)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.labelBn) }
                            )
                        }
                    }
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("পুনরাবৃত্তি (Repeat)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            RepeatRule.NONE,
                            RepeatRule.DAILY,
                            RepeatRule.WEEKLY,
                            RepeatRule.MONTHLY
                        ).forEach { rule ->
                            FilterChip(
                                selected = repeatRule == rule,
                                onClick = { repeatRule = rule },
                                label = { Text(rule.labelBn) }
                            )
                        }
                    }

                    Text("রিমাইন্ডার মোড", style = MaterialTheme.typography.titleMedium)
                    ReminderMode.entries.forEach { mode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = reminderMode == mode,
                                onClick = { reminderMode = mode },
                                label = { Text(mode.labelBn) }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                mode.descBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ক্যাটাগরি ও আনুমানিক সময়", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = categoryId == cat.id,
                                onClick = { categoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }

                    if (projects.isNotEmpty()) {
                        Text("প্রজেক্ট", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = projectId == null,
                                onClick = { projectId = null },
                                label = { Text("কোনোটি নয়") }
                            )
                            projects.forEach { proj ->
                                FilterChip(
                                    selected = projectId == proj.id,
                                    onClick = { projectId = proj.id },
                                    label = { Text(proj.name) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 45, 60, 90).forEach { mins ->
                            FilterChip(
                                selected = estimatedMinutes == mins,
                                onClick = { estimatedMinutes = mins },
                                label = { Text("${BanglaDateTimeFormatter.toBanglaNumber(mins)} মি.") }
                            )
                        }
                    }
                }
            }

            if (existingTask == null) {
                SectionCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("উপ-কাজ (Subtasks)", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = subtaskInput,
                                onValueChange = { subtaskInput = it },
                                placeholder = { Text("উপ-কাজ যোগ করুন...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            IconButton(
                                onClick = {
                                    if (subtaskInput.isNotBlank()) {
                                        subtasksList = subtasksList + subtaskInput.trim()
                                        subtaskInput = ""
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "যোগ করুন", tint = PrimaryBlue)
                            }
                        }
                        subtasksList.forEach { s ->
                            Text("• $s", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("নোট (ঐচ্ছিক)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                shape = RoundedCornerShape(14.dp)
            )

            Button(
                onClick = {
                    if (title.isBlank()) {
                        validationError = "অনুগ্রহ করে কাজের শিরোনাম লিখুন।"
                        return@Button
                    }
                    onSave(
                        existingTask?.id,
                        title,
                        description,
                        scheduledMillis,
                        scheduledMillis,
                        estimatedMinutes,
                        priority,
                        categoryId,
                        projectId,
                        tagsCsv,
                        status,
                        repeatRule,
                        1,
                        selectedDate.dayOfWeek.name,
                        selectedDate.dayOfMonth,
                        reminderMode,
                        reminderOffsetMinutes,
                        notes,
                        subtasksList,
                        enableReminder
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text(
                    text = if (enableReminder && hasScheduledTime) "সংরক্ষণ করুন ও অ্যালার্ম সেট করুন" else "কাজ সংরক্ষণ করুন",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = ZonedDateTime.of(selectedDate, LocalTime.NOON, ZoneId.of("UTC"))
                .toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) { Text("ঠিক আছে") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("বাতিল") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = selectedTime.hour,
            initialMinute = selectedTime.minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("সময় নির্বাচন করুন") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedTime = LocalTime.of(timeState.hour, timeState.minute)
                        showTimePicker = false
                    }
                ) { Text("ঠিক আছে") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("বাতিল") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailScreen(
    task: TaskEntity?,
    subtasks: List<SubtaskEntity>,
    reminders: List<ReminderEntity>,
    zoneId: ZoneId,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onStart: (String) -> Unit,
    onPause: (String) -> Unit,
    onComplete: (TaskEntity) -> Unit,
    onSnooze: (String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onAddSubtask: (String, String) -> Unit,
    onToggleSubtask: (String, Boolean) -> Unit,
    onToggleReminderPaused: (String, Boolean) -> Unit,
    onOpenFocus: (TaskEntity) -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var newSubtask by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("কাজের বিস্তারিত") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
                actions = {
                    if (task != null) {
                        IconButton(onClick = { onEdit(task.id) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "সম্পাদনা")
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "মুছুন", tint = ErrorRed)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (task == null) {
            Column(modifier = Modifier.padding(padding).padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Rounded.TaskAlt,
                    title = "কাজটি পাওয়া যায়নি",
                    subtitle = "সম্ভবত এটি মুছে ফেলা হয়েছে।"
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(task.status.labelBn, PrimaryBlue)
                        StatusPill(task.priority.labelBn, priorityColor(task.priority))
                        if (task.repeatRule != RepeatRule.NONE) {
                            StatusPill(task.repeatRule.labelBn, WarningAmber)
                        }
                    }

                    Text(task.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    if (task.description.isNotBlank()) {
                        Text(task.description, style = MaterialTheme.typography.bodyLarge)
                    }
                    task.scheduledAtMillis?.let {
                        Text(
                            "নির্ধারিত সময়: ${BanglaDateTimeFormatter.formatDateTimeBn(it, zoneId)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrimaryBlue
                        )
                    }
                    Text(
                        "আনুমানিক সময়: ${BanglaDateTimeFormatter.toBanglaNumber(task.estimatedMinutes)} মিনিট • ব্যয়িত: ${BanglaDateTimeFormatter.toBanglaNumber(task.actualMinutesSpent)} মিনিট",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (task.notes.isNotBlank()) {
                        Text("নোট: ${task.notes}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onStart(task.id); onOpenFocus(task) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("শুরু করুন")
                }
                OutlinedButton(
                    onClick = { onPause(task.id) },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("বিরতি")
                }
                Button(
                    onClick = { onComplete(task) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (task.status == TaskStatus.COMPLETED) "পুনরায় খুলুন" else "সম্পন্ন")
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("দ্রুত স্নুজ / সময় পেছান", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { mins ->
                            OutlinedButton(
                                onClick = { onSnooze(task.id, mins) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${BanglaDateTimeFormatter.toBanglaNumber(mins)} মি.")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { onOpenFocus(task) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Timer, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("ফোকাস টাইমার খুলুন")
                    }
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("উপ-কাজ (${BanglaDateTimeFormatter.toBanglaNumber(subtasks.size)})", style = MaterialTheme.typography.titleMedium)
                    subtasks.forEach { sub ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = sub.isCompleted,
                                onCheckedChange = { onToggleSubtask(sub.id, it) }
                            )
                            Text(sub.title, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newSubtask,
                            onValueChange = { newSubtask = it },
                            placeholder = { Text("নতুন উপ-কাজ...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        IconButton(
                            onClick = {
                                if (newSubtask.isNotBlank()) {
                                    onAddSubtask(task.id, newSubtask)
                                    newSubtask = ""
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "যোগ করুন", tint = PrimaryBlue)
                        }
                    }
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = PrimaryBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("শিডিউলকৃত অ্যালার্ম অবস্থা", style = MaterialTheme.typography.titleMedium)
                    }
                    if (reminders.isEmpty()) {
                        Text("এই কাজের জন্য কোনো অ্যালার্ম সংযুক্ত নেই।", style = MaterialTheme.typography.bodySmall)
                    } else {
                        reminders.forEach { r ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${BanglaDateTimeFormatter.formatDateTimeBn(r.triggerAtMillis, zoneId)} • ${r.alarmStatus.labelBn}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(r.lastDeliveryResult, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (r.repeatRule != RepeatRule.NONE) {
                                    TextButton(
                                        onClick = { onToggleReminderPaused(r.id, !r.isPaused) },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text(if (r.isPaused) "পুনরাবৃত্তি চালু করুন" else "পুনরাবৃত্তি সাময়িক বন্ধ করুন")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && task != null) {
        ConfirmActionDialog(
            title = "কাজটি মুছে ফেলবেন?",
            message = "‘${task.title}’ এবং এর সাথে যুক্ত সব ভবিষ্যৎ অ্যালার্ম বাতিল ও মুছে ফেলা হবে।",
            confirmLabel = "মুছে ফেলুন",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDelete(task.id)
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
