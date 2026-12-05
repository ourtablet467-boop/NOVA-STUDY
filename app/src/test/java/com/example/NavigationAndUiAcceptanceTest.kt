package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.design.NovaTheme
import com.example.core.navigation.NovaBottomBar
import com.example.core.navigation.NovaTopLevelDestination
import com.example.domain.model.NovaExpression
import com.example.domain.model.NovaScenePayload
import com.example.domain.model.NovaSceneType
import com.example.feature.nova.NovaFullScreenScene
import com.example.feature.roadmap.UpcomingFeatureScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavigationAndUiAcceptanceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bottom bar displays all six direct destinations including Leaderboard and switches screens`() {
        var currentDestination by mutableStateOf(NovaTopLevelDestination.HOME)

        composeRule.setContent {
            NovaTheme {
                Scaffold(
                    bottomBar = {
                        NovaBottomBar(
                            currentRoute = currentDestination.route,
                            onNavigate = { currentDestination = it },
                            reducedMotion = true
                        )
                    }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        UpcomingFeatureScreen(
                            destination = currentDestination,
                            reducedMotion = true,
                            onOpenHome = { currentDestination = NovaTopLevelDestination.HOME },
                            onOpenKnowMe = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Verify all 6 direct bottom bar destinations exist directly (Leaderboard is NEVER hidden)
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_planner").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_focus").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_battle").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_leaderboard").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_profile").assertIsDisplayed()

        // Navigate directly to Leaderboard via bottom bar
        composeRule.onNodeWithTag("nav_leaderboard").performClick()
        composeRule.waitForIdle()
        assertEquals(NovaTopLevelDestination.LEADERBOARD, currentDestination)
        composeRule.onNodeWithTag("leaderboard_roadmap_screen").assertIsDisplayed()

        // Navigate directly to Planner via bottom bar and verify 3 input methods roadmap copy
        composeRule.onNodeWithTag("nav_planner").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("planner_roadmap_screen").assertIsDisplayed()
        composeRule.onNodeWithText("1. Take Photo (CameraX OCR)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2. Upload from Gallery / PDF").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("3. Write Plan (Keep-Style Notes)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `full screen NOVA scene reacts on tap and dismisses cleanly`() {
        var dismissed = false
        var ctaClicked = false

        composeRule.setContent {
            NovaTheme {
                NovaFullScreenScene(
                    payload = NovaScenePayload(
                        sceneType = NovaSceneType.WELCOME,
                        expression = NovaExpression.WELCOME_BACK,
                        headline = "Welcome back, Sefat.",
                        message = "Your HSC 2027 goals need consistent action.",
                        actionLabel = "Continue to Study",
                        canDismiss = true
                    ),
                    reducedMotion = true,
                    onPrimaryAction = { ctaClicked = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nova_fullscreen_scene").assertIsDisplayed()
        composeRule.onNodeWithTag("nova_scene_avatar").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nova_scene_skip").performClick()
        composeRule.waitForIdle()
        assertTrue(dismissed)

        composeRule.onNodeWithTag("nova_scene_primary_cta").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(ctaClicked)
    }
}
