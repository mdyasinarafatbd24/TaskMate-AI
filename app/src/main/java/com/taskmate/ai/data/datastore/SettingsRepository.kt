package com.taskmate.ai.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.taskmate.ai.domain.model.ReminderMode
import com.taskmate.ai.domain.model.ThemeModeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.ZoneId

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "taskmate_settings")

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val permissionSetupSeen: Boolean = false,
    val userName: String = "বন্ধু",
    val languageCode: String = "bn",
    val themeMode: ThemeModeOption = ThemeModeOption.SYSTEM,
    val timezoneId: String = ZoneId.systemDefault().id.ifBlank { "Asia/Dhaka" },
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val alarmToneUri: String? = null,
    val defaultReminderMode: ReminderMode = ReminderMode.SMART_FOLLOW_UP,
    val defaultReminderOffsetMinutes: Int = 0,
    val autoScheduleExplicitReminders: Boolean = true,
    val nightlyPlannerEnabled: Boolean = true,
    val nightlyPlannerHour: Int = 21,
    val nightlyPlannerMinute: Int = 0,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartHour: Int = 23,
    val quietHoursEndHour: Int = 6,
    val maxFollowUpCount: Int = 3,
    val lastAlarmStatusMessage: String = "এখনও কোনো অ্যালার্ম ট্রিগার হয়নি",
    val lastAlarmErrorMessage: String? = null,
    val lastAlarmTimestampMillis: Long? = null
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PERMISSION_SETUP_SEEN = booleanPreferencesKey("permission_setup_seen")
        val USER_NAME = stringPreferencesKey("user_name")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TIMEZONE_ID = stringPreferencesKey("timezone_id")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val ALARM_TONE_URI = stringPreferencesKey("alarm_tone_uri")
        val DEFAULT_REMINDER_MODE = stringPreferencesKey("default_reminder_mode")
        val DEFAULT_OFFSET_MINUTES = intPreferencesKey("default_offset_minutes")
        val AUTO_SCHEDULE_EXPLICIT = booleanPreferencesKey("auto_schedule_explicit")
        val NIGHTLY_PLANNER_ENABLED = booleanPreferencesKey("nightly_planner_enabled")
        val NIGHTLY_PLANNER_HOUR = intPreferencesKey("nightly_planner_hour")
        val NIGHTLY_PLANNER_MINUTE = intPreferencesKey("nightly_planner_minute")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_START = intPreferencesKey("quiet_hours_start")
        val QUIET_HOURS_END = intPreferencesKey("quiet_hours_end")
        val MAX_FOLLOW_UP = intPreferencesKey("max_follow_up")
        val LAST_ALARM_STATUS = stringPreferencesKey("last_alarm_status")
        val LAST_ALARM_ERROR = stringPreferencesKey("last_alarm_error")
        val LAST_ALARM_TIME = longPreferencesKey("last_alarm_time")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            permissionSetupSeen = prefs[Keys.PERMISSION_SETUP_SEEN] ?: false,
            userName = prefs[Keys.USER_NAME] ?: "বন্ধু",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "bn",
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeModeOption.valueOf(it) }.getOrNull()
            } ?: ThemeModeOption.SYSTEM,
            timezoneId = prefs[Keys.TIMEZONE_ID] ?: ZoneId.systemDefault().id.ifBlank { "Asia/Dhaka" },
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            alarmToneUri = prefs[Keys.ALARM_TONE_URI],
            defaultReminderMode = prefs[Keys.DEFAULT_REMINDER_MODE]?.let {
                runCatching { ReminderMode.valueOf(it) }.getOrNull()
            } ?: ReminderMode.SMART_FOLLOW_UP,
            defaultReminderOffsetMinutes = prefs[Keys.DEFAULT_OFFSET_MINUTES] ?: 0,
            autoScheduleExplicitReminders = prefs[Keys.AUTO_SCHEDULE_EXPLICIT] ?: true,
            nightlyPlannerEnabled = prefs[Keys.NIGHTLY_PLANNER_ENABLED] ?: true,
            nightlyPlannerHour = prefs[Keys.NIGHTLY_PLANNER_HOUR] ?: 21,
            nightlyPlannerMinute = prefs[Keys.NIGHTLY_PLANNER_MINUTE] ?: 0,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
            quietHoursStartHour = prefs[Keys.QUIET_HOURS_START] ?: 23,
            quietHoursEndHour = prefs[Keys.QUIET_HOURS_END] ?: 6,
            maxFollowUpCount = prefs[Keys.MAX_FOLLOW_UP] ?: 3,
            lastAlarmStatusMessage = prefs[Keys.LAST_ALARM_STATUS] ?: "এখনও কোনো অ্যালার্ম ট্রিগার হয়নি",
            lastAlarmErrorMessage = prefs[Keys.LAST_ALARM_ERROR],
            lastAlarmTimestampMillis = prefs[Keys.LAST_ALARM_TIME]
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setPermissionSetupSeen(seen: Boolean) {
        context.dataStore.edit { it[Keys.PERMISSION_SETUP_SEEN] = seen }
    }

    suspend fun updateProfile(name: String, languageCode: String, themeMode: ThemeModeOption) {
        context.dataStore.edit {
            it[Keys.USER_NAME] = name.ifBlank { "বন্ধু" }
            it[Keys.LANGUAGE_CODE] = languageCode
            it[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun updateTimezone(timezoneId: String) {
        context.dataStore.edit { it[Keys.TIMEZONE_ID] = timezoneId }
    }

    suspend fun updateReminderPreferences(
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        defaultMode: ReminderMode,
        defaultOffsetMinutes: Int,
        autoScheduleExplicit: Boolean,
        alarmToneUri: String? = null
    ) {
        context.dataStore.edit {
            it[Keys.SOUND_ENABLED] = soundEnabled
            it[Keys.VIBRATION_ENABLED] = vibrationEnabled
            it[Keys.DEFAULT_REMINDER_MODE] = defaultMode.name
            it[Keys.DEFAULT_OFFSET_MINUTES] = defaultOffsetMinutes
            it[Keys.AUTO_SCHEDULE_EXPLICIT] = autoScheduleExplicit
            if (alarmToneUri != null) {
                it[Keys.ALARM_TONE_URI] = alarmToneUri
            }
        }
    }

    suspend fun updateNightlyPlanner(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.NIGHTLY_PLANNER_ENABLED] = enabled
            it[Keys.NIGHTLY_PLANNER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.NIGHTLY_PLANNER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun updateQuietHours(enabled: Boolean, startHour: Int, endHour: Int) {
        context.dataStore.edit {
            it[Keys.QUIET_HOURS_ENABLED] = enabled
            it[Keys.QUIET_HOURS_START] = startHour.coerceIn(0, 23)
            it[Keys.QUIET_HOURS_END] = endHour.coerceIn(0, 23)
        }
    }

    suspend fun recordAlarmOutcome(statusMessage: String, errorMessage: String?, timestampMillis: Long) {
        context.dataStore.edit {
            it[Keys.LAST_ALARM_STATUS] = statusMessage
            if (errorMessage.isNullOrBlank()) {
                it.remove(Keys.LAST_ALARM_ERROR)
            } else {
                it[Keys.LAST_ALARM_ERROR] = errorMessage
            }
            it[Keys.LAST_ALARM_TIME] = timestampMillis
        }
    }

    suspend fun resetDiagnostics() {
        context.dataStore.edit {
            it[Keys.LAST_ALARM_STATUS] = "ডায়াগনস্টিক রিসেট করা হয়েছে"
            it.remove(Keys.LAST_ALARM_ERROR)
            it.remove(Keys.LAST_ALARM_TIME)
        }
    }
}
