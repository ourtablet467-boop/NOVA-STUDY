package com.example.domain.model

enum class NovaExpression(val label: String) {
    IDLE("Observing"),
    BLINK("Attentive"),
    LOOKING_AROUND("Scanning"),
    GREETING("Greeting"),
    THINKING("Analyzing"),
    STUDYING("Studying"),
    HAPPY("Pleased"),
    PROUD("Proud"),
    DISAPPOINTED("Disappointed"),
    CRYING("Heartbroken"),
    FRUSTRATED("Frustrated"),
    SUSPICIOUS("Suspicious"),
    SIDE_EYE("Side-Eye"),
    SARCASTIC("Sarcastic"),
    MOTIVATING("Motivating"),
    DANCING("Vibing"),
    CELEBRATING("Celebrating"),
    SLEEPING("Resting"),
    WELCOME_BACK("Welcome Back"),
    VICTORY("Victory"),
    ACADEMIC_SETBACK("Setback Alert"),
    WEEKLY_REVIEW("Weekly Review")
}

enum class NovaPresentationLevel {
    CONTEXTUAL,
    INTERACTIVE,
    FULL_SCREEN
}

enum class NovaSceneType(
    val titleEn: String,
    val titleBn: String,
    val defaultExpression: NovaExpression,
    val primaryActionLabel: String
) {
    WELCOME(
        titleEn = "NOVA Reporting For Duty",
        titleBn = "NOVA প্রস্তুত",
        defaultExpression = NovaExpression.WELCOME_BACK,
        primaryActionLabel = "Let's Get Serious"
    ),
    ACHIEVEMENT(
        titleEn = "Target Crushed",
        titleBn = "লক্ষ্য অর্জিত",
        defaultExpression = NovaExpression.VICTORY,
        primaryActionLabel = "Keep Momentum"
    ),
    DISAPPOINTMENT(
        titleEn = "Reality Check",
        titleBn = "বাস্তবতা যাচাই",
        defaultExpression = NovaExpression.CRYING,
        primaryActionLabel = "Fix It Now"
    ),
    MOTIVATION(
        titleEn = "Lock In, HSC 2027",
        titleBn = "মনোযোগ দাও",
        defaultExpression = NovaExpression.MOTIVATING,
        primaryActionLabel = "Back To Work"
    ),
    WEEKLY_REVIEW(
        titleEn = "Weekly Performance Review",
        titleBn = "সাপ্তাহিক মূল্যায়ন",
        defaultExpression = NovaExpression.WEEKLY_REVIEW,
        primaryActionLabel = "Inspect Metrics"
    ),
    FRIDAY_EXAM(
        titleEn = "Friday Examination Briefing",
        titleBn = "শুক্রবারের পরীক্ষা",
        defaultExpression = NovaExpression.STUDYING,
        primaryActionLabel = "Review Scope"
    )
}

data class NovaScenePayload(
    val sceneType: NovaSceneType,
    val expression: NovaExpression = sceneType.defaultExpression,
    val headline: String,
    val message: String,
    val actionLabel: String = sceneType.primaryActionLabel,
    val metricTag: String? = null,
    val canDismiss: Boolean = true
)

data class NovaContextualState(
    val expression: NovaExpression,
    val headline: String,
    val message: String
)
