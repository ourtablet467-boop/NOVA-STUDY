package com.example.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.AcademicRepository
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AccountabilityMode
import com.example.domain.model.CommunicationStyle
import com.example.domain.model.LanguageOption
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.domain.model.PersonalMemory
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SubjectDifficulty
import com.example.domain.model.SubjectPresets
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnboardingUiState(
    val currentStep: Int = 0, // 0..5 (6 steps)
    val displayName: String = "",
    val country: String = "Bangladesh",
    val educationBoard: String = "Dhaka",
    val institution: String = "",
    val academicLevel: String = "HSC",
    val academicGroup: String = "Science",
    val examYear: Int = 2027,
    val selectedPresetIds: Set<String> = setOf("phy_1", "phy_2", "chem_1", "chem_2", "math_1", "math_2", "ict"),
    val customSubjectName: String = "",
    val customSubjects: List<String> = emptyList(),
    val mainTarget: String = "GPA 5.00 & Board Scholarship",
    val universityTarget: String = "",
    val targetExamDate: String = "2027-04",
    val collegeHours: String = "8:30 AM - 1:30 PM",
    val onlineClassHours: String = "",
    val dailyAvailableHours: Double = 5.5,
    val preferredWindows: Set<String> = setOf("Early Morning", "Night"),
    val sleepSchedule: String = "11:30 PM - 5:30 AM",
    val breakPreferences: String = "10 min break every 50 min",
    val recurringResponsibilities: String = "",
    val preferredLanguage: LanguageOption = LanguageOption.BILINGUAL,
    val accountabilityMode: AccountabilityMode = AccountabilityMode.STRICT,
    val communicationStyle: CommunicationStyle = CommunicationStyle.WITTY_SARCASTIC,
    val preferredStudyMethod: String = "Active Recall + Problem Solving",
    val novaSoundEnabled: Boolean = false,
    val novaReducedMotion: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

class OnboardingViewModel(
    private val repository: AcademicRepository,
    private val currentUserId: String,
    initialDisplayName: String
) : ViewModel() {

    private val _state = MutableStateFlow(
        OnboardingUiState(displayName = initialDisplayName)
    )
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    fun nextStep() {
        _state.update { s ->
            if (s.currentStep == 1 && s.displayName.trim().isEmpty()) {
                s.copy(errorMessage = "Please enter your name (or tap Skip if you want a nickname).")
            } else {
                s.copy(currentStep = (s.currentStep + 1).coerceAtMost(5), errorMessage = null)
            }
        }
    }

    fun previousStep() {
        _state.update { s ->
            s.copy(currentStep = (s.currentStep - 1).coerceAtLeast(0), errorMessage = null)
        }
    }

    fun jumpToStep(step: Int) {
        _state.update { it.copy(currentStep = step.coerceIn(0, 5), errorMessage = null) }
    }

    fun updateIdentity(
        displayName: String? = null,
        country: String? = null,
        board: String? = null,
        institution: String? = null,
        level: String? = null,
        group: String? = null,
        examYear: Int? = null
    ) {
        _state.update { s ->
            s.copy(
                displayName = displayName ?: s.displayName,
                country = country ?: s.country,
                educationBoard = board ?: s.educationBoard,
                institution = institution ?: s.institution,
                academicLevel = level ?: s.academicLevel,
                academicGroup = group ?: s.academicGroup,
                examYear = examYear ?: s.examYear,
                errorMessage = null
            )
        }
    }

    fun togglePresetSubject(idSuffix: String) {
        _state.update { s ->
            val updated = if (idSuffix in s.selectedPresetIds) {
                s.selectedPresetIds - idSuffix
            } else {
                s.selectedPresetIds + idSuffix
            }
            s.copy(selectedPresetIds = updated)
        }
    }

    fun updateCustomSubjectInput(value: String) {
        _state.update { it.copy(customSubjectName = value) }
    }

    fun addCustomSubject() {
        _state.update { s ->
            val trimmed = s.customSubjectName.trim()
            if (trimmed.isEmpty() || s.customSubjects.any { it.equals(trimmed, ignoreCase = true) }) {
                s
            } else {
                s.copy(customSubjects = s.customSubjects + trimmed, customSubjectName = "")
            }
        }
    }

    fun updateGoals(
        mainTarget: String? = null,
        universityTarget: String? = null,
        targetExamDate: String? = null
    ) {
        _state.update { s ->
            s.copy(
                mainTarget = mainTarget ?: s.mainTarget,
                universityTarget = universityTarget ?: s.universityTarget,
                targetExamDate = targetExamDate ?: s.targetExamDate
            )
        }
    }

    fun updateSchedule(
        collegeHours: String? = null,
        onlineClassHours: String? = null,
        dailyAvailableHours: Double? = null,
        sleepSchedule: String? = null,
        breakPreferences: String? = null,
        recurringResponsibilities: String? = null
    ) {
        _state.update { s ->
            s.copy(
                collegeHours = collegeHours ?: s.collegeHours,
                onlineClassHours = onlineClassHours ?: s.onlineClassHours,
                dailyAvailableHours = dailyAvailableHours ?: s.dailyAvailableHours,
                sleepSchedule = sleepSchedule ?: s.sleepSchedule,
                breakPreferences = breakPreferences ?: s.breakPreferences,
                recurringResponsibilities = recurringResponsibilities ?: s.recurringResponsibilities
            )
        }
    }

    fun toggleStudyWindow(window: String) {
        _state.update { s ->
            val updated = if (window in s.preferredWindows) s.preferredWindows - window else s.preferredWindows + window
            s.copy(preferredWindows = updated)
        }
    }

    fun updatePreferences(
        language: LanguageOption? = null,
        accountability: AccountabilityMode? = null,
        style: CommunicationStyle? = null,
        studyMethod: String? = null,
        soundEnabled: Boolean? = null,
        reducedMotion: Boolean? = null
    ) {
        _state.update { s ->
            s.copy(
                preferredLanguage = language ?: s.preferredLanguage,
                accountabilityMode = accountability ?: s.accountabilityMode,
                communicationStyle = style ?: s.communicationStyle,
                preferredStudyMethod = studyMethod ?: s.preferredStudyMethod,
                novaSoundEnabled = soundEnabled ?: s.novaSoundEnabled,
                novaReducedMotion = reducedMotion ?: s.novaReducedMotion
            )
        }
    }

    fun completeOnboarding(onFinished: () -> Unit) {
        val s = _state.value
        if (s.isSaving) return
        val resolvedName = s.displayName.trim().ifEmpty { "HSC Student" }
        _state.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            val profile = AcademicProfile(
                userId = currentUserId,
                displayName = resolvedName,
                country = s.country.trim().ifEmpty { "Bangladesh" },
                educationBoard = s.educationBoard.trim().ifEmpty { "Dhaka" },
                institution = s.institution.trim(),
                academicLevel = s.academicLevel.trim().ifEmpty { "HSC" },
                academicGroup = s.academicGroup.trim().ifEmpty { "Science" },
                examYear = s.examYear.coerceIn(2024, 2035),
                curriculum = "NCTB ${s.academicLevel.trim()} ${s.academicGroup.trim()}",
                mainTarget = s.mainTarget.trim(),
                universityTarget = s.universityTarget.trim(),
                targetExamDate = s.targetExamDate.trim(),
                onboardingCompleted = true
            )
            val schedule = ScheduleProfile(
                userId = currentUserId,
                collegeHours = s.collegeHours.trim(),
                onlineClassHours = s.onlineClassHours.trim(),
                dailyAvailableHours = s.dailyAvailableHours.coerceIn(0.0, 18.0),
                preferredStudyWindows = s.preferredWindows.toList().take(10),
                breakPreferences = s.breakPreferences.trim(),
                sleepSchedule = s.sleepSchedule.trim(),
                recurringResponsibilities = s.recurringResponsibilities.trim()
            )
            val prefs = UserPreferences(
                userId = currentUserId,
                preferredLanguage = s.preferredLanguage,
                accountabilityMode = s.accountabilityMode,
                communicationStyle = s.communicationStyle,
                preferredStudyMethod = s.preferredStudyMethod.trim(),
                themeMode = ThemeMode.SYSTEM,
                novaSoundEnabled = s.novaSoundEnabled,
                novaReducedMotion = s.novaReducedMotion,
                novaInteractionEnabled = true
            )

            // Save locally immediately and attempt cloud sync
            repository.saveAcademicProfile(profile)
            repository.saveScheduleProfile(schedule)
            repository.saveUserPreferences(prefs)

            // Persist selected subjects
            SubjectPresets.hscScienceBangladesh
                .filter { it.idSuffix in s.selectedPresetIds }
                .forEach { preset ->
                    repository.saveSubject(
                        Subject(
                            id = "subj_${preset.idSuffix}",
                            userId = currentUserId,
                            name = preset.name,
                            code = preset.code,
                            totalChapters = preset.totalChapters,
                            completedChapters = 0,
                            understandingLevel = 3,
                            difficulty = SubjectDifficulty.MODERATE
                        )
                    )
                }

            s.customSubjects.forEachIndexed { idx, name ->
                repository.saveSubject(
                    Subject(
                        id = "subj_custom_$idx",
                        userId = currentUserId,
                        name = name,
                        totalChapters = 10
                    )
                )
            }

            // Seed confirmed USER_PROVIDED memories into Know Me
            if (profile.mainTarget.isNotBlank()) {
                repository.saveMemory(
                    PersonalMemory(
                        id = "mem_goal_main",
                        userId = currentUserId,
                        category = MemoryCategory.GOAL,
                        title = "Primary Academic Target",
                        value = buildString {
                            append(profile.mainTarget)
                            if (profile.universityTarget.isNotBlank()) {
                                append(" | Admission ambition: ${profile.universityTarget}")
                            }
                        },
                        sourceType = MemorySourceType.USER_PROVIDED,
                        sourceReference = "Onboarding Step 3",
                        confirmedByUser = true
                    )
                )
            }
            repository.saveMemory(
                PersonalMemory(
                    id = "mem_schedule_capacity",
                    userId = currentUserId,
                    category = MemoryCategory.SCHEDULE,
                    title = "Daily Self-Study Capacity",
                    value = "${schedule.dailyAvailableHours} hrs/day | College: ${schedule.collegeHours.ifBlank { "N/A" }} | Windows: ${schedule.preferredStudyWindows.joinToString(", ")}",
                    sourceType = MemorySourceType.USER_PROVIDED,
                    sourceReference = "Onboarding Step 4",
                    confirmedByUser = true
                )
            )

            _state.update { it.copy(isSaving = false) }
            onFinished()
        }
    }
}
