package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AcademicProfileDao {
    @Query("SELECT * FROM academic_profiles WHERE userId = :userId AND pendingDelete = 0 LIMIT 1")
    fun observeProfile(userId: String): Flow<AcademicProfileEntity?>

    @Query("SELECT * FROM academic_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfileOnce(userId: String): AcademicProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AcademicProfileEntity)

    @Query("DELETE FROM academic_profiles WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface ScheduleProfileDao {
    @Query("SELECT * FROM schedule_profiles WHERE userId = :userId AND pendingDelete = 0 LIMIT 1")
    fun observeSchedule(userId: String): Flow<ScheduleProfileEntity?>

    @Query("SELECT * FROM schedule_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getScheduleOnce(userId: String): ScheduleProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScheduleProfileEntity)

    @Query("DELETE FROM schedule_profiles WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface UserPreferencesDao {
    @Query("SELECT * FROM user_preferences WHERE userId = :userId AND pendingDelete = 0 LIMIT 1")
    fun observePreferences(userId: String): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM user_preferences WHERE userId = :userId LIMIT 1")
    suspend fun getPreferencesOnce(userId: String): UserPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: UserPreferencesEntity)

    @Query("DELETE FROM user_preferences WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects WHERE userId = :userId AND pendingDelete = 0 ORDER BY name ASC")
    fun observeSubjects(userId: String): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE userId = :userId")
    suspend fun getAllForUserOnce(userId: String): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SubjectEntity)

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM subjects WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface PersonalMemoryDao {
    @Query("SELECT * FROM personal_memories WHERE userId = :userId AND pendingDelete = 0 AND active = 1 ORDER BY updatedAtMillis DESC")
    fun observeMemories(userId: String): Flow<List<PersonalMemoryEntity>>

    @Query("SELECT * FROM personal_memories WHERE userId = :userId")
    suspend fun getAllForUserOnce(userId: String): List<PersonalMemoryEntity>

    @Query("SELECT * FROM personal_memories WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): PersonalMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PersonalMemoryEntity)

    @Query("DELETE FROM personal_memories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM personal_memories WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface AcademicRecordDao {
    @Query("SELECT * FROM academic_records WHERE userId = :userId AND pendingDelete = 0 ORDER BY examDate DESC, updatedAtMillis DESC")
    fun observeRecords(userId: String): Flow<List<AcademicRecordEntity>>

    @Query("SELECT * FROM academic_records WHERE userId = :userId")
    suspend fun getAllForUserOnce(userId: String): List<AcademicRecordEntity>

    @Query("SELECT * FROM academic_records WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): AcademicRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AcademicRecordEntity)

    @Query("DELETE FROM academic_records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM academic_records WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}
