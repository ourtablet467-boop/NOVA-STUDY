package com.example.domain.planner

import com.example.domain.model.AcademicActivity
import com.example.domain.model.AcademicRecord
import com.example.domain.model.ActivityStatus
import com.example.domain.model.ActivityType
import com.example.domain.model.DailyCapacityBreakdown
import com.example.domain.model.FutureModuleContracts.PlanSufficiencyVerdict
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.PlanEvaluation
import com.example.domain.model.ScheduleBlock
import com.example.domain.model.ScheduleBlockType
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SubjectDifficulty
import com.example.domain.model.WeeklyPlan
import kotlin.math.max
import kotlin.math.min

/**
 * Deterministic plan capacity & sufficiency engine.
 * Strictly separates independent self-study capacity from fixed obligations
 * (college, online classes, coaching, sleep, responsibilities) and flags
 * unconfirmed onboarding defaults rather than fabricating capacity.
 */
object PlanCapacityEngine {

    private const val MINUTES_PER_DAY = 24 * 60
    private const val DEFAULT_SLEEP_AND_ESSENTIALS_MINUTES = 9 * 60 // Conservative 9h sleep+meals buffer if no sleep block entered

    fun evaluate(
        plan: WeeklyPlan,
        activities: List<AcademicActivity>,
        scheduleBlocks: List<ScheduleBlock>,
        scheduleProfile: ScheduleProfile?,
        subjects: List<Subject>,
        records: List<AcademicRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): PlanEvaluation {
        val activeActivities = activities.filter {
            it.status != ActivityStatus.CANCELLED && it.status != ActivityStatus.SKIPPED
        }
        val confirmedBlocks = scheduleBlocks.filter { it.isConfirmedByUser }
        val hasUnconfirmedDefaults = confirmedBlocks.isEmpty()

        val weekDays = PlannerDateUtils.sevenDaysOfWeek(plan.weekStartDate)
        val overlapWarnings = mutableListOf<String>()

        val dailyBreakdowns = weekDays.map { (studyDay, dateStr) ->
            val dayActivities = activeActivities.filter { it.plannedDate == dateStr }
            val plannedMinutes = dayActivities.sumOf { it.estimatedDurationMinutes }

            val blockedMinutes = computeDailyBlockedMinutes(
                studyDay = studyDay,
                confirmedBlocks = confirmedBlocks,
                scheduleProfile = scheduleProfile
            )

            val usableMinutes = computeUsableStudyMinutes(
                confirmedBlocks = confirmedBlocks,
                scheduleProfile = scheduleProfile,
                blockedMinutes = blockedMinutes
            )

            detectTimeSlotOverlaps(studyDay, dayActivities, confirmedBlocks, overlapWarnings)

            DailyCapacityBreakdown(
                dayOfWeek = studyDay,
                plannedDate = dateStr,
                plannedMinutes = plannedMinutes,
                blockedMinutes = blockedMinutes,
                usableStudyMinutes = usableMinutes,
                overloaded = plannedMinutes > usableMinutes && usableMinutes > 0
            )
        }

        val totalPlannedMinutes = dailyBreakdowns.sumOf { it.plannedMinutes }
        val totalCapacityMinutes = dailyBreakdowns.sumOf { it.usableStudyMinutes }
        val subjectDist = activeActivities
            .groupBy { it.subjectName.ifBlank { "General" } }
            .mapValues { (_, list) -> list.sumOf { it.estimatedDurationMinutes } }

        val fridayDate = weekDays.last().second
        val fridayActivities = activeActivities.filter { it.plannedDate == fridayDate }
        val hasFridayExamPrep = fridayActivities.any {
            it.activityType == ActivityType.FRIDAY_EXAM || it.activityType == ActivityType.EXAM_PREP
        } || plan.fridayExamSubjects.isNotEmpty()

        val findings = mutableListOf<String>()
        if (hasUnconfirmedDefaults) {
            findings += "Schedule time blocks are not yet confirmed; using your profile's ${scheduleProfile?.dailyAvailableHours ?: 4.0}h/day estimate conservatively."
        }
        val overloadedDays = dailyBreakdowns.filter { it.overloaded }
        if (overloadedDays.isNotEmpty()) {
            val names = overloadedDays.joinToString(", ") { PlannerDateUtils.studyDayShortLabel(it.dayOfWeek) }
            findings += "Daily overload detected on: $names (planned time exceeds available study blocks)."
        }
        if (!hasFridayExamPrep) {
            findings += "Friday is mandatory Weekly Exam day, but no Friday exam or revision session is scheduled."
        }
        if (overlapWarnings.isNotEmpty()) {
            findings += overlapWarnings
        }

        // Check if weak or critical subjects are neglected
        val weakSubjects = subjects.filter {
            it.difficulty == SubjectDifficulty.CRITICAL || it.understandingLevel <= 2
        }
        weakSubjects.forEach { weak ->
            val plannedForWeak = subjectDist.entries.firstOrNull {
                it.key.equals(weak.name, ignoreCase = true)
            }?.value ?: 0
            if (plannedForWeak < 90) {
                findings += "${weak.name} (${weak.difficulty.label}, level ${weak.understandingLevel}/5) has only ${plannedForWeak} min scheduled this week."
            }
        }

        // Check low recent exam record subjects
        val lowRecentRecord = records.filter { it.percentage < 65.0 }.minByOrNull { it.percentage }
        if (lowRecentRecord != null) {
            val plannedForLow = subjectDist.entries.firstOrNull {
                it.key.equals(lowRecentRecord.subjectName, ignoreCase = true)
            }?.value ?: 0
            if (plannedForLow < 90) {
                findings += "Recent ${lowRecentRecord.examName} showed ${lowRecentRecord.percentage.toInt()}% in ${lowRecentRecord.subjectName}; consider adding targeted practice."
            }
        }

        val ratio = if (totalCapacityMinutes <= 0) 1.0 else totalPlannedMinutes.toDouble() / totalCapacityMinutes.toDouble()
        val verdict = when {
            activeActivities.isEmpty() || ratio < 0.40 -> PlanSufficiencyVerdict.INSUFFICIENT
            ratio < 0.72 -> PlanSufficiencyVerdict.REALISTIC_BELOW_OPTIMAL
            overloadedDays.size >= 3 || ratio > 1.30 -> PlanSufficiencyVerdict.UNREALISTIC
            overloadedDays.isNotEmpty() || ratio > 1.05 -> PlanSufficiencyVerdict.AMBITIOUS
            !hasFridayExamPrep || weakSubjects.any { (subjectDist[it.name] ?: 0) == 0 } -> PlanSufficiencyVerdict.REALISTIC_BELOW_OPTIMAL
            else -> PlanSufficiencyVerdict.APPROPRIATE
        }

        val score = computeScore(
            verdict = verdict,
            hasFridayExamPrep = hasFridayExamPrep,
            overloadedCount = overloadedDays.size,
            overlapCount = overlapWarnings.size,
            subjectSpread = subjectDist.size
        )

        return PlanEvaluation(
            weeklyPlanId = plan.id,
            verdict = verdict,
            scorePercent = score,
            totalPlannedMinutes = totalPlannedMinutes,
            confirmedWeeklyCapacityMinutes = totalCapacityMinutes,
            hasUnconfirmedScheduleDefaults = hasUnconfirmedDefaults,
            overlapWarnings = overlapWarnings,
            dailyBreakdowns = dailyBreakdowns,
            subjectDistributionMinutes = subjectDist,
            deterministicFindings = findings,
            evaluatedAtMillis = nowMillis
        )
    }

