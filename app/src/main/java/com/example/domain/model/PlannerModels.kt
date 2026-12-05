package com.example.domain.model

import com.example.core.common.SyncStatus

enum class WeeklyPlanStatus(val label: String) {
    DRAFT("Draft"),
    CONFIRMED("Confirmed"),
    ACTIVE("Active"),
    ARCHIVED("Archived");

    companion object {
        fun fromRaw(raw: String?): WeeklyPlanStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class DayPlanStatus(val label: String) {
    UPCOMING("Upcoming"),
    CURRENT("Today"),
    LOCKED("Locked Until Date"),
    COMPLETED("Completed"),
    PARTIALLY_COMPLETED("Partial"),
    MISSED("Missed"),
    FRIDAY_EXAM("Friday Exam")
}

enum class ActivityType(val label: String) {
    NEW_CHAPTER("New Chapter"),
    REVISION("Revision"),
    PROBLEM_SOLVING("Problem Solving"),
    MCQ_DRILL("MCQ Drill"),
    CQ_WRITING("CQ Practice"),
    NOTE_MAKING("Note Making"),
    EXAM_PREP("Exam Prep"),
    FRIDAY_EXAM("Friday Exam"),
    CUSTOM("Study Task");

    companion object {
        fun fromRaw(raw: String?): ActivityType =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

enum class ActivityPriority(val label: String, val weight: Int) {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 3),
    CRITICAL("Critical", 4);

    companion object {
        fun fromRaw(raw: String?): ActivityPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class ActivityStatus(val label: String, val isTerminalComplete: Boolean) {
    PENDING("Pending", false),
    IN_PROGRESS("In Progress", false),
    COMPLETED("Completed", true),
    PARTIALLY_COMPLETED("Partial", false),
    POSTPONED("Postponed", false),
    SKIPPED("Skipped", false),
    CANCELLED("Cancelled", false);

    companion object {
        fun fromRaw(raw: String?): ActivityStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class ScheduleBlockType(val label: String) {
    COLLEGE("College Hours"),
    ONLINE_CLASS("Online Class"),
    COACHING("Coaching / Batch"),
    SLEEP("Sleep Window"),
    MEALS_COMMUTE("Meals & Commute"),
    RESPONSIBILITY("Family / Other Responsibility"),
    BREAK("Planned Break");

    companion object {
        fun fromRaw(raw: String?): ScheduleBlockType =
            entries.firstOrNull { it.name == raw } ?: RESPONSIBILITY
    }
}

data class WeeklyPlan(
    val id: String,
    val userId: String,
    val weekStartDate: String, // Always Saturday YYYY-MM-DD (Asia/Dhaka)
    val weekEndDate: String,   // Always Friday YYYY-MM-DD (Asia/Dhaka)
    val title: String,
    val sourceInputMethod: FutureModuleContracts.PlannerInputMethod,
    val sourceNoteId: String? = null,
    val objectives: List<String> = emptyList(),
    val fridayExamSubjects: List<String> = emptyList(),
    val fridayExamFocusNote: String = "",
    val status: WeeklyPlanStatus = WeeklyPlanStatus.DRAFT,
    val evaluationScore: Int? = null,
    val evaluationVerdict: FutureModuleContracts.PlanSufficiencyVerdict? = null,
    val evaluationSummary: String = "",
    val revisionNumber: Int = 1,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

data class AcademicActivity(
    val id: String,
    val userId: String,
    val weeklyPlanId: String,
    val plannedDate: String, // YYYY-MM-DD (Asia/Dhaka)
    val dayOfWeek: FutureModuleContracts.StudyDayOfWeek,
    val subjectId: String? = null,
    val subjectName: String,
    val chapterOrTopic: String = "",
    val title: String,
    val description: String = "",
    val activityType: ActivityType = ActivityType.CUSTOM,
    val priority: ActivityPriority = ActivityPriority.MEDIUM,
    val estimatedDurationMinutes: Int = 45,
    val actualDurationMinutes: Int? = null,
    val preferredTimeSlot: String? = null,
    val status: ActivityStatus = ActivityStatus.PENDING,
    val sortOrder: Int = 0,
    val sourceMethod: FutureModuleContracts.PlannerInputMethod = FutureModuleContracts.PlannerInputMethod.KEEP_STYLE_WRITE_PLAN,
    val linkedNoteId: String? = null,
    val uncertaintyNote: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

data class DayPlan(
    val plannedDate: String,
    val dayOfWeek: FutureModuleContracts.StudyDayOfWeek,
    val isFridayExam: Boolean,
    val status: DayPlanStatus,
    val isExecutionLocked: Boolean,
    val activities: List<AcademicActivity>,
    val totalEstimatedMinutes: Int,
    val completedEstimatedMinutes: Int,
    val actualLoggedMinutes: Int,
    val availableCapacityMinutes: Int
)

data class ChecklistLine(
    val id: String,
    val text: String,
    val checked: Boolean = false,
    val estimatedMinutes: Int? = null
)

data class PlannerNote(
    val id: String,
    val userId: String,
    val title: String = "",
    val bodyText: String = "",
    val isChecklistMode: Boolean = false,
    val checklistItems: List<ChecklistLine> = emptyList(),
    val targetWeekStartDate: String? = null,
    val linkedSubjectId: String? = null,
    val tags: List<String> = emptyList(),
    val convertedPlanId: String? = null,
    val isPinned: Boolean = false,
    val lastEditedAtMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
) {
    fun toPlainTextForConversion(): String = buildString {
        if (title.isNotBlank()) appendLine(title.trim())
        if (bodyText.isNotBlank()) appendLine(bodyText.trim())
        if (checklistItems.isNotEmpty()) {
            checklistItems.forEach { item ->
                val mark = if (item.checked) "[x]" else "[ ]"
                val mins = item.estimatedMinutes?.let { " ($it min)" } ?: ""
                appendLine("$mark ${item.text.trim()}$mins")
            }
        }
    }.trim()
}

data class ScheduleBlock(
    val id: String,
    val userId: String,
    val title: String,
    val blockType: ScheduleBlockType,
    val startTime24: String, // "HH:mm"
    val endTime24: String,   // "HH:mm"
    val daysOfWeek: List<FutureModuleContracts.StudyDayOfWeek>,
    val isConfirmedByUser: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

data class DailyCapacityBreakdown(
    val dayOfWeek: FutureModuleContracts.StudyDayOfWeek,
    val plannedDate: String,
    val plannedMinutes: Int,
    val blockedMinutes: Int,
    val usableStudyMinutes: Int,
    val overloaded: Boolean
)

data class PlanEvaluation(
    val weeklyPlanId: String,
    val verdict: FutureModuleContracts.PlanSufficiencyVerdict,
    val scorePercent: Int,
    val totalPlannedMinutes: Int,
    val confirmedWeeklyCapacityMinutes: Int,
    val hasUnconfirmedScheduleDefaults: Boolean,
    val overlapWarnings: List<String>,
    val dailyBreakdowns: List<DailyCapacityBreakdown>,
    val subjectDistributionMinutes: Map<String, Int>,
    val deterministicFindings: List<String>,
    val aiSummary: String = "",
    val aiRecommendations: List<String> = emptyList(),
    val evaluatedAtMillis: Long = 0L
)

data class PlanRevisionSnapshot(
    val id: String,
    val weeklyPlanId: String,
    val revisionNumber: Int,
    val reason: String,
    val changeSummary: String,
    val createdAtMillis: Long
)
