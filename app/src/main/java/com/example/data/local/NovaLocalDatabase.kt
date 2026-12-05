package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AcademicProfileEntity::class,
        ScheduleProfileEntity::class,
        UserPreferencesEntity::class,
        SubjectEntity::class,
        PersonalMemoryEntity::class,
        AcademicRecordEntity::class,
        WeeklyPlanEntity::class,
        AcademicActivityEntity::class,
        PlannerNoteEntity::class,
        ScheduleBlockEntity::class,
        PlannerImportJobEntity::class,
        PlanRevisionSnapshotEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NovaLocalDatabase : RoomDatabase() {
    abstract fun academicProfileDao(): AcademicProfileDao
    abstract fun scheduleProfileDao(): ScheduleProfileDao
    abstract fun userPreferencesDao(): UserPreferencesDao
    abstract fun subjectDao(): SubjectDao
    abstract fun personalMemoryDao(): PersonalMemoryDao
    abstract fun academicRecordDao(): AcademicRecordDao

    // Part 2 DAOs
    abstract fun weeklyPlanDao(): WeeklyPlanDao
    abstract fun academicActivityDao(): AcademicActivityDao
    abstract fun plannerNoteDao(): PlannerNoteDao
    abstract fun scheduleBlockDao(): ScheduleBlockDao
    abstract fun plannerImportJobDao(): PlannerImportJobDao
    abstract fun planRevisionDao(): PlanRevisionDao

    companion object {
        @Volatile
        private var INSTANCE: NovaLocalDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `weekly_plans` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `weekStartDate` TEXT NOT NULL,
                        `weekEndDate` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `sourceInputMethod` TEXT NOT NULL,
                        `sourceNoteId` TEXT,
                        `objectivesJson` TEXT NOT NULL,
                        `fridayExamSubjectsJson` TEXT NOT NULL,
                        `fridayExamFocusNote` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `evaluationScore` INTEGER,
                        `evaluationVerdict` TEXT,
                        `evaluationSummary` TEXT NOT NULL,
                        `revisionNumber` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weekly_plans_userId_weekStartDate` ON `weekly_plans` (`userId`, `weekStartDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_weekly_plans_userId_status` ON `weekly_plans` (`userId`, `status`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_activities` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `weeklyPlanId` TEXT NOT NULL,
                        `plannedDate` TEXT NOT NULL,
                        `dayOfWeek` TEXT NOT NULL,
                        `subjectId` TEXT,
                        `subjectName` TEXT NOT NULL,
                        `chapterOrTopic` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `activityType` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `estimatedDurationMinutes` INTEGER NOT NULL,
                        `actualDurationMinutes` INTEGER,
                        `preferredTimeSlot` TEXT,
                        `status` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `sourceMethod` TEXT NOT NULL,
                        `linkedNoteId` TEXT,
                        `uncertaintyNote` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_activities_userId_weeklyPlanId` ON `daily_activities` (`userId`, `weeklyPlanId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_activities_userId_plannedDate` ON `daily_activities` (`userId`, `plannedDate`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `planner_notes` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `bodyText` TEXT NOT NULL,
                        `isChecklistMode` INTEGER NOT NULL,
                        `checklistJson` TEXT NOT NULL,
                        `targetWeekStartDate` TEXT,
                        `linkedSubjectId` TEXT,
                        `tagsJson` TEXT NOT NULL,
                        `convertedPlanId` TEXT,
                        `isPinned` INTEGER NOT NULL,
                        `lastEditedAtMillis` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_planner_notes_userId_lastEditedAtMillis` ON `planner_notes` (`userId`, `lastEditedAtMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `schedule_blocks` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `blockType` TEXT NOT NULL,
                        `startTime24` TEXT NOT NULL,
                        `endTime24` TEXT NOT NULL,
                        `daysOfWeekJson` TEXT NOT NULL,
                        `isConfirmedByUser` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_schedule_blocks_userId` ON `schedule_blocks` (`userId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `planner_import_jobs` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `state` TEXT NOT NULL,
                        `pagesJson` TEXT NOT NULL,
                        `draftJson` TEXT,
                        `errorMessage` TEXT,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_planner_import_jobs_userId_updatedAtMillis` ON `planner_import_jobs` (`userId`, `updatedAtMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `plan_revisions` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `weeklyPlanId` TEXT NOT NULL,
                        `revisionNumber` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `changeSummary` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_plan_revisions_weeklyPlanId_revisionNumber` ON `plan_revisions` (`weeklyPlanId`, `revisionNumber`)")
            }
        }

        fun getInstance(context: Context): NovaLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaLocalDatabase::class.java,
                    "nova_study_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
