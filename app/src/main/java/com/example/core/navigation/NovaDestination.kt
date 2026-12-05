package com.example.core.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

enum class NovaTopLevelDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(
        route = "home",
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home"
    ),
    PLANNER(
        route = "planner",
        labelRes = R.string.nav_planner,
        selectedIcon = Icons.Filled.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
        testTag = "nav_planner"
    ),
    FOCUS(
        route = "focus",
        labelRes = R.string.nav_focus,
        selectedIcon = Icons.Filled.CenterFocusStrong,
        unselectedIcon = Icons.Outlined.CenterFocusStrong,
        testTag = "nav_focus"
    ),
    BATTLE(
        route = "battle",
        labelRes = R.string.nav_battle,
        selectedIcon = Icons.Filled.EmojiEvents,
        unselectedIcon = Icons.Outlined.EmojiEvents,
        testTag = "nav_battle"
    ),
    LEADERBOARD(
        route = "leaderboard",
        labelRes = R.string.nav_leaderboard,
        selectedIcon = Icons.Filled.Leaderboard,
        unselectedIcon = Icons.Outlined.Leaderboard,
        testTag = "nav_leaderboard"
    ),
    PROFILE(
        route = "profile",
        labelRes = R.string.nav_profile,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_profile"
    )
}

object NovaSubRoutes {
    const val KNOW_ME = "profile/know_me"
    const val ACADEMIC_RECORDS = "profile/academic_records"
    const val SUBJECTS = "profile/subjects"
    const val SETTINGS_PRIVACY = "profile/settings_privacy"
    const val EDIT_PROFILE = "profile/edit_identity"

    // Part 2: Planner sub-routes
    const val PLANNER_CAMERA = "planner/camera"
    const val PLANNER_GALLERY = "planner/gallery"
    const val PLANNER_WRITE_NOTE = "planner/write_note"
    const val PLANNER_IMPORT_REVIEW = "planner/import_review"
    const val PLANNER_PATHWAY = "planner/pathway"
    const val PLANNER_WEEK_EDITOR = "planner/week_editor"
    const val PLANNER_DAY_DETAIL = "planner/day_detail"
    const val PLANNER_SCHEDULE_BLOCKS = "planner/schedule_blocks"
}
