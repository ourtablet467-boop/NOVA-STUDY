package com.example.domain.model

/**
 * Architectural contracts reserved for Parts 2, 3, and 4.
 * Part 1 defines these strongly typed boundaries so subsequent parts extend
 * the existing repositories, navigation, and Firestore namespaces cleanly
 * without fabricating unimplemented runtime data.
 */
object FutureModuleContracts {

    // Reserved Firestore subcollection names under /users/{uid}/
    const val COLLECTION_WEEKLY_PLANS = "weeklyPlans"
    const val COLLECTION_DAILY_ACTIVITIES = "dailyActivities"
    const val COLLECTION_PLANNER_NOTES = "plannerNotes"
    const val COLLECTION_SCHEDULE_BLOCKS = "scheduleBlocks"
    const val COLLECTION_FOCUS_SESSIONS = "focusSessions"
    const val COLLECTION_ACTIVITY_EVENTS = "activityEvents"
    const val COLLECTION_ACCOUNTABILITY_RECORDS = "accountabilityRecords"
    const val COLLECTION_FRIDAY_EXAMS = "fridayExams"
    const val COLLECTION_BATTLE_PROFILES = "battleProfiles"
    const val COLLECTION_STUDY_GROUPS = "studyGroups"
    const val COLLECTION_LEADERBOARDS = "leaderboards"
    const val COLLECTION_WEEKLY_REPORTS = "weeklyReports"
    const val COLLECTION_MONTHLY_REPORTS = "monthlyReports"

    // PART 2: Three-method Planner + Sat-to-Fri Pathway
    enum class PlannerInputMethod {
        CAMERA_CAPTURE,
        GALLERY_OR_FILE_UPLOAD,
        KEEP_STYLE_WRITE_PLAN
    }

    enum class StudyDayOfWeek(val dayOrder: Int) {
        SATURDAY(0),
        SUNDAY(1),
        MONDAY(2),
        TUESDAY(3),
        WEDNESDAY(4),
        THURSDAY(5),
        FRIDAY_EXAM(6)
    }

    enum class PlanSufficiencyVerdict {
        INSUFFICIENT,
        REALISTIC_BELOW_OPTIMAL,
        APPROPRIATE,
        AMBITIOUS,
        UNREALISTIC
    }

    // PART 3: Cross-Device Telemetry & Focus Shield
    enum class DevicePlatformSource {
        ANDROID_TABLET_OR_PHONE,
        WINDOWS_PC_COMPANION,
        CHROME_MV3_EXTENSION
    }

    enum class ActivityVerificationType {
        VERIFIED_FOCUS_SESSION,
        MANUAL_STUDY_LOG,
        FOREGROUND_APP_USAGE,
        WEB_DOMAIN_USAGE,
        DISTRACTION_EVENT,
        FOCUS_SHIELD_INTERVENTION,
        EMERGENCY_BYPASS_2MIN
    }

    data class CrossDeviceActivityEventContract(
        val eventId: String,
        val userId: String,
        val platformSource: DevicePlatformSource,
        val verificationType: ActivityVerificationType,
        val subjectId: String?,
        val packageOrDomain: String,
        val startedAtMillis: Long,
        val durationSeconds: Long,
        val wasBlocked: Boolean
    )

    // PART 4: Friday Exam, YPT-Inspired Battle & Leaderboard Tiers
    enum class CompetitiveTier(val displayName: String) {
        IRON("Iron"),
        BRONZE("Bronze"),
        SILVER("Silver"),
        GOLD("Gold"),
        DIAMOND("Diamond"),
        PLATINUM("Platinum"),
        INFINITY("Infinity")
    }

    enum class ParticipantLiveStatus {
        STUDYING,
        ON_BREAK,
        SESSION_PAUSED,
        OFFLINE,
        SESSION_COMPLETED
    }

    data class BattleParticipantContract(
        val participantId: String,
        val displayName: String,
        val isAiSimulation: Boolean,
        val liveStatus: ParticipantLiveStatus,
        val currentSubject: String?,
        val todayMinutes: Int,
        val weeklyMinutes: Int,
        val tier: CompetitiveTier
    )
}
