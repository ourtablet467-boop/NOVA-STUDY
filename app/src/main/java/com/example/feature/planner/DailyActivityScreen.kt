package com.example.feature.planner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.HonestEmptyState
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.domain.model.AcademicActivity
import com.example.domain.model.ActivityStatus
import com.example.domain.planner.PlannerDateUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyActivityScreen(
    viewModel: PlannerViewModel,
    onBack: () -> Unit,
    onOpenWeeklyEditor: () -> Unit
) {
    BackHandler(onBack = onBack)

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val dayPlan = state.selectedDayPlan
    val novaColors = LocalNovaColors.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<AcademicActivity?>(null) }
    var loggingDurationActivity by remember { mutableStateOf<AcademicActivity?>(null) }

    val isLocked = dayPlan?.isExecutionLocked == true

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("daily_activity_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = dayPlan?.let { PlannerDateUtils.studyDayLabel(it.dayOfWeek, state.banglaMode) } ?: "Daily Plan",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = dayPlan?.let { PlannerDateUtils.formatDisplayDate(it.plannedDate) } ?: state.selectedDate,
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
                    TextButton(onClick = onOpenWeeklyEditor) {
                        Text("Week Editor")
                    }
                }
            )
        },
        floatingActionButton = {
            if (!isLocked) {
                FloatingActionButton(
                    onClick = {
                        editingActivity = null
                        showAddDialog = true
                    },
                    modifier = Modifier.testTag("daily_add_activity_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Activity")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (statusMessage != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(statusMessage!!, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.clearStatusMessage() }) { Text("OK") }
                        }
                    }
                }
            }

            if (dayPlan == null) {
                item {
                    HonestEmptyState(
                        icon = Icons.Rounded.Schedule,
                        title = "Select a Day",
                        description = "Pick any day from your Saturday–Friday pathway."
                    )
                }
                return@LazyColumn
            }

            // Day capacity & honest duration separation (estimated vs logged vs Part 3 Focus)
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Day Progress", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${dayPlan.completedEstimatedMinutes}/${dayPlan.totalEstimatedMinutes}m est • ${dayPlan.actualLoggedMinutes}m self-logged",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        val progress = if (dayPlan.totalEstimatedMinutes <= 0) 0f
                        else dayPlan.completedEstimatedMinutes.toFloat() / dayPlan.totalEstimatedMinutes
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Note: Self-logged completion is tracked separately from verified Focus timer sessions (Part 3).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (isLocked) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        HonestEmptyState(
                            icon = Icons.Rounded.Lock,
                            title = "Daily Execution Locked Until ${PlannerDateUtils.formatDisplayDate(dayPlan.plannedDate)}",
                            description = "You can still edit, add, or reorganize activities for this future day inside the Full Weekly Plan Editor.",
                            actionLabel = "Edit Inside Weekly Plan",
                            onAction = onOpenWeeklyEditor
                        )
                    }
                }
            } else if (dayPlan.activities.isEmpty()) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        HonestEmptyState(
                            icon = Icons.Rounded.Schedule,
                            title = if (dayPlan.isFridayExam) "Friday Examination Day" else "No Activities Planned Today",
                            description = if (dayPlan.isFridayExam) {
                                "Friday is reserved for weekly mock testing and mistake review. Add your Friday exam scope now."
                            } else {
                                "Tap + to add a study task, chapter, or revision session for today."
                            },
                            actionLabel = "+ Add Activity",
                            onAction = { showAddDialog = true }
                        )
                    }
                }
            } else {
                itemsIndexed(dayPlan.activities, key = { _, act -> act.id }) { index, act ->
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        DailyActivityItemCard(
                            activity = act,
                            canMoveUp = index > 0,
                            canMoveDown = index < dayPlan.activities.lastIndex,
                            onToggleComplete = { checked ->
                                if (checked) {
                                    loggingDurationActivity = act
                                } else {
                                    viewModel.updateActivityStatus(act, ActivityStatus.PENDING, null)
                                }
                            },
                            onStatusChange = { st -> viewModel.updateActivityStatus(act, st, act.actualDurationMinutes) },
                            onEdit = {
                                editingActivity = act
                                showAddDialog = true
                            },
                            onMoveUp = { viewModel.moveActivityOrder(dayPlan.plannedDate, act.id, -1) },
                            onMoveDown = { viewModel.moveActivityOrder(dayPlan.plannedDate, act.id, 1) },
                            onDelete = { viewModel.deleteActivity(act.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog && dayPlan != null) {
        ActivityEditorDialog(
            weekStart = state.selectedWeekStart,
            initialDate = dayPlan.plannedDate,
            subjects = state.subjects,
            existing = editingActivity,
            onDismiss = {
                showAddDialog = false
                editingActivity = null
            },
            onSave = { dateStr, title, subject, customSubj, chapter, type, priority, mins, slot ->
                viewModel.ensureAndSaveManualActivity(
                    plannedDate = dateStr,
                    title = title,
                    subject = subject,
                    customSubjectName = customSubj,
                    chapterOrTopic = chapter,
                    activityType = type,
                    priority = priority,
                    estimatedMinutes = mins,
                    preferredTimeSlot = slot,
                    existingActivity = editingActivity
                )
                showAddDialog = false
                editingActivity = null
            }
        )
    }

    loggingDurationActivity?.let { target ->
        var actualMinText by remember(target.id) { mutableStateOf(target.estimatedDurationMinutes.toString()) }
        AlertDialog(
            onDismissRequest = { loggingDurationActivity = null },
            title = { Text("Complete Activity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "How many minutes did '${target.title}' actually take? (Stored separately from estimated ${target.estimatedDurationMinutes}m.)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = actualMinText,
                        onValueChange = { actualMinText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Actual Minutes (Self-Logged)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val actual = (actualMinText.toIntOrNull() ?: target.estimatedDurationMinutes).coerceIn(0, 720)
                        viewModel.updateActivityStatus(target, ActivityStatus.COMPLETED, actual)
                        loggingDurationActivity = null
                    },
                    modifier = Modifier.testTag("confirm_complete_activity_button")
                ) {
                    Text("Mark Completed")
                }
            },
            dismissButton = {
                TextButton(onClick = { loggingDurationActivity = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyActivityItemCard(
    activity: AcademicActivity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleComplete: (Boolean) -> Unit,
    onStatusChange: (ActivityStatus) -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val isDone = activity.status == ActivityStatus.COMPLETED
    NovaCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isDone,
                onCheckedChange = onToggleComplete,
                modifier = Modifier.testTag("activity_checkbox_${activity.id}")
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (isDone) TextDecoration.LineThrough else null
                )
                Text(
                    text = "${activity.subjectName} • Est: ${activity.estimatedDurationMinutes}m" +
                        (activity.actualDurationMinutes?.let { " • Logged: ${it}m" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canMoveUp) {
                IconButton(onClick = onMoveUp) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp))
                }
            }
            if (canMoveDown) {
                IconButton(onClick = onMoveDown) {
                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit Activity", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Activity", modifier = Modifier.size(18.dp))
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                ActivityStatus.PENDING,
                ActivityStatus.IN_PROGRESS,
                ActivityStatus.PARTIALLY_COMPLETED,
                ActivityStatus.POSTPONED,
                ActivityStatus.SKIPPED
            ).forEach { st ->
                FilterChip(
                    selected = activity.status == st,
                    onClick = { onStatusChange(st) },
                    label = { Text(st.label) }
                )
            }
        }
    }
}
