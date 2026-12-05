package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.common.SyncStatus
import com.example.domain.model.AcademicActivity
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityStatus
import com.example.domain.model.ActivityType
import com.example.domain.model.ChecklistLine
import com.example.domain.model.ExtractedActivityDraft
import com.example.domain.model.ExtractedPlanDraft
import com.example.domain.model.ExtractionConfidence
import com.example.domain.model.ExtractionWarning
import com.example.domain.model.FutureModuleContracts.PlanSufficiencyVerdict
import com.example.domain.model.FutureModuleContracts.PlannerInputMethod
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.ImportJob
import com.example.domain.model.ImportJobState
import com.example.domain.model.ImportSourcePage
import com.example.domain.model.ImportSourceType
import com.example.domain.model.PlanRevisionSnapshot
import com.example.domain.model.PlannerNote
import com.example.domain.model.ScheduleBlock
import com.example.domain.model.ScheduleBlockType
import com.example.domain.model.WeeklyPlan
import com.example.domain.model.WeeklyPlanStatus
import org.json.JSONArray
import org.json.JSONObject

@Entity(
    tableName = "weekly_plans",
    indices = [
        Index(value = ["userId", "weekStartDate"]),
        Index(value = ["userId", "status"])
    ]
)
data class WeeklyPlanEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val weekStartDate: String,
    val weekEndDate: String,
    val title: String,
    val sourceInputMethod: String,
    val sourceNoteId: String?,
    val objectivesJson: String,
    val fridayExamSubjectsJson: String,
    val fridayExamFocusNote: String,
    val status: String,
    val evaluationScore: Int?,
    val evaluationVerdict: String?,
    val evaluationSummary: String,
    val revisionNumber: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = WeeklyPlan(
        id = id,
        userId = userId,
        weekStartDate = weekStartDate,
        weekEndDate = weekEndDate,
        title = title,
        sourceInputMethod = PlannerInputMethod.entries.firstOrNull { it.name == sourceInputMethod }
            ?: PlannerInputMethod.KEEP_STYLE_WRITE_PLAN,
        sourceNoteId = sourceNoteId,
        objectives = decodeStringList(objectivesJson),
        fridayExamSubjects = decodeStringList(fridayExamSubjectsJson),
        fridayExamFocusNote = fridayExamFocusNote,
        status = WeeklyPlanStatus.fromRaw(status),
        evaluationScore = evaluationScore,
        evaluationVerdict = evaluationVerdict?.let { raw ->
            PlanSufficiencyVerdict.entries.firstOrNull { it.name == raw }
        },
        evaluationSummary = evaluationSummary,
        revisionNumber = revisionNumber,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun WeeklyPlan.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    WeeklyPlanEntity(
        id = id,
        userId = userId,
        weekStartDate = weekStartDate,
        weekEndDate = weekEndDate,
        title = title,
        sourceInputMethod = sourceInputMethod.name,
        sourceNoteId = sourceNoteId,
        objectivesJson = encodeStringList(objectives),
        fridayExamSubjectsJson = encodeStringList(fridayExamSubjects),
        fridayExamFocusNote = fridayExamFocusNote,
        status = status.name,
        evaluationScore = evaluationScore,
        evaluationVerdict = evaluationVerdict?.name,
        evaluationSummary = evaluationSummary,
        revisionNumber = revisionNumber,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(
    tableName = "daily_activities",
    indices = [
        Index(value = ["userId", "weeklyPlanId"]),
        Index(value = ["userId", "plannedDate"])
    ]
)
data class AcademicActivityEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val weeklyPlanId: String,
    val plannedDate: String,
    val dayOfWeek: String,
    val subjectId: String?,
    val subjectName: String,
    val chapterOrTopic: String,
    val title: String,
    val description: String,
    val activityType: String,
    val priority: String,
    val estimatedDurationMinutes: Int,
    val actualDurationMinutes: Int?,
    val preferredTimeSlot: String?,
    val status: String,
    val sortOrder: Int,
    val sourceMethod: String,
    val linkedNoteId: String?,
    val uncertaintyNote: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = AcademicActivity(
        id = id,
        userId = userId,
        weeklyPlanId = weeklyPlanId,
        plannedDate = plannedDate,
        dayOfWeek = StudyDayOfWeek.entries.firstOrNull { it.name == dayOfWeek } ?: StudyDayOfWeek.SATURDAY,
        subjectId = subjectId,
        subjectName = subjectName,
        chapterOrTopic = chapterOrTopic,
        title = title,
        description = description,
        activityType = ActivityType.fromRaw(activityType),
        priority = ActivityPriority.fromRaw(priority),
        estimatedDurationMinutes = estimatedDurationMinutes,
        actualDurationMinutes = actualDurationMinutes,
        preferredTimeSlot = preferredTimeSlot,
        status = ActivityStatus.fromRaw(status),
        sortOrder = sortOrder,
        sourceMethod = PlannerInputMethod.entries.firstOrNull { it.name == sourceMethod }
            ?: PlannerInputMethod.KEEP_STYLE_WRITE_PLAN,
        linkedNoteId = linkedNoteId,
        uncertaintyNote = uncertaintyNote,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun AcademicActivity.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    AcademicActivityEntity(
        id = id,
        userId = userId,
        weeklyPlanId = weeklyPlanId,
        plannedDate = plannedDate,
        dayOfWeek = dayOfWeek.name,
        subjectId = subjectId,
        subjectName = subjectName,
        chapterOrTopic = chapterOrTopic,
        title = title,
        description = description,
        activityType = activityType.name,
        priority = priority.name,
        estimatedDurationMinutes = estimatedDurationMinutes,
        actualDurationMinutes = actualDurationMinutes,
        preferredTimeSlot = preferredTimeSlot,
        status = status.name,
        sortOrder = sortOrder,
        sourceMethod = sourceMethod.name,
        linkedNoteId = linkedNoteId,
        uncertaintyNote = uncertaintyNote,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(
    tableName = "planner_notes",
    indices = [Index(value = ["userId", "lastEditedAtMillis"])]
)
data class PlannerNoteEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val bodyText: String,
    val isChecklistMode: Boolean,
    val checklistJson: String,
    val targetWeekStartDate: String?,
    val linkedSubjectId: String?,
    val tagsJson: String,
    val convertedPlanId: String?,
    val isPinned: Boolean,
    val lastEditedAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = PlannerNote(
        id = id,
        userId = userId,
        title = title,
        bodyText = bodyText,
        isChecklistMode = isChecklistMode,
        checklistItems = decodeChecklist(checklistJson),
        targetWeekStartDate = targetWeekStartDate,
        linkedSubjectId = linkedSubjectId,
        tags = decodeStringList(tagsJson),
        convertedPlanId = convertedPlanId,
        isPinned = isPinned,
        lastEditedAtMillis = lastEditedAtMillis,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun PlannerNote.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    PlannerNoteEntity(
        id = id,
        userId = userId,
        title = title,
        bodyText = bodyText,
        isChecklistMode = isChecklistMode,
        checklistJson = encodeChecklist(checklistItems),
        targetWeekStartDate = targetWeekStartDate,
        linkedSubjectId = linkedSubjectId,
        tagsJson = encodeStringList(tags),
        convertedPlanId = convertedPlanId,
        isPinned = isPinned,
        lastEditedAtMillis = lastEditedAtMillis,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(
    tableName = "schedule_blocks",
    indices = [Index(value = ["userId"])]
)
data class ScheduleBlockEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val blockType: String,
    val startTime24: String,
    val endTime24: String,
    val daysOfWeekJson: String,
    val isConfirmedByUser: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = ScheduleBlock(
        id = id,
        userId = userId,
        title = title,
        blockType = ScheduleBlockType.fromRaw(blockType),
        startTime24 = startTime24,
        endTime24 = endTime24,
        daysOfWeek = decodeStringList(daysOfWeekJson).mapNotNull { raw ->
            StudyDayOfWeek.entries.firstOrNull { it.name == raw }
        },
        isConfirmedByUser = isConfirmedByUser,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun ScheduleBlock.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    ScheduleBlockEntity(
        id = id,
        userId = userId,
        title = title,
        blockType = blockType.name,
        startTime24 = startTime24,
        endTime24 = endTime24,
        daysOfWeekJson = encodeStringList(daysOfWeek.map { it.name }),
        isConfirmedByUser = isConfirmedByUser,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(
    tableName = "planner_import_jobs",
    indices = [Index(value = ["userId", "updatedAtMillis"])]
)
data class PlannerImportJobEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val sourceType: String,
    val state: String,
    val pagesJson: String,
    val draftJson: String?,
    val errorMessage: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = ImportJob(
        id = id,
        userId = userId,
        sourceType = ImportSourceType.fromRaw(sourceType),
        state = ImportJobState.fromRaw(state),
        pages = decodePages(pagesJson),
        draft = draftJson?.let { decodeDraft(it) },
        errorMessage = errorMessage,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

fun ImportJob.toEntity() = PlannerImportJobEntity(
    id = id,
    userId = userId,
    sourceType = sourceType.name,
    state = state.name,
    pagesJson = encodePages(pages),
    draftJson = draft?.let { encodeDraft(it) },
    errorMessage = errorMessage,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

@Entity(
    tableName = "plan_revisions",
    indices = [Index(value = ["weeklyPlanId", "revisionNumber"])]
)
data class PlanRevisionSnapshotEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val weeklyPlanId: String,
    val revisionNumber: Int,
    val reason: String,
    val changeSummary: String,
    val createdAtMillis: Long
) {
    fun toDomain() = PlanRevisionSnapshot(
        id = id,
        weeklyPlanId = weeklyPlanId,
        revisionNumber = revisionNumber,
        reason = reason,
        changeSummary = changeSummary,
        createdAtMillis = createdAtMillis
    )
}

internal fun encodeStringList(list: List<String>): String =
    JSONArray().apply { list.forEach { put(it) } }.toString()

internal fun decodeStringList(raw: String): List<String> = try {
    val arr = JSONArray(raw)
    (0 until arr.length()).mapNotNull { idx -> arr.optString(idx)?.takeIf { it.isNotBlank() } }
} catch (_: Exception) {
    emptyList()
}

private fun encodeChecklist(items: List<ChecklistLine>): String =
    JSONArray().apply {
        items.forEach { item ->
            put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("checked", item.checked)
                    item.estimatedMinutes?.let { put("estimatedMinutes", it) }
                }
            )
        }
    }.toString()

private fun decodeChecklist(raw: String): List<ChecklistLine> = try {
    val arr = JSONArray(raw)
    (0 until arr.length()).mapNotNull { idx ->
        val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
        ChecklistLine(
            id = obj.optString("id"),
            text = obj.optString("text"),
            checked = obj.optBoolean("checked", false),
            estimatedMinutes = if (obj.has("estimatedMinutes")) obj.optInt("estimatedMinutes") else null
        )
    }
} catch (_: Exception) {
    emptyList()
}

private fun encodePages(pages: List<ImportSourcePage>): String =
    JSONArray().apply {
        pages.forEach { p ->
            put(
                JSONObject().apply {
                    put("id", p.id)
                    put("pageIndex", p.pageIndex)
                    put("displayName", p.displayName)
                    put("localFilePath", p.localFilePath)
                    put("mimeType", p.mimeType)
                    put("widthPx", p.widthPx)
                    put("heightPx", p.heightPx)
                    put("rotationDegrees", p.rotationDegrees)
                    put("isPdfPage", p.isPdfPage)
                }
            )
        }
    }.toString()

private fun decodePages(raw: String): List<ImportSourcePage> = try {
    val arr = JSONArray(raw)
    (0 until arr.length()).mapNotNull { idx ->
        val o = arr.optJSONObject(idx) ?: return@mapNotNull null
        ImportSourcePage(
            id = o.optString("id"),
            pageIndex = o.optInt("pageIndex"),
            displayName = o.optString("displayName"),
            localFilePath = o.optString("localFilePath"),
            mimeType = o.optString("mimeType"),
            widthPx = o.optInt("widthPx"),
            heightPx = o.optInt("heightPx"),
            rotationDegrees = o.optInt("rotationDegrees"),
            isPdfPage = o.optBoolean("isPdfPage")
        )
    }
} catch (_: Exception) {
    emptyList()
}

private fun encodeDraft(draft: ExtractedPlanDraft): String = JSONObject().apply {
    put("jobId", draft.jobId)
    put("sourceType", draft.sourceType.name)
    draft.sourceNoteId?.let { put("sourceNoteId", it) }
    put("rawExtractedText", draft.rawExtractedText)
    put("suggestedTitle", draft.suggestedTitle)
    put("weekStartDate", draft.weekStartDate)
    put("weekEndDate", draft.weekEndDate)
    put("hasAmbiguousDates", draft.hasAmbiguousDates)
    put("ocrEngineNote", draft.ocrEngineNote)
    put("warnings", JSONArray().apply {
        draft.warnings.forEach { w ->
            put(JSONObject().apply {
                put("code", w.code)
                put("message", w.message)
                w.pageIndex?.let { put("pageIndex", it) }
                put("isBlocking", w.isBlocking)
            })
        }
    })
    put("activities", JSONArray().apply {
        draft.activities.forEach { a ->
            put(JSONObject().apply {
                put("tempId", a.tempId)
                put("title", a.title)
                put("subjectRaw", a.subjectRaw)
                a.matchedSubjectId?.let { put("matchedSubjectId", it) }
                put("matchedSubjectName", a.matchedSubjectName)
                put("chapterOrTopic", a.chapterOrTopic)
                a.plannedDate?.let { put("plannedDate", it) }
                put("dayHintRaw", a.dayHintRaw)
                put("activityType", a.activityType.name)
                put("priority", a.priority.name)
                a.estimatedDurationMinutes?.let { put("estimatedDurationMinutes", it) }
                a.preferredTimeSlot?.let { put("preferredTimeSlot", it) }
                put("confidence", a.confidence.name)
                put("uncertaintyNote", a.uncertaintyNote)
                put("rawSourceLine", a.rawSourceLine)
                put("isIncluded", a.isIncluded)
            })
        }
    })
}.toString()

private fun decodeDraft(raw: String): ExtractedPlanDraft? = try {
    val o = JSONObject(raw)
    val warningsArr = o.optJSONArray("warnings") ?: JSONArray()
    val warnings = (0 until warningsArr.length()).mapNotNull { idx ->
        val w = warningsArr.optJSONObject(idx) ?: return@mapNotNull null
        ExtractionWarning(
            code = w.optString("code"),
            message = w.optString("message"),
            pageIndex = if (w.has("pageIndex")) w.optInt("pageIndex") else null,
            isBlocking = w.optBoolean("isBlocking", false)
        )
    }
    val actsArr = o.optJSONArray("activities") ?: JSONArray()
    val acts = (0 until actsArr.length()).mapNotNull { idx ->
        val a = actsArr.optJSONObject(idx) ?: return@mapNotNull null
        ExtractedActivityDraft(
            tempId = a.optString("tempId"),
            title = a.optString("title"),
            subjectRaw = a.optString("subjectRaw"),
            matchedSubjectId = a.optString("matchedSubjectId").takeIf { it.isNotBlank() },
            matchedSubjectName = a.optString("matchedSubjectName"),
            chapterOrTopic = a.optString("chapterOrTopic"),
            plannedDate = a.optString("plannedDate").takeIf { it.isNotBlank() },
            dayHintRaw = a.optString("dayHintRaw"),
            activityType = ActivityType.fromRaw(a.optString("activityType")),
            priority = ActivityPriority.fromRaw(a.optString("priority")),
            estimatedDurationMinutes = if (a.has("estimatedDurationMinutes")) a.optInt("estimatedDurationMinutes") else null,
            preferredTimeSlot = a.optString("preferredTimeSlot").takeIf { it.isNotBlank() },
            confidence = ExtractionConfidence.fromRaw(a.optString("confidence")),
            uncertaintyNote = a.optString("uncertaintyNote"),
            rawSourceLine = a.optString("rawSourceLine"),
            isIncluded = a.optBoolean("isIncluded", true)
        )
    }
    ExtractedPlanDraft(
        jobId = o.optString("jobId"),
        sourceType = ImportSourceType.fromRaw(o.optString("sourceType")),
        sourceNoteId = o.optString("sourceNoteId").takeIf { it.isNotBlank() },
        rawExtractedText = o.optString("rawExtractedText"),
        suggestedTitle = o.optString("suggestedTitle"),
        weekStartDate = o.optString("weekStartDate"),
        weekEndDate = o.optString("weekEndDate"),
        hasAmbiguousDates = o.optBoolean("hasAmbiguousDates", false),
        activities = acts,
        warnings = warnings,
        ocrEngineNote = o.optString("ocrEngineNote")
    )
} catch (_: Exception) {
    null
}
