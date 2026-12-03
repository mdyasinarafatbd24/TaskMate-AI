package com.taskmate.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskmate.ai.data.datastore.UserSettings
import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.domain.model.TaskStatus
import com.taskmate.ai.domain.planner.DailyPlanSummary
import com.taskmate.ai.domain.planner.ProductivityStats
import com.taskmate.ai.domain.planner.ProductivityStatsCalculator
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import com.taskmate.ai.ui.FocusTimerUiState
import com.taskmate.ai.ui.components.EmptyStateCard
import com.taskmate.ai.ui.components.SectionCard
import com.taskmate.ai.ui.components.StatusPill
import com.taskmate.ai.ui.components.TaskItemCard
import com.taskmate.ai.ui.theme.ErrorRed
import com.taskmate.ai.ui.theme.PrimaryBlue
import com.taskmate.ai.ui.theme.SuccessGreen
import com.taskmate.ai.ui.theme.WarningAmber
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    tasks: List<TaskEntity>,
    zoneId: ZoneId,
    onOpenTaskDetail: (String) -> Unit,
    onToggleComplete: (TaskEntity) -> Unit,
    onCreateTaskForDate: (Long) -> Unit
) {
    var viewMode by remember { mutableStateOf("MONTH") } // DAY, WEEK, MONTH, AGENDA
    var selectedDate by remember { mutableStateOf(LocalDate.now(zoneId)) }

    val tasksForSelectedDate = remember(tasks, selectedDate, zoneId) {
        ProductivityStatsCalculator.tasksForDate(tasks, selectedDate, zoneId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ক্যালেন্ডার ও সময়সূচি", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(
                        onClick = {
                            val millis = ZonedDateTime.of(selectedDate, LocalTime.of(9, 0), zoneId)
                                .toInstant().toEpochMilli()
                            onCreateTaskForDate(millis)
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "এই তারিখে কাজ যোগ করুন", tint = PrimaryBlue)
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "DAY" to "দিন",
                    "WEEK" to "সপ্তাহ",
                    "MONTH" to "মাস",
                    "AGENDA" to "এজেন্ডা"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = viewMode == key,
                        onClick = { viewMode = key },
                        label = { Text(label) }
                    )
                }
            }

            if (viewMode == "MONTH") {
                val month = YearMonth.from(selectedDate)
                SectionCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { selectedDate = selectedDate.minusMonths(1) }) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "আগের মাস")
                            }
                            Text(
                                "${BanglaDateTimeFormatter.monthNameBn(month.monthValue)} ${BanglaDateTimeFormatter.toBanglaNumber(month.year)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { selectedDate = selectedDate.plusMonths(1) }) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "পরের মাস")
                            }
                        }

                        val daysInMonth = month.lengthOfMonth()
                        val firstOffset = (month.atDay(1).dayOfWeek.value % 7)
                        val totalCells = firstOffset + daysInMonth
                        val rows = (totalCells + 6) / 7

                        for (r in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                for (c in 0 until 7) {
                                    val idx = r * 7 + c
                                    val dayNum = idx - firstOffset + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val date = month.atDay(dayNum)
                                        val dayTasks = ProductivityStatsCalculator.tasksForDate(tasks, date, zoneId)
                                        val isSelected = date == selectedDate
                                        val hasOverdue = dayTasks.any {
                                            it.status != TaskStatus.COMPLETED &&
                                                (it.scheduledAtMillis ?: Long.MAX_VALUE) < System.currentTimeMillis()
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(2.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) PrimaryBlue else Color.Transparent)
                                                .clickable { selectedDate = date }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = BanglaDateTimeFormatter.toBanglaNumber(dayNum),
                                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                if (dayTasks.isNotEmpty()) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                when {
                                                                    isSelected -> Color.White
                                                                    hasOverdue -> ErrorRed
                                                                    else -> PrimaryBlue
                                                                }
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (viewMode == "WEEK") {
                val startOfWeek = selectedDate.minusDays(3)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    (0..6).forEach { offset ->
                        val date = startOfWeek.plusDays(offset.toLong())
                        val isSelected = date == selectedDate
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedDate = date },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) PrimaryBlue else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    BanglaDateTimeFormatter.dayOfWeekBn(date.dayOfWeek).take(3),
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    BanglaDateTimeFormatter.toBanglaNumber(date.dayOfMonth),
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            val displayedTasks = if (viewMode == "AGENDA") {
                tasks.filter { it.scheduledAtMillis != null && it.status != TaskStatus.CANCELLED }
                    .sortedBy { it.scheduledAtMillis }
            } else {
                tasksForSelectedDate
            }

            Text(
                text = if (viewMode == "AGENDA") "আসন্ন সব কাজের এজেন্ডা"
                else "${BanglaDateTimeFormatter.formatFullDateWithDayBn(selectedDate)}-এর কাজ",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            if (displayedTasks.isEmpty()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "এই তারিখে কোনো কাজ নেই",
                        subtitle = "উপরের '+' বাটনে ট্যাপ করে এই দিনের জন্য নতুন রিমাইন্ডার যোগ করুন।"
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayedTasks, key = { it.id }) { task ->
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
fun DailyPlannerScreen(
    plan: DailyPlanSummary,
    settings: UserSettings,
    zoneId: ZoneId,
    onBack: () -> Unit,
    onUpdateNightlyPlanner: (Boolean, Int, Int) -> Unit,
    onOpenTaskDetail: (String) -> Unit,
    onScheduleSlot: (Long) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("দৈনিক পরিকল্পনা (Daily Planner)") },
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
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("রাতের পরিকল্পনা রিমাইন্ডার", style = MaterialTheme.typography.titleMedium)
                            val hr12 = if (settings.nightlyPlannerHour > 12) settings.nightlyPlannerHour - 12 else settings.nightlyPlannerHour
                            Text(
                                "প্রতিদিন রাত ${BanglaDateTimeFormatter.toBanglaNumber(hr12)}:${settings.nightlyPlannerMinute.toString().padStart(2, '0')} টায় অফলাইনেও মনে করিয়ে দেবে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.nightlyPlannerEnabled,
                            onCheckedChange = {
                                onUpdateNightlyPlanner(it, settings.nightlyPlannerHour, settings.nightlyPlannerMinute)
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(20 to "রাত ৮টা", 21 to "রাত ৯টা", 22 to "রাত ১০টা").forEach { (hr, lbl) ->
                            FilterChip(
                                selected = settings.nightlyPlannerHour == hr,
                                onClick = { onUpdateNightlyPlanner(settings.nightlyPlannerEnabled, hr, 0) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }

            if (plan.overlappingTaskPairs.isNotEmpty()) {
                SectionCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = WarningAmber)
                            Spacer(Modifier.width(8.dp))
                            Text("সময়ের সংঘর্ষ (Overlapping Deadlines)", style = MaterialTheme.typography.titleMedium, color = WarningAmber)
                        }
                        plan.overlappingTaskPairs.forEach { (a, b) ->
                            Text("• ‘${a.title}’ এবং ‘${b.title}’ প্রায় একই সময়ে নির্ধারিত।", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("আগামীকালের ফাঁকা সময় ও বিরতির পরামর্শ", style = MaterialTheme.typography.titleMedium)
                    Text(plan.breakSuggestionBn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    plan.freeSlots.forEach { slot ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(slot.labelBn, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            OutlinedButton(onClick = { onScheduleSlot(slot.startMillis) }, shape = RoundedCornerShape(10.dp)) {
                                Text("কাজ যোগ করুন")
                            }
                        }
                    }
                }
            }

            Text("অসমাপ্ত ও অগ্রাধিকারপ্রাপ্ত কাজ", style = MaterialTheme.typography.titleMedium)
            if (plan.prioritizedTopTasks.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.EventAvailable,
                    title = "কোনো অসমাপ্ত কাজ নেই",
                    subtitle = "আগামীকালের জন্য নতুন কাজ যোগ করে পরিকল্পনা সাজান।"
                )
            } else {
                plan.prioritizedTopTasks.forEach { task ->
                    SectionCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTaskDetail(task.id) }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleMedium)
                                task.scheduledAtMillis?.let {
                                    Text(BanglaDateTimeFormatter.formatDateTimeBn(it, zoneId), style = MaterialTheme.typography.bodySmall, color = PrimaryBlue)
                                }
                            }
                            StatusPill(task.priority.labelBn, PrimaryBlue)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerScreen(
    state: FocusTimerUiState,
    onBack: () -> Unit,
    onToggleRun: () -> Unit,
    onSetMinutes: (Int) -> Unit,
    onAddExtraMinutes: (Int) -> Unit,
    onCompleteTask: () -> Unit
) {
    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60
    val clockText = "${BanglaDateTimeFormatter.toBanglaDigits(mins.toString().padStart(2, '0'))}:${BanglaDateTimeFormatter.toBanglaDigits(secs.toString().padStart(2, '0'))}"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ফোকাস টাইমার (Focus Timer)") },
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
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.taskTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 25, 45, 60).forEach { m ->
                        FilterChip(
                            selected = state.totalSeconds == m * 60,
                            onClick = { onSetMinutes(m) },
                            label = { Text("${BanglaDateTimeFormatter.toBanglaNumber(m)} মি.") }
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.size(220.dp),
                shape = CircleShape,
                color = PrimaryBlue.copy(alpha = 0.12f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = clockText,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                }
            }

            if (state.completedSessionNotice != null) {
                SectionCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(state.completedSessionNotice, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onAddExtraMinutes(10) }, modifier = Modifier.weight(1f)) {
                                Text("+১০ মিনিট সময় দিন")
                            }
                            Button(
                                onClick = onCompleteTask,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                            ) {
                                Text("কাজ সম্পন্ন")
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onToggleRun,
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Icon(if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.isRunning) "বিরতি" else "শুরু করুন", style = MaterialTheme.typography.titleMedium)
                }

                Button(
                    onClick = onCompleteTask,
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("সম্পন্ন")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    stats: ProductivityStats,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("কর্মদক্ষতা ও পরিসংখ্যান") },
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
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("সার্বিক অগ্রগতি", style = MaterialTheme.typography.titleLarge)
                    StatLine("মোট কাজ", BanglaDateTimeFormatter.toBanglaNumber(stats.totalTasks))
                    StatLine("সম্পন্ন কাজ", BanglaDateTimeFormatter.toBanglaNumber(stats.completedTasks))
                    StatLine("চলমান কাজ", BanglaDateTimeFormatter.toBanglaNumber(stats.activeTasks))
                    StatLine("মেয়াদোত্তীর্ণ কাজ", BanglaDateTimeFormatter.toBanglaNumber(stats.overdueTasks))
                    StatLine("আজকের সম্পন্নের হার", "${BanglaDateTimeFormatter.toBanglaNumber(stats.dailyCompletionRatePercent)}%")
                    StatLine("গত ৭ দিনে সম্পন্ন", BanglaDateTimeFormatter.toBanglaNumber(stats.weeklyCompletedCount))
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("আনুমানিক বনাম ব্যয়িত সময়", style = MaterialTheme.typography.titleMedium)
                    StatLine("মোট আনুমানিক সময়", "${BanglaDateTimeFormatter.toBanglaNumber(stats.totalEstimatedMinutes)} মিনিট")
                    StatLine("মোট ফোকাস ব্যয়িত সময়", "${BanglaDateTimeFormatter.toBanglaNumber(stats.totalActualMinutes)} মিনিট")
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("সবচেয়ে বেশিবার পিছিয়ে যাওয়া কাজ", style = MaterialTheme.typography.titleMedium)
                    if (stats.mostPostponedTasks.isEmpty()) {
                        Text(
                            "কোনো কাজ বারবার পেছানো হয়নি—দারুণ ধারাবাহিকতা!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        stats.mostPostponedTasks.forEach { t ->
                            StatLine(t.title, "${BanglaDateTimeFormatter.toBanglaNumber(t.postponeCount)} বার")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}
