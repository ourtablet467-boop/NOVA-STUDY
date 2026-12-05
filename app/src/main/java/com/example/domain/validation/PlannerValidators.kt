package com.example.domain.validation

import com.example.domain.model.AcademicActivity
import com.example.domain.model.ActivityStatus
import com.example.domain.model.PlannerNote
import com.example.domain.model.ScheduleBlock
import com.example.domain.model.WeeklyPlan
import com.example.domain.planner.PlannerDateUtils

object PlannerValidators {

    fun validateWeeklyPlan(plan: WeeklyPlan): ValidationResult {
        if (plan.userId.isBlank()) return ValidationResult(false, "User identity missing.")
        if (plan.title.trim().length !in 2..120) {
            return ValidationResult(false, "Plan title must be between 2 and 120 characters.")
        }
        if (!PlannerDateUtils.isValidWeekRange(plan.weekStartDate, plan.weekEndDate)) {
            return ValidationResult(false, "Weekly plan must run Saturday through Friday.")
        }
        return ValidationResult(true)
    }

    fun validateActivity(activity: AcademicActivity): ValidationResult {
        if (activity.userId.isBlank()) return ValidationResult(false, "User identity missing.")
        if (activity.title.trim().length !in 2..160) {
            return ValidationResult(false, "Activity title must be between 2 and 160 characters.")
        }
        if (activity.subjectName.trim().isEmpty()) {
            return ValidationResult(false, "Please choose or type a subject name.")
        }
        if (PlannerDateUtils.parseIsoToCalendar(activity.plannedDate) == null) {
            return ValidationResult(false, "Activity needs a valid YYYY-MM-DD date.")
        }
        if (activity.estimatedDurationMinutes !in 5..720) {
            return ValidationResult(false, "Estimated duration must be between 5 and 720 minutes.")
        }
        activity.actualDurationMinutes?.let { actual ->
            if (actual !in 0..720) {
                return ValidationResult(false, "Logged duration must be between 0 and 720 minutes.")
            }
        }
        return ValidationResult(true)
    }

    fun validateNote(note: PlannerNote): ValidationResult {
        if (note.userId.isBlank()) return ValidationResult(false, "User identity missing.")
        if (note.title.isBlank() && note.bodyText.isBlank() && note.checklistItems.all { it.text.isBlank() }) {
            return ValidationResult(false, "Write a note or add a checklist item before saving.")
        }
        return ValidationResult(true)
    }

    fun validateScheduleBlock(block: ScheduleBlock): ValidationResult {
        if (block.userId.isBlank()) return ValidationResult(false, "User identity missing.")
        if (block.title.trim().length !in 2..100) {
            return ValidationResult(false, "Block title must be between 2 and 100 characters.")
        }
        val start = PlannerDateUtils.parseTime24ToMinutes(block.startTime24)
            ?: return ValidationResult(false, "Start time must be valid HH:mm (24h).")
        val end = PlannerDateUtils.parseTime24ToMinutes(block.endTime24)
            ?: return ValidationResult(false, "End time must be valid HH:mm (24h).")
        if (end <= start) {
            return ValidationResult(false, "End time must be after start time (split overnight sleep if needed).")
        }
        if (block.daysOfWeek.isEmpty()) {
            return ValidationResult(false, "Select at least one day of the week.")
        }
        return ValidationResult(true)
    }

    fun findDuplicateActivity(
        existing: List<AcademicActivity>,
        plannedDate: String,
        subjectName: String,
        title: String,
        excludeId: String? = null
    ): AcademicActivity? {
        val normTitle = title.trim().lowercase()
        val normSubject = subjectName.trim().lowercase()
        return existing.firstOrNull { item ->
            item.id != excludeId &&
                item.status != ActivityStatus.CANCELLED &&
                item.plannedDate == plannedDate &&
                item.subjectName.trim().lowercase() == normSubject &&
                item.title.trim().lowercase() == normTitle
        }
    }
}