    fun computeDailyBlockedMinutes(
        studyDay: StudyDayOfWeek,
        confirmedBlocks: List<ScheduleBlock>,
        scheduleProfile: ScheduleProfile?
    ): Int {
        if (confirmedBlocks.isNotEmpty()) {
            val intervals = confirmedBlocks
                .filter { studyDay in it.daysOfWeek }
                .mapNotNull { block ->
                    val start = PlannerDateUtils.parseTime24ToMinutes(block.startTime24)
                    val end = PlannerDateUtils.parseTime24ToMinutes(block.endTime24)
                    if (start != null && end != null && end > start) start..end else null
                }
            val merged = mergeIntervals(intervals)
            val totalBlocked = merged.sumOf { it.last - it.first }
            val hasSleepBlock = confirmedBlocks.any {
                studyDay in it.daysOfWeek && it.blockType == ScheduleBlockType.SLEEP
            }
            return if (hasSleepBlock) totalBlocked else min(MINUTES_PER_DAY, totalBlocked + DEFAULT_SLEEP_AND_ESSENTIALS_MINUTES)
        }

        // Fallback estimate when confirmed schedule blocks are absent
        val dailyStudyTargetMinutes = ((scheduleProfile?.dailyAvailableHours ?: 4.0) * 60.0)
            .toInt()
            .coerceIn(60, 12 * 60)
        return (MINUTES_PER_DAY - dailyStudyTargetMinutes).coerceAtLeast(DEFAULT_SLEEP_AND_ESSENTIALS_MINUTES)
    }

