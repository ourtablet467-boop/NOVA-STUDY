package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.NovaAiService
import com.example.ai.PlannerImportProcessor
import com.example.core.design.NovaTheme
import com.example.core.navigation.NovaBottomBar
import com.example.core.navigation.NovaSubRoutes
import com.example.core.navigation.NovaTopLevelDestination
import com.example.core.security.configureAppCheck
import com.example.data.local.NovaPreferencesStore
import com.example.data.remote.AuthManager
import com.example.data.repository.AcademicRepository
import com.example.data.repository.PlannerFileStorage
import com.example.data.repository.PlannerRepository
import com.example.domain.model.AcademicProfile
import com.example.domain.model.LanguageOption
import com.example.domain.model.ThemeMode
import com.example.domain.planner.PlannerDateUtils
import com.example.feature.auth.AuthScreen
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.onboarding.OnboardingViewModel
import com.example.feature.planner.DailyActivityScreen
import com.example.feature.planner.PlanEditorScreen
import com.example.feature.planner.PlannerScreen
import com.example.feature.planner.PlannerViewModel
import com.example.feature.planner.ScheduleBlocksScreen
import com.example.feature.planner.WeeklyPathwayScreen
import com.example.feature.planner.WeeklyPlanScreen
import com.example.feature.planner.import.CameraCaptureScreen
import com.example.feature.planner.import.GalleryImportScreen
import com.example.feature.planner.import.ImportReviewScreen
import com.example.feature.profile.AcademicRecordsScreen
import com.example.feature.profile.EditIdentityScheduleScreen
import com.example.feature.profile.KnowMeMemoryScreen
import com.example.feature.profile.ProfileHubScreen
import com.example.feature.profile.ProfileViewModel
import com.example.feature.profile.SettingsPrivacyScreen
import com.example.feature.profile.SubjectsSyllabusScreen
import com.example.feature.roadmap.UpcomingFeatureScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.map

private sealed interface ProfileLoadState {
    data object Loading : ProfileLoadState
    data class Ready(val profile: AcademicProfile?) : ProfileLoadState
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check before setContent, ViewModels, or any Firebase usage
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val appContext = applicationContext
            val preferencesStore = remember { NovaPreferencesStore(appContext) }
            val preAuthReducedMotion by preferencesStore.preAuthReducedMotion.collectAsStateWithLifecycle(initialValue = false)
            val currentUser by AuthManager.authStateFlow().collectAsStateWithLifecycle(
                initialValue = Firebase.auth.currentUser
            )

