package com.example

import com.example.domain.model.AcademicActivity
import com.example.domain.model.AcademicRecord
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityStatus
import com.example.domain.model.ActivityType
import com.example.domain.model.AdaptiveProposalAction
import com.example.domain.model.FutureModuleContracts.PlanSufficiencyVerdict
import com.example.domain.model.FutureModuleContracts.PlannerInputMethod
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.ScheduleBlock
import com.example.domain.model.ScheduleBlockType
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SubjectDifficulty
import com.example.domain.model.WeeklyPlan
import com.example.domain.planner.AdaptiveScheduler
import com.example.domain.planner.PlanCapacityEngine
import com.example.domain.planner.PlannerDateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanCapacityAndAdaptiveTest {

    private val weekSat = "2026-12-05"
    private val weekFri = "2026-12-11"

    private fun basePlan() = WeeklyPlan(
        id = "plan_1",
        userId = "u1",
        weekStartDate = weekSat,
        weekEndDate = weekFri,
        title = "HSC Science Test Week",
        sourceInputMethod = PlannerInputMethod.KEEP_STYLE_WRITE_PLAN
    )

    @Test
    fun `flags unconfirmed schedule defaults when no confirmed schedule blocks exist`() {
        val eval = PlanCapacityEngine.evaluate(
            plan = basePlan(),
            activities = listOf(
                AcademicActivity(
                    id = "a1",
                    userId = "u1",
                    weeklyPlanId = "plan_1",
                    plannedDate = "2026-12-05",
                    dayOfWeek = StudyDayOfWeek.SATURDAY,
                    subjectName = "Physics 1st Paper",
                    title = "Vectors Ch 2",
                    estimatedDurationMinutes = 90
                )
            ),
            scheduleBlocks = emptyList(),
            scheduleProfile = ScheduleProfile(userId = "u1", dailyAvailableHours = 4.0),
            subjects = emptyList(),
            records = emptyList()
        )
        assertTrue(eval.hasUnconfirmedScheduleDefaults)
        assertTrue(eval.deterministicFindings.any { it.contains("not yet confirmed") })
    }

    @Test
    fun `unions overlapping fixed schedule blocks and detects activity slot collisions`() {
        val allDays = StudyDayOfWeek.entries.toList()
        val blocks = listOf(
            // Overlapping sleep + morning blocks should union cleanly without double subtracting
            ScheduleBlock(
                id = "b1",
                userId = "u1",
                title = "Night Sleep",
                blockType = ScheduleBlockType.SLEEP,
                startTime24 = "00:00",
                endTime24 = "07:00",
                daysOfWeek = allDays
            ),
            ScheduleBlock(
                id = "b2",
                userId = "u1",
                title = "College",
                blockType = ScheduleBlockType.COLLEGE,
                startTime24 = "08:00",
                endTime24 = "14:00",
                daysOfWeek = listOf(StudyDayOfWeek.SATURDAY, StudyDayOfWeek.SUNDAY)
            ),
            ScheduleBlock(
                id = "b3",
                userId = "u1",
                title = "Evening Rest",
                blockType = ScheduleBlockType.SLEEP,
                startTime24 = "22:30",
                endTime24 = "23:59",
                daysOfWeek = allDays
            )
        )

        val overlappingActivities = listOf(
            AcademicActivity(
                id = "a1",
                userId = "u1",
                weeklyPlanId = "plan_1",
                plannedDate = "2026-12-05",
                dayOfWeek = StudyDayOfWeek.SATURDAY,
                subjectName = "Physics 1st Paper",
                title = "Vectors during college",
                preferredTimeSlot = "09:00-10:30",
                estimatedDurationMinutes = 90
            ),
            AcademicActivity(
                id = "a2",
                userId = "u1",
                weeklyPlanId = "plan_1",
                plannedDate = "2026-12-05",
                dayOfWeek = StudyDayOfWeek.SATURDAY,
                subjectName = "Chemistry 1st Paper",
                title = "Atomic Structure",
                preferredTimeSlot = "10:00-11:00",
                estimatedDurationMinutes = 60
            )
        )

        val eval = PlanCapacityEngine.evaluate(
            plan = basePlan(),
            activities = overlappingActivities,
            scheduleBlocks = blocks,
            scheduleProfile = null,
            subjects = listOf(
                Subject(
                    id = "s1",
                    userId = "u1",
                    name = "Higher Math 1st Paper",
                    difficulty = SubjectDifficulty.CRITICAL,
                    understandingLevel = 2
                )
            ),
            records = listOf(
                AcademicRecord(
                    id = "r1",
                    userId = "u1",
                    examName = "CT-1",
                    examDate = "2026-11",
                    subjectName = "Higher Math 1st Paper",
                    marksObtained = 24.0,
                    maxMarks = 50.0
                )
            )
        )

        assertFalse(eval.hasUnconfirmedScheduleDefaults)
        assertTrue(eval.overlapWarnings.any { it.contains("College") })
        assertTrue(eval.overlapWarnings.any { it.contains("Atomic Structure") })
        assertTrue(eval.deterministicFindings.any { it.contains("Friday is mandatory Weekly Exam day") })
        assertTrue(eval.deterministicFindings.any { it.contains("Higher Math 1st Paper") })
        assertNotEquals(PlanSufficiencyVerdict.APPROPRIATE, eval.verdict)
    }

    @Test
    fun `adaptive scheduler distributes overdue tasks without dumping all on tomorrow and protects Friday`() {
        val seven = PlannerDateUtils.sevenDaysOfWeek(weekSat)
        val todayStr = seven[1].second // Sunday 2026-12-06
        val tomorrowStr = seven[2].second // Monday 2026-12-07

        // Saturday has 2 missed tasks; Monday is nearly full; Wednesday & Thursday have free capacity
        val activities = listOf(
            AcademicActivity(
                id = "missed_1",
                userId = "u1",
                weeklyPlanId = "plan_1",
                plannedDate = weekSat,
                dayOfWeek = StudyDayOfWeek.SATURDAY,
                subjectName = "Physics 1st Paper",
                title = "Missed Physics Ch 3",
                priority = ActivityPriority.HIGH,
                estimatedDurationMinutes = 60,
                status = ActivityStatus.PENDING
            ),
            AcademicActivity(
                id = "missed_2",
                userId = "u1",
                weeklyPlanId = "plan_1",
                plannedDate = weekSat,
                dayOfWeek = StudyDayOfWeek.SATURDAY,
                subjectName = "Chemistry 1st Paper",
                title = "Missed Chem Notes",
                priority = ActivityPriority.MEDIUM,
                estimatedDurationMinutes = 60,
                status = ActivityStatus.PENDING
            ),
            AcademicActivity(
                id = "mon_heavy",
                userId = "u1",
                weeklyPlanId = "plan_1",
                plannedDate = tomorrowStr,
                dayOfWeek = StudyDayOfWeek.MONDAY,
                subjectName = "Higher Math 1st Paper",
                title = "Full Monday Math Block",
                estimatedDurationMinutes = 230,
                status = ActivityStatus.PENDING
            )
        )

        val eval = PlanCapacityEngine.evaluate(
            plan = basePlan(),
            activities = activities,
            scheduleBlocks = emptyList(),
            scheduleProfile = ScheduleProfile(userId = "u1", dailyAvailableHours = 4.0),
            subjects = emptyList(),
            records = emptyList()
        )

        val proposals = AdaptiveScheduler.generateProposals(
            plan = basePlan(),
            activities = activities,
            evaluation = eval,
            todayDate = todayStr
        )

        val movedDates = proposals
            .filter { it.action == AdaptiveProposalAction.MOVE_DATE }
            .mapNotNull { it.proposedTargetDate }

        // Neither missed task should be dumped onto overloaded Monday, and Friday stays protected
        assertTrue(movedDates.isNotEmpty())
        assertTrue(movedDates.none { it == tomorrowStr })
        assertTrue(movedDates.none { it == weekFri })
        assertTrue(proposals.any { it.action == AdaptiveProposalAction.ADD_FRIDAY_EXAM_PREP && it.proposedTargetDate == weekFri })
    }
}
