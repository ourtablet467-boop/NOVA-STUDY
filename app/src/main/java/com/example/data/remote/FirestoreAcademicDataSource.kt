package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.common.SyncStatus
import com.example.core.security.OperationType
import com.example.core.security.handleFirestoreError
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.AcademicRecordSourceType
import com.example.domain.model.AccountabilityMode
import com.example.domain.model.CommunicationStyle
import com.example.domain.model.LanguageOption
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.domain.model.PersonalMemory
import com.example.domain.model.RevisionStatus
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SubjectDifficulty
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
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

class FirestoreAcademicDataSource(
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

    fun observeAcademicProfile(userId: String): Flow<AcademicProfile?> = flow {
        val uid = requireUserId(userId)
        val docRef = userRoot(uid).collection("profile").document("academic")
        emitAll(
            wrapSnapshotCatch(
                docRef.snapshots().map { snapshot ->
                    if (!snapshot.exists()) null else snapshot.toAcademicProfile(uid)
                },
                OperationType.GET,
                docRef.path,
                uid
            )
        )
    }

    fun observeScheduleProfile(userId: String): Flow<ScheduleProfile?> = flow {
        val uid = requireUserId(userId)
        val docRef = userRoot(uid).collection("profile").document("schedule")
        emitAll(
            wrapSnapshotCatch(
                docRef.snapshots().map { snapshot ->
                    if (!snapshot.exists()) null else snapshot.toScheduleProfile(uid)
                },
                OperationType.GET,
                docRef.path,
                uid
            )
        )
    }

    fun observeUserPreferences(userId: String): Flow<UserPreferences?> = flow {
        val uid = requireUserId(userId)
        val docRef = userRoot(uid).collection("profile").document("preferences")
        emitAll(
            wrapSnapshotCatch(
                docRef.snapshots().map { snapshot ->
                    if (!snapshot.exists()) null else snapshot.toUserPreferences(uid)
                },
                OperationType.GET,
                docRef.path,
                uid
            )
        )
    }

    fun observeSubjects(userId: String): Flow<List<Subject>> = flow {
        val uid = requireUserId(userId)
        val colRef = userRoot(uid).collection("subjects")
        emitAll(
            wrapSnapshotCatch(
                colRef.snapshots().map { querySnapshot ->
                    querySnapshot.documents.mapNotNull { it.toSubject(uid) }
                },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    fun observeMemories(userId: String): Flow<List<PersonalMemory>> = flow {
        val uid = requireUserId(userId)
        val colRef = userRoot(uid).collection("memories")
        emitAll(
            wrapSnapshotCatch(
                colRef.snapshots().map { querySnapshot ->
                    querySnapshot.documents.mapNotNull { it.toPersonalMemory(uid) }
                },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    fun observeAcademicRecords(userId: String): Flow<List<AcademicRecord>> = flow {
        val uid = requireUserId(userId)
        val colRef = userRoot(uid).collection("academicRecords")
        emitAll(
            wrapSnapshotCatch(
                colRef.snapshots().map { querySnapshot ->
                    querySnapshot.documents.mapNotNull { it.toAcademicRecord(uid) }
                },
                OperationType.LIST,
                colRef.path,
                uid
            )
        )
    }

    suspend fun upsertAcademicProfile(profile: AcademicProfile): Result<Unit> {
        val path = "users/${profile.userId}/profile/academic"
        return try {
            val uid = requireUserId(profile.userId)
            val docRef = userRoot(uid).collection("profile").document("academic")
            val exists = docRef.get().await().exists()
            val mutableFields = mapOf(
                "displayName" to profile.displayName.trim(),
                "country" to profile.country.trim(),
                "educationBoard" to profile.educationBoard.trim(),
                "institution" to profile.institution.trim(),
                "academicLevel" to profile.academicLevel.trim(),
                "academicGroup" to profile.academicGroup.trim(),
                "examYear" to profile.examYear.toLong(),
                "curriculum" to profile.curriculum.trim(),
                "mainTarget" to profile.mainTarget.trim(),
                "universityTarget" to profile.universityTarget.trim(),
                "targetExamDate" to profile.targetExamDate.trim(),
                "onboardingCompleted" to profile.onboardingCompleted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertScheduleProfile(schedule: ScheduleProfile): Result<Unit> {
        val path = "users/${schedule.userId}/profile/schedule"
        return try {
            val uid = requireUserId(schedule.userId)
            val docRef = userRoot(uid).collection("profile").document("schedule")
            val exists = docRef.get().await().exists()
            val mutableFields = mapOf(
                "collegeHours" to schedule.collegeHours.trim(),
                "onlineClassHours" to schedule.onlineClassHours.trim(),
                "dailyAvailableHours" to schedule.dailyAvailableHours,
                "preferredStudyWindows" to schedule.preferredStudyWindows.take(10),
                "breakPreferences" to schedule.breakPreferences.trim(),
                "sleepSchedule" to schedule.sleepSchedule.trim(),
                "recurringResponsibilities" to schedule.recurringResponsibilities.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertUserPreferences(prefs: UserPreferences): Result<Unit> {
        val path = "users/${prefs.userId}/profile/preferences"
        return try {
            val uid = requireUserId(prefs.userId)
            val docRef = userRoot(uid).collection("profile").document("preferences")
            val exists = docRef.get().await().exists()
            val mutableFields = mapOf(
                "preferredLanguage" to prefs.preferredLanguage.code,
                "accountabilityMode" to prefs.accountabilityMode.name,
                "communicationStyle" to prefs.communicationStyle.name,
                "preferredStudyMethod" to prefs.preferredStudyMethod.trim(),
                "themeMode" to prefs.themeMode.name,
                "novaSoundEnabled" to prefs.novaSoundEnabled,
                "novaReducedMotion" to prefs.novaReducedMotion,
                "novaInteractionEnabled" to prefs.novaInteractionEnabled,
                "reminderQuietHours" to prefs.reminderQuietHours.trim(),
                "nightlyAccountabilityTime" to prefs.nightlyAccountabilityTime.trim(),
                "examRemindersEnabled" to prefs.examRemindersEnabled,
                "weeklyReportRemindersEnabled" to prefs.weeklyReportRemindersEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertSubject(subject: Subject): Result<Unit> {
        val path = "users/${subject.userId}/subjects/${subject.id}"
        return try {
            val uid = requireUserId(subject.userId)
            require(subject.id.isNotBlank()) { "Subject ID cannot be blank" }
            val docRef = userRoot(uid).collection("subjects").document(subject.id)
            val exists = docRef.get().await().exists()
            val mutableFields = mapOf(
                "name" to subject.name.trim(),
                "code" to subject.code.trim(),
                "totalChapters" to subject.totalChapters.toLong(),
                "completedChapters" to subject.completedChapters.toLong(),
                "understandingLevel" to subject.understandingLevel.toLong(),
                "difficulty" to subject.difficulty.name,
                "confirmedStrengths" to subject.confirmedStrengths.trim(),
                "confirmedWeaknesses" to subject.confirmedWeaknesses.trim(),
                "revisionStatus" to subject.revisionStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(userId: String, subjectId: String): Result<Unit> {
        val path = "users/$userId/subjects/$subjectId"
        return try {
            val uid = requireUserId(userId)
            userRoot(uid).collection("subjects").document(subjectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMemory(memory: PersonalMemory): Result<Unit> {
        val path = "users/${memory.userId}/memories/${memory.id}"
        return try {
            val uid = requireUserId(memory.userId)
            require(memory.id.isNotBlank()) { "Memory ID cannot be blank" }
            val docRef = userRoot(uid).collection("memories").document(memory.id)
            val exists = docRef.get().await().exists()
            val mutableFields = buildMap<String, Any> {
                put("category", memory.category.name)
                put("title", memory.title.trim())
                put("value", memory.value.trim())
                put("sourceType", memory.sourceType.name)
                memory.sourceReference?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    put("sourceReference", it)
                }
                memory.confidence?.let { put("confidence", it) }
                put("confirmedByUser", memory.confirmedByUser)
                put("active", memory.active)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
        val path = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireUserId(userId)
            userRoot(uid).collection("memories").document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertAcademicRecord(record: AcademicRecord): Result<Unit> {
        val path = "users/${record.userId}/academicRecords/${record.id}"
        return try {
            val uid = requireUserId(record.userId)
            require(record.id.isNotBlank()) { "Record ID cannot be blank" }
            val docRef = userRoot(uid).collection("academicRecords").document(record.id)
            val exists = docRef.get().await().exists()
            val mutableFields = mapOf(
                "examName" to record.examName.trim(),
                "examDate" to record.examDate.trim(),
                "subjectName" to record.subjectName.trim(),
                "marksObtained" to record.marksObtained,
                "maxMarks" to record.maxMarks,
                "grade" to record.grade.trim(),
                "topicFeedback" to record.topicFeedback.trim(),
                "mistakes" to record.mistakes.trim(),
                "notes" to record.notes.trim(),
                "sourceType" to record.sourceType.name,
                "confirmedByUser" to record.confirmedByUser,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (exists) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAcademicRecord(userId: String, recordId: String): Result<Unit> {
        val path = "users/$userId/academicRecords/$recordId"
        return try {
            val uid = requireUserId(userId)
            userRoot(uid).collection("academicRecords").document(recordId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserDocuments(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val root = userRoot(uid)
            listOf("academic", "schedule", "preferences").forEach { docId ->
                root.collection("profile").document(docId).delete().await()
            }
            listOf("subjects", "memories", "academicRecords").forEach { colName ->
                val docs = root.collection(colName).get().await()
                docs.documents.forEach { it.reference.delete().await() }
            }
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

private fun DocumentSnapshot.toAcademicProfile(uid: String): AcademicProfile {
    val data = data ?: return AcademicProfile(userId = uid)
    return AcademicProfile(
        userId = uid,
        displayName = data["displayName"] as? String ?: "",
        country = data["country"] as? String ?: "Bangladesh",
        educationBoard = data["educationBoard"] as? String ?: "Dhaka",
        institution = data["institution"] as? String ?: "",
        academicLevel = data["academicLevel"] as? String ?: "HSC",
        academicGroup = data["academicGroup"] as? String ?: "Science",
        examYear = (data["examYear"] as? Number)?.toInt() ?: 2027,
        curriculum = data["curriculum"] as? String ?: "NCTB HSC Science",
        mainTarget = data["mainTarget"] as? String ?: "",
        universityTarget = data["universityTarget"] as? String ?: "",
        targetExamDate = data["targetExamDate"] as? String ?: "",
        onboardingCompleted = data["onboardingCompleted"] as? Boolean ?: false,
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}

private fun DocumentSnapshot.toScheduleProfile(uid: String): ScheduleProfile {
    val data = data ?: return ScheduleProfile(userId = uid)
    val rawWindows = (data["preferredStudyWindows"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    return ScheduleProfile(
        userId = uid,
        collegeHours = data["collegeHours"] as? String ?: "",
        onlineClassHours = data["onlineClassHours"] as? String ?: "",
        dailyAvailableHours = (data["dailyAvailableHours"] as? Number)?.toDouble() ?: 5.0,
        preferredStudyWindows = rawWindows,
        breakPreferences = data["breakPreferences"] as? String ?: "",
        sleepSchedule = data["sleepSchedule"] as? String ?: "",
        recurringResponsibilities = data["recurringResponsibilities"] as? String ?: "",
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}

private fun DocumentSnapshot.toUserPreferences(uid: String): UserPreferences {
    val data = data ?: return UserPreferences(userId = uid)
    return UserPreferences(
        userId = uid,
        preferredLanguage = LanguageOption.fromCode(data["preferredLanguage"] as? String),
        accountabilityMode = AccountabilityMode.fromRaw(data["accountabilityMode"] as? String),
        communicationStyle = CommunicationStyle.fromRaw(data["communicationStyle"] as? String),
        preferredStudyMethod = data["preferredStudyMethod"] as? String ?: "Active Recall",
        themeMode = ThemeMode.fromRaw(data["themeMode"] as? String),
        novaSoundEnabled = data["novaSoundEnabled"] as? Boolean ?: false,
        novaReducedMotion = data["novaReducedMotion"] as? Boolean ?: false,
        novaInteractionEnabled = data["novaInteractionEnabled"] as? Boolean ?: true,
        reminderQuietHours = data["reminderQuietHours"] as? String ?: "",
        nightlyAccountabilityTime = data["nightlyAccountabilityTime"] as? String ?: "22:00",
        examRemindersEnabled = data["examRemindersEnabled"] as? Boolean ?: true,
        weeklyReportRemindersEnabled = data["weeklyReportRemindersEnabled"] as? Boolean ?: true,
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}

private fun DocumentSnapshot.toSubject(uid: String): Subject? {
    val data = data ?: return null
    return Subject(
        id = id,
        userId = uid,
        name = data["name"] as? String ?: return null,
        code = data["code"] as? String ?: "",
        totalChapters = (data["totalChapters"] as? Number)?.toInt() ?: 10,
        completedChapters = (data["completedChapters"] as? Number)?.toInt() ?: 0,
        understandingLevel = (data["understandingLevel"] as? Number)?.toInt() ?: 3,
        difficulty = SubjectDifficulty.fromRaw(data["difficulty"] as? String),
        confirmedStrengths = data["confirmedStrengths"] as? String ?: "",
        confirmedWeaknesses = data["confirmedWeaknesses"] as? String ?: "",
        revisionStatus = RevisionStatus.fromRaw(data["revisionStatus"] as? String),
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}

private fun DocumentSnapshot.toPersonalMemory(uid: String): PersonalMemory? {
    val data = data ?: return null
    return PersonalMemory(
        id = id,
        userId = uid,
        category = MemoryCategory.fromRaw(data["category"] as? String),
        title = data["title"] as? String ?: return null,
        value = data["value"] as? String ?: return null,
        sourceType = MemorySourceType.fromRaw(data["sourceType"] as? String),
        sourceReference = data["sourceReference"] as? String,
        confidence = (data["confidence"] as? Number)?.toDouble(),
        confirmedByUser = data["confirmedByUser"] as? Boolean ?: false,
        active = data["active"] as? Boolean ?: true,
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}

private fun DocumentSnapshot.toAcademicRecord(uid: String): AcademicRecord? {
    val data = data ?: return null
    return AcademicRecord(
        id = id,
        userId = uid,
        examName = data["examName"] as? String ?: return null,
        examDate = data["examDate"] as? String ?: "",
        subjectName = data["subjectName"] as? String ?: "",
        marksObtained = (data["marksObtained"] as? Number)?.toDouble() ?: 0.0,
        maxMarks = (data["maxMarks"] as? Number)?.toDouble() ?: 100.0,
        grade = data["grade"] as? String ?: "",
        topicFeedback = data["topicFeedback"] as? String ?: "",
        mistakes = data["mistakes"] as? String ?: "",
        notes = data["notes"] as? String ?: "",
        sourceType = AcademicRecordSourceType.fromRaw(data["sourceType"] as? String),
        confirmedByUser = data["confirmedByUser"] as? Boolean ?: true,
        createdAtMillis = estimateMillis("createdAt"),
        updatedAtMillis = estimateMillis("updatedAt"),
        syncStatus = SyncStatus.SYNCED
    )
}
