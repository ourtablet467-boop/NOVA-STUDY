package com.example.domain.planner

import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Enforces Bangladesh Standard Time (Asia/Dhaka) and the fixed academic week:
 * Saturday -> Sunday -> Monday -> Tuesday -> Wednesday -> Thursday -> Friday (Mandatory Exam Day).
 * Uses Calendar/SimpleDateFormat so it executes safely on Android API 24+ and local JVM tests.
 */
object PlannerDateUtils {
    private val dhakaTz: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private fun isoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = dhakaTz
            isLenient = false
        }

    private fun shortDisplayFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE, dd MMM", Locale.US).apply {
            timeZone = dhakaTz
        }

    private fun rangeFormat(): SimpleDateFormat =
        SimpleDateFormat("dd MMM", Locale.US).apply {
            timeZone = dhakaTz
        }

    fun todayDhaka(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(dhakaTz, Locale.US)
        cal.timeInMillis = nowMillis
        return isoFormat().format(cal.time)
    }

    fun parseIsoToCalendar(dateStr: String): Calendar? {
        val trimmed = dateStr.trim()
        if (!ISO_DATE_REGEX.matches(trimmed)) return null
        return try {
            val parsed = isoFormat().parse(trimmed) ?: return null
            Calendar.getInstance(dhakaTz, Locale.US).apply {
                time = parsed
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun saturdayOfWeek(dateStr: String): String {
        val cal = parseIsoToCalendar(dateStr) ?: parseIsoToCalendar(todayDhaka())!!
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY) {
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        return isoFormat().format(cal.time)
    }

    fun fridayOfWeek(weekStartSaturday: String): String {
        val sat = saturdayOfWeek(weekStartSaturday)
        val cal = parseIsoToCalendar(sat)!!
        cal.add(Calendar.DAY_OF_MONTH, 6)
        return isoFormat().format(cal.time)
    }

    fun shiftWeek(weekStartSaturday: String, weekOffset: Int): String {
        val sat = saturdayOfWeek(weekStartSaturday)
        val cal = parseIsoToCalendar(sat)!!
        cal.add(Calendar.DAY_OF_MONTH, weekOffset * 7)
        return isoFormat().format(cal.time)
    }

    fun addDays(dateStr: String, days: Int): String? {
        val cal = parseIsoToCalendar(dateStr) ?: return null
        cal.add(Calendar.DAY_OF_MONTH, days)
        return isoFormat().format(cal.time)
    }

    fun sevenDaysOfWeek(weekStartSaturday: String): List<Pair<StudyDayOfWeek, String>> {
        val sat = saturdayOfWeek(weekStartSaturday)
        val cal = parseIsoToCalendar(sat)!!
        val orderedDays = listOf(
            StudyDayOfWeek.SATURDAY,
            StudyDayOfWeek.SUNDAY,
            StudyDayOfWeek.MONDAY,
            StudyDayOfWeek.TUESDAY,
            StudyDayOfWeek.WEDNESDAY,
            StudyDayOfWeek.THURSDAY,
            StudyDayOfWeek.FRIDAY_EXAM
        )
        return orderedDays.map { studyDay ->
            val date = isoFormat().format(cal.time)
            cal.add(Calendar.DAY_OF_MONTH, 1)
            studyDay to date
        }
    }

    fun dayOfWeekForDate(dateStr: String): StudyDayOfWeek? {
        val cal = parseIsoToCalendar(dateStr) ?: return null
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> StudyDayOfWeek.SATURDAY
            Calendar.SUNDAY -> StudyDayOfWeek.SUNDAY
            Calendar.MONDAY -> StudyDayOfWeek.MONDAY
            Calendar.TUESDAY -> StudyDayOfWeek.TUESDAY
            Calendar.WEDNESDAY -> StudyDayOfWeek.WEDNESDAY
            Calendar.THURSDAY -> StudyDayOfWeek.THURSDAY
            Calendar.FRIDAY -> StudyDayOfWeek.FRIDAY_EXAM
            else -> null
        }
    }

    fun isValidWeekRange(weekStartDate: String, weekEndDate: String): Boolean {
        val startDay = dayOfWeekForDate(weekStartDate)
        val endDay = dayOfWeekForDate(weekEndDate)
        if (startDay != StudyDayOfWeek.SATURDAY || endDay != StudyDayOfWeek.FRIDAY_EXAM) return false
        return fridayOfWeek(weekStartDate) == weekEndDate
    }

    /**
     * Future-day execution (marking future tasks complete or opening future daily checklist)
     * is locked until the calendar day arrives.
     * Note: Planning/editing future days in the Weekly Plan Review/Editor remains unlocked.
     */
    fun isFutureExecutionLocked(plannedDate: String, todayDate: String = todayDhaka()): Boolean {
        val target = parseIsoToCalendar(plannedDate) ?: return false
        val today = parseIsoToCalendar(todayDate) ?: return false
        return target.after(today)
    }

    fun isPastDate(plannedDate: String, todayDate: String = todayDhaka()): Boolean {
        val target = parseIsoToCalendar(plannedDate) ?: return false
        val today = parseIsoToCalendar(todayDate) ?: return false
        return target.before(today)
    }

    fun formatDisplayDate(dateStr: String): String {
        val cal = parseIsoToCalendar(dateStr) ?: return dateStr
        return shortDisplayFormat().format(cal.time)
    }

    fun formatWeekRangeLabel(weekStartSaturday: String): String {
        val startCal = parseIsoToCalendar(weekStartSaturday) ?: return weekStartSaturday
        val endCal = parseIsoToCalendar(fridayOfWeek(weekStartSaturday)) ?: return weekStartSaturday
        val fmt = rangeFormat()
        return "${fmt.format(startCal.time)} – ${fmt.format(endCal.time)}"
    }

    fun studyDayLabel(day: StudyDayOfWeek, bangla: Boolean = false): String = when (day) {
        StudyDayOfWeek.SATURDAY -> if (bangla) "শনিবার" else "Saturday"
        StudyDayOfWeek.SUNDAY -> if (bangla) "রবিবার" else "Sunday"
        StudyDayOfWeek.MONDAY -> if (bangla) "সোমবার" else "Monday"
        StudyDayOfWeek.TUESDAY -> if (bangla) "মঙ্গলবার" else "Tuesday"
        StudyDayOfWeek.WEDNESDAY -> if (bangla) "বুধবার" else "Wednesday"
        StudyDayOfWeek.THURSDAY -> if (bangla) "বৃহস্পতিবার" else "Thursday"
        StudyDayOfWeek.FRIDAY_EXAM -> if (bangla) "শুক্রবার (পরীক্ষা)" else "Friday (Exam)"
    }

    fun studyDayShortLabel(day: StudyDayOfWeek): String = when (day) {
        StudyDayOfWeek.SATURDAY -> "Sat"
        StudyDayOfWeek.SUNDAY -> "Sun"
        StudyDayOfWeek.MONDAY -> "Mon"
        StudyDayOfWeek.TUESDAY -> "Tue"
        StudyDayOfWeek.WEDNESDAY -> "Wed"
        StudyDayOfWeek.THURSDAY -> "Thu"
        StudyDayOfWeek.FRIDAY_EXAM -> "Fri ★"
    }

    /**
     * Resolves an explicit ISO date or unambiguous day-of-week name inside [weekStartSaturday].
     * Ambiguous hints like "soon", "next week", "later", or empty strings return (null to true)
     * so NOVA never fabricates dates silently.
     */
    fun resolveDateHintWithinWeek(
        rawHint: String,
        weekStartSaturday: String,
        todayStr: String = todayDhaka()
    ): Pair<String?, Boolean> {
        val normalized = rawHint.trim()
        if (normalized.isEmpty()) return null to true

        if (ISO_DATE_REGEX.matches(normalized)) {
            return if (parseIsoToCalendar(normalized) != null) normalized to false else null to true
        }

        val lower = normalized.lowercase(Locale.US)
        if (lower == "today" || lower == "আজ" || lower == "আজকে") {
            return todayStr to false
        }
        if (lower == "tomorrow" || lower == "আগামীকাল") {
            return addDays(todayStr, 1) to false
        }

        val weekDays = sevenDaysOfWeek(weekStartSaturday).associate { it.first to it.second }
        return when {
            "sat" in lower || "শনি" in lower -> weekDays[StudyDayOfWeek.SATURDAY] to false
            "sun" in lower || "রবি" in lower -> weekDays[StudyDayOfWeek.SUNDAY] to false
            "mon" in lower || "সোম" in lower -> weekDays[StudyDayOfWeek.MONDAY] to false
            "tue" in lower || "মঙ্গল" in lower -> weekDays[StudyDayOfWeek.TUESDAY] to false
            "wed" in lower || "বুধ" in lower -> weekDays[StudyDayOfWeek.WEDNESDAY] to false
            "thu" in lower || "বৃহ" in lower -> weekDays[StudyDayOfWeek.THURSDAY] to false
            "fri" in lower || "শুক্র" in lower -> weekDays[StudyDayOfWeek.FRIDAY_EXAM] to false
            else -> null to true
        }
    }

    fun parseTime24ToMinutes(time24: String): Int? {
        val match = TIME_24_REGEX.matchEntire(time24.trim()) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    /**
     * Parses time slot strings such as "07:00-08:30", "7:00 PM - 8:30 PM", "19:00 - 20:15"
     * into minute-of-day intervals for deterministic overlap detection.
     */
    fun parseTimeSlotInterval(slot: String?): IntRange? {
        val raw = slot?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val parts = raw.split("-", "to", "–").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size != 2) return null
        val start = parseFlexibleClockToMinutes(parts[0]) ?: return null
        val end = parseFlexibleClockToMinutes(parts[1]) ?: return null
        return if (end > start) start..end else null
    }

    private fun parseFlexibleClockToMinutes(token: String): Int? {
        parseTime24ToMinutes(token)?.let { return it }
        val match = CLOCK_12_REGEX.matchEntire(token.trim().uppercase(Locale.US)) ?: return null
        val rawHour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val mer = match.groupValues[3]
        if (rawHour !in 1..12 || minute !in 0..59) return null
        val hour24 = when {
            mer == "AM" && rawHour == 12 -> 0
            mer == "AM" -> rawHour
            mer == "PM" && rawHour == 12 -> 12
            else -> rawHour + 12
        }
        return hour24 * 60 + minute
    }

    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val TIME_24_REGEX = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")
    private val CLOCK_12_REGEX = Regex("^(\\d{1,2})(?::([0-5]\\d))?\\s*(AM|PM)$")
}
