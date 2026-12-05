package com.example.domain.validation

import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.MemoryCategory
import com.example.domain.model.PersonalMemory
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import kotlin.math.roundToInt

data class ValidationResult(
    val isValid: Boolean,
    val errorMessage: String? = null
)

data class ProfileCompleteness(
    val percent: Int,
    val completedSteps: Int,
    val totalSteps: Int,
    val missingItems: List<String>
)

object DomainValidators {

    fun validateAcademicProfile(profile: AcademicProfile): ValidationResult {
        val name = profile.displayName.trim()
        if (name.isEmpty()) return ValidationResult(false, "Display name is required.")
        if (name.length > 100) return ValidationResult(false, "Display name must be 100 characters or fewer.")
        if (profile.country.trim().isEmpty()) return ValidationResult(false, "Country is required.")
        if (profile.educationBoard.trim().isEmpty()) return ValidationResult(false, "Education board is required.")
        if (profile.academicLevel.trim().isEmpty()) return ValidationResult(false, "Academic level is required.")
        if (profile.academicGroup.trim().isEmpty()) return ValidationResult(false, "Academic group is required.")
        if (profile.examYear !in 2024..2035) {
            return ValidationResult(false, "Exam year must be between 2024 and 2035.")
        }
        return ValidationResult(true)
    }

    fun validateScheduleProfile(schedule: ScheduleProfile): ValidationResult {
        if (schedule.dailyAvailableHours < 0.0 || schedule.dailyAvailableHours > 18.0) {
            return ValidationResult(false, "Daily available study hours must be between 0 and 18.")
        }
        if (schedule.preferredStudyWindows.size > 10) {
            return ValidationResult(false, "Select at most 10 preferred study windows.")
        }
        return ValidationResult(true)
    }

    fun validateSubject(subject: Subject): ValidationResult {
        val name = subject.name.trim()
        if (name.isEmpty() || name.length > 80) {
            return ValidationResult(false, "Subject name must be 1 to 80 characters.")
        }
        if (subject.totalChapters !in 0..100) {
            return ValidationResult(false, "Total chapters must be between 0 and 100.")
        }
        if (subject.completedChapters < 0 || subject.completedChapters > subject.totalChapters) {
            return ValidationResult(false, "Completed chapters cannot exceed total chapters.")
        }
        if (subject.understandingLevel !in 1..5) {
            return ValidationResult(false, "Understanding level must be between 1 and 5.")
        }
        return ValidationResult(true)
    }

    fun validatePersonalMemory(memory: PersonalMemory): ValidationResult {
        val title = memory.title.trim()
        val value = memory.value.trim()
        if (title.isEmpty() || title.length > 120) {
            return ValidationResult(false, "Memory title must be 1 to 120 characters.")
        }
        if (value.isEmpty() || value.length > 1000) {
            return ValidationResult(false, "Memory detail must be 1 to 1000 characters.")
        }
        val conf = memory.confidence
        if (conf != null && (conf < 0.0 || conf > 1.0)) {
            return ValidationResult(false, "Confidence must be between 0.0 and 1.0.")
        }
        return ValidationResult(true)
    }

    fun validateAcademicRecord(record: AcademicRecord): ValidationResult {
        if (record.examName.trim().isEmpty() || record.examName.trim().length > 120) {
            return ValidationResult(false, "Exam name must be 1 to 120 characters.")
        }
        if (record.examDate.trim().isEmpty() || record.examDate.trim().length > 40) {
            return ValidationResult(false, "Exam date is required.")
        }
        if (record.subjectName.trim().isEmpty() || record.subjectName.trim().length > 80) {
            return ValidationResult(false, "Subject name is required.")
        }
        if (record.maxMarks <= 0.0 || record.maxMarks > 1000.0) {
            return ValidationResult(false, "Maximum marks must be between 1 and 1000.")
        }
        if (record.marksObtained < 0.0 || record.marksObtained > record.maxMarks) {
            return ValidationResult(false, "Marks obtained cannot exceed maximum marks or be negative.")
        }
        return ValidationResult(true)
    }

    fun normalizedMemoryKey(category: MemoryCategory, title: String): String =
        "${category.name}:${title.trim().lowercase().replace(Regex("\\s+"), " ")}"

    fun findDuplicateMemory(
        existing: List<PersonalMemory>,
        category: MemoryCategory,
        title: String,
        excludeId: String? = null
    ): PersonalMemory? {
        val targetKey = normalizedMemoryKey(category, title)
        return existing.firstOrNull { mem ->
            mem.id != excludeId && mem.active && normalizedMemoryKey(mem.category, mem.title) == targetKey
        }
    }

    fun computeProfileCompleteness(
        profile: AcademicProfile?,
        schedule: ScheduleProfile?,
        subjects: List<Subject>,
        memories: List<PersonalMemory>,
        records: List<AcademicRecord>
    ): ProfileCompleteness {
        val missing = mutableListOf<String>()
        var score = 0
        val total = 6

        if (profile != null && profile.displayName.isNotBlank() && profile.educationBoard.isNotBlank()) {
            score++
        } else {
            missing.add("Academic identity")
        }

        if (profile != null && profile.mainTarget.isNotBlank()) {
            score++
        } else {
            missing.add("Academic target")
        }

        if (schedule != null && schedule.dailyAvailableHours > 0.0 && schedule.preferredStudyWindows.isNotEmpty()) {
            score++
        } else {
            missing.add("Daily schedule")
        }

        if (subjects.isNotEmpty()) {
            score++
        } else {
            missing.add("HSC subjects")
        }

        if (memories.any { it.confirmedByUser && it.active }) {
            score++
        } else {
            missing.add("Confirmed Know Me facts")
        }

        if (records.isNotEmpty()) {
            score++
        } else {
            missing.add("Past exam results")
        }

        val percent = ((score.toFloat() / total) * 100f).roundToInt().coerceIn(0, 100)
        return ProfileCompleteness(
            percent = percent,
            completedSteps = score,
            totalSteps = total,
            missingItems = missing
        )
    }
}
