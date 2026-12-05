package com.example

import com.example.ai.NovaAiService
import com.example.domain.model.AcademicActivity
import com.example.domain.model.ExtractionConfidence
import com.example.domain.model.FutureModuleContracts.PlannerInputMethod
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.ImportSourceType
import com.example.domain.model.ScheduleBlock
import com.example.domain.model.ScheduleBlockType
import com.example.domain.model.Subject
import com.example.domain.model.WeeklyPlan
import com.example.domain.planner.SubjectMatcher
import com.example.domain.validation.PlannerValidators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlannerImportAndValidationTest {

    private val sampleSubjects = listOf(
        Subject(id = "s_phy1", userId = "u1", name = "Physics 1st Paper", code = "174"),
        Subject(id = "s_chem2", userId = "u1", name = "Chemistry 2nd Paper", code = "177"),
        Subject(id = "s_ict", userId = "u1", name = "ICT", code = "275")
    )

    @Test
    fun `parsePlanDraftJson never fabricates missing or ambiguous dates and flags uncertainty`() {
        val rawJson = """
            {
              "suggestedTitle": "HSC Week 12",
              "rawTranscription": "Phy 1 Newton laws Mon\nOrganic Chem next week (smudged)",
              "warnings": ["Bottom corner partially smudged"],
              "activities": [
                {
                  "title": "Newtonian Mechanics Practice",
                  "subjectRaw": "Phy 1",
                  "chapterOrTopic": "Ch 4",
                  "plannedDate": "UNKNOWN",
                  "dayHintRaw": "Monday",
                  "activityType": "PROBLEM_SOLVING",
                  "priority": "HIGH",
                  "estimatedDurationMinutes": 60,
                  "preferredTimeSlot": "19:00-20:00",
                  "confidence": "HIGH",
                  "uncertaintyNote": "",
                  "rawSourceLine": "Phy 1 Newton laws Mon"
                },
                {
                  "title": "Organic Chemistry Revision",
                  "subjectRaw": "Chem 2",
                  "chapterOrTopic": "Alkanes",
                  "plannedDate": "UNKNOWN",
                  "dayHintRaw": "next week sometime",
                  "activityType": "REVISION",
                  "priority": "MEDIUM",
                  "estimatedDurationMinutes": 0,
                  "preferredTimeSlot": "",
                  "confidence": "LOW",
                  "uncertaintyNote": "Handwriting faded on date",
                  "rawSourceLine": "Organic Chem next week"
                }
              ]
            }
        """.trimIndent()

        val draft = NovaAiService.parsePlanDraftJson(
            rawJson = rawJson,
            jobId = "job_test",
            sourceType = ImportSourceType.CAMERA_CAPTURE,
            existingSubjects = sampleSubjects,
            weekStartDate = "2026-12-05",
            todayDhaka = "2026-12-05"
        )

        assertNotNull(draft)
        draft!!
        assertEquals(2, draft.activities.size)
        assertTrue(draft.hasAmbiguousDates)

        val first = draft.activities[0]
        assertEquals("s_phy1", first.matchedSubjectId)
        assertEquals("2026-12-07", first.plannedDate) // Unambiguous Monday inside week
        assertEquals(60, first.estimatedDurationMinutes)

        val second = draft.activities[1]
        assertEquals("s_chem2", second.matchedSubjectId)
        assertNull(second.plannedDate) // Never fabricated!
        assertNull(second.estimatedDurationMinutes) // 0 means unspecified, never fabricated
        assertEquals(ExtractionConfidence.LOW, second.confidence)
        assertTrue(second.requiresManualClarification)
        assertTrue(second.uncertaintyNote.contains("Handwriting faded"))
    }

    @Test
    fun `parsePlanDraftJson returns null on malformed json`() {
        val result = NovaAiService.parsePlanDraftJson(
            rawJson = "not-valid-json{{{",
            jobId = "job_bad",
            sourceType = ImportSourceType.TEXT_NOTE,
            existingSubjects = sampleSubjects,
            weekStartDate = "2026-12-05",
            todayDhaka = "2026-12-05"
        )
        assertNull(result)
    }

    @Test
    fun `subject matcher maps English and Bangla aliases without inventing unknown subjects`() {
        val bnPhysics = SubjectMatcher.matchSubject("পদার্থ ১", sampleSubjects)
        assertEquals("s_phy1", bnPhysics.subject?.id)
        assertTrue(bnPhysics.isExactOrAliasMatch)

        val ictCode = SubjectMatcher.matchSubject("275", sampleSubjects)
        assertEquals("s_ict", ictCode.subject?.id)

        val unknown = SubjectMatcher.matchSubject("Sanskrit Literature", sampleSubjects)
        assertNull(unknown.subject)
        assertFalse(unknown.isExactOrAliasMatch)
    }

    @Test
    fun `planner validators reject non Sat-Fri ranges invalid durations and duplicate activities`() {
        val badWeek = WeeklyPlan(
            id = "p1",
            userId = "u1",
            weekStartDate = "2026-12-05",
            weekEndDate = "2026-12-10", // Thursday instead of Friday
            title = "Short Week",
            sourceInputMethod = PlannerInputMethod.CAMERA_CAPTURE
        )
        assertFalse(PlannerValidators.validateWeeklyPlan(badWeek).isValid)

        val badBlock = ScheduleBlock(
            id = "b1",
            userId = "u1",
            title = "Sleep",
            blockType = ScheduleBlockType.SLEEP,
            startTime24 = "23:00",
            endTime24 = "06:00",
            daysOfWeek = listOf(StudyDayOfWeek.SATURDAY)
        )
        assertFalse(PlannerValidators.validateScheduleBlock(badBlock).isValid)

        val act1 = AcademicActivity(
            id = "a1",
            userId = "u1",
            weeklyPlanId = "p1",
            plannedDate = "2026-12-05",
            dayOfWeek = StudyDayOfWeek.SATURDAY,
            subjectName = "Physics 1st Paper",
            title = "Solve Vector MCQs",
            estimatedDurationMinutes = 45
        )
        assertTrue(PlannerValidators.validateActivity(act1).isValid)
        assertNotNull(
            PlannerValidators.findDuplicateActivity(
                existing = listOf(act1),
                plannedDate = "2026-12-05",
                subjectName = " physics 1st paper ",
                title = "solve vector mcqs"
            )
        )
    }
}
