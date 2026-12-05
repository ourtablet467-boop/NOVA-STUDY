package com.example.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.repository.PlannerFileStorage
import com.example.data.repository.PlannerRepository
import com.example.domain.model.ExtractedPlanDraft
import com.example.domain.model.ImportJob
import com.example.domain.model.ImportJobState
import com.example.domain.model.ImportSourcePage
import com.example.domain.model.ImportSourceType
import com.example.domain.model.Subject
import com.example.domain.planner.PlannerDateUtils

/**
 * Orchestrates durable multi-stage Planner import jobs across Camera Capture,
 * Gallery/PDF Upload, and Keep-Style Note Conversion with honest offline handling.
 */
class PlannerImportProcessor(
    private val context: Context,
    private val repository: PlannerRepository,
    private val fileStorage: PlannerFileStorage,
    private val aiGateway: PlannerAiGateway
) {

    fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    suspend fun processImagePagesJob(
        job: ImportJob,
        existingSubjects: List<Subject>,
        weekStartDate: String,
        todayDhaka: String = PlannerDateUtils.todayDhaka()
    ): ImportJob {
        val now = System.currentTimeMillis()
        if (job.pages.isEmpty()) {
            val failed = job.copy(
                state = ImportJobState.FAILED,
                errorMessage = "No readable pages attached.",
                updatedAtMillis = now
            )
            repository.saveImportJob(failed)
            return failed
        }

        if (!isNetworkAvailable()) {
            val offlineJob = job.copy(
                state = ImportJobState.OFFLINE_WAITING,
                errorMessage = "Offline — your ${job.pages.size} captured page(s) are safely cached. Retry extraction when online.",
                updatedAtMillis = now
            )
            repository.saveImportJob(offlineJob)
            return offlineJob
        }

        val extractingJob = job.copy(state = ImportJobState.EXTRACTING, errorMessage = null, updatedAtMillis = now)
        repository.saveImportJob(extractingJob)

        val bitmaps = fileStorage.loadBitmapsForPages(job.pages)
        if (bitmaps.isEmpty()) {
            val failed = extractingJob.copy(
                state = ImportJobState.FAILED,
                errorMessage = "Could not load cached page images from disk.",
                updatedAtMillis = System.currentTimeMillis()
            )
            repository.saveImportJob(failed)
            return failed
        }

        val result = try {
            aiGateway.extractPlanFromImages(
                bitmapsWithLabels = bitmaps,
                existingSubjects = existingSubjects,
                weekStartDate = weekStartDate,
                todayDhaka = todayDhaka
            )
        } finally {
            bitmaps.forEach { (_, bmp) -> runCatching { if (!bmp.isRecycled) bmp.recycle() } }
        }

        return result.fold(
            onSuccess = { draft ->
                val adjustedDraft = draft.copy(
                    jobId = job.id,
                    sourceType = job.sourceType
                )
                val ready = extractingJob.copy(
                    state = ImportJobState.NEEDS_REVIEW,
                    draft = adjustedDraft,
                    errorMessage = null,
                    updatedAtMillis = System.currentTimeMillis()
                )
                repository.saveImportJob(ready)
                ready
            },
            onFailure = { err ->
                val msg = err.localizedMessage ?: "Extraction failed."
                val looksOffline = "timeout" in msg.lowercase() || "network" in msg.lowercase() || "connect" in msg.lowercase()
                val failJob = extractingJob.copy(
                    state = if (looksOffline && !isNetworkAvailable()) ImportJobState.OFFLINE_WAITING else ImportJobState.FAILED,
                    errorMessage = msg,
                    updatedAtMillis = System.currentTimeMillis()
                )
                repository.saveImportJob(failJob)
                failJob
            }
        )
    }

    suspend fun processTextJob(
        job: ImportJob,
        rawText: String,
        sourceNoteId: String?,
        existingSubjects: List<Subject>,
        weekStartDate: String,
        todayDhaka: String = PlannerDateUtils.todayDhaka()
    ): ImportJob {
        val now = System.currentTimeMillis()
        if (rawText.isBlank()) {
            val failed = job.copy(
                state = ImportJobState.FAILED,
                errorMessage = "Text is empty.",
                updatedAtMillis = now
            )
            repository.saveImportJob(failed)
            return failed
        }

        if (!isNetworkAvailable()) {
            val offline = job.copy(
                state = ImportJobState.OFFLINE_WAITING,
                draft = ExtractedPlanDraft(
                    jobId = job.id,
                    sourceType = job.sourceType,
                    sourceNoteId = sourceNoteId,
                    rawExtractedText = rawText,
                    suggestedTitle = "Week of ${PlannerDateUtils.formatWeekRangeLabel(weekStartDate)}",
                    weekStartDate = PlannerDateUtils.saturdayOfWeek(weekStartDate),
                    weekEndDate = PlannerDateUtils.fridayOfWeek(weekStartDate)
                ),
                errorMessage = "Offline — AI conversion needs internet, or add items directly in Weekly Plan.",
                updatedAtMillis = now
            )
            repository.saveImportJob(offline)
            return offline
        }

        val extractingJob = job.copy(state = ImportJobState.EXTRACTING, errorMessage = null, updatedAtMillis = now)
        repository.saveImportJob(extractingJob)

        val result = aiGateway.extractPlanFromText(
            rawText = rawText,
            sourceType = job.sourceType,
            existingSubjects = existingSubjects,
            weekStartDate = weekStartDate,
            todayDhaka = todayDhaka
        )

        return result.fold(
            onSuccess = { draft ->
                val ready = extractingJob.copy(
                    state = ImportJobState.NEEDS_REVIEW,
                    draft = draft.copy(
                        jobId = job.id,
                        sourceType = job.sourceType,
                        sourceNoteId = sourceNoteId
                    ),
                    errorMessage = null,
                    updatedAtMillis = System.currentTimeMillis()
                )
                repository.saveImportJob(ready)
                ready
            },
            onFailure = { err ->
                val failed = extractingJob.copy(
                    state = ImportJobState.FAILED,
                    errorMessage = err.localizedMessage ?: "Failed to convert text.",
                    updatedAtMillis = System.currentTimeMillis()
                )
                repository.saveImportJob(failed)
                failed
            }
        )
    }
}
