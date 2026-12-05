package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.NovaPreferencesStore
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityType
import com.example.domain.model.AdaptiveProposal
import com.example.domain.model.ExtractedActivityDraft
import com.example.domain.model.ExtractedPlanDraft
import com.example.domain.model.ExtractionConfidence
import com.example.domain.model.ExtractionWarning
import com.example.domain.model.ImportSourceType
import com.example.domain.model.MemoryCategory
import com.example.domain.model.NovaExpression
import com.example.domain.model.PersonalMemory
import com.example.domain.model.PlanEvaluation
import com.example.domain.model.ProfileCritiqueResult
import com.example.domain.model.ResultSheetCandidate
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SuggestedMemoryCandidate
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeeklyPlan
import com.example.domain.planner.PlannerDateUtils
import com.example.domain.planner.SubjectMatcher
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class NovaAiService(
    private val preferencesStore: NovaPreferencesStore
) : PlannerAiGateway {
    private val inFlightCritique = AtomicBoolean(false)
    private val inFlightExtraction = AtomicBoolean(false)
    private val inFlightPlanExtraction = AtomicBoolean(false)
    private val inFlightPlanEval = AtomicBoolean(false)

    private val critiqueSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Direct 2-3 sentence evaluation of the student's readiness and goals."),
            "strictObservation" to Schema.string(description = "Specific gap, weak spot, or unrealistic mismatch NOVA refuses to ignore."),
            "recommendedExpression" to Schema.enumeration(
                values = listOf("PROUD", "MOTIVATING", "SUSPICIOUS", "SARCASTIC", "DISAPPOINTED"),
                description = "NOVA's fitting emotional expression for this profile state."
            ),
            "suggestedMemories" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.enumeration(
                            values = MemoryCategory.entries.map { it.name },
                            description = "Memory category"
                        ),
                        "title" to Schema.string(description = "Short memory title (max 80 chars)"),
                        "value" to Schema.string(description = "Clear, factual observation to confirm"),
                        "confidence" to Schema.double(description = "Confidence score 0.0 to 1.0")
                    )
                ),
                description = "At most 3 candidate observations that the student can review and confirm."
            )
        )
    )

    private val resultSheetSchema = Schema.obj(
        properties = mapOf(
            "records" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "examName" to Schema.string(description = "Examination title"),
                        "examDate" to Schema.string(description = "Examination date or YYYY-MM"),
                        "subjectName" to Schema.string(description = "Subject name"),
                        "marksObtained" to Schema.double(description = "Marks obtained"),
                        "maxMarks" to Schema.double(description = "Maximum possible marks"),
                        "grade" to Schema.string(description = "Letter grade if shown, else empty string"),
                        "uncertaintyNote" to Schema.string(description = "Empty if clear, or note any smudged/uncertain digits")
                    )
                ),
                description = "Extracted exam subject rows from the result sheet"
            )
        )
    )

    private fun critiqueConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = critiqueSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun extractionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = resultSheetSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryCritiqueModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = content {
                text(
                    "You are NOVA, an intelligent, sharp, assertive academic accountability companion for an HSC 2027 Science student in Bangladesh. " +
                        "Never flatter small efforts or invent facts not present in the provided context. " +
                        "Evaluate realism between study hours, syllabus completion, and targets."
                )
            },
            generationConfig = critiqueConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCritiqueModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = content {
                text(
                    "You are NOVA, an intelligent, sharp, assertive academic accountability companion for an HSC 2027 Science student in Bangladesh. " +
                        "Never flatter small efforts or invent facts not present in the provided context."
                )
            },
            generationConfig = critiqueConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryExtractionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = content {
                text(
                    "Extract examination marks from the uploaded academic result sheet image. " +
                        "Never guess unreadable digits; flag any uncertain text in uncertaintyNote."
                )
            },
            generationConfig = extractionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackExtractionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = content {
                text(
                    "Extract examination marks from the uploaded academic result sheet image. " +
                        "Never guess unreadable digits; flag any uncertain text in uncertaintyNote."
                )
            },
            generationConfig = extractionConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun evaluateAcademicProfile(
        uid: String,
        profile: AcademicProfile?,
        schedule: ScheduleProfile?,
        preferences: UserPreferences?,
        subjects: List<Subject>,
        memories: List<PersonalMemory>,
        records: List<AcademicRecord>,
        forceRefresh: Boolean = false
    ): Result<ProfileCritiqueResult> {
        if (!forceRefresh) {
            preferencesStore.getCachedCritique(uid)?.let { cached ->
                parseCritiqueJson(cached)?.let { parsed ->
                    if (System.currentTimeMillis() - parsed.generatedAtMillis < CACHE_TTL_MS) {
                        return Result.success(parsed)
                    }
                }
            }
        }

        val (allowed, reason) = preferencesStore.canMakeAiCall()
        if (!allowed) {
            return Result.failure(IllegalStateException(reason ?: "AI cooldown active."))
        }

        if (!inFlightCritique.compareAndSet(false, true)) {
            return Result.failure(IllegalStateException("NOVA is already evaluating your profile."))
        }

        return try {
            val contextPrompt = NovaContextBuilder.buildProfileEvaluationContext(
                profile = profile,
                schedule = schedule,
                preferences = preferences,
                subjects = subjects,
                memories = memories,
                records = records
            )
            val prompt = """
                Evaluate this student's current academic profile, schedule realism, and subject/exam readiness.
                Be honest and direct according to their accountability intensity (${preferences?.accountabilityMode?.name ?: "STRICT"}).
                If their language preference is bn or bilingual, include concise Bangla encouragement or sting where natural, while keeping JSON valid.
                Only suggest up to 3 candidate Know-Me observations strictly grounded in the context below.

                $contextPrompt
            """.trimIndent()

            val jsonText = runWithFallback(
                primary = primaryCritiqueModel,
                fallback = fallbackCritiqueModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("NOVA returned an empty evaluation."))
            }

            preferencesStore.recordAiCall()
            val timestamp = System.currentTimeMillis()
            val wrappedJson = JSONObject(jsonText).apply {
                put("generatedAtMillis", timestamp)
            }.toString()
            preferencesStore.saveCachedCritique(uid, wrappedJson)

            val parsed = parseCritiqueJson(wrappedJson)
                ?: return Result.failure(IllegalStateException("Failed to parse NOVA's evaluation JSON."))
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Profile evaluation timed out after failover", e)
            Result.failure(IllegalStateException("NOVA timed out. Check connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Profile evaluation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to evaluate profile with NOVA."))
        } finally {
            inFlightCritique.set(false)
        }
    }

    suspend fun extractResultSheetCandidates(bitmap: Bitmap): Result<List<ResultSheetCandidate>> {
        val (allowed, reason) = preferencesStore.canMakeAiCall()
        if (!allowed) {
            return Result.failure(IllegalStateException(reason ?: "AI cooldown active."))
        }

        if (!inFlightExtraction.compareAndSet(false, true)) {
            return Result.failure(IllegalStateException("Result sheet extraction already in progress."))
        }

        return try {
            val scaledBitmap = scaleBitmapForPayload(bitmap, maxDim = 1600)
            val multimodalPrompt = content {
                image(scaledBitmap)
                text(
                    "Extract all visible subject marks from this academic result sheet or mark sheet. " +
                        "If any digit, subject name, or total marks is blurry or ambiguous, note it clearly in uncertaintyNote. " +
                        "Use YYYY-MM-DD or YYYY-MM for examDate if visible, otherwise write 'Unknown Date'."
                )
            }

            val jsonText = runWithFallback(
                primary = primaryExtractionModel,
                fallback = fallbackExtractionModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(multimodalPrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("No extraction response returned."))
            }

            preferencesStore.recordAiCall()
            val root = JSONObject(jsonText)
            val array = root.optJSONArray("records") ?: JSONArray()
            val candidates = (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                val subject = obj.optString("subjectName").trim()
                if (subject.isEmpty()) return@mapNotNull null
                val maxMarks = obj.optDouble("maxMarks", 100.0).let { if (it <= 0.0 || it.isNaN()) 100.0 else it }
                val obtained = obj.optDouble("marksObtained", 0.0).let { if (it < 0.0 || it.isNaN()) 0.0 else it }
                ResultSheetCandidate(
                    examName = obj.optString("examName").ifBlank { "Imported Examination" },
                    examDate = obj.optString("examDate").ifBlank { "2026-08" },
                    subjectName = subject,
                    marksObtained = obtained.coerceAtMost(maxMarks),
                    maxMarks = maxMarks,
                    grade = obj.optString("grade"),
                    uncertaintyNote = obj.optString("uncertaintyNote")
                )
            }
            Result.success(candidates)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Result sheet extraction timed out", e)
            Result.failure(IllegalStateException("Result sheet extraction timed out. Try a clearer crop."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Result sheet extraction failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to extract result sheet."))
        } finally {
            inFlightExtraction.set(false)
        }
    }

    private fun parseCritiqueJson(raw: String): ProfileCritiqueResult? = try {
        val obj = JSONObject(raw)
        val exprName = obj.optString("recommendedExpression", "MOTIVATING")
        val expr = NovaExpression.entries.firstOrNull { it.name == exprName } ?: NovaExpression.MOTIVATING
        val arr = obj.optJSONArray("suggestedMemories") ?: JSONArray()
        val suggestions = (0 until arr.length()).mapNotNull { idx ->
            val item = arr.optJSONObject(idx) ?: return@mapNotNull null
            val title = item.optString("title").trim()
            val value = item.optString("value").trim()
            if (title.isEmpty() || value.isEmpty()) return@mapNotNull null
            SuggestedMemoryCandidate(
                category = MemoryCategory.fromRaw(item.optString("category")),
                title = title.take(120),
                value = value.take(500),
                confidence = item.optDouble("confidence", 0.7).coerceIn(0.0, 1.0)
            )
        }.take(3)
        ProfileCritiqueResult(
            summary = obj.optString("summary"),
            strictObservation = obj.optString("strictObservation"),
            recommendedExpression = expr,
            suggestedMemories = suggestions,
            generatedAtMillis = obj.optLong("generatedAtMillis", System.currentTimeMillis())
        )
    } catch (_: Exception) {
        null
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun scaleBitmapForPayload(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private val planExtractionSchema = Schema.obj(
        properties = mapOf(
            "suggestedTitle" to Schema.string(description = "Short descriptive weekly plan title"),
            "rawTranscription" to Schema.string(description = "Verbatim OCR transcription or cleaned text summary from the source"),
            "warnings" to Schema.array(
                items = Schema.string(description = "Any legibility, cropping, or date ambiguity warning"),
                description = "Source extraction warnings"
            ),
            "activities" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Concise study activity title"),
                        "subjectRaw" to Schema.string(description = "Subject name written in source, or empty string if unclear"),
                        "chapterOrTopic" to Schema.string(description = "Chapter number or topic name if visible, else empty"),
                        "plannedDate" to Schema.string(description = "YYYY-MM-DD if explicitly clear from date or weekday, otherwise 'UNKNOWN'"),
                        "dayHintRaw" to Schema.string(description = "Original date/day phrase found in source, e.g. 'Saturday' or 'next week'"),
                        "activityType" to Schema.enumeration(
                            values = ActivityType.entries.map { it.name },
                            description = "Study activity type"
                        ),
                        "priority" to Schema.enumeration(
                            values = ActivityPriority.entries.map { it.name },
                            description = "Priority level"
                        ),
                        "estimatedDurationMinutes" to Schema.integer(description = "Estimated minutes if stated or clear, else 0"),
                        "preferredTimeSlot" to Schema.string(description = "Time window if stated, e.g. '19:00-20:30', else empty string"),
                        "confidence" to Schema.enumeration(
                            values = ExtractionConfidence.entries.map { it.name },
                            description = "Extraction confidence level"
                        ),
                        "uncertaintyNote" to Schema.string(description = "Explain illegible handwriting, uncertain subject/duration, or ambiguous dates; empty if crisp and clear"),
                        "rawSourceLine" to Schema.string(description = "Original line or bullet snippet from source")
                    )
                ),
                description = "Extracted draft study activities"
            )
        )
    )

    private val planEvalSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Concise 2-4 sentence strict evaluation of realism, capacity balance, and Friday exam readiness."),
            "recommendations" to Schema.array(
                items = Schema.string(description = "Specific actionable improvement suggestion"),
                description = "Up to 4 concrete recommendations"
            )
        )
    )

    private fun planExtractionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = planExtractionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun planEvalConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = planEvalSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryPlanExtractionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = content {
                text(
                    "You extract student study plans from handwritten diaries, notebook photos, screenshots, or notes (English and Bangla). " +
                        "CRITICAL HONESTY RULE: Never invent dates, durations, or subjects that are illegible or absent. " +
                        "If a date is missing or ambiguous, set plannedDate to 'UNKNOWN' and explain in uncertaintyNote with confidence UNCERTAIN or LOW."
                )
            },
            generationConfig = planExtractionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPlanExtractionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = content {
                text(
                    "Extract study tasks into JSON. Set plannedDate to 'UNKNOWN' when unclear. Flag uncertain handwriting in uncertaintyNote."
                )
            },
            generationConfig = planExtractionConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryPlanEvalModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = content {
                text(
                    "You are NOVA, a strict HSC 2027 study companion in Bangladesh. Evaluate weekly study plans against the student's confirmed capacity, fixed classes, weak subjects, and mandatory Friday Weekly Exam. Never sugarcoat overloads."
                )
            },
            generationConfig = planEvalConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPlanEvalModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = content {
                text("Evaluate the weekly study plan strictly against deterministic capacity and Friday exam readiness.")
            },
            generationConfig = planEvalConfig(ThinkingLevel.MINIMAL)
        )
    }

    override suspend fun extractPlanFromImages(
        bitmapsWithLabels: List<Pair<String, Bitmap>>,
        existingSubjects: List<Subject>,
        weekStartDate: String,
        todayDhaka: String
    ): Result<ExtractedPlanDraft> {
        if (bitmapsWithLabels.isEmpty()) {
            return Result.failure(IllegalArgumentException("No readable pages supplied."))
        }
        val (allowed, reason) = preferencesStore.canMakeAiCall()
        if (!allowed) {
            return Result.failure(IllegalStateException(reason ?: "AI cooldown active."))
        }
        if (!inFlightPlanExtraction.compareAndSet(false, true)) {
            return Result.failure(IllegalStateException("A plan extraction is already running."))
        }

        return try {
            val subjectListText = existingSubjects.joinToString(", ") { it.name }.ifBlank { "Physics, Chemistry, Higher Math, Biology, ICT, Bangla, English" }
            val weekEnd = PlannerDateUtils.fridayOfWeek(weekStartDate)
            val multimodalPrompt = content {
                bitmapsWithLabels.take(6).forEach { (label, bmp) ->
                    image(scaleBitmapForPayload(bmp, maxDim = 1600))
                    text("Page label: $label")
                }
                text(
                    """
                    Extract all study tasks, chapters, deadlines, durations, and Friday exam notes from the provided image(s).
                    Target Academic Week: Saturday $weekStartDate through Friday $weekEnd (Dhaka today: $todayDhaka).
                    Student's enrolled subjects: $subjectListText.
                    Rules:
                    1. Transcribe visible text faithfully in rawTranscription (English or Bangla).
                    2. For each task, match subjectRaw to what is written; do NOT invent missing subjects.
                    3. Only fill plannedDate as YYYY-MM-DD if the date or weekday inside $weekStartDate..$weekEnd is explicitly written. Otherwise output 'UNKNOWN'.
                    4. If handwriting is smudged, cropped, or unreadable, set confidence to LOW or UNCERTAIN and describe what is unclear in uncertaintyNote.
                    5. Set estimatedDurationMinutes to 0 if no duration is stated.
                    """.trimIndent()
                )
            }

            val jsonText = runWithFallback(
                primary = primaryPlanExtractionModel,
                fallback = fallbackPlanExtractionModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(multimodalPrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("NOVA returned an empty extraction response."))
            }
            preferencesStore.recordAiCall()
            val draft = parsePlanDraftJson(
                rawJson = jsonText,
                jobId = "job_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                sourceType = ImportSourceType.GALLERY_IMAGE,
                existingSubjects = existingSubjects,
                weekStartDate = weekStartDate,
                todayDhaka = todayDhaka
            ) ?: return Result.failure(IllegalStateException("NOVA returned malformed plan JSON. Please retry or edit manually."))
            Result.success(draft)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Multimodal plan extraction timed out", e)
            Result.failure(IllegalStateException("Plan extraction timed out. Try fewer pages or a clearer photo."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Multimodal plan extraction failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to extract plan from images."))
        } finally {
            inFlightPlanExtraction.set(false)
        }
    }

    override suspend fun extractPlanFromText(
        rawText: String,
        sourceType: ImportSourceType,
        existingSubjects: List<Subject>,
        weekStartDate: String,
        todayDhaka: String
    ): Result<ExtractedPlanDraft> {
        if (rawText.isBlank()) {
            return Result.failure(IllegalArgumentException("Write some note text before converting."))
        }
        val (allowed, reason) = preferencesStore.canMakeAiCall()
        if (!allowed) {
            return Result.failure(IllegalStateException(reason ?: "AI cooldown active."))
        }
        if (!inFlightPlanExtraction.compareAndSet(false, true)) {
            return Result.failure(IllegalStateException("Plan conversion already in progress."))
        }

        return try {
            val subjectListText = existingSubjects.joinToString(", ") { it.name }.ifBlank { "Physics, Chemistry, Higher Math, Biology, ICT, Bangla, English" }
            val weekEnd = PlannerDateUtils.fridayOfWeek(weekStartDate)
            val prompt = """
                Convert this student's study note / checklist into structured weekly study activities for the review screen.
                Target Academic Week: Saturday $weekStartDate through Friday $weekEnd (Dhaka today: $todayDhaka).
                Student's enrolled subjects: $subjectListText.
                Rules:
                - Never invent dates or tasks not implied by the text. If a line has no explicit day/date, set plannedDate to 'UNKNOWN' and note 'Date unspecified in note' in uncertaintyNote.
                - Preserve durations in minutes when written (e.g. '1.5h' -> 90, '45m' -> 45), otherwise 0.
                - Preserve Friday mock/exam notes as FRIDAY_EXAM or EXAM_PREP.

                === STUDENT NOTE ===
                ${rawText.take(12_000)}
            """.trimIndent()

            val jsonText = runWithFallback(
                primary = primaryPlanExtractionModel,
                fallback = fallbackPlanExtractionModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("Empty AI conversion response."))
            }
            preferencesStore.recordAiCall()
            val draft = parsePlanDraftJson(
                rawJson = jsonText,
                jobId = "job_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                sourceType = sourceType,
                existingSubjects = existingSubjects,
                weekStartDate = weekStartDate,
                todayDhaka = todayDhaka
            ) ?: return Result.failure(IllegalStateException("Could not parse structured activities from AI response."))
            Result.success(draft.copy(rawExtractedText = draft.rawExtractedText.ifBlank { rawText }))
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Note conversion timed out. Try again with a stable connection."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to convert note into plan."))
        } finally {
            inFlightPlanExtraction.set(false)
        }
    }

    override suspend fun evaluateWeeklyPlan(
        plan: WeeklyPlan,
        evaluationContextPrompt: String,
        deterministicEvaluation: PlanEvaluation
    ): Result<AiPlanEvaluationFeedback> {
        val (allowed, reason) = preferencesStore.canMakeAiCall()
        if (!allowed) {
            return Result.failure(IllegalStateException(reason ?: "AI cooldown active."))
        }
        if (!inFlightPlanEval.compareAndSet(false, true)) {
            return Result.failure(IllegalStateException("NOVA is already evaluating this weekly plan."))
        }
        return try {
            val prompt = """
                Evaluate this weekly study plan honestly and sharply.
                Note: The deterministic capacity engine verdict is ${deterministicEvaluation.verdict.name} (${deterministicEvaluation.scorePercent}/100).
                Respect those hard numbers—never exaggerate free study hours or invent completed syllabus chapters.
                Give concise actionable recommendations (max 4).

                $evaluationContextPrompt
            """.trimIndent()
            val jsonText = runWithFallback(
                primary = primaryPlanEvalModel,
                fallback = fallbackPlanEvalModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            preferencesStore.recordAiCall()
            val obj = JSONObject(jsonText)
            val summary = obj.optString("summary").trim()
            val recsArr = obj.optJSONArray("recommendations") ?: JSONArray()
            val recs = (0 until recsArr.length()).mapNotNull { idx ->
                recsArr.optString(idx)?.trim()?.takeIf { it.isNotEmpty() }
            }.take(4)
            Result.success(
                AiPlanEvaluationFeedback(
                    summary = summary.ifBlank { "Plan reviewed against your schedule capacity." },
                    recommendations = recs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "AI plan evaluation failed."))
        } finally {
            inFlightPlanEval.set(false)
        }
    }

    override suspend fun explainAdaptivePlanChange(
        proposal: AdaptiveProposal,
        weekContext: String
    ): Result<String> {
        val (allowed, _) = preferencesStore.canMakeAiCall()
        if (!allowed) {
            return Result.success(proposal.explanation)
        }
        return try {
            val prompt = """
                In 2 crisp, honest NOVA coaching sentences, explain why this schedule adjustment helps an HSC 2027 student without burning out or neglecting Friday Exam:
                Proposal: ${proposal.title}
                Base Logic: ${proposal.explanation}
                Week Context: ${weekContext.take(600)}
            """.trimIndent()
            val text = runWithFallback(
                primary = primaryCritiqueModel,
                fallback = fallbackCritiqueModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                val raw = buffer.toString().trim()
                if (raw.startsWith("{")) {
                    runCatching { JSONObject(raw).optString("summary") }.getOrNull().orEmpty().ifBlank { proposal.explanation }
                } else {
                    raw.ifBlank { proposal.explanation }
                }
            }
            preferencesStore.recordAiCall()
            Result.success(text)
        } catch (_: Exception) {
            Result.success(proposal.explanation)
        }
    }

    companion object {
        private const val TAG = "NovaAiService"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val CACHE_TTL_MS = 6L * 60L * 60L * 1000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )

        /**
         * Pure JSON parser exposed for deterministic unit tests (verifying strict non-fabrication
         * of missing/ambiguous dates, low-confidence handwriting flags, and invalid JSON safety).
         */
        fun parsePlanDraftJson(
            rawJson: String,
            jobId: String,
            sourceType: ImportSourceType,
            existingSubjects: List<Subject>,
            weekStartDate: String,
            todayDhaka: String
        ): ExtractedPlanDraft? {
            return try {
                val root = JSONObject(rawJson)
                val weekSat = PlannerDateUtils.saturdayOfWeek(weekStartDate)
                val weekFri = PlannerDateUtils.fridayOfWeek(weekSat)
                val rawWarnings = root.optJSONArray("warnings") ?: JSONArray()
                val warnings = mutableListOf<ExtractionWarning>()
                for (i in 0 until rawWarnings.length()) {
                    val msg = rawWarnings.optString(i).trim()
                    if (msg.isNotEmpty()) {
                        warnings += ExtractionWarning(code = "AI_NOTE_$i", message = msg)
                    }
                }

                val actsArr = root.optJSONArray("activities") ?: JSONArray()
                var anyAmbiguousDate = false
                val activities = (0 until actsArr.length()).mapNotNull { idx ->
                    val obj = actsArr.optJSONObject(idx) ?: return@mapNotNull null
                    val title = obj.optString("title").trim()
                    val rawLine = obj.optString("rawSourceLine").trim()
                    if (title.isEmpty() && rawLine.isEmpty()) return@mapNotNull null

                    val subjectRaw = obj.optString("subjectRaw").trim()
                    val matchedSubject = SubjectMatcher.matchSubject(subjectRaw, existingSubjects)
                    val dateCandidate = obj.optString("plannedDate").trim()
                    val dayHint = obj.optString("dayHintRaw").trim()

                    val (resolvedDate, isAmbiguous) = when {
                        PlannerDateUtils.parseIsoToCalendar(dateCandidate) != null -> dateCandidate to false
                        else -> PlannerDateUtils.resolveDateHintWithinWeek(dayHint, weekSat, todayDhaka)
                    }
                    if (resolvedDate == null || isAmbiguous) {
                        anyAmbiguousDate = true
                    }

                    val rawDuration = obj.optInt("estimatedDurationMinutes", 0)
                    val validDuration = if (rawDuration in 5..720) rawDuration else null

                    val rawConf = ExtractionConfidence.fromRaw(obj.optString("confidence"))
                    val baseUncertainty = obj.optString("uncertaintyNote").trim()
                    val finalUncertainty = buildList {
                        if (baseUncertainty.isNotEmpty()) add(baseUncertainty)
                        if (resolvedDate == null) add("Date not clear — please select a day before confirming.")
                    }.joinToString(" ")

                    val effectiveConfidence = if (resolvedDate == null && rawConf == ExtractionConfidence.HIGH) {
                        ExtractionConfidence.MEDIUM
                    } else {
                        rawConf
                    }

                    ExtractedActivityDraft(
                        tempId = "draft_${idx}_${UUID.randomUUID().toString().take(6)}",
                        title = title.ifBlank { rawLine.take(100) },
                        subjectRaw = subjectRaw,
                        matchedSubjectId = matchedSubject.subject?.id,
                        matchedSubjectName = matchedSubject.normalizedDisplayName,
                        chapterOrTopic = obj.optString("chapterOrTopic").trim(),
                        plannedDate = resolvedDate,
                        dayHintRaw = dayHint,
                        activityType = ActivityType.fromRaw(obj.optString("activityType")),
                        priority = ActivityPriority.fromRaw(obj.optString("priority")),
                        estimatedDurationMinutes = validDuration,
                        preferredTimeSlot = obj.optString("preferredTimeSlot").trim().takeIf { it.isNotEmpty() },
                        confidence = effectiveConfidence,
                        uncertaintyNote = finalUncertainty,
                        rawSourceLine = rawLine,
                        isIncluded = true
                    )
                }

                if (anyAmbiguousDate) {
                    warnings += ExtractionWarning(
                        code = "AMBIGUOUS_DATES",
                        message = "Some items did not specify an exact day. Assign their dates in the preview before confirming.",
                        isBlocking = false
                    )
                }

                ExtractedPlanDraft(
                    jobId = jobId,
                    sourceType = sourceType,
                    rawExtractedText = root.optString("rawTranscription").trim(),
                    suggestedTitle = root.optString("suggestedTitle").trim()
                        .ifBlank { "Week of ${PlannerDateUtils.formatWeekRangeLabel(weekSat)}" },
                    weekStartDate = weekSat,
                    weekEndDate = weekFri,
                    hasAmbiguousDates = anyAmbiguousDate,
                    activities = activities,
                    warnings = warnings
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
