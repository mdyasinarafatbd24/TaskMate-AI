package com.taskmate.ai.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import com.taskmate.ai.ai.model.GeminiStructuredAction
import kotlinx.serialization.json.Json
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

sealed class GeminiCallResult {
    data class Success(val action: GeminiStructuredAction) : GeminiCallResult()
    data class Unavailable(val reasonBn: String, val isOffline: Boolean) : GeminiCallResult()
    data class Error(val reasonBn: String) : GeminiCallResult()
}

class FirebaseGeminiClient(private val context: Context) {

    companion object {
        private const val TAG = "FirebaseGeminiClient"
        private const val MODEL_NAME = "gemini-2.5-flash"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun isOnline(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isFirebaseConfigured(): Boolean {
        return runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
    }

    suspend fun interpretUserMessage(
        userMessage: String,
        activeTasksSummary: String,
        zoneId: ZoneId
    ): GeminiCallResult {
        if (!isOnline()) {
            return GeminiCallResult.Unavailable(
                reasonBn = "ইন্টারনেট সংযোগ নেই—অফলাইন বাংলা স্মার্ট পার্সার ব্যবহার করা হচ্ছে।",
                isOffline = true
            )
        }
        if (!isFirebaseConfigured()) {
            return GeminiCallResult.Unavailable(
                reasonBn = "Firebase AI Logic (google-services.json) এখনো যুক্ত করা হয়নি—লোকাল বাংলা AI পার্সার দিয়ে কাজ চলছে।",
                isOffline = false
            )
        }

        val nowZdt = ZonedDateTime.now(zoneId)
        val prompt = """
            You are TaskMate AI, a strict Bangla-first personal task & reminder assistant on Android.
            Current device date-time (ISO-8601): ${nowZdt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}
            Current timezone: ${zoneId.id}
            Current active tasks summary:
            $activeTasksSummary

            Analyze the user's message and return ONLY a valid JSON object matching this exact schema:
            {
              "action": "create_reminder | create_task | list_today_tasks | list_incomplete_tasks | query_most_urgent | create_tomorrow_schedule | snooze_reminder | complete_task | cancel_reminder | general_chat",
              "title": "concise task title in user language without reminder boilerplate",
              "description": "optional details",
              "isoDateTime": "ISO-8601 offset datetime like 2026-12-04T08:00:00+06:00 or null",
              "relativeMinutes": integer or null,
              "repeatRule": "NONE | DAILY | WEEKLY | SELECTED_WEEKDAYS | MONTHLY",
              "repeatDaysOfWeek": "comma-separated English uppercase DayOfWeek e.g. FRIDAY or empty",
              "repeatDayOfMonth": integer 1..31 or null,
              "priority": "LOW | MEDIUM | HIGH | URGENT",
              "targetTaskQuery": "task title hint when updating/snoozing/completing/canceling",
              "snoozeMinutes": integer or null,
              "subtasks": ["optional short subtasks"],
              "needsClarification": boolean,
              "clarificationQuestionBn": "Bangla question if date/time or target is ambiguous",
              "requiresConfirmation": boolean,
              "replyBn": "helpful Bangla response (NEVER claim an alarm is already scheduled)"
            }

            Rules:
            - Never invent a date or time if ambiguous; set needsClarification=true and ask in Bangla.
            - Set requiresConfirmation=true for cancel_reminder or ambiguous tasks.
            - Never pretend an alarm has already fired or been scheduled; the app's native scheduler executes the action after validating this JSON.

            User message: $userMessage
        """.trimIndent()

        return try {
            val ai = Firebase.ai(backend = GenerativeBackend.googleAI())
            val model = ai.generativeModel(
                modelName = MODEL_NAME,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    temperature = 0.2f
                }
            )
            val response = model.generateContent(prompt)
            val rawText = response.text?.trim().orEmpty()
            if (rawText.isBlank()) {
                return GeminiCallResult.Error("Gemini থেকে খালি উত্তর এসেছে।")
            }
            val parsed = json.decodeFromString<GeminiStructuredAction>(rawText)
            GeminiCallResult.Success(parsed)
        } catch (t: Throwable) {
            Log.w(TAG, "Gemini call failed, falling back to local parser", t)
            val message = t.localizedMessage.orEmpty()
            val friendly = when {
                message.contains("429") || message.contains("quota", ignoreCase = true) ->
                    "Gemini অনুরোধ সীমা (Rate limit) অতিক্রম করেছে—লোকাল বাংলা পার্সার ব্যবহার করা হচ্ছে।"
                else -> "Gemini সংযোগে সাময়িক সমস্যা হয়েছে—লোকাল বাংলা পার্সার দিয়ে কাজ চলছে।"
            }
            GeminiCallResult.Error(friendly)
        }
    }

    suspend fun generateDailySummary(
        activeTasksSummary: String,
        zoneId: ZoneId
    ): String? {
        if (!isOnline() || !isFirebaseConfigured()) return null
        return runCatching {
            val ai = Firebase.ai(backend = GenerativeBackend.googleAI())
            val model = ai.generativeModel(modelName = MODEL_NAME)
            val nowZdt = ZonedDateTime.now(zoneId)
            val prompt = """
                You are TaskMate AI. Write a concise, encouraging 1-2 sentence Bangla summary of today's tasks based strictly on the facts below. Do not invent tasks or times.
                Current time: ${nowZdt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}
                Tasks:
                $activeTasksSummary
            """.trimIndent()
            model.generateContent(prompt).text?.trim()?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
