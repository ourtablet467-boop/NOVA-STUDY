package com.example.feature.planner

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiPlanEvaluationFeedback
import com.example.ai.NovaContextBuilder
import com.example.ai.PlannerAiGateway
import com.example.ai.PlannerImportProcessor
import com.example.core.common.UiState
import com.example.data.repository.AcademicRepository
import com.example.data.repository.FileIngestionResult
import com.example.data.repository.PlannerFileStorage
import com.example.data.repository.PlannerRepository
import com.example.domain.model.AcademicActivity
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityStatus
import com.example.domain.model.ActivityType
import com.example.domain.model.AdaptiveProposal
import com.example.domain.model.DayPlan
import com.example.domain.model.DayPlanStatus
import com.example.domain.model.ExtractedActivityDraft
import com.example.domain.model.ExtractedPlanDraft
import com.example.domain.model.FutureModuleContracts.PlannerInputMethod
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.ImportJob
import com.example.domain.model.ImportJobState
import com.example.domain.model.ImportSourcePage
import com.example.domain.model.ImportSourceType
import com.example.domain.model.LanguageOption
import com.example.domain.model.NovaExpression
import com.example.domain.model.NovaScenePayload
import com.example.domain.model.NovaSceneType
import com.example.domain.model.PersonalMemory
import com.example.domain.model.PlanEvaluation
import com.example.domain.model.PlanRevisionSnapshot
import com.example.domain.model.PlannerNote
import com.example.domain.model.ScheduleBlock
import com.example.domain.model.ScheduleBlockType
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeeklyPlan
import com.example.domain.model.WeeklyPlanStatus
import com.example.domain.planner.AdaptiveScheduler
import com.example.domain.planner.PlanCapacityEngine
import com.example.domain.planner.PlannerDateUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class PlannerUiState(
    val selectedWeekStart: String = PlannerDateUtils.saturdayOfWeek(PlannerDateUtils.todayDhaka()),
    val selectedDate: String = PlannerDateUtils.todayDhaka(),
    val todayDhaka: String = PlannerDateUtils.todayDhaka(),
    val activePlan: WeeklyPlan? = null,
    val allPlans: List<WeeklyPlan> = emptyList(),
    val weekActivities: List<AcademicActivity> = emptyList(),
    val dayPlans: List<DayPlan> = emptyList(),
    val notes: List<PlannerNote> = emptyList(),
    val scheduleBlocks: List<ScheduleBlock> = emptyList(),
    val importJobs: List<ImportJob> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val preferences: UserPreferences? = null,
    val profile: AcademicProfile? = null,
    val scheduleProfile: ScheduleProfile? = null,
    val memories: List<PersonalMemory> = emptyList(),
    val records: List<AcademicRecord> = emptyList(),
    val evaluation: PlanEvaluation? = null,
    val adaptiveProposals: List<AdaptiveProposal> = emptyList(),
    val revisions: List<PlanRevisionSnapshot> = emptyList()
) {
    val banglaMode: Boolean
        get() = preferences?.preferredLanguage == LanguageOption.BANGLA

    val reducedMotion: Boolean
        get() = preferences?.novaReducedMotion == true

    val selectedDayPlan: DayPlan?
        get() = dayPlans.firstOrNull { it.plannedDate == selectedDate } ?: dayPlans.firstOrNull()
}

