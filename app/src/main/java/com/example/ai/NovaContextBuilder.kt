package com.example.ai

import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.PersonalMemory
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.UserPreferences

object NovaContextBuilder {

    /**
     * Builds a compact, privacy-conscious academic context snapshot.
     * Excludes raw PII (email, account IDs) and limits memory/record counts
     * so token usage stays predictable.
     */
    fun buildProfileEvaluationContext(
        profile: AcademicProfile?,
        schedule: ScheduleProfile?,
        preferences: UserPreferences?,
        subjects: List<Subject>,
        memories: List<PersonalMemory>,
        records: List<AcademicRecord>
    ): String = buildString {
        appendLine("=== STUDENT ACADEMIC CONTEXT ===")
        if (profile != null) {
            appendLine("Level: ${profile.academicLevel} (${profile.academicGroup}), Exam Year: ${profile.examYear}")
            appendLine("Country/Board: ${profile.country} / ${profile.educationBoard}")
            appendLine("Main Target: ${profile.mainTarget.ifBlank { "Not specified" }}")
            if (profile.universityTarget.isNotBlank()) {
                appendLine("Admission Ambition: ${profile.universityTarget}")
            }
        } else {
            appendLine("Academic profile: Incomplete")
        }

        if (schedule != null) {
            appendLine("Daily Self-Study Capacity: ${schedule.dailyAvailableHours} hrs")
            appendLine("College Hours: ${schedule.collegeHours.ifBlank { "Unspecified" }}")
            appendLine("Online Classes: ${schedule.onlineClassHours.ifBlank { "None listed" }}")
            appendLine("Preferred Study Windows: ${schedule.preferredStudyWindows.joinToString(", ")}")
            if (schedule.recurringResponsibilities.isNotBlank()) {
                appendLine("Responsibilities: ${schedule.recurringResponsibilities}")
            }
        }

        if (preferences != null) {
            appendLine("Accountability Intensity: ${preferences.accountabilityMode.name}")
            appendLine("Communication Style: ${preferences.communicationStyle.name}")
            appendLine("Preferred Language: ${preferences.preferredLanguage.code}")
        }

        if (subjects.isNotEmpty()) {
            appendLine("\n=== SUBJECTS (${subjects.size}) ===")
            subjects.take(12).forEach { s ->
                append("- ${s.name}: ${s.completedChapters}/${s.totalChapters} chapters, ")
                append("understanding ${s.understandingLevel}/5, difficulty ${s.difficulty.name}")
                if (s.confirmedWeaknesses.isNotBlank()) append(", weak: ${s.confirmedWeaknesses}")
                if (s.confirmedStrengths.isNotBlank()) append(", strong: ${s.confirmedStrengths}")
                appendLine()
            }
        } else {
            appendLine("\n=== SUBJECTS: None added yet ===")
        }

        val confirmedMemories = memories.filter { it.active && it.confirmedByUser }.take(10)
        if (confirmedMemories.isNotEmpty()) {
            appendLine("\n=== CONFIRMED KNOW-ME MEMORIES ===")
            confirmedMemories.forEach { m ->
                appendLine("- [${m.category.name}] ${m.title}: ${m.value}")
            }
        }

        if (records.isNotEmpty()) {
            appendLine("\n=== RECENT EXAM RECORDS (${records.size}) ===")
            records.take(10).forEach { r ->
                append("- ${r.examName} (${r.examDate}) | ${r.subjectName}: ${r.marksObtained}/${r.maxMarks}")
                if (r.mistakes.isNotBlank()) append(" | Mistakes: ${r.mistakes}")
                appendLine()
            }
        } else {
            appendLine("\n=== RECENT EXAM RECORDS: None recorded yet ===")
        }
    }

    fun buildPlanEvaluationContext(
        plan: com.example.domain.model.WeeklyPlan,
        activities: List<com.example.domain.model.AcademicActivity>,
        deterministicEval: com.example.domain.model.PlanEvaluation,
        profile: AcademicProfile?,
        schedule: ScheduleProfile?,
        scheduleBlocks: List<com.example.domain.model.ScheduleBlock>,
        preferences: UserPreferences?,
        subjects: List<Subject>,
        memories: List<PersonalMemory>,
        records: List<AcademicRecord>
    ): String = buildString {
        appendLine(buildProfileEvaluationContext(profile, schedule, preferences, subjects, memories, records))
        appendLine()
        appendLine("=== CONFIRMED FIXED SCHEDULE BLOCKS (${scheduleBlocks.count { it.isConfirmedByUser }}) ===")
        if (scheduleBlocks.none { it.isConfirmedByUser }) {
            appendLine("WARNING: Student has NOT confirmed exact daily schedule blocks yet.")
        } else {
            scheduleBlocks.filter { it.isConfirmedByUser }.forEach { blk ->
                appendLine("- ${blk.blockType.label}: ${blk.title} (${blk.startTime24}-${blk.endTime24}) on ${blk.daysOfWeek.joinToString(",") { it.name }}")
            }
        }
        appendLine()
        appendLine("=== WEEKLY PLAN (${plan.weekStartDate} Sat -> ${plan.weekEndDate} Fri) ===")
        appendLine("Title: ${plan.title} | Status: ${plan.status.name} | Verdict Floor: ${deterministicEval.verdict.name}")
        appendLine("Total Planned: ${deterministicEval.totalPlannedMinutes} min vs Capacity: ${deterministicEval.confirmedWeeklyCapacityMinutes} min")
        deterministicEval.dailyBreakdowns.forEach { day ->
            appendLine("- ${day.dayOfWeek.name} (${day.plannedDate}): planned=${day.plannedMinutes}m, blocked=${day.blockedMinutes}m, usable=${day.usableStudyMinutes}m, overloaded=${day.overloaded}")
        }
        if (deterministicEval.deterministicFindings.isNotEmpty()) {
            appendLine("Deterministic Findings:")
            deterministicEval.deterministicFindings.forEach { appendLine("* $it") }
        }
        appendLine("Activities (${activities.size}):")
        activities.take(40).forEach { act ->
            appendLine("- [${act.plannedDate}] ${act.subjectName}: ${act.title} (${act.activityType.name}, ${act.priority.name}, ${act.estimatedDurationMinutes}m, status=${act.status.name})")
        }
    }
}
