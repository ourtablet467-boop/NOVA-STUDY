package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.core.common.SyncStatus
import com.example.data.local.NovaLocalDatabase
import com.example.data.local.toEntity
import com.example.data.remote.FirestoreAcademicDataSource
import com.example.domain.model.AcademicProfile
import com.example.domain.model.AcademicRecord
import com.example.domain.model.PersonalMemory
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.UserPreferences
import com.example.domain.validation.DomainValidators
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SyncSummary(
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val syncedCount: Int = 0
)

class AcademicRepository(
    private val localDb: NovaLocalDatabase,
    private val remote: FirestoreAcademicDataSource
) {
    constructor(context: Context) : this(
        localDb = NovaLocalDatabase.getInstance(context.applicationContext),
        remote = FirestoreAcademicDataSource(context.applicationContext)
    )

    private val profileDao = localDb.academicProfileDao()
    private val scheduleDao = localDb.scheduleProfileDao()
    private val prefsDao = localDb.userPreferencesDao()
    private val subjectDao = localDb.subjectDao()
    private val memoryDao = localDb.personalMemoryDao()
    private val recordDao = localDb.academicRecordDao()

    private var syncJobs: List<Job> = emptyList()

    fun observeAcademicProfile(userId: String): Flow<AcademicProfile?> =
        profileDao.observeProfile(userId).map { it?.toDomain() }

    fun observeScheduleProfile(userId: String): Flow<ScheduleProfile?> =
        scheduleDao.observeSchedule(userId).map { it?.toDomain() }

    fun observeUserPreferences(userId: String): Flow<UserPreferences?> =
        prefsDao.observePreferences(userId).map { it?.toDomain() }

    fun observeSubjects(userId: String): Flow<List<Subject>> =
        subjectDao.observeSubjects(userId).map { list -> list.map { it.toDomain() } }

    fun observeMemories(userId: String): Flow<List<PersonalMemory>> =
        memoryDao.observeMemories(userId).map { list -> list.map { it.toDomain() } }

    fun observeAcademicRecords(userId: String): Flow<List<AcademicRecord>> =
        recordDao.observeRecords(userId).map { list -> list.map { it.toDomain() } }

    fun observeSyncSummary(userId: String): Flow<SyncSummary> = combine(
        observeAcademicProfile(userId),
        observeScheduleProfile(userId),
        observeUserPreferences(userId),
        observeSubjects(userId),
        observeMemories(userId),
        observeAcademicRecords(userId)
    ) { values ->
        val profile = values[0] as AcademicProfile?
        val schedule = values[1] as ScheduleProfile?
        val prefs = values[2] as UserPreferences?
        @Suppress("UNCHECKED_CAST")
        val subjects = values[3] as List<Subject>
        @Suppress("UNCHECKED_CAST")
        val memories = values[4] as List<PersonalMemory>
        @Suppress("UNCHECKED_CAST")
        val records = values[5] as List<AcademicRecord>

        val allStatuses = buildList {
            profile?.syncStatus?.let(::add)
            schedule?.syncStatus?.let(::add)
            prefs?.syncStatus?.let(::add)
            subjects.forEach { add(it.syncStatus) }
            memories.forEach { add(it.syncStatus) }
            records.forEach { add(it.syncStatus) }
        }
        SyncSummary(
            pendingCount = allStatuses.count { it == SyncStatus.PENDING_SYNC || it == SyncStatus.LOCAL_ONLY },
            failedCount = allStatuses.count { it == SyncStatus.SYNC_FAILED },
            syncedCount = allStatuses.count { it == SyncStatus.SYNCED }
        )
    }

    fun startRemoteSync(userId: String, scope: CoroutineScope, onRemoteError: (String) -> Unit = {}) {
        stopRemoteSync()
        syncJobs = listOf(
            scope.launch {
                remote.observeAcademicProfile(userId)
                    .catch { e -> handleStreamFailure(e, onRemoteError) }
                    .collect { remoteProfile ->
                        if (remoteProfile != null) {
                            val local = profileDao.getProfileOnce(userId)
                            if (shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, remoteProfile.updatedAtMillis)) {
                                profileDao.upsert(remoteProfile.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            },
            scope.launch {
                remote.observeScheduleProfile(userId)
                    .catch { e -> handleStreamFailure(e, onRemoteError) }
                    .collect { remoteSchedule ->
                        if (remoteSchedule != null) {
                            val local = scheduleDao.getScheduleOnce(userId)
                            if (shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, remoteSchedule.updatedAtMillis)) {
                                scheduleDao.upsert(remoteSchedule.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            },
            scope.launch {
                remote.observeUserPreferences(userId)
                    .catch { e -> handleStreamFailure(e, onRemoteError) }
                    .collect { remotePrefs ->
                        if (remotePrefs != null) {
                            val local = prefsDao.getPreferencesOnce(userId)
                            if (shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, remotePrefs.updatedAtMillis)) {
                                prefsDao.upsert(remotePrefs.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            },
            scope.launch {
                remote.observeSubjects(userId)
                    .catch { e -> handleStreamFailure(e, onRemoteError) }
                    .collect { remoteList ->
                        remoteList.forEach { remoteItem ->
                            val local = subjectDao.getByIdOnce(remoteItem.id)
                            if (local?.pendingDelete != true &&
                                shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, remoteItem.updatedAtMillis)
                            ) {
                                subjectDao.upsert(remoteItem.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            },
            scope.launch {
                remote.observeMemories(userId)
                    .catch { e -> handleStreamFailure(e, onRemoteError) }
                    .collect { remoteList ->
                        remoteList.forEach { remoteItem ->
                            val local = memoryDao.getByIdOnce(remoteItem.id)
                            if (local?.pendingDelete != true &&
                                shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, remoteItem.updatedAtMillis)
                            ) {
                                memoryDao.upsert(remoteItem.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            },
            scope.launch {
                remote.observeAcademicRecords(userId)
                    .catch { e -> handleStreamFailure(e, onRemoteError) }
                    .collect { remoteList ->
                        remoteList.forEach { remoteItem ->
                            val local = recordDao.getByIdOnce(remoteItem.id)
                            if (local?.pendingDelete != true &&
                                shouldAcceptRemote(local?.syncStatus, local?.updatedAtMillis, remoteItem.updatedAtMillis)
                            ) {
                                recordDao.upsert(remoteItem.toEntity(SyncStatus.SYNCED))
                            }
                        }
                    }
            }
        )
    }

    fun stopRemoteSync() {
        syncJobs.forEach { it.cancel() }
        syncJobs = emptyList()
    }

    private fun shouldAcceptRemote(
        localSyncStatus: String?,
        localUpdatedAt: Long?,
        remoteUpdatedAt: Long
    ): Boolean {
        if (localSyncStatus == null) return true
        val status = SyncStatus.fromRaw(localSyncStatus)
        // Never silently overwrite unsynced or failed local changes with stale remote snapshots
        if (status == SyncStatus.PENDING_SYNC || status == SyncStatus.SYNC_FAILED || status == SyncStatus.LOCAL_ONLY) {
            return false
        }
        return remoteUpdatedAt >= (localUpdatedAt ?: 0L)
    }

    private fun handleStreamFailure(error: Throwable, onRemoteError: (String) -> Unit) {
        if (error is CancellationException) throw error
        Log.w(TAG, "Remote snapshot sync warning (offline fallback active)", error)
        onRemoteError(error.localizedMessage ?: "Cloud sync temporarily unavailable; using local cache.")
    }

    suspend fun saveAcademicProfile(profile: AcademicProfile): Result<Unit> {
        val validation = DomainValidators.validateAcademicProfile(profile)
        if (!validation.isValid) return Result.failure(IllegalArgumentException(validation.errorMessage))

        val now = System.currentTimeMillis()
        val stamped = profile.copy(
            createdAtMillis = if (profile.createdAtMillis == 0L) now else profile.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        profileDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        val remoteResult = remote.upsertAcademicProfile(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        profileDao.upsert(stamped.copy(syncStatus = finalStatus).toEntity(finalStatus))
        return remoteResult
    }

    suspend fun saveScheduleProfile(schedule: ScheduleProfile): Result<Unit> {
        val validation = DomainValidators.validateScheduleProfile(schedule)
        if (!validation.isValid) return Result.failure(IllegalArgumentException(validation.errorMessage))

        val now = System.currentTimeMillis()
        val stamped = schedule.copy(
            createdAtMillis = if (schedule.createdAtMillis == 0L) now else schedule.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        scheduleDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        val remoteResult = remote.upsertScheduleProfile(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        scheduleDao.upsert(stamped.copy(syncStatus = finalStatus).toEntity(finalStatus))
        return remoteResult
    }

    suspend fun saveUserPreferences(prefs: UserPreferences): Result<Unit> {
        val now = System.currentTimeMillis()
        val stamped = prefs.copy(
            createdAtMillis = if (prefs.createdAtMillis == 0L) now else prefs.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        prefsDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        val remoteResult = remote.upsertUserPreferences(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        prefsDao.upsert(stamped.copy(syncStatus = finalStatus).toEntity(finalStatus))
        return remoteResult
    }

    suspend fun saveSubject(subject: Subject): Result<Unit> {
        val validation = DomainValidators.validateSubject(subject)
        if (!validation.isValid) return Result.failure(IllegalArgumentException(validation.errorMessage))

        val now = System.currentTimeMillis()
        val resolvedId = subject.id.ifBlank { "subj_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val stamped = subject.copy(
            id = resolvedId,
            createdAtMillis = if (subject.createdAtMillis == 0L) now else subject.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        subjectDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        val remoteResult = remote.upsertSubject(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        subjectDao.upsert(stamped.copy(syncStatus = finalStatus).toEntity(finalStatus))
        return remoteResult
    }

    suspend fun deleteSubject(userId: String, subjectId: String): Result<Unit> {
        val existing = subjectDao.getByIdOnce(subjectId)
        if (existing != null) {
            subjectDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.PENDING_SYNC.name))
        }
        val remoteResult = remote.deleteSubject(userId, subjectId)
        if (remoteResult.isSuccess) {
            subjectDao.deleteById(subjectId)
        } else if (existing != null) {
            subjectDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.SYNC_FAILED.name))
        }
        return remoteResult
    }

    suspend fun saveMemory(memory: PersonalMemory): Result<Unit> {
        val validation = DomainValidators.validatePersonalMemory(memory)
        if (!validation.isValid) return Result.failure(IllegalArgumentException(validation.errorMessage))

        val currentMemories = memoryDao.getAllForUserOnce(memory.userId)
            .filter { !it.pendingDelete }
            .map { it.toDomain() }
        val duplicate = DomainValidators.findDuplicateMemory(
            existing = currentMemories,
            category = memory.category,
            title = memory.title,
            excludeId = memory.id.ifBlank { null }
        )
        if (duplicate != null && memory.id.isBlank()) {
            // Update existing memory cleanly instead of creating duplicate entries
            return saveMemory(
                duplicate.copy(
                    value = memory.value,
                    sourceType = memory.sourceType,
                    sourceReference = memory.sourceReference,
                    confidence = memory.confidence,
                    confirmedByUser = memory.confirmedByUser
                )
            )
        }

        val now = System.currentTimeMillis()
        val resolvedId = memory.id.ifBlank { "mem_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val stamped = memory.copy(
            id = resolvedId,
            createdAtMillis = if (memory.createdAtMillis == 0L) now else memory.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        memoryDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        val remoteResult = remote.upsertMemory(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        memoryDao.upsert(stamped.copy(syncStatus = finalStatus).toEntity(finalStatus))
        return remoteResult
    }

    suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
        val existing = memoryDao.getByIdOnce(memoryId)
        if (existing != null) {
            memoryDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.PENDING_SYNC.name))
        }
        val remoteResult = remote.deleteMemory(userId, memoryId)
        if (remoteResult.isSuccess) {
            memoryDao.deleteById(memoryId)
        } else if (existing != null) {
            memoryDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.SYNC_FAILED.name))
        }
        return remoteResult
    }

    suspend fun saveAcademicRecord(record: AcademicRecord): Result<Unit> {
        val validation = DomainValidators.validateAcademicRecord(record)
        if (!validation.isValid) return Result.failure(IllegalArgumentException(validation.errorMessage))

        val now = System.currentTimeMillis()
        val resolvedId = record.id.ifBlank { "rec_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val stamped = record.copy(
            id = resolvedId,
            createdAtMillis = if (record.createdAtMillis == 0L) now else record.createdAtMillis,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING_SYNC
        )
        recordDao.upsert(stamped.toEntity(SyncStatus.PENDING_SYNC))
        val remoteResult = remote.upsertAcademicRecord(stamped)
        val finalStatus = if (remoteResult.isSuccess) SyncStatus.SYNCED else SyncStatus.SYNC_FAILED
        recordDao.upsert(stamped.copy(syncStatus = finalStatus).toEntity(finalStatus))
        return remoteResult
    }

    suspend fun deleteAcademicRecord(userId: String, recordId: String): Result<Unit> {
        val existing = recordDao.getByIdOnce(recordId)
        if (existing != null) {
            recordDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.PENDING_SYNC.name))
        }
        val remoteResult = remote.deleteAcademicRecord(userId, recordId)
        if (remoteResult.isSuccess) {
            recordDao.deleteById(recordId)
        } else if (existing != null) {
            recordDao.upsert(existing.copy(pendingDelete = true, syncStatus = SyncStatus.SYNC_FAILED.name))
        }
        return remoteResult
    }

    suspend fun retryPendingSync(userId: String): Result<Int> {
        var syncedItems = 0
        var lastError: Throwable? = null

        profileDao.getProfileOnce(userId)?.let { entity ->
            if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertAcademicProfile(entity.toDomain())
                if (res.isSuccess) {
                    profileDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name))
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            }
        }

        scheduleDao.getScheduleOnce(userId)?.let { entity ->
            if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertScheduleProfile(entity.toDomain())
                if (res.isSuccess) {
                    scheduleDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name))
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            }
        }

        prefsDao.getPreferencesOnce(userId)?.let { entity ->
            if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertUserPreferences(entity.toDomain())
                if (res.isSuccess) {
                    prefsDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name))
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            }
        }

        subjectDao.getAllForUserOnce(userId).forEach { entity ->
            if (entity.pendingDelete) {
                val res = remote.deleteSubject(userId, entity.id)
                if (res.isSuccess) {
                    subjectDao.deleteById(entity.id)
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            } else if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertSubject(entity.toDomain())
                if (res.isSuccess) {
                    subjectDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name))
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            }
        }

        memoryDao.getAllForUserOnce(userId).forEach { entity ->
            if (entity.pendingDelete) {
                val res = remote.deleteMemory(userId, entity.id)
                if (res.isSuccess) {
                    memoryDao.deleteById(entity.id)
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            } else if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertMemory(entity.toDomain())
                if (res.isSuccess) {
                    memoryDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name))
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            }
        }

        recordDao.getAllForUserOnce(userId).forEach { entity ->
            if (entity.pendingDelete) {
                val res = remote.deleteAcademicRecord(userId, entity.id)
                if (res.isSuccess) {
                    recordDao.deleteById(entity.id)
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            } else if (entity.syncStatus != SyncStatus.SYNCED.name) {
                val res = remote.upsertAcademicRecord(entity.toDomain())
                if (res.isSuccess) {
                    recordDao.upsert(entity.copy(syncStatus = SyncStatus.SYNCED.name))
                    syncedItems++
                } else {
                    lastError = res.exceptionOrNull()
                }
            }
        }

        val err = lastError
        return if (err != null) Result.failure(err) else Result.success(syncedItems)
    }

    suspend fun exportUserDataJson(userId: String): String {
        val profile = profileDao.getProfileOnce(userId)?.toDomain()
        val schedule = scheduleDao.getScheduleOnce(userId)?.toDomain()
        val prefs = prefsDao.getPreferencesOnce(userId)?.toDomain()
        val subjects = subjectDao.getAllForUserOnce(userId).filter { !it.pendingDelete }.map { it.toDomain() }
        val memories = memoryDao.getAllForUserOnce(userId).filter { !it.pendingDelete }.map { it.toDomain() }
        val records = recordDao.getAllForUserOnce(userId).filter { !it.pendingDelete }.map { it.toDomain() }

        return JSONObject().apply {
            put("exportedAtMillis", System.currentTimeMillis())
            put("academicProfile", JSONObject().apply {
                put("displayName", profile?.displayName ?: "")
                put("country", profile?.country ?: "")
                put("educationBoard", profile?.educationBoard ?: "")
                put("institution", profile?.institution ?: "")
                put("academicLevel", profile?.academicLevel ?: "")
                put("academicGroup", profile?.academicGroup ?: "")
                put("examYear", profile?.examYear ?: 2027)
                put("mainTarget", profile?.mainTarget ?: "")
                put("universityTarget", profile?.universityTarget ?: "")
            })
            put("schedule", JSONObject().apply {
                put("collegeHours", schedule?.collegeHours ?: "")
                put("onlineClassHours", schedule?.onlineClassHours ?: "")
                put("dailyAvailableHours", schedule?.dailyAvailableHours ?: 0.0)
                put("preferredStudyWindows", JSONArray(schedule?.preferredStudyWindows ?: emptyList<String>()))
            })
            put("preferences", JSONObject().apply {
                put("language", prefs?.preferredLanguage?.code ?: "bilingual")
                put("accountabilityMode", prefs?.accountabilityMode?.name ?: "STRICT")
                put("communicationStyle", prefs?.communicationStyle?.name ?: "WITTY_SARCASTIC")
            })
            put("subjects", JSONArray(subjects.map { s ->
                JSONObject().apply {
                    put("name", s.name)
                    put("completedChapters", s.completedChapters)
                    put("totalChapters", s.totalChapters)
                    put("understandingLevel", s.understandingLevel)
                    put("difficulty", s.difficulty.name)
                }
            }))
            put("memories", JSONArray(memories.map { m ->
                JSONObject().apply {
                    put("category", m.category.name)
                    put("title", m.title)
                    put("value", m.value)
                    put("sourceType", m.sourceType.name)
                    put("confirmedByUser", m.confirmedByUser)
                }
            }))
            put("academicRecords", JSONArray(records.map { r ->
                JSONObject().apply {
                    put("examName", r.examName)
                    put("examDate", r.examDate)
                    put("subjectName", r.subjectName)
                    put("marksObtained", r.marksObtained)
                    put("maxMarks", r.maxMarks)
                    put("grade", r.grade)
                }
            }))
        }.toString(2)
    }

    suspend fun deleteAllUserData(userId: String): Result<Unit> {
        val remoteResult = remote.deleteAllUserDocuments(userId)
        profileDao.deleteForUser(userId)
        scheduleDao.deleteForUser(userId)
        prefsDao.deleteForUser(userId)
        subjectDao.deleteForUser(userId)
        memoryDao.deleteForUser(userId)
        recordDao.deleteForUser(userId)
        return remoteResult
    }

    companion object {
        private const val TAG = "AcademicRepository"
    }
}
