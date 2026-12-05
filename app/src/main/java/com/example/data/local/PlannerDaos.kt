package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WeeklyPlanDao {
    @Query("SELECT * FROM weekly_plans WHERE userId = :userId AND pendingDelete = 0 ORDER BY weekStartDate DESC, updatedAtMillis DESC")
    fun observeWeeklyPlans(userId: String): Flow<List<WeeklyPlanEntity>>

    @Query("SELECT * FROM weekly_plans WHERE userId = :userId")
    suspend fun getAllForUserOnce(userId: String): List<WeeklyPlanEntity>

    @Query("SELECT * FROM weekly_plans WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): WeeklyPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WeeklyPlanEntity)

    @Query("DELETE FROM weekly_plans WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM weekly_plans WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface AcademicActivityDao {
    @Query("SELECT * FROM daily_activities WHERE userId = :userId AND pendingDelete = 0 ORDER BY plannedDate ASC, sortOrder ASC, updatedAtMillis ASC")
    fun observeActivitiesForUser(userId: String): Flow<List<AcademicActivityEntity>>

    @Query("SELECT * FROM daily_activities WHERE weeklyPlanId = :planId AND pendingDelete = 0 ORDER BY plannedDate ASC, sortOrder ASC")
    fun observeActivitiesForPlan(planId: String): Flow<List<AcademicActivityEntity>>

    @Query("SELECT * FROM daily_activities WHERE userId = :userId")
    suspend fun getAllForUserOnce(userId: String): List<AcademicActivityEntity>

    @Query("SELECT * FROM daily_activities WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): AcademicActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AcademicActivityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AcademicActivityEntity>)

    @Query("DELETE FROM daily_activities WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM daily_activities WHERE weeklyPlanId = :planId")
    suspend fun deleteForPlan(planId: String)

    @Query("DELETE FROM daily_activities WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface PlannerNoteDao {
    @Query("SELECT * FROM planner_notes WHERE userId = :userId AND pendingDelete = 0 ORDER BY isPinned DESC, lastEditedAtMillis DESC")
    fun observeNotes(userId: String): Flow<List<PlannerNoteEntity>>

    @Query("SELECT * FROM planner_notes WHERE userId = :userId")
    suspend fun getAllForUserOnce(userId: String): List<PlannerNoteEntity>

    @Query("SELECT * FROM planner_notes WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): PlannerNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlannerNoteEntity)

    @Query("DELETE FROM planner_notes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM planner_notes WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface ScheduleBlockDao {
    @Query("SELECT * FROM schedule_blocks WHERE userId = :userId AND pendingDelete = 0 ORDER BY startTime24 ASC")
    fun observeScheduleBlocks(userId: String): Flow<List<ScheduleBlockEntity>>

    @Query("SELECT * FROM schedule_blocks WHERE userId = :userId")
    suspend fun getAllForUserOnce(userId: String): List<ScheduleBlockEntity>

    @Query("SELECT * FROM schedule_blocks WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): ScheduleBlockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScheduleBlockEntity)

    @Query("DELETE FROM schedule_blocks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM schedule_blocks WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface PlannerImportJobDao {
    @Query("SELECT * FROM planner_import_jobs WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeJobs(userId: String): Flow<List<PlannerImportJobEntity>>

    @Query("SELECT * FROM planner_import_jobs WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): PlannerImportJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PlannerImportJobEntity)

    @Query("DELETE FROM planner_import_jobs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM planner_import_jobs WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}

@Dao
interface PlanRevisionDao {
    @Query("SELECT * FROM plan_revisions WHERE weeklyPlanId = :planId ORDER BY revisionNumber DESC")
    fun observeRevisionsForPlan(planId: String): Flow<List<PlanRevisionSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PlanRevisionSnapshotEntity)

    @Query("DELETE FROM plan_revisions WHERE userId = :userId")
    suspend fun deleteForUser(userId: String)
}
