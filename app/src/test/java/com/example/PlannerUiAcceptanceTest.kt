package com.example

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiPlanEvaluationFeedback
import com.example.ai.PlannerAiGateway
import com.example.ai.PlannerImportProcessor
import com.example.core.design.NovaTheme
import com.example.data.local.NovaLocalDatabase
import com.example.data.remote.FirestoreAcademicDataSource
import com.example.data.remote.PlannerFirestoreDataSource
import com.example.data.repository.AcademicRepository
import com.example.data.repository.PlannerFileStorage
import com.example.data.repository.PlannerRepository
import com.example.domain.model.AdaptiveProposal
import com.example.domain.model.ExtractedActivityDraft
import com.example.domain.model.ExtractedPlanDraft
import com.example.domain.model.ExtractionConfidence
import com.example.domain.model.FutureModuleContracts.PlannerInputMethod
import com.example.domain.model.ImportSourceType
import com.example.domain.model.PlanEvaluation
import com.example.domain.model.Subject
import com.example.domain.model.WeeklyPlan
import com.example.domain.model.WeeklyPlanStatus
import com.example.domain.planner.PlannerDateUtils
import com.example.feature.planner.PlanEditorScreen
import com.example.feature.planner.PlannerScreen
import com.example.feature.planner.PlannerViewModel
import com.example.feature.planner.ScheduleBlocksScreen
import com.example.feature.planner.WeeklyPathwayScreen
import com.example.feature.planner.WeeklyPlanScreen
import com.example.feature.planner.import.ImportReviewScreen
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlannerUiAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: NovaLocalDatabase
    private lateinit var plannerRepo: PlannerRepository
    private lateinit var academicRepo: AcademicRepository
    private lateinit var viewModel: PlannerViewModel

    private val fakeAiGateway = object : PlannerAiGateway {
        override suspend fun extractPlanFromImages(
            bitmapsWithLabels: List<Pair<String, Bitmap>>,
            existingSubjects: List<Subject>,
            weekStartDate: String,
            todayDhaka: String
        ): Result<ExtractedPlanDraft> = Result.success(sampleDraft(weekStartDate, ImportSourceType.CAMERA_CAPTURE))

        override suspend fun extractPlanFromText(
            rawText: String,
            sourceType: ImportSourceType,
            existingSubjects: List<Subject>,
            weekStartDate: String,
            todayDhaka: String
        ): Result<ExtractedPlanDraft> = Result.success(sampleDraft(weekStartDate, sourceType))

        override suspend fun evaluateWeeklyPlan(
            plan: WeeklyPlan,
            evaluationContextPrompt: String,
            deterministicEvaluation: PlanEvaluation
        ): Result<AiPlanEvaluationFeedback> = Result.success(
            AiPlanEvaluationFeedback(
                summary = "Realistic load across Sat–Thu with Friday reserved for Physics mock exam.",
                recommendations = listOf("Keep formulas revised before Friday 9 AM.")
            )
        )

        override suspend fun explainAdaptivePlanChange(
            proposal: AdaptiveProposal,
            weekContext: String
        ): Result<String> = Result.success(proposal.explanation)
    }

    private fun sampleDraft(weekStart: String, sourceType: ImportSourceType): ExtractedPlanDraft {
        val sat = PlannerDateUtils.saturdayOfWeek(weekStart)
        val fri = PlannerDateUtils.fridayOfWeek(sat)
        return ExtractedPlanDraft(
            jobId = "job_ui_test",
            sourceType = sourceType,
            rawExtractedText = "Physics Ch 2 Vectors 60m Sat\nFriday Physics Mock Exam 90m",
            suggestedTitle = "HSC Test Week",
            weekStartDate = sat,
            weekEndDate = fri,
            activities = listOf(
                ExtractedActivityDraft(
                    tempId = "d1",
                    title = "Vectors Practice",
                    subjectRaw = "Physics 1st Paper",
                    matchedSubjectName = "Physics 1st Paper",
                    plannedDate = sat,
                    estimatedDurationMinutes = 60,
                    confidence = ExtractionConfidence.HIGH
                )
            )
        )
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId("nova-test-project")
                    .setApplicationId("1:123456:android:testapp")
                    .setApiKey("test-api-key")
                    .build()
            )
        }
        db = Room.inMemoryDatabaseBuilder(context, NovaLocalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val fileStorage = PlannerFileStorage(context)
        plannerRepo = PlannerRepository(db, PlannerFirestoreDataSource(context), fileStorage)
        academicRepo = AcademicRepository(db, FirestoreAcademicDataSource(context))
        val importProcessor = PlannerImportProcessor(context, plannerRepo, fileStorage, fakeAiGateway)

        viewModel = PlannerViewModel(
            appContext = context,
            plannerRepository = plannerRepo,
            academicRepository = academicRepo,
            fileStorage = fileStorage,
            aiGateway = fakeAiGateway,
            importProcessor = importProcessor,
            currentUserId = "test_user"
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `planner landing displays all three first class input methods cleanly`() {
        composeRule.setContent {
            NovaTheme {
                PlannerScreen(
                    viewModel = viewModel,
                    onOpenCamera = {},
                    onOpenGallery = {},
                    onOpenWritePlan = {},
                    onOpenPathway = {},
                    onOpenWeeklyPlan = {},
                    onOpenScheduleBlocks = {},
                    onOpenImportReview = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("planner_landing_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("planner_landing_screen")
            .performScrollToNode(hasTestTag("planner_take_photo_card"))
        composeRule.onNodeWithTag("planner_take_photo_card").assertIsDisplayed()
        composeRule.onNodeWithText("TAKE PHOTO").assertIsDisplayed()

        composeRule.onNodeWithTag("planner_landing_screen")
            .performScrollToNode(hasTestTag("planner_upload_gallery_card"))
        composeRule.onNodeWithTag("planner_upload_gallery_card").assertIsDisplayed()
        composeRule.onNodeWithText("UPLOAD FROM GALLERY").assertIsDisplayed()

        composeRule.onNodeWithTag("planner_landing_screen")
            .performScrollToNode(hasTestTag("planner_write_plan_card"))
        composeRule.onNodeWithTag("planner_write_plan_card").assertIsDisplayed()
        composeRule.onNodeWithText("WRITE PLAN").assertIsDisplayed()
    }

    @Test
    fun `keep style write plan editor supports note writing checklist toggle and review screen`() {
        var convertedCalled = false

        composeRule.setContent {
            NovaTheme {
                PlanEditorScreen(
                    viewModel = viewModel,
                    onBack = {},
                    onConvertedToReview = { convertedCalled = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("write_plan_editor_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("write_plan_title_input").performTextInput("Week 14 Targets")
        composeRule.onNodeWithTag("write_plan_body_input").performTextInput("Sat Physics Ch 2 60m")
        composeRule.onNodeWithTag("write_plan_checklist_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("write_plan_checklist_item_input").performTextInput("Solve 20 MCQs")
        composeRule.onNodeWithTag("write_plan_add_checklist_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("write_plan_list")
            .performScrollToNode(hasTestTag("convert_note_to_plan_button"))
        composeRule.onNodeWithTag("convert_note_to_plan_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            convertedCalled
        }
        assertTrue(convertedCalled)
    }

    @Test
    fun `weekly pathway displays Saturday through Friday Exam and locks future execution`() {
        // Shift to next week so all 7 days are guaranteed in the future
        viewModel.selectWeekOffset(1)
        runBlocking {
            val nextSat = viewModel.uiState.value.selectedWeekStart
            plannerRepo.saveWeeklyPlan(
                WeeklyPlan(
                    id = "plan_next",
                    userId = "test_user",
                    weekStartDate = nextSat,
                    weekEndDate = PlannerDateUtils.fridayOfWeek(nextSat),
                    title = "Next Week Plan",
                    sourceInputMethod = PlannerInputMethod.KEEP_STYLE_WRITE_PLAN,
                    status = WeeklyPlanStatus.ACTIVE
                )
            )
        }

        composeRule.setContent {
            NovaTheme {
                WeeklyPathwayScreen(
                    viewModel = viewModel,
                    onBack = {},
                    onOpenDayDetail = {},
                    onOpenWeeklyEditor = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weekly_pathway_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("pathway_node_saturday").assertIsDisplayed()
        composeRule.onNodeWithTag("weekly_pathway_list")
            .performScrollToNode(hasTestTag("pathway_node_friday_exam"))
        composeRule.onNodeWithTag("pathway_node_friday_exam").assertIsDisplayed()

        // Tapping locked future day shows future-lock explanation modal rather than completing tasks early
        composeRule.onNodeWithTag("pathway_node_friday_exam").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Friday (Exam) Execution Locked").assertIsDisplayed()
        composeRule.onNodeWithText("Open Weekly Editor").assertIsDisplayed()
    }

    @Test
    fun `weekly plan editor renders cleanly`() {
        composeRule.setContent {
            NovaTheme {
                WeeklyPlanScreen(
                    viewModel = viewModel,
                    onBack = {},
                    onOpenScheduleBlocks = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weekly_plan_editor_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("weekly_add_activity_button").assertIsDisplayed()
    }

    @Test
    fun `schedule blocks screen renders cleanly`() {
        composeRule.setContent {
            NovaTheme {
                ScheduleBlocksScreen(
                    viewModel = viewModel,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("schedule_blocks_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("add_schedule_block_fab").assertIsDisplayed()
    }

    @Test
    fun `daily activity screen renders today plan and completion dialog`() {
        val today = PlannerDateUtils.todayDhaka()
        val sat = PlannerDateUtils.saturdayOfWeek(today)
        runBlocking {
            val plan = plannerRepo.saveWeeklyPlan(
                WeeklyPlan(
                    id = "plan_today",
                    userId = "test_user",
                    weekStartDate = sat,
                    weekEndDate = PlannerDateUtils.fridayOfWeek(sat),
                    title = "Active Week",
                    sourceInputMethod = PlannerInputMethod.KEEP_STYLE_WRITE_PLAN,
                    status = WeeklyPlanStatus.ACTIVE
                )
            ).getOrThrow()
            plannerRepo.saveActivity(
                com.example.domain.model.AcademicActivity(
                    id = "act_today_1",
                    userId = "test_user",
                    weeklyPlanId = plan.id,
                    plannedDate = today,
                    dayOfWeek = PlannerDateUtils.dayOfWeekForDate(today)
                        ?: com.example.domain.model.FutureModuleContracts.StudyDayOfWeek.SATURDAY,
                    subjectName = "Physics 1st Paper",
                    title = "Solve 15 Vector Problems",
                    estimatedDurationMinutes = 45
                )
            )
        }
        viewModel.selectDate(today)

        composeRule.setContent {
            NovaTheme {
                com.example.feature.planner.DailyActivityScreen(
                    viewModel = viewModel,
                    onBack = {},
                    onOpenWeeklyEditor = {}
                )
            }
        }
        composeRule.waitUntil(timeoutMillis = 3000L) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            viewModel.uiState.value.selectedDayPlan?.activities?.isNotEmpty() == true
        }
        composeRule.onNodeWithTag("daily_activity_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Solve 15 Vector Problems").assertIsDisplayed()
        composeRule.onNodeWithTag("activity_checkbox_act_today_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_complete_activity_button").assertIsDisplayed()
    }

    @Test
    fun `import review screen shows no active draft message safely when empty`() {
        composeRule.setContent {
            NovaTheme {
                ImportReviewScreen(
                    viewModel = viewModel,
                    onBack = {},
                    onConfirmed = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("import_review_screen").assertIsDisplayed()
    }
}
