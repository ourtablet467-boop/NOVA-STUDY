package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.common.SyncStatus
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.AcademicRecordSourceType
import com.example.domain.model.AccountabilityMode
import com.example.domain.model.CommunicationStyle
import com.example.domain.model.LanguageOption
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.domain.model.PersonalMemory
import com.example.domain.model.RevisionStatus
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SubjectDifficulty
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences

@Entity(tableName = "academic_profiles")
data class AcademicProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val country: String,
    val educationBoard: String,
    val institution: String,
    val academicLevel: String,
    val academicGroup: String,
    val examYear: Int,
    val curriculum: String,
    val mainTarget: String,
    val universityTarget: String,
    val targetExamDate: String,
    val onboardingCompleted: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = AcademicProfile(
        userId = userId,
        displayName = displayName,
        country = country,
        educationBoard = educationBoard,
        institution = institution,
        academicLevel = academicLevel,
        academicGroup = academicGroup,
        examYear = examYear,
        curriculum = curriculum,
        mainTarget = mainTarget,
        universityTarget = universityTarget,
        targetExamDate = targetExamDate,
        onboardingCompleted = onboardingCompleted,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun AcademicProfile.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    AcademicProfileEntity(
        userId = userId,
        displayName = displayName,
        country = country,
        educationBoard = educationBoard,
        institution = institution,
        academicLevel = academicLevel,
        academicGroup = academicGroup,
        examYear = examYear,
        curriculum = curriculum,
        mainTarget = mainTarget,
        universityTarget = universityTarget,
        targetExamDate = targetExamDate,
        onboardingCompleted = onboardingCompleted,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(tableName = "schedule_profiles")
data class ScheduleProfileEntity(
    @PrimaryKey val userId: String,
    val collegeHours: String,
    val onlineClassHours: String,
    val dailyAvailableHours: Double,
    val preferredStudyWindowsJoined: String,
    val breakPreferences: String,
    val sleepSchedule: String,
    val recurringResponsibilities: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = ScheduleProfile(
        userId = userId,
        collegeHours = collegeHours,
        onlineClassHours = onlineClassHours,
        dailyAvailableHours = dailyAvailableHours,
        preferredStudyWindows = if (preferredStudyWindowsJoined.isBlank()) {
            emptyList()
        } else {
            preferredStudyWindowsJoined.split("||").filter { it.isNotBlank() }
        },
        breakPreferences = breakPreferences,
        sleepSchedule = sleepSchedule,
        recurringResponsibilities = recurringResponsibilities,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun ScheduleProfile.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    ScheduleProfileEntity(
        userId = userId,
        collegeHours = collegeHours,
        onlineClassHours = onlineClassHours,
        dailyAvailableHours = dailyAvailableHours,
        preferredStudyWindowsJoined = preferredStudyWindows.joinToString("||"),
        breakPreferences = breakPreferences,
        sleepSchedule = sleepSchedule,
        recurringResponsibilities = recurringResponsibilities,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val userId: String,
    val preferredLanguage: String,
    val accountabilityMode: String,
    val communicationStyle: String,
    val preferredStudyMethod: String,
    val themeMode: String,
    val novaSoundEnabled: Boolean,
    val novaReducedMotion: Boolean,
    val novaInteractionEnabled: Boolean,
    val reminderQuietHours: String,
    val nightlyAccountabilityTime: String,
    val examRemindersEnabled: Boolean,
    val weeklyReportRemindersEnabled: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = UserPreferences(
        userId = userId,
        preferredLanguage = LanguageOption.fromCode(preferredLanguage),
        accountabilityMode = AccountabilityMode.fromRaw(accountabilityMode),
        communicationStyle = CommunicationStyle.fromRaw(communicationStyle),
        preferredStudyMethod = preferredStudyMethod,
        themeMode = ThemeMode.fromRaw(themeMode),
        novaSoundEnabled = novaSoundEnabled,
        novaReducedMotion = novaReducedMotion,
        novaInteractionEnabled = novaInteractionEnabled,
        reminderQuietHours = reminderQuietHours,
        nightlyAccountabilityTime = nightlyAccountabilityTime,
        examRemindersEnabled = examRemindersEnabled,
        weeklyReportRemindersEnabled = weeklyReportRemindersEnabled,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun UserPreferences.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    UserPreferencesEntity(
        userId = userId,
        preferredLanguage = preferredLanguage.code,
        accountabilityMode = accountabilityMode.name,
        communicationStyle = communicationStyle.name,
        preferredStudyMethod = preferredStudyMethod,
        themeMode = themeMode.name,
        novaSoundEnabled = novaSoundEnabled,
        novaReducedMotion = novaReducedMotion,
        novaInteractionEnabled = novaInteractionEnabled,
        reminderQuietHours = reminderQuietHours,
        nightlyAccountabilityTime = nightlyAccountabilityTime,
        examRemindersEnabled = examRemindersEnabled,
        weeklyReportRemindersEnabled = weeklyReportRemindersEnabled,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val code: String,
    val totalChapters: Int,
    val completedChapters: Int,
    val understandingLevel: Int,
    val difficulty: String,
    val confirmedStrengths: String,
    val confirmedWeaknesses: String,
    val revisionStatus: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = Subject(
        id = id,
        userId = userId,
        name = name,
        code = code,
        totalChapters = totalChapters,
        completedChapters = completedChapters,
        understandingLevel = understandingLevel,
        difficulty = SubjectDifficulty.fromRaw(difficulty),
        confirmedStrengths = confirmedStrengths,
        confirmedWeaknesses = confirmedWeaknesses,
        revisionStatus = RevisionStatus.fromRaw(revisionStatus),
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun Subject.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    SubjectEntity(
        id = id,
        userId = userId,
        name = name,
        code = code,
        totalChapters = totalChapters,
        completedChapters = completedChapters,
        understandingLevel = understandingLevel,
        difficulty = difficulty.name,
        confirmedStrengths = confirmedStrengths,
        confirmedWeaknesses = confirmedWeaknesses,
        revisionStatus = revisionStatus.name,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(tableName = "personal_memories")
data class PersonalMemoryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String,
    val title: String,
    val value: String,
    val sourceType: String,
    val sourceReference: String?,
    val confidence: Double?,
    val confirmedByUser: Boolean,
    val active: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = PersonalMemory(
        id = id,
        userId = userId,
        category = MemoryCategory.fromRaw(category),
        title = title,
        value = value,
        sourceType = MemorySourceType.fromRaw(sourceType),
        sourceReference = sourceReference,
        confidence = confidence,
        confirmedByUser = confirmedByUser,
        active = active,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun PersonalMemory.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    PersonalMemoryEntity(
        id = id,
        userId = userId,
        category = category.name,
        title = title,
        value = value,
        sourceType = sourceType.name,
        sourceReference = sourceReference,
        confidence = confidence,
        confirmedByUser = confirmedByUser,
        active = active,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )

@Entity(tableName = "academic_records")
data class AcademicRecordEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val examName: String,
    val examDate: String,
    val subjectName: String,
    val marksObtained: Double,
    val maxMarks: Double,
    val grade: String,
    val topicFeedback: String,
    val mistakes: String,
    val notes: String,
    val sourceType: String,
    val confirmedByUser: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String,
    val pendingDelete: Boolean = false
) {
    fun toDomain() = AcademicRecord(
        id = id,
        userId = userId,
        examName = examName,
        examDate = examDate,
        subjectName = subjectName,
        marksObtained = marksObtained,
        maxMarks = maxMarks,
        grade = grade,
        topicFeedback = topicFeedback,
        mistakes = mistakes,
        notes = notes,
        sourceType = AcademicRecordSourceType.fromRaw(sourceType),
        confirmedByUser = confirmedByUser,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncStatus.fromRaw(syncStatus)
    )
}

fun AcademicRecord.toEntity(sync: SyncStatus = syncStatus, pendingDelete: Boolean = false) =
    AcademicRecordEntity(
        id = id,
        userId = userId,
        examName = examName,
        examDate = examDate,
        subjectName = subjectName,
        marksObtained = marksObtained,
        maxMarks = maxMarks,
        grade = grade,
        topicFeedback = topicFeedback,
        mistakes = mistakes,
        notes = notes,
        sourceType = sourceType.name,
        confirmedByUser = confirmedByUser,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis,
        syncStatus = sync.name,
        pendingDelete = pendingDelete
    )
