package com.example.domain.planner

import com.example.domain.model.AcademicActivity
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityStatus
import com.example.domain.model.ActivityType
import com.example.domain.model.AdaptiveProposal
import com.example.domain.model.AdaptiveProposalAction
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.PlanEvaluation
import com.example.domain.model.WeeklyPlan
import java.util.UUID

/**
 * Generates realistic, approval-required adaptive scheduling proposals.
 * Never blindly dumps all missed tasks into tomorrow; balances capacity through Thursday
 * while protecting Friday Weekly Examination readiness.
 */
object AdaptiveScheduler {

    fun generateProposals(
        plan: WeeklyPlan,
        activities: List<AcademicActivity>,
        evaluation: PlanEvaluation,
        todayDate: String = PlannerDateUtils.todayDhaka()
    ): List<AdaptiveProposal> {
        val proposals = mutableListOf<AdaptiveProposal>()
        val weekDays = PlannerDateUtils.sevenDaysOfWeek(plan.weekStartDate)
        val fridayDate = weekDays.last().second

        // Track remaining free capacity per future/today day (Sat..Thu preferred before Friday)
        val remainingCapacityByDate = evaluation.dailyBreakdowns.associate { breakdown ->
            breakdown.plannedDate to (breakdown.usableStudyMinutes - breakdown.plannedMinutes).coerceAtLeast(0)
        }.toMutableMap()

        // 1. Overdue / missed tasks from earlier days in this week
        val missedOrOverdue = activities.filter { act ->
            act.plannedDate < todayDate &&
                (act.status == ActivityStatus.PENDING ||
                    act.status == ActivityStatus.IN_PROGRESS ||
                    act.status == ActivityStatus.PARTIALLY_COMPLETED ||
                    act.status == ActivityStatus.POSTPONED)
        }.sortedWith(
            compareByDescending<AcademicActivity> { it.priority.weight }
                .thenBy { it.estimatedDurationMinutes }
        )

        val eligibleRecoveryDays = weekDays
            .filter { (day, dateStr) -> dateStr >= todayDate && day != StudyDayOfWeek.FRIDAY_EXAM }
            .map { it.second }

        missedOrOverdue.take(5).forEach { missed ->
            val duration = missed.estimatedDurationMinutes
            // Pick lightest eligible day that has capacity, instead of blindly piling everything on tomorrow
            val bestDay = eligibleRecoveryDays
                .filter { (remainingCapacityByDate[it] ?: 0) >= duration }
                .maxByOrNull { remainingCapacityByDate[it] ?: 0 }

            when {
                bestDay != null -> {
                    remainingCapacityByDate[bestDay] = (remainingCapacityByDate[bestDay] ?: 0) - duration
                    val dayLabel = PlannerDateUtils.formatDisplayDate(bestDay)
                    proposals += AdaptiveProposal(
                        id = newProposalId(),
                        title = "Reschedule '${missed.title}' to $dayLabel",
                        explanation = "Missed on ${PlannerDateUtils.formatDisplayDate(missed.plannedDate)}. $dayLabel has free study capacity so tomorrow isn't overloaded.",
                        action = AdaptiveProposalAction.MOVE_DATE,
                        affectedActivityId = missed.id,
                        affectedActivityTitle = missed.title,
                        proposedTargetDate = bestDay
                    )
                }
                duration >= 60 && eligibleRecoveryDays.isNotEmpty() -> {
                    // Split big missed block into two smaller focused parts across available days
                    val firstDay = eligibleRecoveryDays.first()
                    val secondDay = eligibleRecoveryDays.getOrElse(1) { firstDay }
                    val half = (duration / 2).coerceAtLeast(25)
                    proposals += AdaptiveProposal(
                        id = newProposalId(),
                        title = "Split '${missed.title}' into two ${half}m sessions",
                        explanation = "Moving a full ${duration}m task onto one day would overload your schedule. Splitting across ${PlannerDateUtils.formatDisplayDate(firstDay)} and ${PlannerDateUtils.formatDisplayDate(secondDay)} keeps it achievable.",
                        action = AdaptiveProposalAction.SPLIT_TASK,
                        affectedActivityId = missed.id,
                        affectedActivityTitle = missed.title,
                        proposedTargetDate = firstDay,
                        proposedDurationMinutes = half,
                        splitSecondTitle = "${missed.title} (Part 2)",
                        splitSecondDate = secondDay
                    )
                }
                missed.priority <= ActivityPriority.MEDIUM -> {
                    val nextSat = PlannerDateUtils.shiftWeek(plan.weekStartDate, 1)
                    proposals += AdaptiveProposal(
                        id = newProposalId(),
                        title = "Defer '${missed.title}' to Next Week",
                        explanation = "Your remaining Sat–Thu capacity this week is tight. Moving lower-priority work protects core chapters and Friday Exam prep.",
                        action = AdaptiveProposalAction.POSTPONE_TO_NEXT_WEEK,
                        affectedActivityId = missed.id,
                        affectedActivityTitle = missed.title,
                        proposedTargetDate = nextSat
                    )
                }
                else -> {
                    val compressed = (duration * 2 / 3).coerceAtLeast(30)
                    val target = eligibleRecoveryDays.firstOrNull() ?: todayDate
                    proposals += AdaptiveProposal(
                        id = newProposalId(),
                        title = "Convert '${missed.title}' to ${compressed}m Active Revision",
                        explanation = "Compress high-priority missed work into key formulas & past questions on ${PlannerDateUtils.formatDisplayDate(target)}.",
                        action = AdaptiveProposalAction.CONVERT_TO_REVISION,
                        affectedActivityId = missed.id,
                        affectedActivityTitle = missed.title,
                        proposedTargetDate = target,
                        proposedDurationMinutes = compressed
                    )
                }
            }
        }

        // 2. Overloaded future/today day warnings -> shorten or lighten
        evaluation.dailyBreakdowns
            .filter { it.overloaded && it.plannedDate >= todayDate }
            .take(2)
            .forEach { overloaded ->
                val dayActs = activities.filter {
                    it.plannedDate == overloaded.plannedDate &&
                        it.status == ActivityStatus.PENDING &&
                        it.estimatedDurationMinutes >= 60
                }
                val candidate = dayActs.minByOrNull { it.priority.weight }
                if (candidate != null) {
                    val excess = (overloaded.plannedMinutes - overloaded.usableStudyMinutes).coerceAtLeast(15)
                    val shortened = (candidate.estimatedDurationMinutes - excess).coerceAtLeast(25)
                    if (shortened < candidate.estimatedDurationMinutes) {
                        proposals += AdaptiveProposal(
                            id = newProposalId(),
                            title = "Trim '${candidate.title}' to ${shortened}m on ${PlannerDateUtils.studyDayShortLabel(overloaded.dayOfWeek)}",
                            explanation = "${PlannerDateUtils.formatDisplayDate(overloaded.plannedDate)} is overloaded by ${excess}m compared to your usable study blocks.",
                            action = AdaptiveProposalAction.SHORTEN_DURATION,
                            affectedActivityId = candidate.id,
                            affectedActivityTitle = candidate.title,
                            proposedDurationMinutes = shortened
                        )
                    }
                }
            }

        // 3. Recognize extra completed work today or this week (actual > estimated or extra completed tasks)
        val extraCompleted = activities.filter {
            it.status == ActivityStatus.COMPLETED &&
                (it.actualDurationMinutes ?: 0) > it.estimatedDurationMinutes + 20
        }
        if (extraCompleted.isNotEmpty() && missedOrOverdue.isEmpty()) {
            val nextPending = activities.firstOrNull {
                it.plannedDate >= todayDate && it.status == ActivityStatus.PENDING && it.estimatedDurationMinutes >= 45
            }
            if (nextPending != null) {
                val adjusted = (nextPending.estimatedDurationMinutes - 15).coerceAtLeast(30)
                proposals += AdaptiveProposal(
                    id = newProposalId(),
                    title = "Lighten '${nextPending.title}' after extra completed work",
                    explanation = "You already logged extra study effort beyond estimates. Trimming ${nextPending.title} to ${adjusted}m prevents burnout.",
                    action = AdaptiveProposalAction.MARK_EXTRA_WORK,
                    affectedActivityId = nextPending.id,
                    affectedActivityTitle = nextPending.title,
                    proposedDurationMinutes = adjusted
                )
            }
        }

        // 4. Mandatory Friday Exam safeguard
        val hasFridayExamTask = activities.any {
            it.plannedDate == fridayDate &&
                it.status != ActivityStatus.CANCELLED &&
                (it.activityType == ActivityType.FRIDAY_EXAM || it.activityType == ActivityType.EXAM_PREP)
        }
        if (!hasFridayExamTask && todayDate <= fridayDate) {
            val topSubject = activities
                .filter { it.status != ActivityStatus.CANCELLED }
                .groupBy { it.subjectName }
                .maxByOrNull { it.value.sumOf { a -> a.estimatedDurationMinutes } }
                ?.key ?: "HSC Science"
            proposals += AdaptiveProposal(
                id = newProposalId(),
                title = "Add Friday Weekly Exam Prep ($topSubject)",
                explanation = "Friday is NOVA's mandatory Weekly Exam day. Schedule a dedicated 60m exam & mistake review session.",
                action = AdaptiveProposalAction.ADD_FRIDAY_EXAM_PREP,
                affectedActivityId = null,
                affectedActivityTitle = "Friday Weekly Mock Exam ($topSubject)",
                proposedTargetDate = fridayDate,
                proposedDurationMinutes = 60
            )
        }

        return proposals
    }

    private fun newProposalId(): String =
        "prop_${UUID.randomUUID().toString().replace("-", "").take(10)}"
}
