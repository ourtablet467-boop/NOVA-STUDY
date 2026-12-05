package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.core.common.SyncStatus
import com.example.data.local.NovaLocalDatabase
import com.example.data.local.PlanRevisionSnapshotEntity
import com.example.data.local.toEntity
import com.example.data.remote.PlannerFirestoreDataSource
import com.example.domain.model.AcademicActivity
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityStatus
import com.example.domain.model.ActivityType
import com.example.domain.model.AdaptiveProposal
import com.example.domain.model.AdaptiveProposalAction
import com.example.domain.model.ExtractedPlanDraft
import com.example.domain.model.FutureModuleContracts.PlannerInputMethod
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.ImportJob
import com.example.domain.model.ImportJobState
import com.example.domain.model.ImportSourceType
import com.example.domain.model.PlanRevisionSnapshot
import com.example.domain.model.PlannerNote
import com.example.domain.model.ScheduleBlock
import com.example.domain.model.WeeklyPlan
import com.example.domain.model.WeeklyPlanStatus
import com.example.domain.planner.PlannerDateUtils
import com.example.domain.validation.PlannerValidators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.UUID

class PlannerRepository(
    private val localDb: NovaLocalDatabase,
    private val remote: PlannerFirestoreDataSource,
    private val fileStorage: PlannerFileStorage
) {
    constructor(context: Context) : this(
        localDb = NovaLocalDatabase.getInstance(context.applicationContext),
        remote = PlannerFirestoreDataSource(context.applicationContext),
        fileStorage = PlannerFileStorage(context.applicationContext)
    )

    private val weeklyPlanDao = localDb.weeklyPlanDao()
    private val activityDao = localDb.academicActivityDao()
    private val noteDao = localDb.plannerNoteDao()
    private val blockDao = localDb.scheduleBlockDao()
    private val importJobDao = localDb.plannerImportJobDao()
    private val revisionDao = localDb.planRevisionDao()

    private var syncJobs: List<Job> = emptyList()

    fun observeWeeklyPlans(userId: String): Flow<List<WeeklyPlan>> =
        weeklyPlanDao.observeWeeklyPlans(userId).map { list -> list.map { it.toDomain() } }

    fun observeAllActivities(userId: String): Flow<List<AcademicActivity>> =
        activityDao.observeActivitiesForUser(userId).map { list -> list.map { it.toDomain() } }

    fun observeNotes(userId: String): Flow<List<PlannerNote>> =
        noteDao.observeNotes(userId).map { list -> list.map { it.toDomain() } }

    fun observeScheduleBlocks(userId: String): Flow<List<ScheduleBlock>> =
        blockDao.observeScheduleBlocks(userId).map { list -> list.map { it.toDomain() } }

    fun observeImportJobs(userId: String): Flow<List<ImportJob>> =
        importJobDao.observeJobs(userId).map { list -> list.map { it.toDomain() } }

    fun observeRevisions(planId: String): Flow<List<PlanRevisionSnapshot>> =
        revisionDao.observeRevisionsForPlan(planId).map { list -> list.map { it.toDomain() } }

    fun startRemoteSync(userId: String, scope: CoroutineScope, onRemoteError: (String) -> Unit = {}) {
        stopRemoteSync()
        syncJobs = listOf(
            scope.launch {
                remote.observeWeeklyPlans(userId)
                    .catch { e -> handleStreamError(e, onRemoteError) }
                    .collect { remoteList ->
                        remoteList.forEach { item ->
                            val local = weeklyPlanDao.getByIdOnce(item.id)
                            if (local?.pendingDelete != true &&
                                shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, item.updatedAtMillis)
                            ) {
                                weeklyPlanDao.upsert(item.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            },
            scope.launch {
                remote.observeDailyActivities(userId)
                    .catch { e -> handleStreamError(e, onRemoteError) }
                    .collect { remoteList ->
                        remoteList.forEach { item ->
                            val local = activityDao.getByIdOnce(item.id)
                            if (local?.pendingDelete != true &&
                                shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, item.updatedAtMillis)
                            ) {
                                activityDao.upsert(item.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            },
            scope.launch {
                remote.observePlannerNotes(userId)
                    .catch { e -> handleStreamError(e, onRemoteError) }
                    .collect { remoteList ->
                        remoteList.forEach { item ->
                            val local = noteDao.getByIdOnce(item.id)
                            if (local?.pendingDelete != true &&
                                shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, item.updatedAtMillis)
                            ) {
                                noteDao.upsert(item.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            },
            scope.launch {
                remote.observeScheduleBlocks(userId)
                    .catch { e -> handleStreamError(e, onRemoteError) }
                    .collect { remoteList ->
                        remoteList.forEach { item ->
                            val local = blockDao.getByIdOnce(item.id)
                            if (local?.pendingDelete != true &&
                                shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, item.updatedAtMillis)
                            ) {
                                blockDao.upsert(item.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            }
        )
    }

    fun stopRemoteSync() {
        syncJobs.forEach { it.cancel() }
        syncJobs = emptyList()
    }

    private fun shouldAcceptRemote(
        localSyncStatus: String?,
        localUpdatedAt: Long?,
        remoteUpdatedAt: Long
    ): Boolean {
        if (localSyncStatus == null) return true
        val status = SyncStatus.fromRaw(localSyncStatus)
        if (status == SyncStatus.PENDING_SYNC || status == SyncStatus.SYNC_FAILED || status == SyncStatus.LOCAL_ONLY) {
            return false
        }
        return remoteUpdatedAt >= (localUpdatedAt ?: 0L)
    }

    private fun handleStreamError(error: Throwable, onRemoteError: (String) -> Unit) {
        if (error is CancellationException) throw error
        Log.w(TAG, "Planner remote sync warning (offline cache active)", error)
        onRemoteError(error.localizedMessage ?: "Planner cloud sync unavailable; saved locally.")
    }

    suspend fun saveWeeklyPlan(
        plan: WeeklyPlan,
        revisionReason: String? = null
    ): Result<WeeklyPlan> {
        val validation = PlannerValidators.validateWeeklyPlan(plan)
        if (!validation.isValid) return Result.failure(IllegalArgumentException(validation.errorMessage))

        val now = System.currentTimeMillis()
        val resolvedId = plan.id.ifBlank { "plan_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val existing = weeklyPlanDao.getByIdOnce(resolvedId)?.toDomain()
        val bumpRevision = existing != null &&
            (existing.status == WeeklyPlanStatus.CONFIRMED || existing.status == WeeklyPlanStatus.ACTIVE) &&
            revisionReason != null

        val nextRevision = if (bumpRevision) existing!!.revisionNumber + 1 else plan.revisionNumber
        val stamped = plan.copy(
            id = resolvedId,
            revisionNumber = nextRevision,
            createdAtMillis = if (plan.createdAtMillis == 0L) now else plan.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        weeklyPlanDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))

        if (bumpRevision) {
            revisionDao.insert(
                PlanRevisionSnapshotEntity(
                    id = "rev_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    userId = stamped.userId,
                    weeklyPlanId = stamped.id,
                    revisionNumber = nextRevision,
                    reason = revisionReason.orEmpty(),
                    changeSummary = "${stamped.title} (Rev $nextRevision)",
                    createdAtMillis = now
                )
            )
        }

        val remoteResult = remote.upsertWeeklyPlan(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        val finalized = stamped.copy(syncStatus = finalStatus)
        weeklyPlanDao.upsert(finalized.toEntity(finalStatus))
        return if (remoteResult.isSuccess) Result.success(finalized) else Result.success(finalized)
    }

    suspend fun saveActivity(activity: AcademicActivity): Result<AcademicActivity> {
        val validation = PlannerValidators.validateActivity(activity)
        if (!validation.isValid) return Result.failure(IllegalArgumentException(validation.errorMessage))

        val existingForUser = activityDao.getAllForUserOnce(activity.userId)
            .filter { !it.pendingDelete }
            .map { it.toDomain() }
        val duplicate = PlannerValidators.findDuplicateActivity(
            existing = existingForUser,
            plannedDate = activity.plannedDate,
            subjectName = activity.subjectName,
            title = activity.title,
            excludeId = activity.id.ifBlank { null }
        )
        if (duplicate != null && activity.id.isBlank()) {
            return Result.failure(IllegalStateException("An identical activity already exists for ${activity.plannedDate}."))
        }

        val now = System.currentTimeMillis()
        val resolvedId = activity.id.ifBlank { "act_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val resolvedDay = PlannerDateUtils.dayOfWeekForDate(activity.plannedDate) ?: activity.dayOfWeek
        val stamped = activity.copy(
            id = resolvedId,
            dayOfWeek = resolvedDay,
            createdAtMillis = if (activity.createdAtMillis == 0L) now else activity.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        activityDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        val remoteResult = remote.upsertDailyActivity(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        val finalized = stamped.copy(syncStatus = finalStatus)
        activityDao.upsert(finalized.toEntity(finalStatus))
        return Result.success(finalized)
    }

    suspend fun deleteActivity(userId: String, activityId: String): Result<Unit> {
        val existing = activityDao.getByIdOnce(activityId)
        if (existing != null) {
            activityDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.PENDING_SYNC.name))
        }
        val remoteResult = remote.deleteDailyActivity(userId, activityId)
        if (remoteResult.isSuccess) {
            activityDao.deleteById(activityId)
        } else if (existing != null) {
            activityDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.SYNC_FAILED.name))
        }
        return remoteResult
    }

    suspend fun swapActivityOrder(userId: String, first: AcademicActivity, second: AcademicActivity) {
        saveActivity(first.copy(sortOrder = second.sortOrder))
        saveActivity(second.copy(sortOrder = first.sortOrder))
    }

    suspend fun saveNoteLocalAutosave(note: PlannerNote, syncToCloud: Boolean = false): PlannerNote {
        val now = System.currentTimeMillis()
        val resolvedId = note.id.ifBlank { "note_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val stamped = note.copy(
            id = resolvedId,
            lastEditedAtMillis = now,
            createdAtMillis = if (note.createdAtMillis == 0L) now else note.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        noteDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        if (!syncToCloud) return stamped
        val remoteResult = remote.upsertPlannerNote(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        val finalized = stamped.copy(syncStatus = finalStatus)
        noteDao.upsert(finalized.toEntity(finalStatus))
        return finalized
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        val existing = noteDao.getByIdOnce(noteId)
        if (existing != null) {
            noteDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.PENDING_SYNC.name))
        }
        val remoteResult = remote.deletePlannerNote(userId, noteId)
        if (remoteResult.isSuccess) {
            noteDao.deleteById(noteId)
        } else if (existing != null) {
            noteDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.SYNC_FAILED.name))
        }
        return remoteResult
    }

    suspend fun saveScheduleBlock(block: ScheduleBlock): Result<ScheduleBlock> {
        val validation = PlannerValidators.validateScheduleBlock(block)
        if (!validation.isValid) return Result.failure(IllegalArgumentException(validation.errorMessage))

        val now = System.currentTimeMillis()
        val resolvedId = block.id.ifBlank { "blk_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val stamped = block.copy(
            id = resolvedId,
            createdAtMillis = if (block.createdAtMillis == 0L) now else block.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        blockDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        val remoteResult = remote.upsertScheduleBlock(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        val finalized = stamped.copy(syncStatus = finalStatus)
        blockDao.upsert(finalized.toEntity(finalStatus))
        return Result.success(finalized)
    }

    suspend fun deleteScheduleBlock(userId: String, blockId: String): Result<Unit> {
        val existing = blockDao.getByIdOnce(blockId)
        if (existing != null) {
            blockDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.PENDING_SYNC.name))
        }
        val remoteResult = remote.deleteScheduleBlock(userId, blockId)
        if (remoteResult.isSuccess) {
            blockDao.deleteById(blockId)
        } else if (existing != null) {
            blockDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.SYNC_FAILED.name))
        }
        return remoteResult
    }

    suspend fun saveImportJob(job: ImportJob) {
        importJobDao.upsert(job.toEntity())
    }

    suspend fun discardImportJob(jobId: String) {
        val existing = importJobDao.getByIdOnce(jobId)?.toDomain()
        if (existing != null) {
            importJobDao.upsert(
                existing.copy(
                    state = ImportJobState.DISCARDED,
                    updatedAtMillis = System.currentTimeMillis()
                ).toEntity()
            )
        }
        fileStorage.deleteJobFiles(jobId)
    }

    /**
     * Commits an approved ExtractedPlanDraft into a WeeklyPlan and its verified AcademicActivity list.
     * Refuses to proceed if any included draft still has null/missing plannedDate.
     * Preserves the source PlannerNote text untouched (only stamps convertedPlanId metadata).
     */
    suspend fun confirmDraftIntoWeeklyPlan(
        userId: String,
        draft: ExtractedPlanDraft,
        publishImmediately: Boolean
    ): Result<WeeklyPlan> {
        val included = draft.activities.filter { it.isIncluded }
        if (included.isEmpty()) {
            return Result.failure(IllegalArgumentException("Include at least one activity before confirming."))
        }
        val unresolvedDate = included.firstOrNull { it.plannedDate.isNullOrBlank() }
        if (unresolvedDate != null) {
            return Result.failure(
                IllegalArgumentException("Assign a date to '${unresolvedDate.title.ifBlank { "untitled task" }}' before confirming.")
            )
        }

        val weekStart = PlannerDateUtils.saturdayOfWeek(draft.weekStartDate)
        val weekEnd = PlannerDateUtils.fridayOfWeek(weekStart)
        val sourceMethod = when (draft.sourceType) {
            ImportSourceType.CAMERA_CAPTURE -> PlannerInputMethod.CAMERA_CAPTURE
            ImportSourceType.TEXT_NOTE -> PlannerInputMethod.KEEP_STYLE_WRITE_PLAN
            else -> PlannerInputMethod.GALLERY_OR_FILE_UPLOAD
        }

        // Reuse existing plan for this week if present, otherwise create one
        val existingWeekPlan = weeklyPlanDao.getAllForUserOnce(userId)
            .filter { !it.pendingDelete && it.weekStartDate == weekStart }
            .maxByOrNull { it.updatedAtMillis }
            ?.toDomain()

        val planTitle = draft.suggestedTitle.ifBlank {
            "Week of ${PlannerDateUtils.formatWeekRangeLabel(weekStart)}"
        }
        val fridaySubjects = included
            .filter { it.plannedDate == weekEnd || it.activityType == ActivityType.FRIDAY_EXAM }
            .map { it.matchedSubjectName.ifBlank { it.subjectRaw }.ifBlank { "HSC Science" } }
            .distinct()

        val targetPlan = if (existingWeekPlan != null) {
            existingWeekPlan.copy(
                title = existingWeekPlan.title.ifBlank { planTitle },
                status = if (publishImmediately) WeeklyPlanStatus.ACTIVE else existingWeekPlan.status,
                fridayExamSubjects = (existingWeekPlan.fridayExamSubjects + fridaySubjects).distinct()
            )
        } else {
            WeeklyPlan(
                id = "",
                userId = userId,
                weekStartDate = weekStart,
                weekEndDate = weekEnd,
                title = planTitle,
                sourceInputMethod = sourceMethod,
                sourceNoteId = draft.sourceNoteId,
                fridayExamSubjects = fridaySubjects,
                status = if (publishImmediately) WeeklyPlanStatus.ACTIVE else WeeklyPlanStatus.CONFIRMED
            )
        }

        val savedPlan = saveWeeklyPlan(
            plan = targetPlan,
            revisionReason = if (existingWeekPlan != null) "Merged imported activities (${draft.sourceType.label})" else null
        ).getOrElse { return Result.failure(it) }

        val existingActs = activityDao.getAllForUserOnce(userId)
            .filter { !it.pendingDelete && it.weeklyPlanId == savedPlan.id }
            .map { it.toDomain() }
        var orderCounter = (existingActs.maxOfOrNull { it.sortOrder } ?: 0) + 1

        included.forEach { item ->
            val dateStr = item.plannedDate!!
            val day = PlannerDateUtils.dayOfWeekForDate(dateStr) ?: StudyDayOfWeek.SATURDAY
            val subjName = item.matchedSubjectName.ifBlank { item.subjectRaw }.ifBlank { "General Study" }
            val activity = AcademicActivity(
                id = "",
                userId = userId,
                weeklyPlanId = savedPlan.id,
                plannedDate = dateStr,
                dayOfWeek = day,
                subjectId = item.matchedSubjectId,
                subjectName = subjName,
                chapterOrTopic = item.chapterOrTopic,
                title = item.title.ifBlank { "$subjName Study Session" },
                description = item.rawSourceLine,
                activityType = item.activityType,
                priority = item.priority,
                estimatedDurationMinutes = (item.estimatedDurationMinutes ?: 45).coerceIn(10, 480),
                preferredTimeSlot = item.preferredTimeSlot,
                status = ActivityStatus.PENDING,
                sortOrder = orderCounter++,
                sourceMethod = sourceMethod,
                linkedNoteId = draft.sourceNoteId,
                uncertaintyNote = item.uncertaintyNote
            )
            saveActivity(activity)
        }

        // Preserve original note text untouched; only mark linked convertedPlanId
        draft.sourceNoteId?.let { noteId ->
            noteDao.getByIdOnce(noteId)?.toDomain()?.let { note ->
                saveNoteLocalAutosave(note.copy(convertedPlanId = savedPlan.id), syncToCloud = true)
            }
        }

        importJobDao.getByIdOnce(draft.jobId)?.toDomain()?.let { job ->
            saveImportJob(
                job.copy(
                    state = ImportJobState.COMPLETED,
                    draft = draft,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
        fileStorage.deleteJobFiles(draft.jobId)

        return Result.success(savedPlan)
    }

    suspend fun applyAdaptiveProposal(
        userId: String,
        plan: WeeklyPlan,
        proposal: AdaptiveProposal
    ): Result<Unit> {
        val now = System.currentTimeMillis()
        when (proposal.action) {
            AdaptiveProposalAction.MOVE_DATE,
            AdaptiveProposalAction.POSTPONE_TO_NEXT_WEEK -> {
                val actId = proposal.affectedActivityId ?: return Result.failure(IllegalStateException("Missing activity ID."))
                val act = activityDao.getByIdOnce(actId)?.toDomain() ?: return Result.failure(IllegalStateException("Activity not found."))
                val newDate = proposal.proposedTargetDate ?: return Result.failure(IllegalStateException("Missing target date."))
                val targetWeekStart = PlannerDateUtils.saturdayOfWeek(newDate)
                var targetPlanId = act.weeklyPlanId
                if (targetWeekStart != plan.weekStartDate) {
                    // Create or reuse destination week's plan
                    val destPlan = weeklyPlanDao.getAllForUserOnce(userId)
                        .firstOrNull { !it.pendingDelete && it.weekStartDate == targetWeekStart }
                        ?.toDomain()
                        ?: saveWeeklyPlan(
                            WeeklyPlan(
                                id = "",
                                userId = userId,
                                weekStartDate = targetWeekStart,
                                weekEndDate = PlannerDateUtils.fridayOfWeek(targetWeekStart),
                                title = "Week of ${PlannerDateUtils.formatWeekRangeLabel(targetWeekStart)}",
                                sourceInputMethod = plan.sourceInputMethod,
                                status = WeeklyPlanStatus.DRAFT
                            )
                        ).getOrThrow()
                    targetPlanId = destPlan.id
                }
                saveActivity(
                    act.copy(
                        weeklyPlanId = targetPlanId,
                        plannedDate = newDate,
                        dayOfWeek = PlannerDateUtils.dayOfWeekForDate(newDate) ?: act.dayOfWeek,
                        status = ActivityStatus.PENDING
                    )
                )
            }
            AdaptiveProposalAction.SPLIT_TASK -> {
                val actId = proposal.affectedActivityId ?: return Result.failure(IllegalStateException("Missing activity ID."))
                val act = activityDao.getByIdOnce(actId)?.toDomain() ?: return Result.failure(IllegalStateException("Activity not found."))
                val firstDate = proposal.proposedTargetDate ?: act.plannedDate
                val secondDate = proposal.splitSecondDate ?: firstDate
                val half = proposal.proposedDurationMinutes ?: (act.estimatedDurationMinutes / 2).coerceAtLeast(25)
                saveActivity(
                    act.copy(
                        title = "${act.title} (Part 1)",
                        plannedDate = firstDate,
                        dayOfWeek = PlannerDateUtils.dayOfWeekForDate(firstDate) ?: act.dayOfWeek,
                        estimatedDurationMinutes = half,
                        status = ActivityStatus.PENDING
                    )
                )
                saveActivity(
                    act.copy(
                        id = "",
                        title = proposal.splitSecondTitle ?: "${act.title} (Part 2)",
                        plannedDate = secondDate,
                        dayOfWeek = PlannerDateUtils.dayOfWeekForDate(secondDate) ?: act.dayOfWeek,
                        estimatedDurationMinutes = half,
                        status = ActivityStatus.PENDING,
                        sortOrder = act.sortOrder + 1
                    )
                )
            }
            AdaptiveProposalAction.SHORTEN_DURATION,
            AdaptiveProposalAction.MARK_EXTRA_WORK -> {
                val actId = proposal.affectedActivityId ?: return Result.failure(IllegalStateException("Missing activity ID."))
                val act = activityDao.getByIdOnce(actId)?.toDomain() ?: return Result.failure(IllegalStateException("Activity not found."))
                val newMinutes = proposal.proposedDurationMinutes ?: return Result.failure(IllegalStateException("Missing duration."))
                saveActivity(act.copy(estimatedDurationMinutes = newMinutes))
            }
            AdaptiveProposalAction.CONVERT_TO_REVISION -> {
                val actId = proposal.affectedActivityId ?: return Result.failure(IllegalStateException("Missing activity ID."))
                val act = activityDao.getByIdOnce(actId)?.toDomain() ?: return Result.failure(IllegalStateException("Activity not found."))
                val targetDate = proposal.proposedTargetDate ?: act.plannedDate
                val mins = proposal.proposedDurationMinutes ?: 35
                saveActivity(
                    act.copy(
                        plannedDate = targetDate,
                        dayOfWeek = PlannerDateUtils.dayOfWeekForDate(targetDate) ?: act.dayOfWeek,
                        activityType = ActivityType.REVISION,
                        estimatedDurationMinutes = mins,
                        status = ActivityStatus.PENDING
                    )
                )
            }
            AdaptiveProposalAction.ADD_FRIDAY_EXAM_PREP -> {
                val friday = proposal.proposedTargetDate ?: plan.weekEndDate
                saveActivity(
                    AcademicActivity(
                        id = "",
                        userId = userId,
                        weeklyPlanId = plan.id,
                        plannedDate = friday,
                        dayOfWeek = StudyDayOfWeek.FRIDAY_EXAM,
                        subjectName = plan.fridayExamSubjects.firstOrNull() ?: "HSC Science",
                        title = proposal.affectedActivityTitle.ifBlank { "Friday Weekly Mock Exam" },
                        activityType = ActivityType.FRIDAY_EXAM,
                        priority = ActivityPriority.HIGH,
                        estimatedDurationMinutes = proposal.proposedDurationMinutes ?: 60,
                        status = ActivityStatus.PENDING,
                        sortOrder = 900,
                        sourceMethod = plan.sourceInputMethod
                    )
                )
            }
            AdaptiveProposalAction.KEEP_LIGHT_RECOVERY -> { /* Non-destructive informational action */ }
        }

        saveWeeklyPlan(
            plan = plan.copy(updatedAtMillis = now),
            revisionReason = "Approved adaptive adjustment: ${proposal.title}"
        )
        return Result.success(Unit)
    }

    suspend fun retryPendingSync(userId: String): Result<Int> {
        var synced = 0
        var lastError: Throwable? = null

        weeklyPlanDao.getAllForUserOnce(userId).forEach { entity ->
            if (entity.pendingDelete) {
                val res = remote.deleteWeeklyPlan(userId, entity.id)
                if (res.isSuccess) { weeklyPlanDao.deleteById(entity.id); synced++ } else lastError = res.exceptionOrNull()
            } else if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertWeeklyPlan(entity.toDomain())
                if (res.isSuccess) { weeklyPlanDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name)); synced++ } else lastError = res.exceptionOrNull()
            }
        }

        activityDao.getAllForUserOnce(userId).forEach { entity ->
            if (entity.pendingDelete) {
                val res = remote.deleteDailyActivity(userId, entity.id)
                if (res.isSuccess) { activityDao.deleteById(entity.id); synced++ } else lastError = res.exceptionOrNull()
            } else if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertDailyActivity(entity.toDomain())
                if (res.isSuccess) { activityDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name)); synced++ } else lastError = res.exceptionOrNull()
            }
        }

        noteDao.getAllForUserOnce(userId).forEach { entity ->
            if (entity.pendingDelete) {
                val res = remote.deletePlannerNote(userId, entity.id)
                if (res.isSuccess) { noteDao.deleteById(entity.id); synced++ } else lastError = res.exceptionOrNull()
            } else if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertPlannerNote(entity.toDomain())
                if (res.isSuccess) { noteDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name)); synced++ } else lastError = res.exceptionOrNull()
            }
        }

        blockDao.getAllForUserOnce(userId).forEach { entity ->
            if (entity.pendingDelete) {
                val res = remote.deleteScheduleBlock(userId, entity.id)
                if (res.isSuccess) { blockDao.deleteById(entity.id); synced++ } else lastError = res.exceptionOrNull()
            } else if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertScheduleBlock(entity.toDomain())
                if (res.isSuccess) { blockDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name)); synced++ } else lastError = res.exceptionOrNull()
            }
        }

        return lastError?.let { Result.failure(it) } ?: Result.success(synced)
    }

    suspend fun deleteAllPlannerDataLocalAndRemote(userId: String) {
        weeklyPlanDao.getAllForUserOnce(userId).forEach { remote.deleteWeeklyPlan(userId, it.id) }
        activityDao.getAllForUserOnce(userId).forEach { remote.deleteDailyActivity(userId, it.id) }
        noteDao.getAllForUserOnce(userId).forEach { remote.deletePlannerNote(userId, it.id) }
        blockDao.getAllForUserOnce(userId).forEach { remote.deleteScheduleBlock(userId, it.id) }
        importJobDao.observeJobs(userId)
        weeklyPlanDao.deleteForUser(userId)
        activityDao.deleteForUser(userId)
        noteDao.deleteForUser(userId)
        blockDao.deleteForUser(userId)
        importJobDao.deleteForUser(userId)
        revisionDao.deleteForUser(userId)
    }

    companion object {
        private const val TAG = "PlannerRepository"
    }
}
