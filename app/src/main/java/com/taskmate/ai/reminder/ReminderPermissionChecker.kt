package com.taskmate.ai.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class ReminderPermissionStatus(
    val postNotificationsGranted: Boolean,
    val appNotificationsEnabled: Boolean,
    val reminderChannelEnabled: Boolean,
    val exactAlarmGranted: Boolean,
    val fullScreenIntentGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean
) {
    val canDeliverNotification: Boolean
        get() = postNotificationsGranted && appNotificationsEnabled && reminderChannelEnabled

    val allRecommendedGranted: Boolean
        get() = canDeliverNotification && exactAlarmGranted && fullScreenIntentGranted

    fun primaryMissingReasonBn(): String? = when {
        !postNotificationsGranted -> "নোটিফিকেশন পারমিশন বন্ধ আছে (Android 13+)"
        !appNotificationsEnabled -> "অ্যাপের সব নোটিফিকেশন সিস্টেম থেকে বন্ধ করা আছে"
        !reminderChannelEnabled -> "রিমাইন্ডার নোটিফিকেশন চ্যানেল বন্ধ করা আছে"
        !exactAlarmGranted -> "সঠিক সময়ে অ্যালার্ম (Exact Alarm) পারমিশন নেই"
        !fullScreenIntentGranted -> "ফুল-স্ক্রিন রিমাইন্ডার পারমিশন নেই (সাধারণ নোটিফিকেশন হিসেবে দেখাবে)"
        else -> null
    }
}

class ReminderPermissionChecker(private val context: Context) {

    fun checkStatus(): ReminderPermissionStatus {
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val powerManager = context.getSystemService(PowerManager::class.java)

        val postNotificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val appNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()

        val reminderChannelEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = notificationManager?.getNotificationChannel(ReminderNotificationManager.CHANNEL_ALARM)
            channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
        } else {
            true
        }

        val exactAlarmGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() ?: false
        } else {
            true
        }

        val fullScreenIntentGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificationManager?.canUseFullScreenIntent() ?: false
        } else {
            true
        }

        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true

        return ReminderPermissionStatus(
            postNotificationsGranted = postNotificationsGranted,
            appNotificationsEnabled = appNotificationsEnabled,
            reminderChannelEnabled = reminderChannelEnabled,
            exactAlarmGranted = exactAlarmGranted,
            fullScreenIntentGranted = fullScreenIntentGranted,
            ignoringBatteryOptimizations = ignoringBattery
        )
    }

    fun buildAppNotificationSettingsIntent(): Intent {
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildChannelSettingsIntent(channelId: String = ReminderNotificationManager.CHANNEL_ALARM): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppNotificationSettingsIntent()
        }
    }

    fun buildExactAlarmSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppNotificationSettingsIntent()
        }
    }

    fun buildFullScreenIntentSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            buildAppNotificationSettingsIntent()
        }
    }

    fun buildBatteryOptimizationIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
