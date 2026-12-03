package com.taskmate.ai.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taskmate.ai.data.datastore.UserSettings
import com.taskmate.ai.data.local.entity.CategoryEntity
import com.taskmate.ai.data.local.entity.ProjectEntity
import com.taskmate.ai.domain.model.ReminderMode
import com.taskmate.ai.domain.model.ThemeModeOption
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import com.taskmate.ai.reminder.ReminderPermissionChecker
import com.taskmate.ai.reminder.ReminderPermissionStatus
import com.taskmate.ai.ui.TestAlarmUiState
import com.taskmate.ai.ui.components.ConfirmActionDialog
import com.taskmate.ai.ui.components.SectionCard
import com.taskmate.ai.ui.components.StatusPill
import com.taskmate.ai.ui.theme.ErrorRed
import com.taskmate.ai.ui.theme.PrimaryBlue
import com.taskmate.ai.ui.theme.SuccessGreen
import com.taskmate.ai.ui.theme.WarningAmber
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    upcomingCount: Int,
    permissionStatus: ReminderPermissionStatus,
    onOpenReminderDiagnostics: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenCategoriesProjects: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenBackupPrivacy: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("সেটিংস ও টুলস", fontWeight = FontWeight.Bold) })
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsMenuRow(
                icon = Icons.Rounded.Alarm,
                title = "Reminder & Alarm ডায়াগনস্টিকস",
                subtitle = "১০ সেকেন্ডের টেস্ট অ্যালার্ম, পারমিশন ও আসন্ন অ্যালার্ম (${BanglaDateTimeFormatter.toBanglaNumber(upcomingCount)}টি)",
                badge = if (permissionStatus.canDeliverNotification) "প্রস্তুত" else "সমস্যা",
                badgePositive = permissionStatus.canDeliverNotification,
                onClick = onOpenReminderDiagnostics
            )
            SettingsMenuRow(
                icon = Icons.Rounded.Security,
                title = "পারমিশন সেটআপ",
                subtitle = "নোটিফিকেশন, Exact Alarm, ফুল-স্ক্রিন ও ব্যাটারি অপটিমাইজেশন",
                onClick = onOpenPermissions
            )
            SettingsMenuRow(
                icon = Icons.Rounded.EventNote,
                title = "দৈনিক পরিকল্পনা (Daily Planner)",
                subtitle = "রাতের অটো রিমাইন্ডার ও আগামীকালের সময়সূচি",
                onClick = onOpenPlanner
            )
            SettingsMenuRow(
                icon = Icons.Rounded.Timer,
                title = "ফোকাস টাইমার",
                subtitle = "কাজে মনোযোগ দেওয়ার টাইমার ও সেশন ট্র্যাকিং",
                onClick = onOpenFocus
            )
            SettingsMenuRow(
                icon = Icons.Rounded.Analytics,
                title = "কর্মদক্ষতা ও পরিসংখ্যান",
                subtitle = "সম্পন্ন কাজ, ব্যয়িত সময় ও সাপ্তাহিক অগ্রগতি",
                onClick = onOpenStatistics
            )
            SettingsMenuRow(
                icon = Icons.Rounded.Category,
                title = "ক্যাটাগরি ও প্রজেক্ট",
                subtitle = "কাজের ধরন ও প্রজেক্ট তৈরি বা পরিচালনা",
                onClick = onOpenCategoriesProjects
            )
            SettingsMenuRow(
                icon = Icons.Rounded.Person,
                title = "প্রোফাইল ও থিম পছন্দ",
                subtitle = "নাম, ভাষা, ডার্ক থিম ও টাইমজোন",
                onClick = onOpenProfile
            )
            SettingsMenuRow(
                icon = Icons.Rounded.Backup,
                title = "ব্যাকআপ ও গোপনীয়তা",
                subtitle = "লোকাল ডাটা এক্সপোর্ট ও সব তথ্য মুছে ফেলার নিয়ন্ত্রণ",
                onClick = onOpenBackupPrivacy
            )
        }
    }
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    badgePositive: Boolean = true,
    onClick: () -> Unit
) {
    SectionCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (badge != null) {
                StatusPill(badge, if (badgePositive) SuccessGreen else ErrorRed)
                Spacer(Modifier.width(6.dp))
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSettingsScreen(
    settings: UserSettings,
    permissionStatus: ReminderPermissionStatus,
    permissionChecker: ReminderPermissionChecker,
    upcomingCount: Int,
    testAlarmState: TestAlarmUiState,
    onBack: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onStart10SecTestAlarm: () -> Unit,
    onCancelTestAlarm: () -> Unit,
    onSendImmediateTestNotification: () -> Unit,
    onUpdatePreferences: (Boolean, Boolean, ReminderMode, Int, Boolean) -> Unit,
    onUpdateQuietHours: (Boolean, Int, Int) -> Unit,
    onUpdateTimezone: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        onRefreshPermissions()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reminder & Alarm") },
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
            // Test Alarm Card
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = PrimaryBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("আসল টেস্ট অ্যালার্ম ও ডায়াগনস্টিক", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        "এই বাটনটি আসল AlarmManager, BroadcastReceiver এবং NotificationManager ব্যবহার করে ১০ সেকেন্ড পরে একটি বাস্তব অ্যালার্ম চালাবে।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (testAlarmState.isRunning) {
                        Text(
                            "কাউন্টডাউন: ${BanglaDateTimeFormatter.toBanglaNumber(testAlarmState.countdownSeconds)} সেকেন্ড বাকি...",
                            style = MaterialTheme.typography.titleMedium,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = onCancelTestAlarm,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("টেস্ট অ্যালার্ম বাতিল করুন")
                        }
                    } else {
                        Button(
                            onClick = onStart10SecTestAlarm,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Text("১০ সেকেন্ডের টেস্ট অ্যালার্ম")
                        }
                    }

                    OutlinedButton(
                        onClick = onSendImmediateTestNotification,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("তাৎক্ষণিক টেস্ট নোটিফিকেশন (অ্যালার্ম ছাড়া)")
                    }

                    testAlarmState.statusMessage?.let { msg ->
                        StatusPill(
                            text = msg,
                            color = when (testAlarmState.isSuccess) {
                                true -> SuccessGreen
                                false -> ErrorRed
                                null -> PrimaryBlue
                            }
                        )
                    }
                }
            }

            // Live Diagnostic Statuses
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("সিস্টেম পারমিশন ও স্ট্যাটাস", style = MaterialTheme.typography.titleMedium)

                    DiagnosticRow(
                        label = "নোটিফিকেশন পারমিশন",
                        ok = permissionStatus.postNotificationsGranted && permissionStatus.appNotificationsEnabled,
                        fixLabel = "অনুমতি দিন",
                        onFix = {
                            if (!permissionStatus.postNotificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                context.startActivity(permissionChecker.buildAppNotificationSettingsIntent())
                            }
                        }
                    )
                    DiagnosticRow(
                        label = "নোটিফিকেশন চ্যানেল",
                        ok = permissionStatus.reminderChannelEnabled,
                        fixLabel = "চ্যানেল খুলুন",
                        onFix = { context.startActivity(permissionChecker.buildChannelSettingsIntent()) }
                    )
                    DiagnosticRow(
                        label = "Exact Alarm পারমিশন",
                        ok = permissionStatus.exactAlarmGranted,
                        fixLabel = "সেটিংস",
                        onFix = { context.startActivity(permissionChecker.buildExactAlarmSettingsIntent()) }
                    )
                    DiagnosticRow(
                        label = "ফুল-স্ক্রিন রিমাইন্ডার",
                        ok = permissionStatus.fullScreenIntentGranted,
                        fixLabel = "সেটিংস",
                        onFix = { context.startActivity(permissionChecker.buildFullScreenIntentSettingsIntent()) }
                    )

                    Text("আসন্ন অ্যালার্ম সংখ্যা: ${BanglaDateTimeFormatter.toBanglaNumber(upcomingCount)}টি", style = MaterialTheme.typography.bodyMedium)
                    Text("সর্বশেষ অ্যালার্ম ফলাফল: ${settings.lastAlarmStatusMessage}", style = MaterialTheme.typography.bodySmall)
                    settings.lastAlarmErrorMessage?.let { err ->
                        Text("সর্বশেষ সতর্কতা/ত্রুটি: $err", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                    }
                }
            }

            // Sound, Vibration & Quiet Hours
            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("শব্দ, ভাইব্রেশন ও ডিফল্ট নিয়ম", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("অ্যালার্ম সাউন্ড")
                        Switch(
                            checked = settings.soundEnabled,
                            onCheckedChange = {
                                onUpdatePreferences(
                                    it,
                                    settings.vibrationEnabled,
                                    settings.defaultReminderMode,
                                    settings.defaultReminderOffsetMinutes,
                                    settings.autoScheduleExplicitReminders
                                )
                            }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ভাইব্রেশন")
                        Switch(
                            checked = settings.vibrationEnabled,
                            onCheckedChange = {
                                onUpdatePreferences(
                                    settings.soundEnabled,
                                    it,
                                    settings.defaultReminderMode,
                                    settings.defaultReminderOffsetMinutes,
                                    settings.autoScheduleExplicitReminders
                                )
                            }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("কোয়ায়েট আওয়ার (রাত ১১টা – সকাল ৬টা)")
                            Text("এই সময়ে স্মার্ট ফলো-আপ বিরত থাকবে", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.quietHoursEnabled,
                            onCheckedChange = { onUpdateQuietHours(it, 23, 6) }
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("স্বয়ংক্রিয় শিডিউল (স্পষ্ট সময় থাকলে)")
                            Text("চ্যাটে তারিখ ও সময় স্পষ্ট থাকলে প্রিভিউ ছাড়াই শিডিউল করবে", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.autoScheduleExplicitReminders,
                            onCheckedChange = {
                                onUpdatePreferences(
                                    settings.soundEnabled,
                                    settings.vibrationEnabled,
                                    settings.defaultReminderMode,
                                    settings.defaultReminderOffsetMinutes,
                                    it
                                )
                            }
                        )
                    }

                    Text("টাইমজোন (${settings.timezoneId})", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Asia/Dhaka", ZoneId.systemDefault().id, "UTC", "Asia/Kolkata", "Asia/Riyadh")
                            .distinct()
                            .forEach { tz ->
                                FilterChip(
                                    selected = settings.timezoneId == tz,
                                    onClick = { onUpdateTimezone(tz) },
                                    label = { Text(tz) }
                                )
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    ok: Boolean,
    fixLabel: String,
    onFix: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill(if (ok) "চালু" else "বন্ধ", if (ok) SuccessGreen else ErrorRed)
            if (!ok) {
                OutlinedButton(onClick = onFix, shape = RoundedCornerShape(10.dp)) {
                    Text(fixLabel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesProjectsScreen(
    categories: List<CategoryEntity>,
    projects: List<ProjectEntity>,
    onBack: () -> Unit,
    onCreateCategory: (String, Long) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onCreateProject: (String, String, Long) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    var catInput by remember { mutableStateOf("") }
    var projInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ক্যাটাগরি ও প্রজেক্ট") },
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
                    Text("ক্যাটাগরি", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = catInput,
                            onValueChange = { catInput = it },
                            placeholder = { Text("নতুন ক্যাটাগরি...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            if (catInput.isNotBlank()) {
                                onCreateCategory(catInput, 0xFF2563EB)
                                catInput = ""
                            }
                        }) { Text("যোগ") }
                    }
                    categories.forEach { cat ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("• ${cat.name}", style = MaterialTheme.typography.bodyLarge)
                            if (!cat.isDefault) {
                                IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "মুছুন", tint = ErrorRed)
                                }
                            }
                        }
                    }
                }
            }

            SectionCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("প্রজেক্ট", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = projInput,
                            onValueChange = { projInput = it },
                            placeholder = { Text("নতুন প্রজেক্ট...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            if (projInput.isNotBlank()) {
                                onCreateProject(projInput, "", 0xFF16A34A)
                                projInput = ""
                            }
                        }) { Text("যোগ") }
                    }
                    if (projects.isEmpty()) {
                        Text("এখনও কোনো প্রজেক্ট তৈরি করা হয়নি।", style = MaterialTheme.typography.bodySmall)
                    } else {
                        projects.forEach { proj ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("• ${proj.name}", style = MaterialTheme.typography.bodyLarge)
                                IconButton(onClick = { onDeleteProject(proj.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "মুছুন", tint = ErrorRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onSaveProfile: (String, String, ThemeModeOption) -> Unit
) {
    var name by remember(settings.userName) { mutableStateOf(settings.userName) }
    var lang by remember(settings.languageCode) { mutableStateOf(settings.languageCode) }
    var theme by remember(settings.themeMode) { mutableStateOf(settings.themeMode) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("প্রোফাইল ও পছন্দ") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("আপনার নাম") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )

            Text("অ্যাপের ভাষা", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = lang == "bn", onClick = { lang = "bn" }, label = { Text("বাংলা (ডিফল্ট)") })
                FilterChip(selected = lang == "en", onClick = { lang = "en" }, label = { Text("English") })
            }

            Text("থিম (Theme)", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeModeOption.entries.forEach { option ->
                    FilterChip(
                        selected = theme == option,
                        onClick = { theme = option },
                        label = { Text(option.labelBn) }
                    )
                }
            }

            Button(
                onClick = { onSaveProfile(name, lang, theme) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("সংরক্ষণ করুন")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupPrivacyScreen(
    onBack: () -> Unit,
    onExportJson: ((String) -> Unit) -> Unit,
    onDeleteAllData: () -> Unit
) {
    var exportedPreview by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ব্যাকআপ ও গোপনীয়তা") },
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
                    Text("লোকাল-ফার্স্ট ও গোপনীয়তা নীতি", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "• আপনার সব কাজ, নোট এবং রিমাইন্ডার আপনার ফোনের লোকাল Room ডাটাবেসে সংরক্ষিত থাকে।\n• কোনো গোপন API key অ্যাপের কোডে রাখা হয়নি।\n• অ্যালার্ম এবং অফলাইন বাংলা পার্সার ইন্টারনেট ছাড়াই কাজ করে।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = { onExportJson { exportedPreview = it } },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("কাজের JSON ব্যাকআপ তৈরি করুন")
            }

            exportedPreview?.let { jsonText ->
                SectionCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("ব্যাকআপ প্রিভিউ:", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(jsonText.take(1200), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            OutlinedButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
            ) {
                Text("সব ডাটা ও অ্যালার্ম মুছে ফেলুন")
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmActionDialog(
            title = "সব ডাটা মুছে ফেলবেন?",
            message = "সব কাজ, রিমাইন্ডার, অ্যালার্ম এবং AI চ্যাট ইতিহাস স্থায়ীভাবে মুছে যাবে।",
            confirmLabel = "হ্যাঁ, সব মুছুন",
            isDestructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteAllData()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
