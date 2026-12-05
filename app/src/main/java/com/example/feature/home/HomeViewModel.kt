package com.example.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NovaAiService
import com.example.core.common.UiState
import com.example.data.local.NovaPreferencesStore
import com.example.data.repository.AcademicRepository
import com.example.data.repository.SyncSummary
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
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
import com.example.domain.validation.DomainValidators
import com.example.domain.validation.ProfileCompleteness
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
    private val currentUserId: String
) : ViewModel() {

    private val _critiqueState = MutableStateFlow<UiState<ProfileCritiqueResult>>(UiState.Idle)
    val critiqueState: StateFlow<UiState<ProfileCritiqueResult>> = _critiqueState.asStateFlow()

    private val _activeFullScreenScene = MutableStateFlow<NovaScenePayload?>(null)
    val activeFullScreenScene: StateFlow<NovaScenePayload?> = _activeFullScreenScene.asStateFlow()

    private val _tapCount = MutableStateFlow(0)
    val tapCount: StateFlow<Int> = _tapCount.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    val uiData: StateFlow<HomeUiData> = combine(
        repository.observeAcademicProfile(currentUserId),
        repository.observeScheduleProfile(currentUserId),
        repository.observeUserPreferences(currentUserId),
        repository.observeSubjects(currentUserId),
        repository.observeMemories(currentUserId),
        repository.observeAcademicRecords(currentUserId),
        repository.observeSyncSummary(currentUserId),
        _tapCount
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

        val completeness = DomainValidators.computeProfileCompleteness(
            profile = profile,
            schedule = schedule,
            subjects = subjects,
            memories = memories,
            records = records
        )
        val contextual = buildContextualNova(profile, schedule, subjects, memories, records, completeness, taps)

        HomeUiData(
            profile = profile,
            schedule = schedule,
            preferences = prefs,
            subjects = subjects,
            memories = memories,
            records = records,
            syncSummary = syncSummary,
            completeness = completeness,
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

    fun retryCloudSync() {
        viewModelScope.launch {
            val res = repository.retryPendingSync(currentUserId)
            _syncMessage.value = res.fold(
                onSuccess = { count -> if (count > 0) "Synced $count pending item(s) to cloud." else "All local records are up to date." },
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
        taps: Int
    ): NovaContextualState {
        val name = profile?.displayName?.ifBlank { "Student" } ?: "Student"
        if (taps > 0) {
            val reactions = listOf(
                NovaContextualState(
                    NovaExpression.SARCASTIC,
                    "Tapping me won't finish Physics.",
                    "Go log a real exam score or check your weak chapters in Know Me."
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
                    "Now lock back in. Keep your Know Me profile 100% honest."
                )
            )
            return reactions[(taps - 1) % reactions.size]
        }

        val unconfirmedCount = memories.count { !it.confirmedByUser && it.active }
        return when {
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
                "${subjects.size} subjects and ${records.size} exam record(s) tracked. Tap me or run an AI Profile Critique."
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