class PlannerViewModel(
    private val appContext: Context,
    private val plannerRepository: PlannerRepository,
    private val academicRepository: AcademicRepository,
    private val fileStorage: PlannerFileStorage,
    private val aiGateway: PlannerAiGateway,
    private val importProcessor: PlannerImportProcessor,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedWeekStart = MutableStateFlow(
        PlannerDateUtils.saturdayOfWeek(PlannerDateUtils.todayDhaka())
    )
    private val _selectedDate = MutableStateFlow(PlannerDateUtils.todayDhaka())
    private val _activeImportJob = MutableStateFlow<ImportJob?>(null)
    val activeImportJob: StateFlow<ImportJob?> = _activeImportJob.asStateFlow()

    private val _activeNote = MutableStateFlow(newBlankNote())
    val activeNote: StateFlow<PlannerNote> = _activeNote.asStateFlow()

    private val _noteSaveIndicator = MutableStateFlow("Draft")
    val noteSaveIndicator: StateFlow<String> = _noteSaveIndicator.asStateFlow()

    private val _aiFeedbackState = MutableStateFlow<UiState<AiPlanEvaluationFeedback>>(UiState.Idle)
    val aiFeedbackState: StateFlow<UiState<AiPlanEvaluationFeedback>> = _aiFeedbackState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _dismissedProposalIds = MutableStateFlow<Set<String>>(emptySet())

    private val _activeScene = MutableStateFlow<NovaScenePayload?>(null)
    val activeScene: StateFlow<NovaScenePayload?> = _activeScene.asStateFlow()

    private var noteAutosaveJob: Job? = null

    private val plannerDataFlow = combine(
        plannerRepository.observeWeeklyPlans(currentUserId),
        plannerRepository.observeAllActivities(currentUserId),
        plannerRepository.observeNotes(currentUserId),
        plannerRepository.observeScheduleBlocks(currentUserId),
        plannerRepository.observeImportJobs(currentUserId)
    ) { plans, activities, notes, blocks, jobs ->
        PlannerRepoBundle(plans, activities, notes, blocks, jobs)
    }

    private val academicBundleFlow = combine(
        academicRepository.observeAcademicProfile(currentUserId),
        academicRepository.observeScheduleProfile(currentUserId),
        academicRepository.observeUserPreferences(currentUserId),
        academicRepository.observeSubjects(currentUserId),
        academicRepository.observeMemories(currentUserId),
        academicRepository.observeAcademicRecords(currentUserId)
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        AcademicBundle(
            profile = arr[0] as AcademicProfile?,
            schedule = arr[1] as ScheduleProfile?,
            prefs = arr[2] as UserPreferences?,
            subjects = arr[3] as List<Subject>,
            memories = arr[4] as List<PersonalMemory>,
            records = arr[5] as List<AcademicRecord>
        )
    }

    private val activePlanRevisionsFlow = combine(
        plannerRepository.observeWeeklyPlans(currentUserId),
        _selectedWeekStart
    ) { plans, weekSat ->
        plans.firstOrNull { it.weekStartDate == weekSat && it.status != WeeklyPlanStatus.ARCHIVED }?.id
    }.flatMapLatest { planId ->
        if (planId == null) flowOf(emptyList()) else plannerRepository.observeRevisions(planId)
    }

    val uiState: StateFlow<PlannerUiState> = combine(
        _selectedWeekStart,
        _selectedDate,
        plannerDataFlow,
        academicBundleFlow,
        _dismissedProposalIds,
        activePlanRevisionsFlow
    ) { arr ->
        val weekStart = arr[0] as String
        val selectedDate = arr[1] as String
        val pBundle = arr[2] as PlannerRepoBundle
        val aBundle = arr[3] as AcademicBundle
        @Suppress("UNCHECKED_CAST")
        val dismissedIds = arr[4] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val revisions = arr[5] as List<PlanRevisionSnapshot>

        val today = PlannerDateUtils.todayDhaka()
        val activePlan = pBundle.plans
            .filter { it.weekStartDate == weekStart && it.status != WeeklyPlanStatus.ARCHIVED }
            .maxByOrNull { it.updatedAtMillis }

        val weekActivities = if (activePlan != null) {
            pBundle.activities.filter { it.weeklyPlanId == activePlan.id }
        } else {
            val weekDates = PlannerDateUtils.sevenDaysOfWeek(weekStart).map { it.second }.toSet()
            pBundle.activities.filter { it.plannedDate in weekDates }
        }.sortedWith(compareBy<AcademicActivity> { it.plannedDate }.thenBy { it.sortOrder })

        val evaluation = activePlan?.let { plan ->
            PlanCapacityEngine.evaluate(
                plan = plan,
                activities = weekActivities,
                scheduleBlocks = pBundle.blocks,
                scheduleProfile = aBundle.schedule,
                subjects = aBundle.subjects,
                records = aBundle.records
            )
        }

        val dayPlans = buildDayPlans(
            weekStart = weekStart,
            today = today,
            activities = weekActivities,
            evaluation = evaluation,
            scheduleBlocks = pBundle.blocks,
            scheduleProfile = aBundle.schedule
        )

        val proposals = if (activePlan != null && evaluation != null) {
            AdaptiveScheduler.generateProposals(
                plan = activePlan,
                activities = weekActivities,
                evaluation = evaluation,
                todayDate = today
            ).filterNot { it.id in dismissedIds }
        } else {
            emptyList()
        }

        PlannerUiState(
            selectedWeekStart = weekStart,
            selectedDate = selectedDate,
            todayDhaka = today,
            activePlan = activePlan,
            allPlans = pBundle.plans,
            weekActivities = weekActivities,
            dayPlans = dayPlans,
            notes = pBundle.notes,
            scheduleBlocks = pBundle.blocks,
            importJobs = pBundle.jobs.filter { !it.state.isTerminal || it.state == ImportJobState.OFFLINE_WAITING },
            subjects = aBundle.subjects,
            preferences = aBundle.prefs,
            profile = aBundle.profile,
            scheduleProfile = aBundle.schedule,
            memories = aBundle.memories,
            records = aBundle.records,
            evaluation = evaluation,
            adaptiveProposals = proposals,
            revisions = revisions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PlannerUiState()
    )

    init {
        plannerRepository.startRemoteSync(currentUserId, viewModelScope) { err ->
            _statusMessage.value = err
        }
    }

    fun selectWeekOffset(deltaWeeks: Int) {
        val nextSat = PlannerDateUtils.shiftWeek(_selectedWeekStart.value, deltaWeeks)
        _selectedWeekStart.value = nextSat
        _aiFeedbackState.value = UiState.Idle
        val today = PlannerDateUtils.todayDhaka()
        _selectedDate.value = if (PlannerDateUtils.saturdayOfWeek(today) == nextSat) today else nextSat
    }

    fun selectDate(dateStr: String) {
        val sat = PlannerDateUtils.saturdayOfWeek(dateStr)
        _selectedWeekStart.value = sat
        _selectedDate.value = dateStr
    }

    // =========================================================================
    // METHOD 1 & 2: CAMERA CAPTURE + GALLERY/PDF UPLOAD PIPELINE
    // =========================================================================

    fun startNewCameraJob(): ImportJob {
        val now = System.currentTimeMillis()
        val job = ImportJob(
            id = newJobId(),
            userId = currentUserId,
            sourceType = ImportSourceType.CAMERA_CAPTURE,
            state = ImportJobState.CAPTURING,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        _activeImportJob.value = job
        viewModelScope.launch { plannerRepository.saveImportJob(job) }
        return job
    }

    fun startNewGalleryJob(sourceType: ImportSourceType = ImportSourceType.GALLERY_IMAGE): ImportJob {
        val now = System.currentTimeMillis()
        val job = ImportJob(
            id = newJobId(),
            userId = currentUserId,
            sourceType = sourceType,
            state = ImportJobState.CREATED,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        _activeImportJob.value = job
        viewModelScope.launch { plannerRepository.saveImportJob(job) }
        return job
    }

    fun resumeImportJob(job: ImportJob) {
        _activeImportJob.value = job
    }

    fun createCameraTempFile(): File {
        val job = _activeImportJob.value ?: startNewCameraJob()
        return fileStorage.createCameraOutputFile(job.id)
    }

    fun attachCameraPhotoFile(file: File) {
        val job = _activeImportJob.value ?: startNewCameraJob()
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = fileStorage.normalizeCapturedPhoto(job.id, file, job.pages.size)) {
                is FileIngestionResult.Success -> {
                    val updated = job.copy(
                        state = ImportJobState.PREPROCESSING,
                        pages = job.pages + res.pages,
                        errorMessage = null,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    _activeImportJob.value = updated
                    plannerRepository.saveImportJob(updated)
                }
                is FileIngestionResult.Failure -> {
                    _statusMessage.value = res.userMessage
                }
            }
            _isBusy.value = false
        }
    }

    fun rotatePage(page: ImportSourcePage) {
        val job = _activeImportJob.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val rotated = fileStorage.rotateSavedPageClockwise(page)
            if (rotated != null) {
                val updated = job.copy(
                    pages = job.pages.map { if (it.id == page.id) rotated else it },
                    updatedAtMillis = System.currentTimeMillis()
                )
                _activeImportJob.value = updated
                plannerRepository.saveImportJob(updated)
            }
            _isBusy.value = false
        }
    }

    fun removePage(page: ImportSourcePage) {
        val job = _activeImportJob.value ?: return
        viewModelScope.launch {
            fileStorage.deletePageFile(page.localFilePath)
            val remaining = job.pages.filterNot { it.id == page.id }
                .mapIndexed { idx, p -> p.copy(pageIndex = idx) }
            val updated = job.copy(pages = remaining, updatedAtMillis = System.currentTimeMillis())
            _activeImportJob.value = updated
            plannerRepository.saveImportJob(updated)
        }
    }

    fun ingestGalleryUris(uris: List<Uri>, isScreenshot: Boolean = false) {
        val job = _activeImportJob.value ?: startNewGalleryJob(
            if (isScreenshot) ImportSourceType.GALLERY_SCREENSHOT else ImportSourceType.GALLERY_IMAGE
        )
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = fileStorage.ingestImageUris(job.id, uris, job.pages.size, isScreenshot)) {
                is FileIngestionResult.Success -> {
                    val updated = job.copy(
                        sourceType = if (isScreenshot) ImportSourceType.GALLERY_SCREENSHOT else ImportSourceType.GALLERY_IMAGE,
                        state = ImportJobState.PREPROCESSING,
                        pages = job.pages + res.pages,
                        errorMessage = null,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    _activeImportJob.value = updated
                    plannerRepository.saveImportJob(updated)
                }
                is FileIngestionResult.Failure -> _statusMessage.value = res.userMessage
            }
            _isBusy.value = false
        }
    }

    fun ingestDocumentUri(uri: Uri, onTextReadyForReview: () -> Unit) {
        val job = _activeImportJob.value ?: startNewGalleryJob(ImportSourceType.PDF_DOCUMENT)
        viewModelScope.launch {
            _isBusy.value = true
            when (val res = fileStorage.ingestDocumentUri(job.id, uri, job.pages.size)) {
                is FileIngestionResult.Success -> {
                    if (res.extractedPlainText != null) {
                        val textJob = job.copy(
                            sourceType = ImportSourceType.TEXT_NOTE,
                            state = ImportJobState.EXTRACTING,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                        _activeImportJob.value = textJob
                        val processed = importProcessor.processTextJob(
                            job = textJob,
                            rawText = res.extractedPlainText,
                            sourceNoteId = null,
                            existingSubjects = uiState.value.subjects,
                            weekStartDate = _selectedWeekStart.value
                        )
                        _activeImportJob.value = processed
                        if (processed.state == ImportJobState.NEEDS_REVIEW || processed.state == ImportJobState.OFFLINE_WAITING) {
                            onTextReadyForReview()
                        } else if (processed.errorMessage != null) {
                            _statusMessage.value = processed.errorMessage
                        }
                    } else {
                        val updated = job.copy(
                            sourceType = ImportSourceType.PDF_DOCUMENT,
                            state = ImportJobState.PREPROCESSING,
                            pages = job.pages + res.pages,
                            errorMessage = null,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                        _activeImportJob.value = updated
                        plannerRepository.saveImportJob(updated)
                    }
                }
                is FileIngestionResult.Failure -> _statusMessage.value = res.userMessage
            }
            _isBusy.value = false
        }
    }

    fun processActiveImageJob(onReadyForReview: () -> Unit) {
        val job = _activeImportJob.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val resultJob = importProcessor.processImagePagesJob(
                job = job,
                existingSubjects = uiState.value.subjects,
                weekStartDate = _selectedWeekStart.value
            )
            _activeImportJob.value = resultJob
            _isBusy.value = false
            if (resultJob.state == ImportJobState.NEEDS_REVIEW) {
                onReadyForReview()
            } else if (resultJob.errorMessage != null) {
                _statusMessage.value = resultJob.errorMessage
            }
        }
    }

    // =========================================================================
    // METHOD 3: GOOGLE KEEP-STYLE WRITE PLAN + CONVERT
    // =========================================================================

    fun openNewNote() {
        noteAutosaveJob?.cancel()
        _activeNote.value = newBlankNote()
        _noteSaveIndicator.value = "New note"
    }

    fun openExistingNote(note: PlannerNote) {
        noteAutosaveJob?.cancel()
        _activeNote.value = note
        _noteSaveIndicator.value = "Saved locally"
    }

    fun updateActiveNoteDraft(updated: PlannerNote, immediateSync: Boolean = false) {
        val stamped = updated.copy(
            targetWeekStartDate = updated.targetWeekStartDate ?: _selectedWeekStart.value,
            lastEditedAtMillis = System.currentTimeMillis()
        )
        _activeNote.value = stamped
        _noteSaveIndicator.value = "Saving..."
        noteAutosaveJob?.cancel()
        noteAutosaveJob = viewModelScope.launch {
            if (!immediateSync) delay(350L)
            val saved = plannerRepository.saveNoteLocalAutosave(stamped, syncToCloud = immediateSync)
            if (_activeNote.value.id.isBlank() || _activeNote.value.id == saved.id) {
                _activeNote.value = saved
            }
            _noteSaveIndicator.value = if (immediateSync) "Synced" else "Saved locally"
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            plannerRepository.deleteNote(currentUserId, noteId)
            if (_activeNote.value.id == noteId) {
                openNewNote()
            }
        }
    }

    fun convertActiveNoteToWeeklyPlan(onReadyForReview: () -> Unit) {
        val current = _activeNote.value
        val plain = current.toPlainTextForConversion()
        if (plain.isBlank()) {
            _statusMessage.value = "Write some tasks or checklist items before converting."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            // Preserve the note intact immediately before conversion
            val savedNote = plannerRepository.saveNoteLocalAutosave(current, syncToCloud = true)
            _activeNote.value = savedNote
            val job = ImportJob(
                id = newJobId(),
                userId = currentUserId,
                sourceType = ImportSourceType.TEXT_NOTE,
                state = ImportJobState.EXTRACTING,
                createdAtMillis = System.currentTimeMillis(),
                updatedAtMillis = System.currentTimeMillis()
            )
            val processed = importProcessor.processTextJob(
                job = job,
                rawText = plain,
                sourceNoteId = savedNote.id,
                existingSubjects = uiState.value.subjects,
                weekStartDate = savedNote.targetWeekStartDate ?: _selectedWeekStart.value
            )
            _activeImportJob.value = processed
            _isBusy.value = false
            if (processed.state == ImportJobState.NEEDS_REVIEW || processed.state == ImportJobState.OFFLINE_WAITING) {
                onReadyForReview()
            } else if (processed.errorMessage != null) {
                _statusMessage.value = processed.errorMessage
            }
        }
    }

    // =========================================================================
    // DRAFT REVIEW & CONFIRMATION
    // =========================================================================

    fun updateDraftTitle(newTitle: String) {
        val job = _activeImportJob.value ?: return
        val draft = job.draft ?: return
        _activeImportJob.value = job.copy(draft = draft.copy(suggestedTitle = newTitle))
    }

    fun updateDraftActivity(tempId: String, transform: (ExtractedActivityDraft) -> ExtractedActivityDraft) {
        val job = _activeImportJob.value ?: return
        val draft = job.draft ?: return
        val updatedList = draft.activities.map { if (it.tempId == tempId) transform(it) else it }
        _activeImportJob.value = job.copy(draft = draft.copy(activities = updatedList))
    }

    fun addBlankDraftActivity() {
        val job = _activeImportJob.value ?: return
        val draft = job.draft ?: ExtractedPlanDraft(
            jobId = job.id,
            sourceType = job.sourceType,
            weekStartDate = _selectedWeekStart.value,
            weekEndDate = PlannerDateUtils.fridayOfWeek(_selectedWeekStart.value)
        )
        val newItem = ExtractedActivityDraft(
            tempId = "draft_${UUID.randomUUID().toString().take(8)}",
            title = "",
            subjectRaw = uiState.value.subjects.firstOrNull()?.name ?: "Physics 1st Paper",
            matchedSubjectId = uiState.value.subjects.firstOrNull()?.id,
            matchedSubjectName = uiState.value.subjects.firstOrNull()?.name ?: "Physics 1st Paper",
            plannedDate = _selectedWeekStart.value,
            estimatedDurationMinutes = 45
        )
        _activeImportJob.value = job.copy(
            state = ImportJobState.NEEDS_REVIEW,
            draft = draft.copy(activities = draft.activities + newItem)
        )
    }

    fun removeDraftActivity(tempId: String) {
        val job = _activeImportJob.value ?: return
        val draft = job.draft ?: return
        _activeImportJob.value = job.copy(
            draft = draft.copy(activities = draft.activities.filterNot { it.tempId == tempId })
        )
    }

    fun confirmActiveDraft(publishImmediately: Boolean, onConfirmed: () -> Unit) {
        val job = _activeImportJob.value ?: return
        val draft = job.draft ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = plannerRepository.confirmDraftIntoWeeklyPlan(
                userId = currentUserId,
                draft = draft,
                publishImmediately = publishImmediately
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { plan ->
                    _selectedWeekStart.value = plan.weekStartDate
                    _activeImportJob.value = null
                    _statusMessage.value = if (publishImmediately) {
                        "Weekly plan published (${plan.weekStartDate} – ${plan.weekEndDate})."
                    } else {
                        "Weekly plan saved as draft."
                    }
                    if (publishImmediately) {
                        _activeScene.value = NovaScenePayload(
                            sceneType = NovaSceneType.MOTIVATION,
                            expression = NovaExpression.PROUD,
                            headline = "Plan Locked In.",
                            message = "${plan.title} is live from Saturday to Friday. Now prove you can execute every block honestly.",
                            metricTag = PlannerDateUtils.formatWeekRangeLabel(plan.weekStartDate)
                        )
                    }
                    onConfirmed()
                },
                onFailure = { err ->
                    _statusMessage.value = err.localizedMessage ?: "Review items before confirming."
                }
            )
        }
    }

    fun discardActiveImportJob() {
        val job = _activeImportJob.value ?: return
        _activeImportJob.value = null
        viewModelScope.launch { plannerRepository.discardImportJob(job.id) }
    }

    // =========================================================================
    // WEEKLY PLAN, DAILY ACTIVITIES, EVALUATION & ADAPTIVE SCHEDULING
    // =========================================================================

    fun ensureAndSaveManualActivity(
        plannedDate: String,
        title: String,
        subject: Subject?,
        customSubjectName: String,
        chapterOrTopic: String,
        activityType: ActivityType,
        priority: ActivityPriority,
        estimatedMinutes: Int,
        preferredTimeSlot: String?,
        existingActivity: AcademicActivity? = null
    ) {
        viewModelScope.launch {
            val weekSat = PlannerDateUtils.saturdayOfWeek(plannedDate)
            val weekFri = PlannerDateUtils.fridayOfWeek(weekSat)
            val plan = uiState.value.allPlans
                .firstOrNull { it.weekStartDate == weekSat && it.status != WeeklyPlanStatus.ARCHIVED }
                ?: plannerRepository.saveWeeklyPlan(
                    WeeklyPlan(
                        id = "",
                        userId = currentUserId,
                        weekStartDate = weekSat,
                        weekEndDate = weekFri,
                        title = "Week of ${PlannerDateUtils.formatWeekRangeLabel(weekSat)}",
                        sourceInputMethod = PlannerInputMethod.KEEP_STYLE_WRITE_PLAN,
                        status = WeeklyPlanStatus.ACTIVE
                    )
                ).getOrNull()

            if (plan == null) {
                _statusMessage.value = "Could not create weekly plan container."
                return@launch
            }

            val dayOrderNext = (uiState.value.weekActivities.maxOfOrNull { it.sortOrder } ?: 0) + 1
            val subjectName = subject?.name ?: customSubjectName.trim().ifBlank { "General Study" }
            val activity = (existingActivity ?: AcademicActivity(
                id = "",
                userId = currentUserId,
                weeklyPlanId = plan.id,
                plannedDate = plannedDate,
                dayOfWeek = PlannerDateUtils.dayOfWeekForDate(plannedDate) ?: StudyDayOfWeek.SATURDAY,
                subjectName = subjectName,
                title = title,
                sortOrder = dayOrderNext
            )).copy(
                plannedDate = plannedDate,
                dayOfWeek = PlannerDateUtils.dayOfWeekForDate(plannedDate) ?: StudyDayOfWeek.SATURDAY,
                subjectId = subject?.id,
                subjectName = subjectName,
                chapterOrTopic = chapterOrTopic.trim(),
                title = title.trim(),
                activityType = activityType,
                priority = priority,
                estimatedDurationMinutes = estimatedMinutes.coerceIn(5, 720),
                preferredTimeSlot = preferredTimeSlot?.trim()?.takeIf { it.isNotEmpty() }
            )

            plannerRepository.saveActivity(activity).fold(
                onSuccess = { _statusMessage.value = "Activity saved." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Invalid activity." }
            )
        }
    }

    fun updateActivityStatus(
        activity: AcademicActivity,
        newStatus: ActivityStatus,
        actualMinutes: Int? = activity.actualDurationMinutes
    ) {
        if (PlannerDateUtils.isFutureExecutionLocked(activity.plannedDate, PlannerDateUtils.todayDhaka()) &&
            newStatus == ActivityStatus.COMPLETED
        ) {
            _statusMessage.value = "Future day activities cannot be completed until ${PlannerDateUtils.formatDisplayDate(activity.plannedDate)}."
            return
        }
        viewModelScope.launch {
            plannerRepository.saveActivity(
                activity.copy(
                    status = newStatus,
                    actualDurationMinutes = actualMinutes
                )
            )
            // Celebrate Friday completion milestone
            val todayActs = uiState.value.weekActivities.filter { it.plannedDate == activity.plannedDate }
            if (activity.dayOfWeek == StudyDayOfWeek.FRIDAY_EXAM &&
                newStatus == ActivityStatus.COMPLETED &&
                todayActs.all { it.id == activity.id || it.status == ActivityStatus.COMPLETED }
            ) {
                _activeScene.value = NovaScenePayload(
                    sceneType = NovaSceneType.FRIDAY_EXAM,
                    expression = NovaExpression.VICTORY,
                    headline = "Friday Exam Day Completed!",
                    message = "You finished Friday's examination prep and review milestones for this week.",
                    metricTag = "Week ${PlannerDateUtils.formatWeekRangeLabel(uiState.value.selectedWeekStart)}"
                )
            }
        }
    }

    fun moveActivityOrder(dayDate: String, activityId: String, direction: Int) {
        val dayActs = uiState.value.weekActivities
            .filter { it.plannedDate == dayDate }
            .sortedBy { it.sortOrder }
        val idx = dayActs.indexOfFirst { it.id == activityId }
        val targetIdx = idx + direction
        if (idx < 0 || targetIdx !in dayActs.indices) return
        viewModelScope.launch {
            plannerRepository.swapActivityOrder(currentUserId, dayActs[idx], dayActs[targetIdx])
        }
    }

    fun deleteActivity(activityId: String) {
        viewModelScope.launch { plannerRepository.deleteActivity(currentUserId, activityId) }
    }

    fun publishPlan(plan: WeeklyPlan) {
        viewModelScope.launch {
            val eval = uiState.value.evaluation
            plannerRepository.saveWeeklyPlan(
                plan = plan.copy(
                    status = WeeklyPlanStatus.ACTIVE,
                    evaluationScore = eval?.scorePercent,
                    evaluationVerdict = eval?.verdict
                ),
                revisionReason = "Published active week"
            ).onSuccess {
                _statusMessage.value = "Weekly plan is now Active."
            }
        }
    }

    fun evaluateActivePlanWithAi() {
        val state = uiState.value
        val plan = state.activePlan ?: return
        val deterministic = state.evaluation ?: return
        viewModelScope.launch {
            _aiFeedbackState.value = UiState.Loading
            val ctx = NovaContextBuilder.buildPlanEvaluationContext(
                plan = plan,
                activities = state.weekActivities,
                deterministicEval = deterministic,
                profile = state.profile,
                schedule = state.scheduleProfile,
                scheduleBlocks = state.scheduleBlocks,
                preferences = state.preferences,
                subjects = state.subjects,
                memories = state.memories,
                records = state.records
            )
            val result = aiGateway.evaluateWeeklyPlan(plan, ctx, deterministic)
            result.fold(
                onSuccess = { feedback ->
                    _aiFeedbackState.value = UiState.Success(feedback)
                    plannerRepository.saveWeeklyPlan(
                        plan.copy(
                            evaluationScore = deterministic.scorePercent,
                            evaluationVerdict = deterministic.verdict,
                            evaluationSummary = feedback.summary
                        )
                    )
                },
                onFailure = { err ->
                    _aiFeedbackState.value = UiState.Error(err.localizedMessage ?: "AI evaluation unavailable.")
                }
            )
        }
    }

    fun acceptAdaptiveProposal(proposal: AdaptiveProposal) {
        val plan = uiState.value.activePlan ?: return
        viewModelScope.launch {
            plannerRepository.applyAdaptiveProposal(currentUserId, plan, proposal).fold(
                onSuccess = {
                    _dismissedProposalIds.value = _dismissedProposalIds.value + proposal.id
                    _statusMessage.value = "Schedule adjusted: ${proposal.title}"
                },
                onFailure = { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not apply schedule adjustment."
                }
            )
        }
    }

    fun dismissAdaptiveProposal(proposalId: String) {
        _dismissedProposalIds.value = _dismissedProposalIds.value + proposalId
    }

    fun saveScheduleBlock(
        id: String,
        title: String,
        blockType: ScheduleBlockType,
        startTime24: String,
        endTime24: String,
        daysOfWeek: List<StudyDayOfWeek>
    ) {
        viewModelScope.launch {
            val block = ScheduleBlock(
                id = id,
                userId = currentUserId,
                title = title.trim(),
                blockType = blockType,
                startTime24 = startTime24.trim(),
                endTime24 = endTime24.trim(),
                daysOfWeek = daysOfWeek,
                isConfirmedByUser = true
            )
            plannerRepository.saveScheduleBlock(block).fold(
                onSuccess = { _statusMessage.value = "Schedule block saved." },
                onFailure = { err -> _statusMessage.value = err.localizedMessage ?: "Invalid schedule block." }
            )
        }
    }

    fun deleteScheduleBlock(blockId: String) {
        viewModelScope.launch { plannerRepository.deleteScheduleBlock(currentUserId, blockId) }
    }

    fun retryCloudSync() {
        viewModelScope.launch {
            plannerRepository.retryPendingSync(currentUserId).fold(
                onSuccess = { count ->
                    _statusMessage.value = if (count > 0) "Synced $count planner item(s)." else "Planner synced."
                },
                onFailure = { err ->
                    _statusMessage.value = "Sync failed: ${err.localizedMessage ?: "Offline"}"
                }
            )
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissScene() {
        _activeScene.value = null
    }

    override fun onCleared() {
        super.onCleared()
        plannerRepository.stopRemoteSync()
    }

    private fun buildDayPlans(
        weekStart: String,
        today: String,
        activities: List<AcademicActivity>,
        evaluation: PlanEvaluation?,
        scheduleBlocks: List<ScheduleBlock>,
        scheduleProfile: ScheduleProfile?
    ): List<DayPlan> {
        val sevenDays = PlannerDateUtils.sevenDaysOfWeek(weekStart)
        val breakdownMap = evaluation?.dailyBreakdowns?.associateBy { it.plannedDate }.orEmpty()
        val confirmedBlocks = scheduleBlocks.filter { it.isConfirmedByUser }

        return sevenDays.map { (studyDay, dateStr) ->
            val dayActs = activities.filter { it.plannedDate == dateStr && it.status != ActivityStatus.CANCELLED }
            val isFuture = PlannerDateUtils.isFutureExecutionLocked(dateStr, today)
            val isPast = PlannerDateUtils.isPastDate(dateStr, today)
            val isToday = dateStr == today
            val isFriday = studyDay == StudyDayOfWeek.FRIDAY_EXAM

            val completedCount = dayActs.count { it.status == ActivityStatus.COMPLETED }
            val partialCount = dayActs.count { it.status == ActivityStatus.PARTIALLY_COMPLETED }

            val status = when {
                isFuture -> DayPlanStatus.LOCKED
                isFriday && (dayActs.isEmpty() || completedCount < dayActs.size) -> DayPlanStatus.FRIDAY_EXAM
                isToday -> DayPlanStatus.CURRENT
                dayActs.isNotEmpty() && completedCount == dayActs.size -> DayPlanStatus.COMPLETED
                completedCount > 0 || partialCount > 0 -> DayPlanStatus.PARTIALLY_COMPLETED
                isPast && dayActs.isNotEmpty() -> DayPlanStatus.MISSED
                else -> DayPlanStatus.UPCOMING
            }

            val fallbackBlocked = PlanCapacityEngine.computeDailyBlockedMinutes(studyDay, confirmedBlocks, scheduleProfile)
            val capacityMin = breakdownMap[dateStr]?.usableStudyMinutes
                ?: (24 * 60 - fallbackBlocked - 90).coerceAtLeast(60)

            DayPlan(
                plannedDate = dateStr,
                dayOfWeek = studyDay,
                isFridayExam = isFriday,
                status = status,
                isExecutionLocked = isFuture,
                activities = dayActs,
                totalEstimatedMinutes = dayActs.sumOf { it.estimatedDurationMinutes },
                completedEstimatedMinutes = dayActs.filter { it.status == ActivityStatus.COMPLETED }
                    .sumOf { it.estimatedDurationMinutes },
                actualLoggedMinutes = dayActs.sumOf { it.actualDurationMinutes ?: 0 },
                availableCapacityMinutes = capacityMin
            )
        }
    }

    private fun newBlankNote() = PlannerNote(
        id = "",
        userId = currentUserId,
        targetWeekStartDate = _selectedWeekStart.value,
        lastEditedAtMillis = System.currentTimeMillis()
    )

    private fun newJobId(): String = "job_${UUID.randomUUID().toString().replace("-", "").take(10)}"

    private data class PlannerRepoBundle(
        val plans: List<WeeklyPlan>,
        val activities: List<AcademicActivity>,
        val notes: List<PlannerNote>,
        val blocks: List<ScheduleBlock>,
        val jobs: List<ImportJob>
    )

    private data class AcademicBundle(
        val profile: AcademicProfile?,
        val schedule: ScheduleProfile?,
        val prefs: UserPreferences?,
        val subjects: List<Subject>,
        val memories: List<PersonalMemory>,
        val records: List<AcademicRecord>
    )
}
