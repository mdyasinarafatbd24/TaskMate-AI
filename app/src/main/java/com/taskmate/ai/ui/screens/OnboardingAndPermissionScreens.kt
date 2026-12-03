package com.taskmate.ai.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taskmate.ai.reminder.ReminderPermissionChecker
import com.taskmate.ai.reminder.ReminderPermissionStatus
import com.taskmate.ai.ui.components.SectionCard
import com.taskmate.ai.ui.components.StatusPill
import com.taskmate.ai.ui.theme.DarkNavy
import com.taskmate.ai.ui.theme.PrimaryBlue
import com.taskmate.ai.ui.theme.SuccessGreen
import com.taskmate.ai.ui.theme.WarningAmber
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(800L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkNavy),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                modifier = Modifier.size(88.dp),
                shape = CircleShape,
                color = PrimaryBlue
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.TaskAlt,
                        contentDescription = "TaskMate AI",
                        tint = Color.White,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "TaskMate AI",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "আপনার ব্যক্তিগত AI ও স্মার্ট রিমাইন্ডার সহকারী",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF94A3B8)
            )
        }
    }
}

@Composable
fun OnboardingScreen(
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = PrimaryBlue.copy(alpha = 0.12f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(34.dp))
                }
            }
            Text(
                text = "TaskMate AI-তে স্বাগতম",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "বাংলা বা ইংরেজিতে বলুন বা লিখুন—আপনার কাজ মনে রাখা এবং সঠিক সময়ে ফোনের অ্যালার্ম বাজানো এখন আরও নির্ভরযোগ্য।",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OnboardingFeatureCard(
                icon = Icons.Rounded.Alarm,
                title = "আসল Android অ্যালার্ম",
                description = "অ্যাপ বন্ধ থাকলেও ফোনের AlarmManager দিয়ে নির্ধারিত সময়ে নোটিফিকেশন ও অ্যালার্ম দেবে।"
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.AutoAwesome,
                title = "বাংলা AI সহকারী (অনলাইন ও অফলাইন)",
                description = "“আজ রাত ১০টায় ওষুধ খাওয়ার কথা মনে করিয়ে দিও” বললেই সময় বুঝে কাজ সেভ ও শিডিউল করবে।"
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "স্মার্ট ফলো-আপ ও দৈনিক পরিকল্পনা",
                description = "ভুলে গেলে স্মার্ট ফলো-আপ দেবে এবং প্রতিদিন রাতে আগামীকালের পরিকল্পনা সাজাতে সাহায্য করবে।"
            )
        }

        Column(modifier = Modifier.padding(top = 24.dp)) {
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("শুরু করুন ও পারমিশন দেখুন", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    SectionCard {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PrimaryBlue.copy(alpha = 0.12f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = PrimaryBlue)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionSetupScreen(
    permissionStatus: ReminderPermissionStatus,
    permissionChecker: ReminderPermissionChecker,
    onRefreshPermissions: () -> Unit,
    onContinue: () -> Unit,
    showBackSkip: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("রিমাইন্ডার পারমিশন সেটআপ") },
                actions = {
                    if (showBackSkip) {
                        TextButton(onClick = onContinue) {
                            Text("পরে করব")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "সময়মতো অ্যালার্ম ও নোটিফিকেশন পাওয়ার জন্য নিচের অনুমতিগুলো কেন প্রয়োজন তা এখানে পরিষ্কারভাবে দেওয়া হলো:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            PermissionExplainCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "১. নোটিফিকেশন পারমিশন",
                reason = "Android 13+ ফোনে রিমাইন্ডার বা টেস্ট অ্যালার্ম পর্দায় দেখানোর জন্য এই অনুমতি আবশ্যক।",
                granted = permissionStatus.postNotificationsGranted && permissionStatus.appNotificationsEnabled,
                actionLabel = if (permissionStatus.postNotificationsGranted) "সেটিংস খুলুন" else "অনুমতি দিন",
                onAction = {
                    if (!permissionStatus.postNotificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.startActivity(permissionChecker.buildAppNotificationSettingsIntent())
                    }
                }
            )

            PermissionExplainCard(
                icon = Icons.Rounded.Alarm,
                title = "২. সঠিক সময়ে অ্যালার্ম (Exact Alarm)",
                reason = "নির্ধারিত মিনিট ও সেকেন্ডেই অ্যালার্ম বাজাতে সাহায্য করে। এটি না থাকলে Android ব্যাটারি বাঁচাতে অ্যালার্ম কিছুটা দেরি করতে পারে।",
                granted = permissionStatus.exactAlarmGranted,
                actionLabel = "Exact Alarm সেটিংস",
                onAction = {
                    context.startActivity(permissionChecker.buildExactAlarmSettingsIntent())
                }
            )

            PermissionExplainCard(
                icon = Icons.Rounded.Fullscreen,
                title = "৩. ফুল-স্ক্রিন রিমাইন্ডার",
                reason = "স্ক্রিন লক থাকা অবস্থায় বড় অ্যালার্ম স্ক্রিন দেখানোর জন্য। কিছু ফোনে এটি বন্ধ থাকলে সাধারণ হাই-প্রায়োরিটি নোটিফিকেশন দেখাবে।",
                granted = permissionStatus.fullScreenIntentGranted,
                actionLabel = "ফুল-স্ক্রিন সেটিংস",
                onAction = {
                    context.startActivity(permissionChecker.buildFullScreenIntentSettingsIntent())
                }
            )

            PermissionExplainCard(
                icon = Icons.Rounded.BatterySaver,
                title = "৪. ব্যাটারি অপটিমাইজেশন ছাড়",
                reason = "Xiaomi, Samsung, Oppo, Vivo ফোনে ব্যাকগ্রাউন্ডে অ্যালার্ম বন্ধ হওয়া ঠেকাতে ব্যাটারি Unrestricted রাখা ভালো।",
                granted = permissionStatus.ignoringBatteryOptimizations,
                actionLabel = "ব্যাটারি সেটিংস",
                onAction = {
                    context.startActivity(permissionChecker.buildBatteryOptimizationIntent())
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("সম্পন্ন — অ্যাপে প্রবেশ করুন")
            }

            Text(
                text = "পারমিশন না দিলেও আপনি কাজ তৈরি, তালিকা দেখা এবং ক্যালেন্ডার ব্যবহার করতে পারবেন।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun PermissionExplainCard(
    icon: ImageVector,
    title: String,
    reason: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    SectionCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(icon, contentDescription = null, tint = PrimaryBlue)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(
                    text = if (granted) "চালু আছে" else "প্রয়োজন",
                    color = if (granted) SuccessGreen else WarningAmber
                )
            }
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!granted) {
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("সিস্টেম দ্বারা নিশ্চিতকৃত", style = MaterialTheme.typography.labelMedium, color = SuccessGreen)
                }
            }
        }
    }
}
