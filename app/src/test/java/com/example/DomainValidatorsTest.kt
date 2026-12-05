package com.example

import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.AccountabilityMode
import com.example.domain.model.CommunicationStyle
import com.example.domain.model.LanguageOption
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.domain.model.PersonalMemory
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.validation.DomainValidators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainValidatorsTest {

    @Test
    fun `rejects completed chapters exceeding total chapters`() {
        val invalid = Subject(
            id = "subj_1",
            userId = "u1",
            name = "Physics 1st Paper",
            totalChapters = 10,
            completedChapters = 11
        )
        val res = DomainValidators.validateSubject(invalid)
        assertFalse(res.isValid)
        assertNotNull(res.errorMessage)
    }

    @Test
    fun `rejects marks obtained exceeding max marks`() {
        val invalid = AcademicRecord(
            id = "rec_1",
            userId = "u1",
            examName = "Half Yearly",
            examDate = "2026-08",
            subjectName = "Higher Math 1st Paper",
            marksObtained = 105.0,
            maxMarks = 100.0
        )
        val res = DomainValidators.validateAcademicRecord(invalid)
        assertFalse(res.isValid)
    }

    @Test
    fun `rejects invalid exam year and excessive study hours`() {
        val badProfile = AcademicProfile(userId = "u1", displayName = "Sefat", examYear = 2019)
        assertFalse(DomainValidators.validateAcademicProfile(badProfile).isValid)

        val badSchedule = ScheduleProfile(userId = "u1", dailyAvailableHours = 21.0)
        assertFalse(DomainValidators.validateScheduleProfile(badSchedule).isValid)
    }

    @Test
    fun `deduplicates personal memories across case and extra spaces`() {
        val existing = listOf(
            PersonalMemory(
                id = "m1",
                userId = "u1",
                category = MemoryCategory.ACADEMIC,
                title = "Weak  in  Integration",
                value = "Needs extra practice",
                sourceType = MemorySourceType.USER_PROVIDED
            )
        )
        val match = DomainValidators.findDuplicateMemory(
            existing = existing,
            category = MemoryCategory.ACADEMIC,
            title = "weak in integration"
        )
        assertNotNull(match)
        assertEquals("m1", match?.id)

        val differentCategory = DomainValidators.findDuplicateMemory(
            existing = existing,
            category = MemoryCategory.SCHEDULE,
            title = "weak in integration"
        )
        assertNull(differentCategory)
    }

    @Test
    fun `computes profile completeness accurately across 6 pillars`() {
        val full = DomainValidators.computeProfileCompleteness(
            profile = AcademicProfile(userId = "u1", displayName = "Sefat", mainTarget = "GPA 5.00"),
            schedule = ScheduleProfile(userId = "u1", dailyAvailableHours = 5.0),
            subjects = listOf(Subject(id = "s1", userId = "u1", name = "Physics 1st Paper")),
            memories = listOf(
                PersonalMemory(
                    id = "m1",
                    userId = "u1",
                    category = MemoryCategory.GOAL,
                    title = "Goal",
                    value = "BUET",
                    sourceType = MemorySourceType.USER_PROVIDED,
                    confirmedByUser = true
                )
            ),
            records = listOf(
                AcademicRecord(
                    id = "r1",
                    userId = "u1",
                    examName = "Class Test",
                    examDate = "2026-08",
                    subjectName = "Physics",
                    marksObtained = 42.0,
                    maxMarks = 50.0
                )
            )
        )
        assertEquals(100, full.percent)
        assertTrue(full.missingItems.isEmpty())
    }

    @Test
    fun `safe enum fallbacks prevent crashes on unknown remote values`() {
        assertEquals(LanguageOption.BILINGUAL, LanguageOption.fromCode("unknown_lang"))
        assertEquals(AccountabilityMode.STRICT, AccountabilityMode.fromRaw("UNKNOWN_MODE"))
        assertEquals(CommunicationStyle.WITTY_SARCASTIC, CommunicationStyle.fromRaw(null))
        assertEquals(MemorySourceType.USER_PROVIDED, MemorySourceType.fromRaw("UNKNOWN_SOURCE"))
    }
}
