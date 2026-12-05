package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.SyncStatus
import com.example.data.local.NovaLocalDatabase
import com.example.data.local.PlannerNoteEntity
import com.example.data.local.WeeklyPlanEntity
import com.example.domain.model.FutureModuleContracts.PlannerInputMethod
import com.example.domain.model.WeeklyPlanStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NovaDatabaseMigrationTest {

    private val dbName = "migration_test_nova.db"

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `migration from v1 to v2 preserves Part 1 tables and initializes Part 2 Planner tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create genuine Room v1 schema and seed Part 1 user data
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { v1Db ->
            v1Db.version = 1
            v1Db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `academic_profiles` (
                    `userId` TEXT NOT NULL,
                    `displayName` TEXT NOT NULL,
                    `country` TEXT NOT NULL,
                    `educationBoard` TEXT NOT NULL,
                    `institution` TEXT NOT NULL,
                    `academicLevel` TEXT NOT NULL,
                    `academicGroup` TEXT NOT NULL,
                    `examYear` INTEGER NOT NULL,
                    `curriculum` TEXT NOT NULL,
                    `mainTarget` TEXT NOT NULL,
                    `universityTarget` TEXT NOT NULL,
                    `targetExamDate` TEXT NOT NULL,
                    `onboardingCompleted` INTEGER NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`userId`)
                )
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `schedule_profiles` (
                    `userId` TEXT NOT NULL,
                    `collegeHours` TEXT NOT NULL,
                    `onlineClassHours` TEXT NOT NULL,
                    `dailyAvailableHours` REAL NOT NULL,
                    `preferredStudyWindowsJoined` TEXT NOT NULL,
                    `breakPreferences` TEXT NOT NULL,
                    `sleepSchedule` TEXT NOT NULL,
                    `recurringResponsibilities` TEXT NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`userId`)
                )
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `user_preferences` (
                    `userId` TEXT NOT NULL,
                    `preferredLanguage` TEXT NOT NULL,
                    `accountabilityMode` TEXT NOT NULL,
                    `communicationStyle` TEXT NOT NULL,
                    `preferredStudyMethod` TEXT NOT NULL,
                    `themeMode` TEXT NOT NULL,
                    `novaSoundEnabled` INTEGER NOT NULL,
                    `novaReducedMotion` INTEGER NOT NULL,
                    `novaInteractionEnabled` INTEGER NOT NULL,
                    `reminderQuietHours` TEXT NOT NULL,
                    `nightlyAccountabilityTime` TEXT NOT NULL,
                    `examRemindersEnabled` INTEGER NOT NULL,
                    `weeklyReportRemindersEnabled` INTEGER NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`userId`)
                )
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `subjects` (
                    `id` TEXT NOT NULL,
                    `userId` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `code` TEXT NOT NULL,
                    `totalChapters` INTEGER NOT NULL,
                    `completedChapters` INTEGER NOT NULL,
                    `understandingLevel` INTEGER NOT NULL,
                    `difficulty` TEXT NOT NULL,
                    `confirmedStrengths` TEXT NOT NULL,
                    `confirmedWeaknesses` TEXT NOT NULL,
                    `revisionStatus` TEXT NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `personal_memories` (
                    `id` TEXT NOT NULL,
                    `userId` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `value` TEXT NOT NULL,
                    `sourceType` TEXT NOT NULL,
                    `sourceReference` TEXT,
                    `confidence` REAL,
                    `confirmedByUser` INTEGER NOT NULL,
                    `active` INTEGER NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `academic_records` (
                    `id` TEXT NOT NULL,
                    `userId` TEXT NOT NULL,
                    `examName` TEXT NOT NULL,
                    `examDate` TEXT NOT NULL,
                    `subjectName` TEXT NOT NULL,
                    `marksObtained` REAL NOT NULL,
                    `maxMarks` REAL NOT NULL,
                    `grade` TEXT NOT NULL,
                    `topicFeedback` TEXT NOT NULL,
                    `mistakes` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    `sourceType` TEXT NOT NULL,
                    `confirmedByUser` INTEGER NOT NULL,
                    `createdAtMillis` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    `syncStatus` TEXT NOT NULL,
                    `pendingDelete` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            v1Db.execSQL(
                """
                INSERT INTO `academic_profiles` VALUES (
                    'u1', 'Sefat', 'Bangladesh', 'Dhaka', 'Notre Dame College',
                    'HSC', 'Science', 2027, 'NCTB', 'GPA 5.00', 'BUET', '2027-06-01',
                    1, 1000, 1000, 'SYNCED', 0
                )
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, NovaLocalDatabase::class.java, dbName)
            .addMigrations(NovaLocalDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val loadedProfile = migratedDb.academicProfileDao().getProfileOnce("u1")
            assertNotNull(loadedProfile)
            assertEquals("Sefat", loadedProfile?.displayName)
            assertEquals("Notre Dame College", loadedProfile?.institution)

            migratedDb.weeklyPlanDao().upsert(
                WeeklyPlanEntity(
                    id = "plan_mig_1",
                    userId = "u1",
                    weekStartDate = "2026-12-05",
                    weekEndDate = "2026-12-11",
                    title = "Post Migration Week",
                    sourceInputMethod = PlannerInputMethod.KEEP_STYLE_WRITE_PLAN.name,
                    sourceNoteId = null,
                    objectivesJson = "[]",
                    fridayExamSubjectsJson = "[]",
                    fridayExamFocusNote = "",
                    status = WeeklyPlanStatus.ACTIVE.name,
                    evaluationScore = 88,
                    evaluationVerdict = null,
                    evaluationSummary = "",
                    revisionNumber = 1,
                    createdAtMillis = 2000L,
                    updatedAtMillis = 2000L,
                    syncStatus = SyncStatus.LOCAL_ONLY.name,
                    pendingDelete = false
                )
            )
            migratedDb.plannerNoteDao().upsert(
                PlannerNoteEntity(
                    id = "note_mig_1",
                    userId = "u1",
                    title = "Physics Reminders",
                    bodyText = "Revise Vector calculus",
                    isChecklistMode = false,
                    checklistJson = "[]",
                    targetWeekStartDate = "2026-12-05",
                    linkedSubjectId = null,
                    tagsJson = "[]",
                    convertedPlanId = null,
                    isPinned = true,
                    lastEditedAtMillis = 2000L,
                    createdAtMillis = 2000L,
                    updatedAtMillis = 2000L,
                    syncStatus = SyncStatus.LOCAL_ONLY.name,
                    pendingDelete = false
                )
            )

            assertEquals("Post Migration Week", migratedDb.weeklyPlanDao().getByIdOnce("plan_mig_1")?.title)
            assertEquals("Physics Reminders", migratedDb.plannerNoteDao().getByIdOnce("note_mig_1")?.title)
        } finally {
            migratedDb.close()
        }
    }
}
