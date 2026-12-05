package com.example.feature.profile

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NovaAiService
import com.example.core.common.UiState
import com.example.data.repository.AcademicRepository
import com.example.data.repository.SyncSummary
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.AcademicRecordSourceType
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.domain.model.PersonalMemory
import com.example.domain.model.ResultSheetCandidate
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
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

data class ProfileUiData(
    val profile: AcademicProfile? = null,
    val schedule: ScheduleProfile? = null,
    val preferences: UserPreferences? = null,
    val subjects: List<Subject> = emptyList(),
    val memories: List<PersonalMemory> = emptyList(),
    val records: List<AcademicRecord> = emptyList(),
    val syncSummary: SyncSummary = SyncSummary(),
    val completeness: ProfileCompleteness = ProfileCompleteness(0, 0, 6, emptyList())
)

class ProfileViewModel(
    val repository: AcademicRepository,
    private val aiService: NovaAiService,
    private val currentUserId: String,
    val userEmail: String
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _extractionState = MutableStateFlow<UiState<List<ResultSheetCandidate>>>(UiState.Idle)
    val extractionState: StateFlow<UiState<List<ResultSheetCandidate>>> = _extractionState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val uiData: StateFlow<ProfileUiData> = combine(
        repository.observeAcademicProfile(currentUserId),
        repository.observeScheduleProfile(currentUserId),
        repository.observeUserPreferences(currentUserId),
        repository.observeSubjects(currentUserId),
        repository.observeMemories(currentUserId),
        repository.observeAcademicRecords(currentUserId),
        repository.observeSyncSummary(currentUserId)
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

        val completeness = DomainValidators.computeProfileCompleteness(
            profile = profile,
            schedule = schedule,
            subjects = subjects,
            memories = memories,
            records = records
        )

        ProfileUiData(
            profile = profile,
            schedule = schedule,
            preferences = prefs,
            subjects = subjects,
            memories = memories,
            records = records,
            syncSummary = syncSummary,
            completeness = completeness
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ProfileUiData()
    )

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun saveIdentityAndSchedule(profile: AcademicProfile, schedule: ScheduleProfile, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val pRes = repository.saveAcademicProfile(profile.copy(userId = currentUserId, onboardingCompleted = true))
            if (pRes.isFailure) {
                val err = pRes.exceptionOrNull()?.localizedMessage ?: "Failed to save academic identity."
                if (DomainValidators.validateAcademicProfile(profile).isValid) {
                    // Local save succeeded; cloud queued
                    repository.saveScheduleProfile(schedule.copy(userId = currentUserId))
                    _statusMessage.value = "Saved locally. Cloud sync queued."
                    onSuccess()
                } else {
                    _statusMessage.value = err
                }
                return@launch
            }
            val sRes = repository.saveScheduleProfile(schedule.copy(userId = currentUserId))
            if (sRes.isFailure && !DomainValidators.validateScheduleProfile(schedule).isValid) {
                _statusMessage.value = sRes.exceptionOrNull()?.localizedMessage ?: "Invalid schedule fields."
                return@launch
            }
            _statusMessage.value = if (sRes.isSuccess) {
                "Academic identity & schedule saved to cloud."
            } else {
                "Saved locally. Cloud sync queued."
            }
            onSuccess()
        }
    }

    fun saveSubject(subject: Subject, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val prepared = subject.copy(userId = currentUserId)
            val validation = DomainValidators.validateSubject(prepared)
            if (!validation.isValid) {
                _statusMessage.value = validation.errorMessage
                return@launch
            }
            val res = repository.saveSubject(prepared)
            _statusMessage.value = if (res.isSuccess) {
                "Subject '${prepared.name}' saved."
            } else {
                "Subject '${prepared.name}' saved locally (pending sync)."
            }
            onSuccess()
        }
    }

    fun adjustSubjectChapters(subject: Subject, delta: Int) {
        val nextCompleted = (subject.completedChapters + delta).coerceIn(0, subject.totalChapters)
        if (nextCompleted == subject.completedChapters) return
        saveSubject(subject.copy(completedChapters = nextCompleted))
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            val res = repository.deleteSubject(currentUserId, subjectId)
            _statusMessage.value = if (res.isSuccess) "Subject deleted." else "Marked for deletion (offline)."
        }
    }

    fun saveMemory(memory: PersonalMemory, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val prepared = memory.copy(userId = currentUserId)
            val validation = DomainValidators.validatePersonalMemory(prepared)
            if (!validation.isValid) {
                _statusMessage.value = validation.errorMessage
                return@launch
            }
            val res = repository.saveMemory(prepared)
            _statusMessage.value = if (res.isSuccess) {
                "Know Me fact saved."
            } else {
                "Saved locally (pending cloud sync)."
            }
            onSuccess()
        }
    }

    fun confirmMemory(memory: PersonalMemory) {
        saveMemory(
            memory.copy(
                confirmedByUser = true,
                sourceReference = memory.sourceReference ?: "User confirmed in Know Me"
            )
        )
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            val res = repository.deleteMemory(currentUserId, memoryId)
            _statusMessage.value = if (res.isSuccess) "Memory deleted." else "Memory removal queued for sync."
        }
    }

    fun saveAcademicRecord(record: AcademicRecord, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val prepared = record.copy(userId = currentUserId)
            val validation = DomainValidators.validateAcademicRecord(prepared)
            if (!validation.isValid) {
                _statusMessage.value = validation.errorMessage
                return@launch
            }
            val res = repository.saveAcademicRecord(prepared)
            _statusMessage.value = if (res.isSuccess) {
                "Exam record '${prepared.subjectName}' saved."
            } else {
                "Exam record saved locally (pending sync)."
            }
            onSuccess()
        }
    }

    fun deleteAcademicRecord(recordId: String) {
        viewModelScope.launch {
            val res = repository.deleteAcademicRecord(currentUserId, recordId)
            _statusMessage.value = if (res.isSuccess) "Exam record deleted." else "Deletion queued for sync."
        }
    }

    fun extractResultSheet(bitmap: Bitmap) {
        viewModelScope.launch {
            _extractionState.value = UiState.Loading
            val res = aiService.extractResultSheetCandidates(bitmap)
            _extractionState.value = res.fold(
                onSuccess = { list ->
                    if (list.isEmpty()) {
                        UiState.Error("No clear marks rows were detected. Try a brighter, tighter crop or enter marks manually.")
                    } else {
                        UiState.Success(list)
                    }
                },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to read result sheet.") }
            )
        }
    }

    fun updateCandidate(index: Int, updated: ResultSheetCandidate) {
        val current = (_extractionState.value as? UiState.Success)?.data ?: return
        if (index !in current.indices) return
        val mutable = current.toMutableList()
        mutable[index] = updated
        _extractionState.value = UiState.Success(mutable)
    }

    fun removeCandidate(index: Int) {
        val current = (_extractionState.value as? UiState.Success)?.data ?: return
        if (index !in current.indices) return
        val mutable = current.toMutableList().apply { removeAt(index) }
        _extractionState.value = if (mutable.isEmpty()) UiState.Idle else UiState.Success(mutable)
    }

    fun confirmAndSaveCandidates() {
        val candidates = (_extractionState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            var savedCount = 0
            var invalidCount = 0
            candidates.forEach { candidate ->
                val record = AcademicRecord(
                    id = "",
                    userId = currentUserId,
                    examName = candidate.examName.trim().ifBlank { "Imported Examination" },
                    examDate = candidate.examDate.trim().ifBlank { "2026-08" },
                    subjectName = candidate.subjectName.trim(),
                    marksObtained = candidate.marksObtained,
                    maxMarks = candidate.maxMarks,
                    grade = candidate.grade.trim(),
                    notes = candidate.uncertaintyNote.trim(),
                    sourceType = AcademicRecordSourceType.DOCUMENT_EXTRACTED,
                    confirmedByUser = true
                )
                if (DomainValidators.validateAcademicRecord(record).isValid) {
                    repository.saveAcademicRecord(record)
                    savedCount++
                } else {
                    invalidCount++
                }
            }
            if (savedCount > 0) {
                repository.saveMemory(
                    PersonalMemory(
                        id = "",
                        userId = currentUserId,
                        category = MemoryCategory.ACADEMIC,
                        title = "Result Sheet Verified ($savedCount subjects)",
                        value = candidates.joinToString("; ") { "${it.subjectName}: ${it.marksObtained}/${it.maxMarks}" }.take(900),
                        sourceType = MemorySourceType.DOCUMENT_EXTRACTED,
                        sourceReference = "Photo Picker AI Extraction (User Confirmed)",
                        confirmedByUser = true
                    )
                )
            }
            _isBusy.value = false
            _extractionState.value = UiState.Idle
            _statusMessage.value = if (invalidCount == 0) {
                "Confirmed & saved $savedCount extracted result(s)."
            } else {
                "Saved $savedCount result(s); skipped $invalidCount invalid row(s)."
            }
        }
    }

    fun clearExtraction() {
        _extractionState.value = UiState.Idle
    }

    fun updatePreferences(updated: UserPreferences) {
        viewModelScope.launch {
            val res = repository.saveUserPreferences(updated.copy(userId = currentUserId))
            if (res.isFailure) {
                _statusMessage.value = "Preference updated locally (pending cloud sync)."
            }
        }
    }

    fun retryCloudSync() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.retryPendingSync(currentUserId)
            _isBusy.value = false
            _statusMessage.value = res.fold(
                onSuccess = { count -> if (count > 0) "Synced $count item(s) to cloud." else "All records already synced." },
                onFailure = { e -> "Sync failed: ${e.localizedMessage ?: "Check connection"}" }
            )
        }
    }

    suspend fun exportJson(): String = repository.exportUserDataJson(currentUserId)

    fun deleteAllData(onFinished: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteAllUserData(currentUserId)
            _isBusy.value = false
            _statusMessage.value = if (res.isSuccess) {
                "All personal academic records deleted."
            } else {
                "Local vault cleared. Cloud deletion will retry when online."
            }
            onFinished()
        }
    }
}
