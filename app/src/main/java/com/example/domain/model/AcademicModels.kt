package com.example.domain.model

import com.example.core.common.SyncStatus

enum class LanguageOption(val code: String, val displayLabel: String) {
    ENGLISH("en", "English"),
    BANGLA("bn", "বাংলা"),
    BILINGUAL("bilingual", "Bilingual (EN + বাংলা)");

    companion object {
        fun fromCode(code: String?): LanguageOption =
            entries.firstOrNull { it.code == code } ?: BILINGUAL
    }
}

enum class AccountabilityMode(val label: String, val bnLabel: String, val description: String) {
    BALANCED("Balanced", "ভারসাম্যপূর্ণ", "Firm check-ins with fair schedule adjustments."),
    STRICT("Strict", "কঠোর", "Direct critique, zero sugarcoating on missed study targets."),
    VERY_STRICT("Very Strict", "অতি কঠোর", "Relentless accountability, sharp roasting, strict recovery challenges.");

    companion object {
        fun fromRaw(raw: String?): AccountabilityMode =
            entries.firstOrNull { it.name == raw } ?: STRICT
    }
}

enum class CommunicationStyle(val label: String, val description: String) {
    DIRECT_COACH("Direct Coach", "Blunt, clear, action-oriented."),
    WITTY_SARCASTIC("Witty & Sarcastic", "Sharp humor and playful roasting when you slack off."),
    ANALYTICAL("Analytical", "Data-driven breakdowns of syllabus gaps and focus patterns.");

    companion object {
        fun fromRaw(raw: String?): CommunicationStyle =
            entries.firstOrNull { it.name == raw } ?: WITTY_SARCASTIC
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class SubjectDifficulty(val label: String) {
    EASY("Easy"),
    MODERATE("Moderate"),
    CHALLENGING("Challenging"),
    CRITICAL("Critical Focus");

    companion object {
        fun fromRaw(raw: String?): SubjectDifficulty =
            entries.firstOrNull { it.name == raw } ?: MODERATE
    }
}

enum class RevisionStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    REVISED("Revised");

    companion object {
        fun fromRaw(raw: String?): RevisionStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_STARTED
    }
}

enum class MemoryCategory(val label: String) {
    ACADEMIC("Academic"),
    SCHEDULE("Schedule"),
    BEHAVIOUR("Behaviour"),
    PREFERENCE("Preference"),
    GOAL("Goal"),
    STRENGTH_WEAKNESS("Strength & Weakness");

    companion object {
        fun fromRaw(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: ACADEMIC
    }
}

enum class MemorySourceType(val label: String, val isAutoTrusted: Boolean) {
    USER_PROVIDED("User Provided", true),
    DOCUMENT_EXTRACTED("Document Extracted", true),
    WEB_RESEARCHED("Web Researched", false),
    AI_INFERRED("AI Inferred", false),
    SYSTEM_OBSERVED("System Observed", false);

    companion object {
        fun fromRaw(raw: String?): MemorySourceType =
            entries.firstOrNull { it.name == raw } ?: USER_PROVIDED
    }
}

enum class AcademicRecordSourceType(val label: String) {
    USER_PROVIDED("Manual Entry"),
    DOCUMENT_EXTRACTED("Result Sheet Import");

