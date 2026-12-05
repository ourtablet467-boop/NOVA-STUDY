package com.example.domain.planner

import com.example.domain.model.Subject
import java.util.Locale

/**
 * Matches free-form English and Bangla HSC subject names from OCR/notes against
 * the student's saved Subject catalog without inventing unconfirmed subjects.
 */
object SubjectMatcher {

    data class MatchResult(
        val subject: Subject?,
        val normalizedDisplayName: String,
        val isExactOrAliasMatch: Boolean
    )

    private val aliasMap: Map<String, List<String>> = mapOf(
        "physics 1st paper" to listOf("phy 1", "physics 1", "physics i", "পদার্থ ১", "পদার্থবিজ্ঞান ১", "174"),
        "physics 2nd paper" to listOf("phy 2", "physics 2", "physics ii", "পদার্থ ২", "পদার্থবিজ্ঞান ২", "175"),
        "chemistry 1st paper" to listOf("chem 1", "chemistry 1", "রসায়ন ১", "রসায়ন ১", "176"),
        "chemistry 2nd paper" to listOf("chem 2", "chemistry 2", "রসায়ন ২", "রসায়ন ২", "177"),
        "higher math 1st paper" to listOf("math 1", "hmath 1", "hm 1", "higher math 1", "উচ্চতর গণিত ১", "গণিত ১", "265"),
        "higher math 2nd paper" to listOf("math 2", "hmath 2", "hm 2", "higher math 2", "উচ্চতর গণিত ২", "গণিত ২", "266"),
        "biology 1st paper" to listOf("bio 1", "botany", "biology 1", "জীববিজ্ঞান ১", "উদ্ভিদবিজ্ঞান", "178"),
        "biology 2nd paper" to listOf("bio 2", "zoology", "biology 2", "জীববিজ্ঞান ২", "প্রাণিবিজ্ঞান", "179"),
        "ict" to listOf("ict", "information", "তথ্য ও যোগাযোগ", "আইসিটি", "275"),
        "bangla" to listOf("bangla", "bengali", "বাংলা", "101", "102"),
        "english" to listOf("english", "eng", "ইংরেজি", "107", "108")
    )

    private val generalSubjectHints: Map<String, String> = mapOf(
        "physics" to "physics",
        "পদার্থ" to "physics",
        "chemistry" to "chemistry",
        "রসায়ন" to "chemistry",
        "রসায়ন" to "chemistry",
        "math" to "higher math",
        "গণিত" to "higher math",
        "biology" to "biology",
        "জীববিজ্ঞান" to "biology",
        "ict" to "ict",
        "bangla" to "bangla",
        "বাংলা" to "bangla",
        "english" to "english",
        "ইংরেজি" to "english"
    )

    fun matchSubject(rawText: String, userSubjects: List<Subject>): MatchResult {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return MatchResult(null, "General Study", false)

        val lower = cleaned.lowercase(Locale.US)

        // 1. Direct name or code match
        userSubjects.firstOrNull { subj ->
            subj.name.equals(cleaned, ignoreCase = true) ||
                (subj.code.isNotBlank() && subj.code.equals(cleaned, ignoreCase = true))
        }?.let { return MatchResult(it, it.name, true) }

        // 2. Alias map lookup -> match to user's corresponding subject
        for ((canonical, aliases) in aliasMap) {
            if (lower == canonical || aliases.any { alias -> lower.contains(alias) }) {
                userSubjects.firstOrNull { subj ->
                    subj.name.lowercase(Locale.US) == canonical ||
                        subj.name.lowercase(Locale.US).contains(canonical.substringBefore(" ")) &&
                        (
                            canonical.contains("1st") && subj.name.contains("1st", ignoreCase = true) ||
                                canonical.contains("2nd") && subj.name.contains("2nd", ignoreCase = true) ||
                                (!canonical.contains("1st") && !canonical.contains("2nd"))
                            )
                }?.let { return MatchResult(it, it.name, true) }
            }
        }

        // 3. Partial prefix / general family match (prefers 1st paper or first matching subject only if unambiguous)
        val familyMatches = userSubjects.filter { subj ->
            val subjLower = subj.name.lowercase(Locale.US)
            subjLower.contains(lower) || lower.contains(subjLower) ||
                generalSubjectHints.any { (hint, family) -> lower.contains(hint) && subjLower.contains(family) }
        }
        if (familyMatches.size == 1) {
            return MatchResult(familyMatches.first(), familyMatches.first().name, true)
        }

        return MatchResult(null, cleaned, false)
    }
}
