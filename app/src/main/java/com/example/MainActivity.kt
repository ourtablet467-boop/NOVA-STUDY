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
import com.example.core.design.NovaTheme
import com.example.core.navigation.NovaBottomBar
import com.example.core.navigation.NovaSubRoutes
import com.example.core.navigation.NovaTopLevelDestination
import com.example.core.security.configureAppCheck
import com.example.data.local.NovaPreferencesStore
import com.example.data.remote.AuthManager
import com.example.data.repository.AcademicRepository
import com.example.domain.model.AcademicProfile
import com.example.domain.model.LanguageOption
import com.example.domain.model.ThemeMode
import com.example.feature.auth.AuthScreen
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.onboarding.OnboardingViewModel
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
                    val aiService = remember(activeUser.uid) { NovaAiService(preferencesStore) }

                    val homeViewModel: HomeViewModel = viewModel(
                        key = "home_${activeUser.uid}",
                        factory = viewModelFactory {
                            initializer {
                                HomeViewModel(
                                    repository = repository,
                                    aiService = aiService,
                                    preferencesStore = preferencesStore,
                                    currentUserId = activeUser.uid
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
                                        profileViewModel = profileViewModel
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
    profileViewModel: ProfileViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val homeData by homeViewModel.uiData.collectAsStateWithLifecycle()
    val activeScene by homeViewModel.activeFullScreenScene.collectAsStateWithLifecycle()

    val reducedMotion = homeData.preferences?.novaReducedMotion == true
    val banglaMode = homeData.preferences?.preferredLanguage == LanguageOption.BANGLA
    val hideBottomBar = activeScene != null && currentRoute == NovaTopLevelDestination.HOME.route

    val navigateTab: (NovaTopLevelDestination) -> Unit = { dest ->
        if (dest == NovaTopLevelDestination.PROFILE && currentRoute?.startsWith("profile/") == true) {
            navController.popBackStack(NovaTopLevelDestination.PROFILE.route, inclusive = false)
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
                    onNavigateToFocus = { navigateTab(NovaTopLevelDestination.FOCUS) }
                )
            }
            composable(NovaTopLevelDestination.PLANNER.route) {
                UpcomingFeatureScreen(
                    destination = NovaTopLevelDestination.PLANNER,
                    reducedMotion = reducedMotion,
                    onOpenHome = { navigateTab(NovaTopLevelDestination.HOME) },
                    onOpenKnowMe = { navController.navigate(NovaSubRoutes.KNOW_ME) }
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
                    onSignedOut = {}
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