    private fun computeUsableStudyMinutes(
        confirmedBlocks: List<ScheduleBlock>,
        scheduleProfile: ScheduleProfile?,
        blockedMinutes: Int
    ): Int {
        if (confirmedBlocks.isNotEmpty()) {
            // Keep at least 90 min human recovery headroom from raw unblocked hours
            return max(0, MINUTES_PER_DAY - blockedMinutes - 90)
        }
        return ((scheduleProfile?.dailyAvailableHours ?: 4.0) * 60.0)
            .toInt()
            .coerceIn(60, 12 * 60)
    }

    private fun mergeIntervals(intervals: List<IntRange>): List<IntRange> {
        if (intervals.isEmpty()) return emptyList()
        val sorted = intervals.sortedBy { it.first }
        val result = mutableListOf(sorted.first())
        for (i in 1 until sorted.size) {
            val current = sorted[i]
            val last = result.last()
            if (current.first <= last.last) {
                result[result.lastIndex] = last.first..max(last.last, current.last)
            } else {
                result += current
            }
        }
        return result
    }

    private fun detectTimeSlotOverlaps(
        studyDay: StudyDayOfWeek,
        dayActivities: List<AcademicActivity>,
        confirmedBlocks: List<ScheduleBlock>,
        warnings: MutableList<String>
    ) {
        val dayName = PlannerDateUtils.studyDayShortLabel(studyDay)
        val activitySlots = dayActivities.mapNotNull { act ->
            val range = PlannerDateUtils.parseTimeSlotInterval(act.preferredTimeSlot) ?: return@mapNotNull null
            act to range
        }.sortedBy { it.second.first }

        for (i in 0 until activitySlots.size) {
            val (actA, rangeA) = activitySlots[i]
            // Check against confirmed blocked classes/college/sleep
            confirmedBlocks.filter { studyDay in it.daysOfWeek }.forEach { block ->
                val bStart = PlannerDateUtils.parseTime24ToMinutes(block.startTime24) ?: return@forEach
                val bEnd = PlannerDateUtils.parseTime24ToMinutes(block.endTime24) ?: return@forEach
                if (rangeA.first < bEnd && bStart < rangeA.last) {
                    warnings += "$dayName: '${actA.title}' (${actA.preferredTimeSlot}) overlaps ${block.title} (${block.startTime24}-${block.endTime24})."
                }
            }
            // Check pairwise activity slot collisions
            for (j in i + 1 until activitySlots.size) {
                val (actB, rangeB) = activitySlots[j]
                if (rangeA.first < rangeB.last && rangeB.first < rangeA.last) {
                    warnings += "$dayName: '${actA.title}' overlaps '${actB.title}'."
                }
            }
        }
    }

    private fun computeScore(
        verdict: PlanSufficiencyVerdict,
        hasFridayExamPrep: Boolean,
        overloadedCount: Int,
        overlapCount: Int,
        subjectSpread: Int
    ): Int {
        var score = when (verdict) {
            PlanSufficiencyVerdict.APPROPRIATE -> 88
            PlanSufficiencyVerdict.AMBITIOUS -> 74
            PlanSufficiencyVerdict.REALISTIC_BELOW_OPTIMAL -> 68
            PlanSufficiencyVerdict.INSUFFICIENT -> 42
            PlanSufficiencyVerdict.UNREALISTIC -> 46
        }
        if (hasFridayExamPrep) score += 6 else score -= 10
        if (subjectSpread >= 3) score += 4
        score -= (overloadedCount * 6).coerceAtMost(24)
        score -= (overlapCount * 7).coerceAtMost(21)
        return score.coerceIn(10, 100)
    }
}
