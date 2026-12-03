package com.taskmate.ai.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.domain.model.TaskPriority
import com.taskmate.ai.domain.model.TaskStatus
import com.taskmate.ai.domain.planner.ProductivityStats
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import com.taskmate.ai.reminder.ReminderPermissionStatus
import com.taskmate.ai.ui.components.EmptyStateCard
import com.taskmate.ai.ui.components.SectionCard
import com.taskmate.ai.ui.components.StatusPill
import com.taskmate.ai.ui.components.TaskItemCard
import com.taskmate.ai.ui.theme.ErrorRed
import com.taskmate.ai.ui.theme.PrimaryBlue
import com.taskmate.ai.ui.theme.SuccessGreen
import com.taskmate.ai.ui.theme.WarningAmber
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@Composable
fun HomeDashboardScreen(
    userName: String,
    zoneId: ZoneId,
    tasks: List<TaskEntity>,
    upcomingReminders: List<ReminderEntity>,
    stats: ProductivityStats,
    dashboardSummary: String,
    isOnline: Boolean,
    permissionStatus: ReminderPermissionStatus,
    onQuickAddTask: (String) -> Unit,
    onOpenTaskDetail: (String) -> Unit,
    onToggleTaskComplete: (TaskEntity) -> Unit,
    onOpenNewReminder: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenPermissionFix: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenFocusTimer: () -> Unit
) {
    var quickTitle by remember { mutableStateOf("") }
    val now = System.currentTimeMillis()
    val today = LocalDate.now(zoneId)
    val greeting = BanglaDateTimeFormatter.greetingBn(ZonedDateTime.now(zoneId))

    val activeTasks = tasks.filter { it.status != TaskStatus.COMPLETED && it.status != TaskStatus.CANCELLED }
    val overdueTasks = activeTasks.filter {
        val target = it.deadlineAtMillis ?: it.scheduledAtMillis
        target != null && target < now
    }
    val dueSoonTasks = activeTasks.filter {
        val target = it.scheduledAtMillis ?: it.deadlineAtMillis
        target != null && target in now..(now + 24 * 60 * 60_000L)
    }
    val importantTasks = activeTasks.filter {
        it.priority == TaskPriority.URGENT || it.priority == TaskPriority.HIGH
    }.take(4)

    val nextReminder = upcomingReminders.firstOrNull { it.triggerAtMillis >= now }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting & Date Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${BanglaDateTimeFormatter.formatFullDateWithDayBn(today)} • স্বাগতম, $userName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Permission Diagnostic Warning Banner if notifications are blocked
        if (!permissionStatus.canDeliverNotification) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ErrorRed.copy(alpha = 0.10f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = ErrorRed)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "নোটিফিকেশন পারমিশন চালু নেই",
                                style = MaterialTheme.typography.titleMedium,
                                color = ErrorRed
                            )
                            Text(
                                permissionStatus.primaryMissingReasonBn() ?: "অ্যালার্ম দেখাতে অনুমতি প্রয়োজন।",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        TextButton(onClick = onOpenPermissionFix) {
                            Text("ঠিক করুন", color = ErrorRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Today's Progress + Next Reminder Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PrimaryBlue)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "আজকের অগ্রগতি",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "${BanglaDateTimeFormatter.toBanglaNumber(stats.dailyCompletionRatePercent)}%",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val progress = (stats.dailyCompletionRatePercent / 100f).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.28f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DashboardMetricPill("মোট", stats.totalTasks)
                        DashboardMetricPill("সম্পন্ন", stats.completedTasks)
                        DashboardMetricPill("বাকি", stats.activeTasks)
                        DashboardMetricPill("মেয়াদোত্তীর্ণ", stats.overdueTasks)
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.15f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "পরবর্তী অ্যালার্ম",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = if (nextReminder != null) {
                                        "${nextReminder.title} • ${BanglaDateTimeFormatter.formatDateTimeBn(nextReminder.triggerAtMillis, zoneId)}"
                                    } else {
                                        "কোনো আসন্ন অ্যালার্ম শিডিউল করা নেই"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenNewReminder,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("+ নতুন রিমাইন্ডার", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenFocusTimer,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ফোকাস")
                }
                FilledTonalButton(
                    onClick = onOpenPlanner,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }

        // AI Summary Card
        item {
            SectionCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PrimaryBlue)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (isOnline) "AI দৈনিক সারসংক্ষেপ" else "অফলাইন দৈনিক সারসংক্ষেপ",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        StatusPill(
                            text = if (isOnline) "অনলাইন" else "অফলাইন",
                            color = if (isOnline) SuccessGreen else WarningAmber
                        )
                    }
                    Text(
                        text = dashboardSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onOpenAiAssistant,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("AI সহকারীর সাথে কথা বলুন →", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Quick Add Task Field
        item {
            SectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickTitle,
                        onValueChange = { quickTitle = it },
                        placeholder = { Text("দ্রুত কাজ যোগ করুন...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (quickTitle.isNotBlank()) {
                                onQuickAddTask(quickTitle)
                                quickTitle = ""
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "যোগ করুন", tint = PrimaryBlue)
                    }
                }
            }
        }

        // Overdue Tasks
        if (overdueTasks.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "মেয়াদোত্তীর্ণ কাজ (${BanglaDateTimeFormatter.toBanglaNumber(overdueTasks.size)})",
                        style = MaterialTheme.typography.titleMedium,
                        color = ErrorRed
                    )
                }
            }
            items(overdueTasks.take(3), key = { "overdue_${it.id}" }) { task ->
                TaskItemCard(
                    task = task,
                    zoneId = zoneId,
                    onClick = { onOpenTaskDetail(task.id) },
                    onToggleComplete = { onToggleTaskComplete(task) }
                )
            }
        }

        // Upcoming Alarms Section
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "আসন্ন অ্যালার্ম ও রিমাইন্ডার (${BanglaDateTimeFormatter.toBanglaNumber(upcomingReminders.size)})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        if (upcomingReminders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Schedule,
                    title = "কোনো আসন্ন অ্যালার্ম নেই",
                    subtitle = "উপরের '+ নতুন রিমাইন্ডার' বাটন বা AI সহকারী ব্যবহার করে রিমাইন্ডার সেট করুন।"
                )
            }
        } else {
            items(upcomingReminders.take(4), key = { "rem_${it.id}" }) { rem ->
                SectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rem.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                BanglaDateTimeFormatter.formatDateTimeBn(rem.triggerAtMillis, zoneId),
                                style = MaterialTheme.typography.bodySmall,
                                color = PrimaryBlue
                            )
                        }
                        StatusPill(text = rem.alarmStatus.labelBn, color = SuccessGreen)
                    }
                }
            }
        }

        // Due Soon or Important Tasks
        if (dueSoonTasks.isNotEmpty() || importantTasks.isNotEmpty()) {
            item {
                Text("শীঘ্রই করণীয় ও গুরুত্বপূর্ণ কাজ", style = MaterialTheme.typography.titleMedium)
            }
            val combined = (dueSoonTasks + importantTasks).distinctBy { it.id }.take(5)
            items(combined, key = { "soon_${it.id}" }) { task ->
                TaskItemCard(
                    task = task,
                    zoneId = zoneId,
                    onClick = { onOpenTaskDetail(task.id) },
                    onToggleComplete = { onToggleTaskComplete(task) }
                )
            }
        } else if (tasks.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CheckCircle,
                    title = "আপনার কাজের তালিকা এখনো খালি",
                    subtitle = "প্রথম কাজ বা রিমাইন্ডার যোগ করলে এখানে আজকের সব তথ্য দেখা যাবে।"
                )
            }
        }
    }
}

@Composable
private fun DashboardMetricPill(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = BanglaDateTimeFormatter.toBanglaNumber(count),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.85f),
            style = MaterialTheme.typography.bodySmall
        )
    }
}
