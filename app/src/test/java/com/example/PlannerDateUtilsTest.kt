package com.example

import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.planner.PlannerDateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlannerDateUtilsTest {

    @Test
    fun `saturday to friday week boundaries resolve accurately from any weekday`() {
        // 2026-12-05 is Saturday, 2026-12-08 is Tuesday, 2026-12-11 is Friday
        val satFromSat = PlannerDateUtils.saturdayOfWeek("2026-12-05")
        val satFromTue = PlannerDateUtils.saturdayOfWeek("2026-12-08")
        val satFromFri = PlannerDateUtils.saturdayOfWeek("2026-12-11")

        assertEquals("2026-12-05", satFromSat)
        assertEquals("2026-12-05", satFromTue)
        assertEquals("2026-12-05", satFromFri)
        assertEquals("2026-12-11", PlannerDateUtils.fridayOfWeek(satFromTue))
        assertTrue(PlannerDateUtils.isValidWeekRange("2026-12-05", "2026-12-11"))
        assertFalse(PlannerDateUtils.isValidWeekRange("2026-12-05", "2026-12-10"))

        val sevenDays = PlannerDateUtils.sevenDaysOfWeek("2026-12-05")
        assertEquals(7, sevenDays.size)
        assertEquals(StudyDayOfWeek.SATURDAY to "2026-12-05", sevenDays.first())
        assertEquals(StudyDayOfWeek.FRIDAY_EXAM to "2026-12-11", sevenDays.last())
    }

    @Test
    fun `shiftWeek moves across adjacent Saturday to Friday weeks`() {
        assertEquals("2026-12-12", PlannerDateUtils.shiftWeek("2026-12-05", 1))
        assertEquals("2026-11-28", PlannerDateUtils.shiftWeek("2026-12-05", -1))
    }

    @Test
    fun `future execution is locked only after today`() {
        val today = "2026-12-08"
        assertFalse(PlannerDateUtils.isFutureExecutionLocked("2026-12-07", today))
        assertFalse(PlannerDateUtils.isFutureExecutionLocked("2026-12-08", today))
        assertTrue(PlannerDateUtils.isFutureExecutionLocked("2026-12-09", today))
    }

    @Test
    fun `ambiguous date hints return null so dates are never fabricated`() {
        val weekSat = "2026-12-05"
        val (soonDate, soonAmbiguous) = PlannerDateUtils.resolveDateHintWithinWeek("soon", weekSat, "2026-12-06")
        assertNull(soonDate)
        assertTrue(soonAmbiguous)

        val (nextWeekDate, nextWeekAmbiguous) = PlannerDateUtils.resolveDateHintWithinWeek("next week sometime", weekSat, "2026-12-06")
        assertNull(nextWeekDate)
        assertTrue(nextWeekAmbiguous)

        val (friDate, friAmbiguous) = PlannerDateUtils.resolveDateHintWithinWeek("Friday exam", weekSat, "2026-12-06")
        assertEquals("2026-12-11", friDate)
        assertFalse(friAmbiguous)
    }

    @Test
    fun `parses 24h and 12h time slot intervals cleanly`() {
        val morning = PlannerDateUtils.parseTimeSlotInterval("08:30 - 10:00")
        assertEquals(510..600, morning)

        val evening = PlannerDateUtils.parseTimeSlotInterval("7:00 PM - 8:30 PM")
        assertEquals((19 * 60)..(20 * 60 + 30), evening)

        assertNull(PlannerDateUtils.parseTimeSlotInterval("21:00 - 19:00"))
    }
}
