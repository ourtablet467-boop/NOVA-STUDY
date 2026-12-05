package com.example.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.SyncStatus
import com.example.core.common.UiState
import com.example.core.design.HonestEmptyState
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.core.design.SectionHeader
import com.example.core.design.SyncStatusBadge
import com.example.domain.model.ActivityStatus
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.LanguageOption
import com.example.domain.model.NovaSceneType
import com.example.domain.planner.PlannerDateUtils
import com.example.feature.nova.NovaFullScreenScene
import com.example.feature.nova.NovaInteractiveStage
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToKnowMe: () -> Unit,
    onNavigateToRecords: () -> Unit,
    onNavigateToSubjects: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToFocus: () -> Unit,
    onNavigateToPathway: () -> Unit = onNavigateToPlanner,
    onOpenTodayPlanner: () -> Unit = onNavigateToPlanner
) {
    val data by viewModel.uiData.collectAsStateWithLifecycle()
    val critiqueState by viewModel.critiqueState.collectAsStateWithLifecycle()
    val activeScene by viewModel.activeFullScreenScene.collectAsStateWithLifecycle()
    val tapCount by viewModel.tapCount.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    val reducedMotion = data.preferences?.novaReducedMotion == true
    val banglaMode = data.preferences?.preferredLanguage == LanguageOption.BANGLA
    val novaColors = LocalNovaColors.current

    if (activeScene != null) {
        NovaFullScreenScene(
            payload = activeScene!!,
            reducedMotion = reducedMotion,
            banglaMode = banglaMode,
            onPrimaryAction = { viewModel.dismissFullScreenScene() },
            onDismiss = { viewModel.dismissFullScreenScene() }
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                // Header with student name + sync indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (banglaMode) "স্বাগতম, ${data.profile?.displayName ?: "শিক্ষার্থী"}"
                            else "Welcome, ${data.profile?.displayName?.ifBlank { "Student" } ?: "Student"}",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "${data.profile?.academicLevel ?: "HSC"} ${data.profile?.academicGroup ?: "Science"} • ${data.profile?.examYear ?: 2027} (${data.profile?.educationBoard ?: "Dhaka"})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val overallSync = when {
                        data.syncSummary.failedCount > 0 -> SyncStatus.SYNC_FAILED
                        data.syncSummary.pendingCount > 0 -> SyncStatus.PENDING_SYNC
                        data.syncSummary.syncedCount > 0 -> SyncStatus.SYNCED
                        else -> SyncStatus.LOCAL_ONLY
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SyncStatusBadge(status = overallSync)
                        if (overallSync != SyncStatus.SYNCED) {
                            TextButton(onClick = { viewModel.retryCloudSync() }) {
                                Text("Sync")
                            }
                        }
                    }
                }

                if (syncMessage != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = syncMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearSyncMessage() }) {
                                Text("OK")
                            }
                        }
                    }
                }
            }
        }

        // Level B Interactive NOVA Stage
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                NovaInteractiveStage(
                    expression = data.contextualNova.expression,
                    headline = data.contextualNova.headline,
                    message = data.contextualNova.message,
                    tapCount = tapCount,
                    reducedMotion = reducedMotion,
                    onTapNova = { viewModel.onTapNova() },
                    onOpenFullScreen = { viewModel.openDemoFullScreenScene(NovaSceneType.MOTIVATION) }
                )
            }
        }

        // NOVA AI Profile Critique Card
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "NOVA Reality Check (AI)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.requestProfileCritique(forceRefresh = true) },
                            enabled = critiqueState !is UiState.Loading,
                            modifier = Modifier.testTag("request_ai_critique_button")
                        ) {
                            Text(if (critiqueState is UiState.Success) "Re-evaluate" else "Analyze Vault")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    when (val state = critiqueState) {
                        UiState.Idle -> {
                            Text(
                                text = "Tap 'Analyze Vault' to let NOVA evaluate whether your study hours, syllabus, and exam scores actually match your HSC 2027 goals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        UiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("NOVA is auditing your academic profile...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is UiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = novaColors.dangerSubtle,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = novaColors.danger,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is UiState.Success -> {
                            val res = state.data
                            Text(res.summary, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = novaColors.warningSubtle,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Strict Note: ${res.strictObservation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = novaColors.warning,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            if (res.suggestedMemories.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "AI-Inferred Suggestions (Review before trusting):",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                res.suggestedMemories.forEach { suggestion ->
                                    Spacer(Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(suggestion.title, style = MaterialTheme.typography.titleSmall)
                                            Text(suggestion.value, style = MaterialTheme.typography.bodySmall)
                                            Spacer(Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = {
                                                        viewModel.saveSuggestedMemoryAsUnconfirmedOrConfirmed(
                                                            suggestion,
                                                            confirmedByUser = true
                                                        )
                                                    }
                                                ) {
                                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Confirm & Save")
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        viewModel.saveSuggestedMemoryAsUnconfirmedOrConfirmed(
                                                            suggestion,
                                                            confirmedByUser = false
                                                        )
                                                    }
                                                ) {
                                                    Text("Save as Unconfirmed")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Academic Overview & Profile Completeness
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                SectionHeader(
                    title = "Academic Overview",
                    actionLabel = "Know Me",
                    onActionClick = onNavigateToKnowMe
                )
                Spacer(Modifier.height(8.dp))
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Know Me Completeness",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "${data.completeness.percent}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { data.completeness.percent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            label = "Subjects",
                            value = "${data.subjects.size}",
                            onClick = onNavigateToSubjects,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Confirmed Facts",
                            value = "${data.memories.count { it.confirmedByUser }}",
                            onClick = onNavigateToKnowMe,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "Exam Logs",
                            value = "${data.records.size}",
                            onClick = onNavigateToRecords,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!data.profile?.mainTarget.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Target: ${data.profile?.mainTarget}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!data.profile?.universityTarget.isNullOrBlank()) {
                        Text(
                            text = "Admission: ${data.profile?.universityTarget}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Real Today's Execution connected to Part 2 Weekly Planner (never fabricated)
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                SectionHeader(
                    title = "Today's Execution",
                    actionLabel = if (data.activeWeeklyPlan != null) "Pathway" else "Open Planner",
                    onActionClick = if (data.activeWeeklyPlan != null) onNavigateToPathway else onNavigateToPlanner
                )
                Spacer(Modifier.height(8.dp))
                val isFridayExam = PlannerDateUtils.dayOfWeekForDate(data.todayDhaka) == StudyDayOfWeek.FRIDAY_EXAM
                NovaCard(
                    modifier = Modifier.testTag("home_today_execution_card"),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    if (data.activeWeeklyPlan == null && data.todayActivities.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "No Weekly Plan Active",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "No daily activities scheduled yet. Snap your diary, upload a screenshot/PDF, or write a Keep-style note in Planner.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onNavigateToPlanner,
                                modifier = Modifier.weight(1f).testTag("home_open_planner_button")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Create Plan")
                            }
                            OutlinedButton(onClick = onNavigateToFocus, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Focus")
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = data.activeWeeklyPlan?.title ?: "This Week's Schedule",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isFridayExam) "Friday Weekly Exam Day • ${data.todayDhaka}"
                                    else "${data.weekCompletedCount}/${data.weekActivitiesCount} weekly activities done",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isFridayExam) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isFridayExam) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "EXAM DAY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        if (data.weekActivitiesCount > 0) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { data.weekCompletedCount.toFloat() / data.weekActivitiesCount.coerceAtLeast(1) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        if (data.todayActivities.isEmpty()) {
                            Text(
                                text = "Nothing scheduled specifically for today (${data.todayDhaka}). Open the 7-day pathway to assign or adjust tasks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            data.todayActivities.take(4).forEach { act ->
                                val done = act.status == ActivityStatus.COMPLETED
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = done,
                                        onCheckedChange = { viewModel.toggleTodayActivityCompleted(act) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = act.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        Text(
                                            text = "${act.subjectName} • ${act.estimatedDurationMinutes}m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (data.todayActivities.size > 4) {
                                Text(
                                    text = "+${data.todayActivities.size - 4} more tasks today",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onOpenTodayPlanner, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Today's List")
                            }
                            OutlinedButton(onClick = onNavigateToPathway, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pathway")
                            }
                        }
                    }
                }
            }
        }

        // Recent Academic Records (Real records or Honest Empty State)
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                SectionHeader(
                    title = "Recent Exam Records",
                    actionLabel = "Manage",
                    onActionClick = onNavigateToRecords
                )
                Spacer(Modifier.height(8.dp))
                if (data.records.isEmpty()) {
                    HonestEmptyState(
                        icon = Icons.Rounded.Assignment,
                        title = "No Examination Results Yet",
                        description = "Add your 1st-year final or college class test marks—or import a mark sheet photo—so NOVA stops flying blind.",
                        actionLabel = "Add Exam Result",
                        onAction = onNavigateToRecords
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.records.take(3).forEach { record ->
                            NovaCard(onClick = onNavigateToRecords) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(record.subjectName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${record.examName} • ${record.examDate}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${record.marksObtained}/${record.maxMarks}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1f%%", record.percentage),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Scene Showcase Triggers (verifies all Part 1 scene archetypes cleanly)
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                NovaCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("NOVA Full-Screen Scenes", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.openDemoFullScreenScene(NovaSceneType.WELCOME) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Welcome") }
                        OutlinedButton(
                            onClick = { viewModel.openDemoFullScreenScene(NovaSceneType.ACHIEVEMENT) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Victory") }
                        OutlinedButton(
                            onClick = { viewModel.openDemoFullScreenScene(NovaSceneType.DISAPPOINTMENT) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Setback") }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NovaCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        contentPadding = PaddingValues(12.dp),
        onClick = onClick
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
