package com.example.feature.planner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.core.design.NovaVioletBorder
import com.example.domain.model.DayPlan
import com.example.domain.model.DayPlanStatus
import com.example.domain.model.NovaExpression
import com.example.domain.planner.PlannerDateUtils
import com.example.feature.nova.NovaContextualBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyPathwayScreen(
    viewModel: PlannerViewModel,
    onBack: () -> Unit,
    onOpenDayDetail: (String) -> Unit,
    onOpenWeeklyEditor: () -> Unit
) {
    BackHandler(onBack = onBack)

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val novaColors = LocalNovaColors.current
    var lockedDayNotice by remember { mutableStateOf<DayPlan?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("weekly_pathway_screen")
    ) {
        TopAppBar(
            title = {
                Column {
                    Text("Saturday → Friday Pathway", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = PlannerDateUtils.formatWeekRangeLabel(state.selectedWeekStart),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                TextButton(
                    onClick = onOpenWeeklyEditor,
                    modifier = Modifier.testTag("pathway_open_week_editor")
                ) {
                    Text("Edit Week")
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("weekly_pathway_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaContextualBanner(
                        expression = if (state.activePlan == null) NovaExpression.THINKING else NovaExpression.MOTIVATING,
                        headline = state.activePlan?.title ?: "Saturday → Friday Academic Path",
                        message = if (state.activePlan == null) {
                            "This week has no published plan yet, so empty days await your plan. Friday is always Weekly Examination day."
                        } else {
                            "Execution locks future days until their calendar date arrives, while full-week editing stays open under Edit Week."
                        },
                        reducedMotion = state.reducedMotion
                    )
                }
            }

            // Connected winding 7-day nodes (Saturday -> Sunday -> Monday -> Tuesday -> Wednesday -> Thursday -> Friday Exam)
            itemsIndexed(state.dayPlans, key = { _, day -> day.plannedDate }) { index, day ->
                val xOffset = when (index % 4) {
                    1 -> 28.dp
                    3 -> (-28).dp
                    else -> 0.dp
                }

                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (index > 0) {
                        // Visual pathway connector dot bridge
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            repeat(2) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (day.isExecutionLocked) MaterialTheme.colorScheme.outlineVariant
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                        )
                                )
                            }
                        }
                    }

                    PathwayDayNodeCard(
                        day = day,
                        bangla = state.banglaMode,
                        modifier = Modifier
                            .offset(x = xOffset)
                            .fillMaxWidth(0.88f)
                            .testTag("pathway_node_${day.dayOfWeek.name.lowercase()}"),
                        onClick = {
                            if (day.isExecutionLocked) {
                                lockedDayNotice = day
                            } else {
                                viewModel.selectDate(day.plannedDate)
                                onOpenDayDetail(day.plannedDate)
                            }
                        }
                    )
                }
            }

            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    Spacer(Modifier.height(6.dp))
                    NovaTactileButton(
                        text = "Review & Edit Full 7-Day Plan",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        onClick = onOpenWeeklyEditor,
                        testTag = "pathway_review_full_week_button"
                    )
                }
            }
        }
    }

    lockedDayNotice?.let { lockedDay ->
        AlertDialog(
            onDismissRequest = { lockedDayNotice = null },
            title = { Text("${PlannerDateUtils.studyDayLabel(lockedDay.dayOfWeek)} Execution Locked") },
            text = {
                Text(
                    "Daily execution unlocks on ${PlannerDateUtils.formatDisplayDate(lockedDay.plannedDate)} so future days aren't marked complete early.\n\n" +
                        "Want to add, reschedule, or edit activities for ${PlannerDateUtils.studyDayShortLabel(lockedDay.dayOfWeek)}? Open the Full Weekly Plan Editor."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        lockedDayNotice = null
                        onOpenWeeklyEditor()
                    }
                ) {
                    Text("Open Weekly Editor")
                }
            },
            dismissButton = {
                TextButton(onClick = { lockedDayNotice = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun PathwayDayNodeCard(
    day: DayPlan,
    bangla: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val novaColors = LocalNovaColors.current
    val (bg, border, iconTint, icon) = when (day.status) {
        DayPlanStatus.COMPLETED -> QuadStyle(
            novaColors.successSubtle.copy(alpha = 0.7f),
            novaColors.success,
            novaColors.success,
            Icons.Rounded.CheckCircle
        )
        DayPlanStatus.CURRENT -> QuadStyle(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primary,
            Icons.Rounded.PlayArrow
        )
        DayPlanStatus.FRIDAY_EXAM -> QuadStyle(
            novaColors.warningSubtle.copy(alpha = 0.85f),
            novaColors.warning,
            novaColors.warning,
            Icons.Rounded.EmojiEvents
        )
        DayPlanStatus.LOCKED -> QuadStyle(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.outline,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.Lock
        )
        DayPlanStatus.PARTIALLY_COMPLETED -> QuadStyle(
            novaColors.warningSubtle.copy(alpha = 0.55f),
            novaColors.warning,
            novaColors.warning,
            Icons.Rounded.Schedule
        )
        DayPlanStatus.MISSED -> QuadStyle(
            novaColors.dangerSubtle.copy(alpha = 0.65f),
            novaColors.danger,
            novaColors.danger,
            Icons.Rounded.WarningAmber
        )
        DayPlanStatus.UPCOMING -> QuadStyle(
            MaterialTheme.colorScheme.surface,
            novaColors.cyan,
            novaColors.cyan,
            Icons.Rounded.Schedule
        )
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(if (day.status == DayPlanStatus.CURRENT || day.isFridayExam) 2.5.dp else 1.5.dp, border),
        tonalElevation = if (day.isExecutionLocked) 0.dp else 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(border.copy(alpha = 0.16f))
                    .border(2.dp, if (day.status == DayPlanStatus.CURRENT) NovaVioletBorder else border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = day.status.label, tint = iconTint, modifier = Modifier.size(22.dp))
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = PlannerDateUtils.studyDayLabel(day.dayOfWeek, bangla),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = day.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = iconTint,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${PlannerDateUtils.formatDisplayDate(day.plannedDate)} • ${day.activities.size} task(s) • ${day.totalEstimatedMinutes}m",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (day.isFridayExam) {
                    Text(
                        text = "Mandatory Weekly Examination & Mistake Review",
                        style = MaterialTheme.typography.labelSmall,
                        color = novaColors.warning,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private data class QuadStyle(
    val bg: Color,
    val border: Color,
    val iconTint: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
