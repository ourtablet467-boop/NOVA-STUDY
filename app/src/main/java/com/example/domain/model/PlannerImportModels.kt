package com.example.domain.model

enum class ImportJobState(val label: String, val isTerminal: Boolean) {
    CREATED("Created", false),
    CAPTURING("Capturing", false),
    PREPROCESSING("Preparing Pages", false),
    EXTRACTING("Extracting with NOVA AI", false),
    NEEDS_REVIEW("Review Required", false),
    CONFIRMING("Saving Plan", false),
    COMPLETED("Completed", true),
    FAILED("Extraction Failed", true),
    OFFLINE_WAITING("Waiting for Network", false),
    DISCARDED("Discarded", true),
    CANCELLED("Cancelled", true);

    companion object {
        fun fromRaw(raw: String?): ImportJobState =
            entries.firstOrNull { it.name == raw } ?: CREATED
    }
}

enum class ImportSourceType(val label: String) {
    CAMERA_CAPTURE("Take Photo"),
    GALLERY_IMAGE("Gallery Photo"),
    GALLERY_SCREENSHOT("Screenshot"),
    PDF_DOCUMENT("PDF Document"),
    TEXT_NOTE("Write Plan Note"),
    MANUAL_ACTIVITY("Manual Entry");

    companion object {
        fun fromRaw(raw: String?): ImportSourceType =
            entries.firstOrNull { it.name == raw } ?: GALLERY_IMAGE
    }
}

enum class ExtractionConfidence(val label: String) {
    HIGH("High"),
    MEDIUM("Check"),
    LOW("Low"),
    UNCERTAIN("Uncertain");

    companion object {
        fun fromRaw(raw: String?): ExtractionConfidence =
            entries.firstOrNull { it.name == raw } ?: UNCERTAIN
    }
}

data class ImportSourcePage(
    val id: String,
    val pageIndex: Int,
    val displayName: String,
    val localFilePath: String,
    val mimeType: String,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val rotationDegrees: Int = 0,
    val isPdfPage: Boolean = false
)

data class ExtractionWarning(
    val code: String,
    val message: String,
    val pageIndex: Int? = null,
    val isBlocking: Boolean = false
)

data class ExtractedActivityDraft(
    val tempId: String,
    val title: String,
    val subjectRaw: String,
    val matchedSubjectId: String? = null,
    val matchedSubjectName: String = "",
    val chapterOrTopic: String = "",
    val plannedDate: String? = null, // Never fabricated if missing/ambiguous
    val dayHintRaw: String = "",
    val activityType: ActivityType = ActivityType.CUSTOM,
    val priority: ActivityPriority = ActivityPriority.MEDIUM,
    val estimatedDurationMinutes: Int? = null,
    val preferredTimeSlot: String? = null,
    val confidence: ExtractionConfidence = ExtractionConfidence.MEDIUM,
    val uncertaintyNote: String = "",
    val rawSourceLine: String = "",
    val isIncluded: Boolean = true
) {
    val requiresManualClarification: Boolean
        get() = plannedDate == null ||
            confidence == ExtractionConfidence.LOW ||
            confidence == ExtractionConfidence.UNCERTAIN ||
            uncertaintyNote.isNotBlank() ||
            title.isBlank()
}

data class ExtractedPlanDraft(
    val jobId: String,
    val sourceType: ImportSourceType,
    val sourceNoteId: String? = null,
    val rawExtractedText: String = "",
    val suggestedTitle: String = "",
    val weekStartDate: String,
    val weekEndDate: String,
    val hasAmbiguousDates: Boolean = false,
    val activities: List<ExtractedActivityDraft> = emptyList(),
    val warnings: List<ExtractionWarning> = emptyList(),
    val ocrEngineNote: String = ""
)

data class ImportJob(
    val id: String,
    val userId: String,
    val sourceType: ImportSourceType,
    val state: ImportJobState = ImportJobState.CREATED,
    val pages: List<ImportSourcePage> = emptyList(),
    val draft: ExtractedPlanDraft? = null,
    val errorMessage: String? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

enum class AdaptiveProposalAction(val label: String) {
    MOVE_DATE("Reschedule"),
    SPLIT_TASK("Split Task"),
    SHORTEN_DURATION("Adjust Duration"),
    CONVERT_TO_REVISION("Convert to Revision"),
    POSTPONE_TO_NEXT_WEEK("Move to Next Week"),
    KEEP_LIGHT_RECOVERY("Light Recovery"),
    ADD_FRIDAY_EXAM_PREP("Add Friday Exam Prep"),
    MARK_EXTRA_WORK("Adjust After Extra Work")
}

data class AdaptiveProposal(
    val id: String,
    val title: String,
    val explanation: String,
    val action: AdaptiveProposalAction,
    val affectedActivityId: String? = null,
    val affectedActivityTitle: String = "",
    val proposedTargetDate: String? = null,
    val proposedDurationMinutes: Int? = null,
    val splitSecondTitle: String? = null,
    val splitSecondDate: String? = null,
    val isAiExplained: Boolean = false
)
