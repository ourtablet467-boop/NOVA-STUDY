package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.NovaPreferencesStore
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.MemoryCategory
import com.example.domain.model.NovaExpression
import com.example.domain.model.PersonalMemory
import com.example.domain.model.ProfileCritiqueResult
import com.example.domain.model.ResultSheetCandidate
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SuggestedMemoryCandidate
import com.example.domain.model.UserPreferences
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
import java.util.concurrent.atomic.AtomicBoolean

class NovaAiService(
    private val preferencesStore: NovaPreferencesStore
) {
    private val inFlightCritique = AtomicBoolean(false)
    private val inFlightExtraction = AtomicBoolean(false)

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
    }
}
