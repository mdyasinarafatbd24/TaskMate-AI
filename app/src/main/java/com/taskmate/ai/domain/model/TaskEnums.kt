package com.taskmate.ai.domain.model

enum class TaskPriority(val labelBn: String, val labelEn: String, val sortRank: Int) {
    LOW("কম", "Low", 1),
    MEDIUM("মাঝারি", "Medium", 2),
    HIGH("গুরুত্বপূর্ণ", "High", 3),
    URGENT("জরুরি", "Urgent", 4)
}

enum class TaskStatus(val labelBn: String, val labelEn: String) {
    INBOX("ইনবক্স", "Inbox"),
    PLANNED("পরিকল্পিত", "Planned"),
    IN_PROGRESS("চলমান", "In Progress"),
    WAITING("অপেক্ষমাণ", "Waiting"),
    COMPLETED("সম্পন্ন", "Completed"),
    CANCELLED("বাতিল", "Cancelled")
}

enum class RepeatRule(val labelBn: String, val labelEn: String) {
    NONE("একবার", "Once"),
    DAILY("প্রতিদিন", "Every day"),
    WEEKLY("প্রতি সপ্তাহে", "Every week"),
    SELECTED_WEEKDAYS("নির্দিষ্ট দিন", "Selected weekdays"),
    MONTHLY("প্রতি মাসে", "Every month"),
    CUSTOM_INTERVAL("কাস্টম দিন পরপর", "Custom interval")
}

enum class ReminderMode(val labelBn: String, val descBn: String) {
    GENTLE(
        "জেন্টল",
        "নির্ধারিত সময়ে শুধুমাত্র একবার রিমাইন্ডার দেবে।"
    ),
    SMART_FOLLOW_UP(
        "স্মার্ট ফলো-আপ",
        "কাজ শুরু না করলে ১০ মিনিট পর ফলো-আপ জিজ্ঞাসা করবে (সর্বোচ্চ ৩ বার)।"
    ),
    FOCUS_ACCOUNTABILITY(
        "ফোকাস অ্যাকাউন্টেবিলিটি",
        "শুরু করলে ফোকাস টাইমার চলবে এবং নির্ধারিত সময় শেষে অতিরিক্ত সময় লাগবে কি না জানতে চাইবে।"
    )
}

enum class AlarmStatus(val labelBn: String) {
    PENDING("অপেক্ষমাণ"),
    SCHEDULED_EXACT("সঠিক সময়ে অ্যালার্ম শিডিউল্ড"),
    SCHEDULED_INEXACT("আনুমানিক সময়ে অ্যালার্ম শিডিউল্ড"),
    TRIGGERED("ট্রিগার হয়েছে"),
    SNOOZED("স্নুজ করা হয়েছে"),
    COMPLETED("সম্পন্ন"),
    CANCELLED("বাতিল"),
    FAILED("শিডিউল ব্যর্থ")
}

enum class ReminderKind {
    TASK_PRIMARY,
    SMART_FOLLOW_UP,
    DAILY_PLANNER,
    TEST_ALARM
}

enum class ThemeModeOption(val labelBn: String) {
    SYSTEM("সিস্টেম অনুযায়ী"),
    LIGHT("লাইট থিম"),
    DARK("ডার্ক থিম")
}
