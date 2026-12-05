package com.example.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NovaAiService
import com.example.core.common.UiState
import com.example.data.local.NovaPreferencesStore
import com.example.data.repository.AcademicRepository
import com.example.data.repository.PlannerRepository
import com.example.data.repository.SyncSummary
import com.example.domain.model.AcademicActivity
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.ActivityStatus
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.MemorySourceType
import com.example.domain.model.NovaContextualState
import com.example.domain.model.NovaExpression
import com.example.domain.model.NovaScenePayload
import com.example.domain.model.NovaSceneType
import com.example.domain.model.PersonalMemory
import com.example.domain.model.ProfileCritiqueResult
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SuggestedMemoryCandidate
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeeklyPlan
import com.example.domain.model.WeeklyPlanStatus
import com.example.domain.planner.PlannerDateUtils
import com.example.domain.validation.DomainValidators
import com.example.domain.validation.ProfileCompleteness
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiData(
    val profile: AcademicProfile? = null,
    val schedule: ScheduleProfile? = null,
    val preferences: UserPreferences? = null,
    val subjects: List<Subject> = emptyList(),
    val memories: List<PersonalMemory> = emptyList(),
    val records: List<AcademicRecord> = emptyList(),
    val syncSummary: SyncSummary = SyncSummary(),
    val completeness: ProfileCompleteness = ProfileCompleteness(0, 0, 6, emptyList()),
    val activeWeeklyPlan: WeeklyPlan? = null,
    val todayActivities: List<AcademicActivity> = emptyList(),
    val weekActivitiesCount: Int = 0,
    val weekCompletedCount: Int = 0,
    val todayDhaka: String = PlannerDateUtils.todayDhaka(),
    val contextualNova: NovaContextualState = NovaContextualState(
        expression = NovaExpression.IDLE,
        headline = "Ready when you are.",
        message = "Let's inspect your academic vault."
    )
)

