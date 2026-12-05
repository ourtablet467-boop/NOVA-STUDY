package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.common.SyncStatus
import com.example.core.security.OperationType
import com.example.core.security.handleFirestoreError
import com.example.domain.model.AcademicActivity
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityStatus
import com.example.domain.model.ActivityType
import com.example.domain.model.ChecklistLine
import com.example.domain.model.FutureModuleContracts
import com.example.domain.model.FutureModuleContracts.PlanSufficiencyVerdict
import com.example.domain.model.FutureModuleContracts.PlannerInputMethod
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.PlannerNote
import com.example.domain.model.ScheduleBlock
import com.example.domain.model.ScheduleBlockType
import com.example.domain.model.WeeklyPlan
import com.example.domain.model.WeeklyPlanStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PlannerFirestoreDataSource(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Authenticated user changed; refusing cross-user Firestore operation." }
        return uid
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun <T> wrapSnapshotCatch(
        flow: Flow<T>,
        operationType: OperationType,
        path: String,
        uid: String
    ): Flow<T> = flow.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeWeeklyPlans(userId: String): Flow<List<WeeklyPlan>> = flow {
        val uid = requireUserId(userId)
        val colRef = userRoot(uid).collection(FutureModuleContracts.COLLECTION_WEEKLY_PLANS)
        emitAll(
            wrapSnapshotCatch(
                colRef.snapshots().map { qs -> qs.documents.mapNotNull { it.toWeeklyPlan(uid) } },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    fun observeDailyActivities(userId: String): Flow<List<AcademicActivity>> = flow {
        val uid = requireUserId(userId)
        val colRef = userRoot(uid).collection(FutureModuleContracts.COLLECTION_DAILY_ACTIVITIES)
        emitAll(
            wrapSnapshotCatch(
                colRef.snapshots().map { qs -> qs.documents.mapNotNull { it.toAcademicActivity(uid) } },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    fun observePlannerNotes(userId: String): Flow<List<PlannerNote>> = flow {
        val uid = requireUserId(userId)
        val colRef = userRoot(uid).collection(FutureModuleContracts.COLLECTION_PLANNER_NOTES)
        emitAll(
            wrapSnapshotCatch(
                colRef.snapshots().map { qs -> qs.documents.mapNotNull { it.toPlannerNote(uid) } },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    fun observeScheduleBlocks(userId: String): Flow<List<ScheduleBlock>> = flow {
        val uid = requireUserId(userId)
        val colRef = userRoot(uid).collection(FutureModuleContracts.COLLECTION_SCHEDULE_BLOCKS)
        emitAll(
            wrapSnapshotCatch(
                colRef.snapshots().map { qs -> qs.documents.mapNotNull { it.toScheduleBlock(uid) } },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    suspend fun upsertWeeklyPlan(plan: WeeklyPlan): Result<Unit> {
        val path = "users/${plan.userId}/${FutureModuleContracts.COLLECTION_WEEKLY_PLANS}/${plan.id}"
        return try {
            val uid = requireUserId(plan.userId)
            val docRef = userRoot(uid).collection(FutureModuleContracts.COLLECTION_WEEKLY_PLANS).document(plan.id)
            val exists = docRef.get().await().exists()
            val mutableFields = buildMap<String, Any> {
                put("weekStartDate", plan.weekStartDate)
                put("weekEndDate", plan.weekEndDate)
                put("title", plan.title.trim())
                put("sourceInputMethod", plan.sourceInputMethod.name)
                plan.sourceNoteId?.takeIf { it.isNotBlank() }?.let { put("sourceNoteId", it) }
                put("objectives", plan.objectives.take(12))
                put("fridayExamSubjects", plan.fridayExamSubjects.take(12))
                put("fridayExamFocusNote", plan.fridayExamFocusNote.trim())
                put("status", plan.status.name)
                plan.evaluationScore?.let { put("evaluationScore", it.toLong()) }
                plan.evaluationVerdict?.let { put("evaluationVerdict", it.name) }
                put("evaluationSummary", plan.evaluationSummary.trim())
                put("revisionNumber", plan.revisionNumber.toLong())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWeeklyPlan(userId: String, planId: String): Result<Unit> {
        val path = "users/$userId/${FutureModuleContracts.COLLECTION_WEEKLY_PLANS}/$planId"
        return try {
            val uid = requireUserId(userId)
            userRoot(uid).collection(FutureModuleContracts.COLLECTION_WEEKLY_PLANS).document(planId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertDailyActivity(activity: AcademicActivity): Result<Unit> {
        val path = "users/${activity.userId}/${FutureModuleContracts.COLLECTION_DAILY_ACTIVITIES}/${activity.id}"
        return try {
            val uid = requireUserId(activity.userId)
            val docRef = userRoot(uid).collection(FutureModuleContracts.COLLECTION_DAILY_ACTIVITIES).document(activity.id)
            val exists = docRef.get().await().exists()
            val mutableFields = buildMap<String, Any> {
                put("weeklyPlanId", activity.weeklyPlanId)
                put("plannedDate", activity.plannedDate)
                put("dayOfWeek", activity.dayOfWeek.name)
                activity.subjectId?.takeIf { it.isNotBlank() }?.let { put("subjectId", it) }
                put("subjectName", activity.subjectName.trim())
                put("chapterOrTopic", activity.chapterOrTopic.trim())
                put("title", activity.title.trim())
                put("description", activity.description.trim())
                put("activityType", activity.activityType.name)
                put("priority", activity.priority.name)
                put("estimatedDurationMinutes", activity.estimatedDurationMinutes.toLong())
                activity.actualDurationMinutes?.let { put("actualDurationMinutes", it.toLong()) }
                activity.preferredTimeSlot?.takeIf { it.isNotBlank() }?.let { put("preferredTimeSlot", it.trim()) }
                put("status", activity.status.name)
                put("sortOrder", activity.sortOrder.toLong())
                put("sourceMethod", activity.sourceMethod.name)
                activity.linkedNoteId?.takeIf { it.isNotBlank() }?.let { put("linkedNoteId", it) }
                put("uncertaintyNote", activity.uncertaintyNote.trim())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDailyActivity(userId: String, activityId: String): Result<Unit> {
        val path = "users/$userId/${FutureModuleContracts.COLLECTION_DAILY_ACTIVITIES}/$activityId"
        return try {
            val uid = requireUserId(userId)
            userRoot(uid).collection(FutureModuleContracts.COLLECTION_DAILY_ACTIVITIES).document(activityId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPlannerNote(note: PlannerNote): Result<Unit> {
        val path = "users/${note.userId}/${FutureModuleContracts.COLLECTION_PLANNER_NOTES}/${note.id}"
        return try {
            val uid = requireUserId(note.userId)
            val docRef = userRoot(uid).collection(FutureModuleContracts.COLLECTION_PLANNER_NOTES).document(note.id)
            val exists = docRef.get().await().exists()
            val checklistMaps = note.checklistItems.take(80).map { line ->
                buildMap<String, Any> {
                    put("id", line.id)
                    put("text", line.text.trim())
                    put("checked", line.checked)
                    line.estimatedMinutes?.let { put("estimatedMinutes", it.toLong()) }
                }
            }
            val mutableFields = buildMap<String, Any> {
                put("title", note.title.trim())
                put("bodyText", note.bodyText)
                put("isChecklistMode", note.isChecklistMode)
                put("checklistItems", checklistMaps)
                note.targetWeekStartDate?.takeIf { it.isNotBlank() }?.let { put("targetWeekStartDate", it) }
                note.linkedSubjectId?.takeIf { it.isNotBlank() }?.let { put("linkedSubjectId", it) }
                put("tags", note.tags.take(10))
                note.convertedPlanId?.takeIf { it.isNotBlank() }?.let { put("convertedPlanId", it) }
                put("isPinned", note.isPinned)
                put("lastEditedAtMillis", note.lastEditedAtMillis)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlannerNote(userId: String, noteId: String): Result<Unit> {
        val path = "users/$userId/${FutureModuleContracts.COLLECTION_PLANNER_NOTES}/$noteId"
        return try {
            val uid = requireUserId(userId)
            userRoot(uid).collection(FutureModuleContracts.COLLECTION_PLANNER_NOTES).document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertScheduleBlock(block: ScheduleBlock): Result<Unit> {
        val path = "users/${block.userId}/${FutureModuleContracts.COLLECTION_SCHEDULE_BLOCKS}/${block.id}"
        return try {
            val uid = requireUserId(block.userId)
            val docRef = userRoot(uid).collection(FutureModuleContracts.COLLECTION_SCHEDULE_BLOCKS).document(block.id)
            val exists = docRef.get().await().exists()
            val mutableFields = mapOf(
                "title" to block.title.trim(),
                "blockType" to block.blockType.name,
                "startTime24" to block.startTime24.trim(),
                "endTime24" to block.endTime24.trim(),
                "daysOfWeek" to block.daysOfWeek.map { it.name },
                "isConfirmedByUser" to block.isConfirmedByUser,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                docRef.set(mutableFields + mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteScheduleBlock(userId: String, blockId: String): Result<Unit> {
        val path = "users/$userId/${FutureModuleContracts.COLLECTION_SCHEDULE_BLOCKS}/$blockId"
        return try {
            val uid = requireUserId(userId)
            userRoot(uid).collection(FutureModuleContracts.COLLECTION_SCHEDULE_BLOCKS).document(blockId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}

private fun DocumentSnapshot.estimateMillis(field: String): Long {
    val ts = getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    return ts?.toDate()?.time ?: System.currentTimeMillis()
}

private fun DocumentSnapshot.toWeeklyPlan(uid: String): WeeklyPlan? {
    val data = data ?: return null
    val weekStart = data["weekStartDate"] as? String ?: return null
    val weekEnd = data["weekEndDate"] as? String ?: return null
    val title = data["title"] as? String ?: return null
    val objectives = (data["objectives"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    val fridaySubjects = (data["fridayExamSubjects"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return WeeklyPlan(
        id = id,
        userId = uid,
        weekStartDate = weekStart,
        weekEndDate = weekEnd,
        title = title,
        sourceInputMethod = PlannerInputMethod.entries.firstOrNull { it.name == data["sourceInputMethod"] }
            ?: PlannerInputMethod.KEEP_STYLE_WRITE_PLAN,
        sourceNoteId = data["sourceNoteId"] as? String,
        objectives = objectives,
        fridayExamSubjects = fridaySubjects,
        fridayExamFocusNote = data["fridayExamFocusNote"] as? String ?: "",
        status = WeeklyPlanStatus.fromRaw(data["status"] as? String),
        evaluationScore = (data["evaluationScore"] as? Number)?.toInt(),
        evaluationVerdict = (data["evaluationVerdict"] as? String)?.let { raw ->
            PlanSufficiencyVerdict.entries.firstOrNull { it.name == raw }
        },
        evaluationSummary = data["evaluationSummary"] as? String ?: "",
        revisionNumber = (data["revisionNumber"] as? Number)?.toInt() ?: 1,
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}

private fun DocumentSnapshot.toAcademicActivity(uid: String): AcademicActivity? {
    val data = data ?: return null
    val planId = data["weeklyPlanId"] as? String ?: return null
    val title = data["title"] as? String ?: return null
    val dateStr = data["plannedDate"] as? String ?: return null
    return AcademicActivity(
        id = id,
        userId = uid,
        weeklyPlanId = planId,
        plannedDate = dateStr,
        dayOfWeek = StudyDayOfWeek.entries.firstOrNull { it.name == data["dayOfWeek"] }
            ?: StudyDayOfWeek.SATURDAY,
        subjectId = data["subjectId"] as? String,
        subjectName = data["subjectName"] as? String ?: "General Study",
        chapterOrTopic = data["chapterOrTopic"] as? String ?: "",
        title = title,
        description = data["description"] as? String ?: "",
        activityType = ActivityType.fromRaw(data["activityType"] as? String),
        priority = ActivityPriority.fromRaw(data["priority"] as? String),
        estimatedDurationMinutes = (data["estimatedDurationMinutes"] as? Number)?.toInt() ?: 45,
        actualDurationMinutes = (data["actualDurationMinutes"] as? Number)?.toInt(),
        preferredTimeSlot = data["preferredTimeSlot"] as? String,
        status = ActivityStatus.fromRaw(data["status"] as? String),
        sortOrder = (data["sortOrder"] as? Number)?.toInt() ?: 0,
        sourceMethod = PlannerInputMethod.entries.firstOrNull { it.name == data["sourceMethod"] }
            ?: PlannerInputMethod.KEEP_STYLE_WRITE_PLAN,
        linkedNoteId = data["linkedNoteId"] as? String,
        uncertaintyNote = data["uncertaintyNote"] as? String ?: "",
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}

private fun DocumentSnapshot.toPlannerNote(uid: String): PlannerNote? {
    val data = data ?: return null
    val rawItems = data["checklistItems"] as? List<*> ?: emptyList<Any>()
    val checklist = rawItems.mapNotNull { entry ->
        val m = entry as? Map<*, *> ?: return@mapNotNull null
        ChecklistLine(
            id = m["id"] as? String ?: return@mapNotNull null,
            text = m["text"] as? String ?: "",
            checked = m["checked"] as? Boolean ?: false,
            estimatedMinutes = (m["estimatedMinutes"] as? Number)?.toInt()
        )
    }
    val tags = (data["tags"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return PlannerNote(
        id = id,
        userId = uid,
        title = data["title"] as? String ?: "",
        bodyText = data["bodyText"] as? String ?: "",
        isChecklistMode = data["isChecklistMode"] as? Boolean ?: false,
        checklistItems = checklist,
        targetWeekStartDate = data["targetWeekStartDate"] as? String,
        linkedSubjectId = data["linkedSubjectId"] as? String,
        tags = tags,
        convertedPlanId = data["convertedPlanId"] as? String,
        isPinned = data["isPinned"] as? Boolean ?: false,
        lastEditedAtMillis = (data["lastEditedAtMillis"] as? Number)?.toLong() ?: estimateMillis("updatedAt"),
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}

private fun DocumentSnapshot.toScheduleBlock(uid: String): ScheduleBlock? {
    val data = data ?: return null
    val title = data["title"] as? String ?: return null
    val days = (data["daysOfWeek"] as? List<*>)?.mapNotNull { raw ->
        StudyDayOfWeek.entries.firstOrNull { it.name == raw }
    } ?: emptyList()
    return ScheduleBlock(
        id = id,
        userId = uid,
        title = title,
        blockType = ScheduleBlockType.fromRaw(data["blockType"] as? String),
        startTime24 = data["startTime24"] as? String ?: return null,
        endTime24 = data["endTime24"] as? String ?: return null,
        daysOfWeek = days,
        isConfirmedByUser = data["isConfirmedByUser"] as? Boolean ?: true,
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}