            val activeUser = currentUser
            if (activeUser == null) {
                NovaTheme(themeMode = ThemeMode.SYSTEM) {
                    AuthScreen(
                        reducedMotion = preAuthReducedMotion,
                        onAuthSuccess = {}
                    )
                }
            } else {
                key(activeUser.uid) {
                    val repository = remember(activeUser.uid) { AcademicRepository(appContext) }
                    val plannerRepository = remember(activeUser.uid) { PlannerRepository(appContext) }
                    val fileStorage = remember(activeUser.uid) { PlannerFileStorage(appContext) }
                    val aiService = remember(activeUser.uid) { NovaAiService(preferencesStore) }
                    val importProcessor = remember(activeUser.uid) {
                        PlannerImportProcessor(appContext, plannerRepository, fileStorage, aiService)
                    }

                    val homeViewModel: HomeViewModel = viewModel(
                        key = "home_${activeUser.uid}",
                        factory = viewModelFactory {
                            initializer {
                                HomeViewModel(
                                    repository = repository,
                                    aiService = aiService,
                                    preferencesStore = preferencesStore,
                                    currentUserId = activeUser.uid,
                                    plannerRepository = plannerRepository
                                )
                            }
                        }
                    )

                    val profileViewModel: ProfileViewModel = viewModel(
                        key = "profile_${activeUser.uid}",
                        factory = viewModelFactory {
                            initializer {
                                ProfileViewModel(
                                    repository = repository,
                                    aiService = aiService,
                                    currentUserId = activeUser.uid,
                                    userEmail = activeUser.email.orEmpty()
                                )
                            }
                        }
                    )

                    val plannerViewModel: PlannerViewModel = viewModel(
                        key = "planner_${activeUser.uid}",
                        factory = viewModelFactory {
                            initializer {
                                PlannerViewModel(
                                    appContext = appContext,
                                    plannerRepository = plannerRepository,
                                    academicRepository = repository,
                                    fileStorage = fileStorage,
                                    aiGateway = aiService,
                                    importProcessor = importProcessor,
                                    currentUserId = activeUser.uid
                                )
                            }
                        }
                    )

                    val profileCheck by remember(activeUser.uid) {
                        repository.observeAcademicProfile(activeUser.uid)
                            .map<AcademicProfile?, ProfileLoadState> { ProfileLoadState.Ready(it) }
                    }.collectAsStateWithLifecycle(initialValue = ProfileLoadState.Loading)

                    val homeData by homeViewModel.uiData.collectAsStateWithLifecycle()
                    val themeMode = homeData.preferences?.themeMode ?: ThemeMode.SYSTEM
                    val isBanglaPrimary = homeData.preferences?.preferredLanguage == LanguageOption.BANGLA

                    NovaTheme(
                        themeMode = themeMode,
                        isBanglaPrimary = isBanglaPrimary
                    ) {
                        when (val check = profileCheck) {
                            ProfileLoadState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                            is ProfileLoadState.Ready -> {
                                val profile = check.profile
                                if (profile == null || !profile.onboardingCompleted) {
                                    val onboardingViewModel: OnboardingViewModel = viewModel(
                                        key = "onboarding_${activeUser.uid}",
                                        factory = viewModelFactory {
                                            initializer {
                                                OnboardingViewModel(
                                                    repository = repository,
                                                    currentUserId = activeUser.uid,
                                                    initialDisplayName = activeUser.displayName.orEmpty()
                                                )
                                            }
                                        }
                                    )
                                    OnboardingScreen(
                                        viewModel = onboardingViewModel,
                                        onCompleted = {}
                                    )
                                } else {
                                    NovaAuthenticatedShell(
                                        homeViewModel = homeViewModel,
                                        plannerViewModel = plannerViewModel,
                                        profileViewModel = profileViewModel,
                                        plannerRepository = plannerRepository,
                                        currentUserId = activeUser.uid
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NovaAuthenticatedShell(
    homeViewModel: HomeViewModel,
    plannerViewModel: PlannerViewModel,
    profileViewModel: ProfileViewModel,
    plannerRepository: PlannerRepository,
    currentUserId: String
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val homeData by homeViewModel.uiData.collectAsStateWithLifecycle()
    val activeScene by homeViewModel.activeFullScreenScene.collectAsStateWithLifecycle()
    val plannerActiveScene by plannerViewModel.activeScene.collectAsStateWithLifecycle()

    val reducedMotion = homeData.preferences?.novaReducedMotion == true
    val banglaMode = homeData.preferences?.preferredLanguage == LanguageOption.BANGLA
    val hideBottomBar = (activeScene != null && currentRoute == NovaTopLevelDestination.HOME.route) ||
        (plannerActiveScene != null && currentRoute == NovaTopLevelDestination.PLANNER.route) ||
        currentRoute == NovaSubRoutes.PLANNER_CAMERA

    val navigateTab: (NovaTopLevelDestination) -> Unit = { dest ->
        if (dest == NovaTopLevelDestination.PROFILE && currentRoute?.startsWith("profile/") == true) {
            navController.popBackStack(NovaTopLevelDestination.PROFILE.route, inclusive = false)
        } else if (dest == NovaTopLevelDestination.PLANNER && currentRoute?.startsWith("planner/") == true) {
            navController.popBackStack(NovaTopLevelDestination.PLANNER.route, inclusive = false)
        } else {
            navController.navigate(dest.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (!hideBottomBar) {
                NovaBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = navigateTab,
                    reducedMotion = reducedMotion,
                    banglaMode = banglaMode
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = NovaTopLevelDestination.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(NovaTopLevelDestination.HOME.route) {
                HomeScreen(
                    viewModel = homeViewModel,
                    onNavigateToKnowMe = { navController.navigate(NovaSubRoutes.KNOW_ME) },
                    onNavigateToRecords = { navController.navigate(NovaSubRoutes.ACADEMIC_RECORDS) },
                    onNavigateToSubjects = { navController.navigate(NovaSubRoutes.SUBJECTS) },
                    onNavigateToPlanner = { navigateTab(NovaTopLevelDestination.PLANNER) },
                    onNavigateToFocus = { navigateTab(NovaTopLevelDestination.FOCUS) },
                    onNavigateToPathway = { navController.navigate(NovaSubRoutes.PLANNER_PATHWAY) },
                    onOpenTodayPlanner = {
                        plannerViewModel.selectDate(PlannerDateUtils.todayDhaka())
                        navController.navigate(NovaSubRoutes.PLANNER_DAY_DETAIL)
                    }
                )
            }
            composable(NovaTopLevelDestination.PLANNER.route) {
                PlannerScreen(
                    viewModel = plannerViewModel,
                    onOpenCamera = {
                        navController.navigate(NovaSubRoutes.PLANNER_CAMERA)
                    },
                    onOpenGallery = {
                        navController.navigate(NovaSubRoutes.PLANNER_GALLERY)
                    },
                    onOpenWritePlan = {
                        navController.navigate(NovaSubRoutes.PLANNER_WRITE_NOTE)
                    },
                    onOpenPathway = {
                        navController.navigate(NovaSubRoutes.PLANNER_PATHWAY)
                    },
                    onOpenWeeklyPlan = {
                        navController.navigate(NovaSubRoutes.PLANNER_WEEK_EDITOR)
                    },
                    onOpenScheduleBlocks = {
                        navController.navigate(NovaSubRoutes.PLANNER_SCHEDULE_BLOCKS)
                    },
                    onOpenImportReview = {
                        navController.navigate(NovaSubRoutes.PLANNER_IMPORT_REVIEW)
                    }
                )
            }
            composable(NovaSubRoutes.PLANNER_CAMERA) {
                CameraCaptureScreen(
                    viewModel = plannerViewModel,
                    onBack = { navController.popBackStack() },
                    onSwitchToGallery = {
                        plannerViewModel.startNewGalleryJob()
                        navController.navigate(NovaSubRoutes.PLANNER_GALLERY) {
                            popUpTo(NovaSubRoutes.PLANNER_CAMERA) { inclusive = true }
                        }
                    },
                    onReadyForReview = {
                        navController.navigate(NovaSubRoutes.PLANNER_IMPORT_REVIEW) {
                            popUpTo(NovaSubRoutes.PLANNER_CAMERA) { inclusive = true }
                        }
                    }
                )
            }
            composable(NovaSubRoutes.PLANNER_GALLERY) {
                GalleryImportScreen(
                    viewModel = plannerViewModel,
                    onBack = { navController.popBackStack() },
                    onReadyForReview = {
                        navController.navigate(NovaSubRoutes.PLANNER_IMPORT_REVIEW) {
                            popUpTo(NovaSubRoutes.PLANNER_GALLERY) { inclusive = true }
                        }
                    }
                )
            }
            composable(NovaSubRoutes.PLANNER_WRITE_NOTE) {
                PlanEditorScreen(
                    viewModel = plannerViewModel,
                    onBack = { navController.popBackStack() },
                    onConvertedToReview = {
                        navController.navigate(NovaSubRoutes.PLANNER_IMPORT_REVIEW)
                    }
                )
            }
            composable(NovaSubRoutes.PLANNER_IMPORT_REVIEW) {
                ImportReviewScreen(
                    viewModel = plannerViewModel,
                    onBack = { navController.popBackStack() },
                    onConfirmed = {
                        navController.navigate(NovaSubRoutes.PLANNER_PATHWAY) {
                            popUpTo(NovaTopLevelDestination.PLANNER.route) { inclusive = false }
                        }
                    }
                )
            }
            composable(NovaSubRoutes.PLANNER_PATHWAY) {
                WeeklyPathwayScreen(
                    viewModel = plannerViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenDayDetail = { dateStr ->
                        plannerViewModel.selectDate(dateStr)
                        navController.navigate(NovaSubRoutes.PLANNER_DAY_DETAIL)
                    },
                    onOpenWeeklyEditor = {
                        navController.navigate(NovaSubRoutes.PLANNER_WEEK_EDITOR)
                    }
                )
            }
            composable(NovaSubRoutes.PLANNER_WEEK_EDITOR) {
                WeeklyPlanScreen(
                    viewModel = plannerViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenScheduleBlocks = {
                        navController.navigate(NovaSubRoutes.PLANNER_SCHEDULE_BLOCKS)
                    }
                )
            }
            composable(NovaSubRoutes.PLANNER_DAY_DETAIL) {
                DailyActivityScreen(
                    viewModel = plannerViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenWeeklyEditor = {
                        navController.navigate(NovaSubRoutes.PLANNER_WEEK_EDITOR)
                    }
                )
            }
            composable(NovaSubRoutes.PLANNER_SCHEDULE_BLOCKS) {
                ScheduleBlocksScreen(
                    viewModel = plannerViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(NovaTopLevelDestination.FOCUS.route) {
                UpcomingFeatureScreen(
                    destination = NovaTopLevelDestination.FOCUS,
                    reducedMotion = reducedMotion,
                    onOpenHome = { navigateTab(NovaTopLevelDestination.HOME) },
                    onOpenKnowMe = { navController.navigate(NovaSubRoutes.KNOW_ME) }
                )
            }
            composable(NovaTopLevelDestination.BATTLE.route) {
                UpcomingFeatureScreen(
                    destination = NovaTopLevelDestination.BATTLE,
                    reducedMotion = reducedMotion,
                    onOpenHome = { navigateTab(NovaTopLevelDestination.HOME) },
                    onOpenKnowMe = { navController.navigate(NovaSubRoutes.KNOW_ME) }
                )
            }
            composable(NovaTopLevelDestination.LEADERBOARD.route) {
                UpcomingFeatureScreen(
                    destination = NovaTopLevelDestination.LEADERBOARD,
                    reducedMotion = reducedMotion,
                    onOpenHome = { navigateTab(NovaTopLevelDestination.HOME) },
                    onOpenKnowMe = { navController.navigate(NovaSubRoutes.KNOW_ME) }
                )
            }
            composable(NovaTopLevelDestination.PROFILE.route) {
                ProfileHubScreen(
                    viewModel = profileViewModel,
                    onOpenKnowMe = { navController.navigate(NovaSubRoutes.KNOW_ME) },
                    onOpenRecords = { navController.navigate(NovaSubRoutes.ACADEMIC_RECORDS) },
                    onOpenSubjects = { navController.navigate(NovaSubRoutes.SUBJECTS) },
                    onOpenSettings = { navController.navigate(NovaSubRoutes.SETTINGS_PRIVACY) },
                    onEditIdentity = { navController.navigate(NovaSubRoutes.EDIT_PROFILE) }
                )
            }
            composable(NovaSubRoutes.KNOW_ME) {
                KnowMeMemoryScreen(
                    viewModel = profileViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(NovaSubRoutes.ACADEMIC_RECORDS) {
                AcademicRecordsScreen(
                    viewModel = profileViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(NovaSubRoutes.SUBJECTS) {
                SubjectsSyllabusScreen(
                    viewModel = profileViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(NovaSubRoutes.SETTINGS_PRIVACY) {
                SettingsPrivacyScreen(
                    viewModel = profileViewModel,
                    onBack = { navController.popBackStack() },
                    onSignedOut = {},
                    onBeforeSignOutExtra = { plannerRepository.stopRemoteSync() },
                    onDeleteAllExtra = { plannerRepository.deleteAllPlannerDataLocalAndRemote(currentUserId) }
                )
            }
            composable(NovaSubRoutes.EDIT_PROFILE) {
                EditIdentityScheduleScreen(
                    viewModel = profileViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