    companion object {
        fun fromRaw(raw: String?): AcademicRecordSourceType =
            entries.firstOrNull { it.name == raw } ?: USER_PROVIDED
    }
}

data class AcademicProfile(
    val userId: String,
    val displayName: String = "",
    val country: String = "Bangladesh",
    val educationBoard: String = "Dhaka",
    val institution: String = "",
    val academicLevel: String = "HSC",
    val academicGroup: String = "Science",
    val examYear: Int = 2027,
    val curriculum: String = "NCTB HSC Science",
    val mainTarget: String = "GPA 5.00 & Board Scholarship",
    val universityTarget: String = "",
    val targetExamDate: String = "2027-04",
    val onboardingCompleted: Boolean = false,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

data class ScheduleProfile(
    val userId: String,
    val collegeHours: String = "8:30 AM - 1:30 PM",
    val onlineClassHours: String = "",
    val dailyAvailableHours: Double = 5.0,
    val preferredStudyWindows: List<String> = listOf("Early Morning", "Evening", "Night"),
    val breakPreferences: String = "10 min break every 50 min",
    val sleepSchedule: String = "11:30 PM - 5:30 AM",
    val recurringResponsibilities: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

data class UserPreferences(
    val userId: String,
    val preferredLanguage: LanguageOption = LanguageOption.BILINGUAL,
    val accountabilityMode: AccountabilityMode = AccountabilityMode.STRICT,
    val communicationStyle: CommunicationStyle = CommunicationStyle.WITTY_SARCASTIC,
    val preferredStudyMethod: String = "Active Recall + Problem Solving",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val novaSoundEnabled: Boolean = false,
    val novaReducedMotion: Boolean = false,
    val novaInteractionEnabled: Boolean = true,
    val reminderQuietHours: String = "11:30 PM - 5:30 AM",
    val nightlyAccountabilityTime: String = "22:00",
    val examRemindersEnabled: Boolean = true,
    val weeklyReportRemindersEnabled: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

data class Subject(
    val id: String,
    val userId: String,
    val name: String,
    val code: String = "",
    val totalChapters: Int = 10,
    val completedChapters: Int = 0,
    val understandingLevel: Int = 3,
    val difficulty: SubjectDifficulty = SubjectDifficulty.MODERATE,
    val confirmedStrengths: String = "",
    val confirmedWeaknesses: String = "",
    val revisionStatus: RevisionStatus = RevisionStatus.NOT_STARTED,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
) {
    val completionFraction: Float
        get() = if (totalChapters <= 0) 0f else (completedChapters.toFloat() / totalChapters).coerceIn(0f, 1f)
}

data class PersonalMemory(
    val id: String,
    val userId: String,
    val category: MemoryCategory,
    val title: String,
    val value: String,
    val sourceType: MemorySourceType,
    val sourceReference: String? = null,
    val confidence: Double? = null,
    val confirmedByUser: Boolean = true,
    val active: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

data class AcademicRecord(
    val id: String,
    val userId: String,
    val examName: String,
    val examDate: String,
    val subjectName: String,
    val marksObtained: Double,
    val maxMarks: Double,
    val grade: String = "",
    val topicFeedback: String = "",
    val mistakes: String = "",
    val notes: String = "",
    val sourceType: AcademicRecordSourceType = AcademicRecordSourceType.USER_PROVIDED,
    val confirmedByUser: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
) {
    val percentage: Double
        get() = if (maxMarks <= 0.0) 0.0 else ((marksObtained / maxMarks) * 100.0).coerceIn(0.0, 100.0)
}

data class ResultSheetCandidate(
    val examName: String,
    val examDate: String,
    val subjectName: String,
    val marksObtained: Double,
    val maxMarks: Double,
    val grade: String,
    val uncertaintyNote: String = ""
)

data class ProfileCritiqueResult(
    val summary: String,
    val strictObservation: String,
    val recommendedExpression: NovaExpression,
    val suggestedMemories: List<SuggestedMemoryCandidate>,
    val generatedAtMillis: Long
)

data class SuggestedMemoryCandidate(
    val category: MemoryCategory,
    val title: String,
    val value: String,
    val confidence: Double
)

object SubjectPresets {
    data class PresetSubject(
        val idSuffix: String,
        val name: String,
        val code: String,
        val totalChapters: Int
    )

    val hscScienceBangladesh: List<PresetSubject> = listOf(
        PresetSubject("phy_1", "Physics 1st Paper", "174", 10),
        PresetSubject("phy_2", "Physics 2nd Paper", "175", 11),
        PresetSubject("chem_1", "Chemistry 1st Paper", "176", 5),
        PresetSubject("chem_2", "Chemistry 2nd Paper", "177", 5),
        PresetSubject("math_1", "Higher Math 1st Paper", "265", 10),
        PresetSubject("math_2", "Higher Math 2nd Paper", "266", 10),
        PresetSubject("bio_1", "Biology 1st Paper", "178", 12),
        PresetSubject("bio_2", "Biology 2nd Paper", "179", 12),
        PresetSubject("ict", "ICT", "275", 6),
        PresetSubject("bangla", "Bangla", "101", 12),
        PresetSubject("english", "English", "107", 12)
    )

    val bangladeshBoards: List<String> = listOf(
        "Dhaka",
        "Rajshahi",
        "Chattogram",
        "Cumilla",
        "Sylhet",
        "Jashore",
        "Barishal",
        "Dinajpur",
        "Mymensingh",
        "Madrasah",
        "Technical",
        "Other"
    )
}
