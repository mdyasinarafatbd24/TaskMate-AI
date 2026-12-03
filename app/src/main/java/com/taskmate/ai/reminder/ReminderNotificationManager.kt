package com.taskmate.ai.reminder

import android.annotation.SuppressLint
import android.app.Notification
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.taskmate.ai.MainActivity
import com.taskmate.ai.R
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.domain.model.ReminderKind
import com.taskmate.ai.domain.util.BanglaDateTimeFormatter
import com.taskmate.ai.reminder.receiver.ReminderActionReceiver
import com.taskmate.ai.reminder.ui.FullScreenReminderActivity
import java.time.ZoneId

data class NotificationPostResult(
    val posted: Boolean,
    val usedFullScreenIntent: Boolean,
    val errorMessage: String? = null
)

class ReminderNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_ALARM = "taskmate_reminder_alarm"
        const val CHANNEL_FOLLOW_UP = "taskmate_smart_followup"
        const val CHANNEL_PLANNER = "taskmate_daily_planner"
        const val IMMEDIATE_TEST_NOTIFICATION_ID = 990011
    }

    private val permissionChecker = ReminderPermissionChecker(context)

    fun ensureChannelsCreated() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.reminder_channel_desc)
            enableLights(true)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(false)
            setSound(alarmSound, audioAttributes)
        }

        val followUpChannel = NotificationChannel(
            CHANNEL_FOLLOW_UP,
            context.getString(R.string.followup_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.followup_channel_desc)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val plannerChannel = NotificationChannel(
            CHANNEL_PLANNER,
            context.getString(R.string.planner_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.planner_channel_desc)
        }

        manager.createNotificationChannel(alarmChannel)
        manager.createNotificationChannel(followUpChannel)
        manager.createNotificationChannel(plannerChannel)
    }

    @SuppressLint("MissingPermission")
    fun showReminderNotification(reminder: ReminderEntity): NotificationPostResult {
        ensureChannelsCreated()
        val permissions = permissionChecker.checkStatus()

        if (!permissions.postNotificationsGranted) {
            return NotificationPostResult(
                posted = false,
                usedFullScreenIntent = false,
                errorMessage = "নোটিফিকেশন পারমিশন (POST_NOTIFICATIONS) দেওয়া হয়নি।"
            )
        }
        if (!permissions.appNotificationsEnabled) {
            return NotificationPostResult(
                posted = false,
                usedFullScreenIntent = false,
                errorMessage = "ফোনের সেটিংস থেকে TaskMate AI-এর নোটিফিকেশন বন্ধ করা আছে।"
            )
        }
        if (!permissions.reminderChannelEnabled) {
            return NotificationPostResult(
                posted = false,
                usedFullScreenIntent = false,
                errorMessage = "রিমাইন্ডার নোটিফিকেশন চ্যানেল বন্ধ আছে।"
            )
        }

        val zoneId = runCatching { ZoneId.of(reminder.timezoneId) }.getOrDefault(ZoneId.systemDefault())
        val timeLabel = BanglaDateTimeFormatter.formatDateTimeBn(reminder.triggerAtMillis, zoneId)
        val notificationId = reminder.alarmRequestCode

        val fullScreenIntent = Intent(context, FullScreenReminderActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(FullScreenReminderActivity.EXTRA_REMINDER_ID, reminder.id)
            putExtra(FullScreenReminderActivity.EXTRA_TASK_ID, reminder.taskId)
            putExtra(FullScreenReminderActivity.EXTRA_TITLE, reminder.title)
            putExtra(FullScreenReminderActivity.EXTRA_DESCRIPTION, reminder.description)
            putExtra(FullScreenReminderActivity.EXTRA_TIME_LABEL, timeLabel)
            putExtra(FullScreenReminderActivity.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(FullScreenReminderActivity.EXTRA_KIND, reminder.reminderKind.name)
            putExtra(FullScreenReminderActivity.EXTRA_FULLSCREEN_LIMITED, !permissions.fullScreenIntentGranted)
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("extra_reminder_id", reminder.id)
            putExtra("extra_task_id", reminder.taskId)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId + 10_000,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val startIntent = buildActionPendingIntent(
            reminder = reminder,
            action = ReminderActionReceiver.ACTION_START_TASK,
            requestOffset = 1,
            notificationId = notificationId
        )
        val snooze5Intent = buildActionPendingIntent(
            reminder = reminder,
            action = ReminderActionReceiver.ACTION_SNOOZE_5,
            requestOffset = 2,
            notificationId = notificationId
        )
        val completeIntent = buildActionPendingIntent(
            reminder = reminder,
            action = ReminderActionReceiver.ACTION_COMPLETE_TASK,
            requestOffset = 3,
            notificationId = notificationId
        )
        val dismissIntent = buildActionPendingIntent(
            reminder = reminder,
            action = ReminderActionReceiver.ACTION_DISMISS,
            requestOffset = 4,
            notificationId = notificationId
        )

        val channelId = when (reminder.reminderKind) {
            ReminderKind.DAILY_PLANNER -> CHANNEL_PLANNER
            ReminderKind.SMART_FOLLOW_UP -> CHANNEL_FOLLOW_UP
            else -> CHANNEL_ALARM
        }

        val labelPrefix = when (reminder.reminderKind) {
            ReminderKind.TEST_ALARM -> "TaskMate AI টেস্ট অ্যালার্ম"
            ReminderKind.DAILY_PLANNER -> "রাতের দৈনিক পরিকল্পনা"
            ReminderKind.SMART_FOLLOW_UP -> "কাজ ফলো-আপ (${BanglaDateTimeFormatter.toBanglaNumber(reminder.followUpAttempt)})"
            ReminderKind.TASK_PRIMARY -> "কাজের রিমাইন্ডার"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$labelPrefix: ${reminder.title}")
            .setContentText(
                if (reminder.description.isNotBlank()) {
                    "$timeLabel • ${reminder.description}"
                } else {
                    "সময়: $timeLabel"
                }
            )
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    buildString {
                        append("কাজ: ${reminder.title}\nসময়: $timeLabel")
                        if (reminder.description.isNotBlank()) {
                            append("\nবিবরণ: ${reminder.description}")
                        }
                        if (!permissions.fullScreenIntentGranted && reminder.reminderKind != ReminderKind.DAILY_PLANNER) {
                            append("\n(ফুল-স্ক্রিন পারমিশন না থাকায় হাই-প্রায়োরিটি নোটিফিকেশন হিসেবে দেখানো হয়েছে)")
                        }
                    }
                )
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(
                if (reminder.reminderKind == ReminderKind.DAILY_PLANNER) {
                    NotificationCompat.CATEGORY_REMINDER
                } else {
                    NotificationCompat.CATEGORY_ALARM
                }
            )
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setDeleteIntent(dismissIntent)
            .setContentIntent(
                if (reminder.reminderKind == ReminderKind.DAILY_PLANNER) contentPendingIntent else fullScreenPendingIntent
            )
            .addAction(0, "কাজ শুরু করি", startIntent)
            .addAction(0, "৫ মি. পরে", snooze5Intent)
            .addAction(0, "সম্পন্ন", completeIntent)

        val shouldUseFullScreen = reminder.reminderKind != ReminderKind.DAILY_PLANNER &&
            permissions.fullScreenIntentGranted

        if (shouldUseFullScreen) {
            builder.setFullScreenIntent(fullScreenPendingIntent, true)
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            NotificationPostResult(
                posted = true,
                usedFullScreenIntent = shouldUseFullScreen,
                errorMessage = if (!permissions.fullScreenIntentGranted && reminder.reminderKind != ReminderKind.DAILY_PLANNER) {
                    "নোটিফিকেশন দেখানো হয়েছে, তবে ফুল-স্ক্রিন অ্যালার্ম পারমিশন নেই।"
                } else {
                    null
                }
            )
        } catch (se: SecurityException) {
            NotificationPostResult(
                posted = false,
                usedFullScreenIntent = false,
                errorMessage = "নোটিফিকেশন পাঠাতে নিরাপত্তা অনুমতি ব্যর্থ: ${se.localizedMessage ?: "Permission denied"}"
            )
        } catch (t: Throwable) {
            NotificationPostResult(
                posted = false,
                usedFullScreenIntent = false,
                errorMessage = "নোটিফিকেশন দেখাতে ত্রুটি: ${t.localizedMessage ?: t::class.java.simpleName}"
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun postImmediateTestNotification(): NotificationPostResult {
        ensureChannelsCreated()
        val permissions = permissionChecker.checkStatus()
        if (!permissions.canDeliverNotification) {
            return NotificationPostResult(
                posted = false,
                usedFullScreenIntent = false,
                errorMessage = permissions.primaryMissingReasonBn() ?: "নোটিফিকেশন পারমিশন নেই।"
            )
        }
        val openIntent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            IMMEDIATE_TEST_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("তাৎক্ষণিক টেস্ট নোটিফিকেশন (অ্যালার্ম নয়)")
            .setContentText("নোটিফিকেশন চ্যানেল এবং পারমিশন সঠিকভাবে কাজ করছে।")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(IMMEDIATE_TEST_NOTIFICATION_ID, notification)
            NotificationPostResult(posted = true, usedFullScreenIntent = false)
        } catch (t: Throwable) {
            NotificationPostResult(
                posted = false,
                usedFullScreenIntent = false,
                errorMessage = t.localizedMessage ?: "তাৎক্ষণিক নোটিফিকেশন ব্যর্থ"
            )
        }
    }

    fun cancelNotification(notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    private fun buildActionPendingIntent(
        reminder: ReminderEntity,
        action: String,
        requestOffset: Int,
        notificationId: Int
    ): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            this.action = action
            putExtra(ReminderActionReceiver.EXTRA_REMINDER_ID, reminder.id)
            putExtra(ReminderActionReceiver.EXTRA_TASK_ID, reminder.taskId)
            putExtra(ReminderActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val code = (notificationId * 10 + requestOffset).let { if (it < 0) -it else it }
        return PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