class HomeViewModel(
    private val repository: AcademicRepository,
    private val aiService: NovaAiService,
    private val preferencesStore: NovaPreferencesStore,
    private val currentUserId: String,
    private val plannerRepository: PlannerRepository? = null
) : ViewModel() {

    private val _critiqueState = MutableStateFlow<UiState<ProfileCritiqueResult>>(UiState.Idle)
    val critiqueState: StateFlow<UiState<ProfileCritiqueResult>> = _critiqueState.asStateFlow()

    private val _activeFullScreenScene = MutableStateFlow<NovaScenePayload?>(null)
    val activeFullScreenScene: StateFlow<NovaScenePayload?> = _activeFullScreenScene.asStateFlow()

    private val _tapCount = MutableStateFlow(0)
    val tapCount: StateFlow<Int> = _tapCount.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val plannerSummaryFlow = combine(
        plannerRepository?.observeWeeklyPlans(currentUserId) ?: flowOf(emptyList()),
        plannerRepository?.observeAllActivities(currentUserId) ?: flowOf(emptyList())
    ) { plans, activities ->
        plans to activities
    }

    val uiData: StateFlow<HomeUiData> = combine(
        repository.observeAcademicProfile(currentUserId),
        repository.observeScheduleProfile(currentUserId),
        repository.observeUserPreferences(currentUserId),
        repository.observeSubjects(currentUserId),
        repository.observeMemories(currentUserId),
        repository.observeAcademicRecords(currentUserId),
        repository.observeSyncSummary(currentUserId),
        _tapCount,
        plannerSummaryFlow
    ) { values ->
        val profile = values[0] as AcademicProfile?
        val schedule = values[1] as ScheduleProfile?
        val prefs = values[2] as UserPreferences?
        @Suppress("UNCHECKED_CAST")
        val subjects = values[3] as List<Subject>
        @Suppress("UNCHECKED_CAST")
        val memories = values[4] as List<PersonalMemory>
        @Suppress("UNCHECKED_CAST")
        val records = values[5] as List<AcademicRecord>
        val syncSummary = values[6] as SyncSummary
        val taps = values[7] as Int
        @Suppress("UNCHECKED_CAST")
        val plannerPair = values[8] as Pair<List<WeeklyPlan>, List<AcademicActivity>>

        val today = PlannerDateUtils.todayDhaka()
        val weekStart = PlannerDateUtils.saturdayOfWeek(today)
        val activePlan = plannerPair.first
            .filter { it.weekStartDate == weekStart && it.status != WeeklyPlanStatus.ARCHIVED }
            .maxByOrNull { it.updatedAtMillis }
        val weekActivities = if (activePlan != null) {
            plannerPair.second.filter { it.weeklyPlanId == activePlan.id && it.status != ActivityStatus.CANCELLED }
        } else {
            val weekDates = PlannerDateUtils.sevenDaysOfWeek(weekStart).map { it.second }.toSet()
            plannerPair.second.filter { it.plannedDate in weekDates && it.status != ActivityStatus.CANCELLED }
        }
        val todayActs = weekActivities
            .filter { it.plannedDate == today }
            .sortedBy { it.sortOrder }

        val completeness = DomainValidators.computeProfileCompleteness(
            profile = profile,
            schedule = schedule,
            subjects = subjects,
            memories = memories,
            records = records
        )
        val contextual = buildContextualNova(
            profile = profile,
            schedule = schedule,
            subjects = subjects,
            memories = memories,
            records = records,
            completeness = completeness,
            activePlan = activePlan,
            todayActivities = todayActs,
            todayDhaka = today,
            taps = taps
        )

        HomeUiData(
            profile = profile,
            schedule = schedule,
            preferences = prefs,
            subjects = subjects,
            memories = memories,
            records = records,
            syncSummary = syncSummary,
            completeness = completeness,
            activeWeeklyPlan = activePlan,
            todayActivities = todayActs,
            weekActivitiesCount = weekActivities.size,
            weekCompletedCount = weekActivities.count { it.status == ActivityStatus.COMPLETED },
            todayDhaka = today,
            contextualNova = contextual
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeUiData()
    )

    init {
        repository.startRemoteSync(currentUserId, viewModelScope)
        checkWelcomeSceneCooldown()
    }

    private fun checkWelcomeSceneCooldown() {
        viewModelScope.launch {
            val profile = uiData.value.profile
            if (profile?.onboardingCompleted == true && preferencesStore.shouldShowWelcomeScene()) {
                _activeFullScreenScene.value = NovaScenePayload(
                    sceneType = NovaSceneType.WELCOME,
                    expression = NovaExpression.WELCOME_BACK,
                    headline = "Welcome back, ${profile.displayName}.",
                    message = "Your ${profile.academicLevel} ${profile.examYear} target won't achieve itself. Review your Know Me profile or upload past exam results so I know your real baseline.",
                    metricTag = "${profile.academicLevel} ${profile.academicGroup} • ${profile.educationBoard}"
                )
                preferencesStore.markWelcomeSceneShown()
            }
        }
    }

    fun onTapNova() {
        _tapCount.value += 1
    }

    fun openDemoFullScreenScene(sceneType: NovaSceneType = NovaSceneType.MOTIVATION) {
        val data = uiData.value
        val name = data.profile?.displayName?.ifBlank { "Student" } ?: "Student"
        _activeFullScreenScene.value = when (sceneType) {
            NovaSceneType.WELCOME -> NovaScenePayload(
                sceneType = NovaSceneType.WELCOME,
                headline = "Back on deck, $name.",
                message = "Profile completeness is ${data.completeness.percent}%. Keep every subject and exam score honest.",
                metricTag = "${data.subjects.size} Subjects • ${data.records.size} Exam Records"
            )
            NovaSceneType.MOTIVATION -> NovaScenePayload(
                sceneType = NovaSceneType.MOTIVATION,
                headline = "Stop negotiating with your goals, $name.",
                message = "Your daily target is ${data.schedule?.dailyAvailableHours ?: 5.0} hours. Every missing exam record or incomplete syllabus chapter hides a gap.",
                metricTag = "HSC ${data.profile?.examYear ?: 2027}"
            )
            NovaSceneType.DISAPPOINTMENT -> NovaScenePayload(
                sceneType = NovaSceneType.DISAPPOINTMENT,
                headline = "Unverified gaps detected.",
                message = if (data.records.isEmpty()) {
                    "You still haven't logged a single past examination result. Without real marks, any study plan is guesswork."
                } else {
                    "Review your lowest scoring topics before assuming your syllabus is under control."
                },
                metricTag = "Accountability Mode: ${data.preferences?.accountabilityMode?.label ?: "Strict"}"
            )
            NovaSceneType.ACHIEVEMENT -> NovaScenePayload(
                sceneType = NovaSceneType.ACHIEVEMENT,
                headline = "Solid foundation built.",
                message = "Your academic vault is ${data.completeness.percent}% complete with ${data.memories.count { it.confirmedByUser }} confirmed Know Me facts.",
                metricTag = "${data.completeness.percent}% Vault Complete"
            )
            else -> NovaScenePayload(
                sceneType = sceneType,
                headline = sceneType.titleEn,
                message = "Full integration for this milestone activates in the upcoming module.",
                metricTag = "HSC ${data.profile?.examYear ?: 2027}"
            )
        }
    }

    fun dismissFullScreenScene() {
        _activeFullScreenScene.value = null
    }

    fun requestProfileCritique(forceRefresh: Boolean = true) {
        val data = uiData.value
        viewModelScope.launch {
            _critiqueState.value = UiState.Loading
            val result = aiService.evaluateAcademicProfile(
                uid = currentUserId,
                profile = data.profile,
                schedule = data.schedule,
                preferences = data.preferences,
                subjects = data.subjects,
                memories = data.memories,
                records = data.records,
                forceRefresh = forceRefresh
            )
            _critiqueState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to get NOVA critique.") }
            )
        }
    }

    fun saveSuggestedMemoryAsUnconfirmedOrConfirmed(
        candidate: SuggestedMemoryCandidate,
        confirmedByUser: Boolean
    ) {
        viewModelScope.launch {
            repository.saveMemory(
                PersonalMemory(
                    id = "",
                    userId = currentUserId,
                    category = candidate.category,
                    title = candidate.title,
                    value = candidate.value,
                    sourceType = MemorySourceType.AI_INFERRED,
                    sourceReference = "NOVA Profile Critique",
                    confidence = candidate.confidence,
                    confirmedByUser = confirmedByUser
                )
            )
        }
    }

    fun toggleTodayActivityCompleted(activity: AcademicActivity) {
        val repo = plannerRepository ?: return
        viewModelScope.launch {
            val nextStatus = if (activity.status == ActivityStatus.COMPLETED) {
                ActivityStatus.PENDING
            } else {
                ActivityStatus.COMPLETED
            }
            repo.saveActivity(activity.copy(status = nextStatus))
        }
    }

    fun retryCloudSync() {
        viewModelScope.launch {
            val res = repository.retryPendingSync(currentUserId)
            val plannerCount = plannerRepository?.retryPendingSync(currentUserId)?.getOrNull() ?: 0
            _syncMessage.value = res.fold(
                onSuccess = { count ->
                    val total = count + plannerCount
                    if (total > 0) "Synced $total pending item(s) to cloud." else "All local records are up to date."
                },
                onFailure = { e -> "Sync failed: ${e.localizedMessage ?: "Offline"}" }
            )
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    private fun buildContextualNova(
        profile: AcademicProfile?,
        schedule: ScheduleProfile?,
        subjects: List<Subject>,
        memories: List<PersonalMemory>,
        records: List<AcademicRecord>,
        completeness: ProfileCompleteness,
        activePlan: WeeklyPlan?,
        todayActivities: List<AcademicActivity>,
        todayDhaka: String,
        taps: Int
    ): NovaContextualState {
        val name = profile?.displayName?.ifBlank { "Student" } ?: "Student"
        if (taps > 0) {
            val reactions = listOf(
                NovaContextualState(
                    NovaExpression.SARCASTIC,
                    "Tapping me won't finish Physics.",
                    "Go log a real exam score or finish today's planned study blocks."
                ),
                NovaContextualState(
                    NovaExpression.SIDE_EYE,
                    "Still procrastinating, $name?",
                    "You set ${schedule?.dailyAvailableHours ?: 5.0} hrs/day as your target. Make sure your syllabus reflects it."
                ),
                NovaContextualState(
                    NovaExpression.MOTIVATING,
                    "Precision beats panic.",
                    "HSC ${profile?.examYear ?: 2027} rewards daily consistency, not last-night cramming."
                ),
                NovaContextualState(
                    NovaExpression.DANCING,
                    "Okay, quick vibe check complete.",
                    "Now lock back in. Keep your Know Me profile and study log 100% honest."
                )
            )
            return reactions[(taps - 1) % reactions.size]
        }

        val isFridayExam = PlannerDateUtils.dayOfWeekForDate(todayDhaka) == StudyDayOfWeek.FRIDAY_EXAM
        val pendingToday = todayActivities.count { it.status != ActivityStatus.COMPLETED }
        val unconfirmedCount = memories.count { !it.confirmedByUser && it.active }
        return when {
            isFridayExam && activePlan != null -> NovaContextualState(
                NovaExpression.WEEKLY_REVIEW,
                "Friday Weekly Exam Day, $name",
                if (pendingToday > 0) "$pendingToday exam/review block(s) left today. Test yourself honestly."
                else "Weekly assessment blocks checked off—stay sharp for tomorrow's new Saturday cycle."
            )
            todayActivities.isNotEmpty() && pendingToday > 0 -> NovaContextualState(
                NovaExpression.STUDYING,
                "$pendingToday task(s) scheduled today",
                "${activePlan?.title ?: "This week's plan"} is active. Work through your planned blocks one by one."
            )
            todayActivities.isNotEmpty() && pendingToday == 0 -> NovaContextualState(
                NovaExpression.PROUD,
                "Today's blocks complete!",
                "All ${todayActivities.size} planned task(s) finished for $todayDhaka."
            )
            unconfirmedCount > 0 -> NovaContextualState(
                NovaExpression.THINKING,
                "$unconfirmedCount AI suggestion(s) need review",
                "I never treat guesses as facts. Confirm or reject unverified memories in Know Me."
            )
            records.isEmpty() -> NovaContextualState(
                NovaExpression.SUSPICIOUS,
                "Missing exam baseline, $name",
                "Add at least one past exam mark sheet in Academic Records so I know where you actually stand."
            )
            completeness.percent >= 85 -> NovaContextualState(
                NovaExpression.PROUD,
                "Baseline vault is ${completeness.percent}% sharp",
                "${subjects.size} subjects and ${records.size} exam record(s) tracked. Build or run your Sat–Fri plan in Planner."
            )
            else -> NovaContextualState(
                NovaExpression.MOTIVATING,
                "Vault ${completeness.percent}% complete",
                "Finish: ${completeness.missingItems.joinToString(", ")}."
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.stopRemoteSync()
    }
}
