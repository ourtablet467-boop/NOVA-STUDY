package com.example.ai

import android.graphics.Bitmap
import com.example.domain.model.AdaptiveProposal
import com.example.domain.model.ExtractedPlanDraft
import com.example.domain.model.ImportSourceType
import com.example.domain.model.PlanEvaluation
import com.example.domain.model.Subject
import com.example.domain.model.WeeklyPlan

data class AiPlanEvaluationFeedback(
    val summary: String,
    val recommendations: List<String>
)

interface PlannerAiGateway {
    suspend fun extractPlanFromImages(
        bitmapsWithLabels: List<Pair<String, Bitmap>>,
        existingSubjects: List<Subject>,
        weekStartDate: String,
        todayDhaka: String
    ): Result<ExtractedPlanDraft>

    suspend fun extractPlanFromText(
        rawText: String,
        sourceType: ImportSourceType,
        existingSubjects: List<Subject>,
        weekStartDate: String,
        todayDhaka: String
    ): Result<ExtractedPlanDraft>

    suspend fun evaluateWeeklyPlan(
        plan: WeeklyPlan,
        evaluationContextPrompt: String,
        deterministicEvaluation: PlanEvaluation
    ): Result<AiPlanEvaluationFeedback>

    suspend fun explainAdaptivePlanChange(
        proposal: AdaptiveProposal,
        weekContext: String
    ): Result<String>
}
