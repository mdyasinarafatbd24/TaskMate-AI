package com.taskmate.ai.reminder.ui

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taskmate.ai.MainActivity
import com.taskmate.ai.TaskMateApplication
import com.taskmate.ai.domain.model.AlarmStatus
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import com.taskmate.ai.reminder.ReminderSoundPlayer
import com.taskmate.ai.ui.theme.TaskMateTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId

class FullScreenReminderActivity : ComponentActivity() {

    companion object {
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_DESCRIPTION = "extra_description"
        const val EXTRA_TIME_LABEL = "extra_time_label"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_KIND = "extra_kind"
        const val EXTRA_FULLSCREEN_LIMITED = "extra_fullscreen_limited"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenFlags()

        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID).orEmpty()
        val taskId = intent.getStringExtra(EXTRA_TASK_ID)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "কাজের রিমাইন্ডার"
        val description = intent.getStringExtra(EXTRA_DESCRIPTION).orEmpty()
        val timeLabel = intent.getStringExtra(EXTRA_TIME_LABEL).orEmpty()
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val fullScreenLimited = intent.getBooleanExtra(EXTRA_FULLSCREEN_LIMITED, false)

        val app = application as TaskMateApplication

        setContent {
            TaskMateTheme(darkTheme = true) {
                val scope = rememberCoroutineScope()
                FullScreenReminderScreen(
                    title = title,
                    description = description,
                    scheduledTimeLabel = timeLabel,
                    fullScreenLimited = fullScreenLimited,
                    onStartTask = {
                        acknowledgeAndStop(app, notificationId)
                        scope.launch {
                            if (!taskId.isNullOrBlank()) {
                                app.taskRepository.startTask(taskId)
                                app.reminderScheduler.cancelRemindersForTask(taskId, "কাজ শুরু করা হয়েছে")
                            }
                            if (reminderId.isNotBlank()) {
                                app.database.reminderDao().updateDeliveryOutcome(
                                    reminderId,
                                    AlarmStatus.COMPLETED,
                                    "কাজ শুরু করা হয়েছে",
                                    null,
                                    System.currentTimeMillis()
                                )
                            }
                            startActivity(
                                Intent(this@FullScreenReminderActivity, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                    putExtra("extra_focus_task_id", taskId)
                                }
                            )
                            finish()
                        }
                    },
                    onSnooze = { minutes ->
                        acknowledgeAndStop(app, notificationId)
                        scope.launch {
                            if (reminderId.isNotBlank()) {
                                app.reminderScheduler.snoozeReminder(reminderId, minutes)
                            }
                            finish()
                        }
                    },
                    onComplete = {
                        acknowledgeAndStop(app, notificationId)
                        scope.launch {
                            if (!taskId.isNullOrBlank()) {
                                app.taskRepository.completeTask(taskId)
                            } else if (reminderId.isNotBlank()) {
                                app.database.reminderDao().updateDeliveryOutcome(
                                    reminderId,
                                    AlarmStatus.COMPLETED,
                                    "সম্পন্ন হয়েছে",
                                    null,
                                    System.currentTimeMillis()
                                )
                            }
                            finish()
                        }
                    },
                    onReschedule = {
                        acknowledgeAndStop(app, notificationId)
                        startActivity(
                            Intent(this@FullScreenReminderActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                putExtra("extra_reschedule_task_id", taskId)
                                putExtra("extra_reminder_id", reminderId)
                            }
                        )
                        finish()
                    },
                    onDismiss = {
                        acknowledgeAndStop(app, notificationId)
                        scope.launch {
                            if (reminderId.isNotBlank()) {
                                app.database.reminderDao().updateDeliveryOutcome(
                                    reminderId,
                                    AlarmStatus.TRIGGERED,
                                    "ব্যবহারকারী বন্ধ করেছেন",
                                    null,
                                    System.currentTimeMillis()
                                )
                            }
                            finish()
                        }
                    }
                )
            }
        }
    }

    private fun acknowledgeAndStop(app: TaskMateApplication, notificationId: Int) {
        ReminderSoundPlayer.stop()
        if (notificationId != -1) {
            app.notificationManager.cancelNotification(notificationId)
        }
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }
}

@Composable
private fun FullScreenReminderScreen(
    title: String,
    description: String,
    scheduledTimeLabel: String,
    fullScreenLimited: Boolean,
    onStartTask: () -> Unit,
    onSnooze: (Int) -> Unit,
    onComplete: () -> Unit,
    onReschedule: () -> Unit,
    onDismiss: () -> Unit
) {
    var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "alarm_wave")
    val outerScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outer_pulse"
    )
    val innerScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "inner_pulse"
    )

    val liveTime = BanglaDateTimeFormatter.formatTimeBn(currentMillis, ZoneId.systemDefault())

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0B1220)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF1E293B)
                ) {
                    Text(
                        text = "TaskMate AI Reminder • কাজের রিমাইন্ডার",
                        color = Color(0xFF93C5FD),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = liveTime,
                    color = Color(0xFFF8FAFC),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold
                )

                if (scheduledTimeLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "নির্ধারিত সময়: $scheduledTimeLabel",
                        color = Color(0xFF94A3B8),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(160.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .scale(outerScale)
                            .background(Color(0xFF2563EB).copy(alpha = 0.18f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .scale(innerScale)
                            .background(Color(0xFF2563EB).copy(alpha = 0.34f), CircleShape)
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(84.dp)
                            .background(Color(0xFF2563EB), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = "কাজের রিমাইন্ডার অ্যালার্ম",
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = title,
                    color = Color(0xFFF8FAFC),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                if (description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = description,
                        color = Color(0xFFCBD5E1),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }

                if (fullScreenLimited) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "দ্রষ্টব্য: আপনার ফোনে ফুল-স্ক্রিন অ্যালার্ম সীমিত থাকলে এটি নোটিফিকেশন হিসেবেও প্রদর্শিত হয়।",
                        color = Color(0xFFFBBF24),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onStartTask,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("কাজ শুরু করি", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 10, 15).forEach { mins ->
                        FilledTonalButton(
                            onClick = { onSnooze(mins) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF1E293B),
                                contentColor = Color(0xFFE2E8F0)
                            )
                        ) {
                            Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${BanglaDateTimeFormatter.toBanglaNumber(mins)} মি.", fontSize = 13.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onComplete,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("সম্পন্ন", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onReschedule,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF93C5FD))
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("সময় পরিবর্তন")
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("বন্ধ করুন")
                }
            }
        }
    }
}
