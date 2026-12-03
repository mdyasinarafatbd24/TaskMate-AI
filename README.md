# TaskMate AI — Native Android Project (Kotlin + Jetpack Compose + Material 3)

TaskMate AI is a Bangla-first, offline-capable personal AI task & smart reminder Android application using native `AlarmManager`, `BroadcastReceiver`, `NotificationManager`, `Room`, `DataStore`, `WorkManager`, and optional `Firebase AI Logic (gemini-2.5-flash)`.

## Project Structure
- `app/src/main/java/com/taskmate/ai/data/` — Room entities, DAOs, TypeConverters, database, DataStore settings, `TaskRepository`
- `app/src/main/java/com/taskmate/ai/domain/` — Enums, Bangla date/time formatting, recurrence & quiet-hours calculator, daily planner, statistics
- `app/src/main/java/com/taskmate/ai/reminder/` — `AndroidReminderScheduler`, `ReminderSchedulePolicy`, `ReminderPermissionChecker`, `ReminderNotificationManager`, `ReminderSoundPlayer`, `FullScreenReminderActivity`, `ReminderAlarmReceiver`, `ReminderActionReceiver`, `BootAndTimeChangeReceiver`, `ReminderRescheduleWorker`
- `app/src/main/java/com/taskmate/ai/ai/` — `BanglaReminderParser` (offline), `FirebaseGeminiClient` (`gemini-2.5-flash`), `AiCommandValidator`, `AssistantOrchestrator`
- `app/src/main/java/com/taskmate/ai/ui/` — Material 3 theme, reusable components, `MainViewModel`, and all 17 screens

## How to Build & Install the APK (Android Studio or CLI)
1. Install **Android Studio** (Meerkat / Narwhal or newer) with **Android SDK Platform 35** and **JDK 17**.
2. Open the folder `TASKMATE AI` in Android Studio and let Gradle sync (`gradle-8.11.1`, `AGP 8.9.0`, `Kotlin 2.1.20`).
3. Optional — Enable cloud Gemini AI:
   - Run `npx -y firebase-tools@latest init ailogic` and choose **Gemini Developer API**.
   - Download `google-services.json` from Firebase Console and place it inside `app/google-services.json`.
   - Note: Without `google-services.json`, the project still builds and runs completely using the offline Bangla smart parser (`BanglaReminderParser`).
4. Build Debug APK:
   - In Android Studio: **Build → Build Bundle(s) / APK(s) → Build APK(s)**
   - Or via CLI (with Gradle installed / Android Studio wrapper): `gradle assembleDebug`
   - Output APK: `app/build/outputs/apk/debug/app-debug.apk`
5. Run Unit Tests:
   - `gradle testDebugUnitTest`

## Physical Android Phone Verification Checklist
1. Install `app-debug.apk` on a physical Android phone (Android 8–15).
2. Complete Onboarding & Permission Setup (`POST_NOTIFICATIONS`, `Exact Alarm`, `Full-screen intent`, and disable battery optimization for your OEM such as Xiaomi/Samsung/Oppo/Vivo).
3. Go to **Settings → Reminder & Alarm** and tap **"১০ সেকেন্ডের টেস্ট অ্যালার্ম"**. Lock or minimize the app and verify the real alarm & notification fire after 10 seconds.
4. Open **AI সহকারী**, send `"আজ রাত ১০টায় আমাকে পানি খাওয়ার কথা মনে করিয়ে দিও"`, verify the `"রিমাইন্ডার তৈরি হয়েছে"` card, close the app, and confirm the alarm fires at the scheduled time.
5. Restart the phone and confirm future alarms remain scheduled via `BootAndTimeChangeReceiver` + `ReminderRescheduleWorker`.
