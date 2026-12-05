package com.example.feature.planner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.UiState
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.domain.model.AcademicActivity
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityType
import com.example.domain.model.FutureModuleContracts.PlanSufficiencyVerdict
import com.example.domain.model.FutureModuleContracts.StudyDayOfWeek
import com.example.domain.model.Subject
import com.example.domain.model.WeeklyPlanStatus
import com.example.domain.planner.PlannerDateUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WeeklyPlanScreen(
    viewModel: PlannerViewModel,
    onBack: () -> Unit,
    onOpenScheduleBlocks: () -> Unit
) {
    BackHandler(onBack = onBack)

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiFeedback by viewModel.aiFeedbackState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val novaColors = LocalNovaColors.current

    var editorDialogDate by remember { mutableStateOf<String?>(null) }
    var editingActivity by remember { mutableStateOf<AcademicActivity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("weekly_plan_editor_screen")
    ) {
        TopAppBar(
            title = {
                Column {
                    Text("Weekly Plan Review & Editor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                IconButton(
                    onClick = { editorDialogDate = state.selectedWeekStart },
                    modifier = Modifier.testTag("weekly_add_activity_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Weekly Activity")
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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

            // Plan header + Publish action
            item {
                val plan = state.activePlan
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = plan?.title ?: "Week of ${PlannerDateUtils.formatWeekRangeLabel(state.selectedWeekStart)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (plan == null) "Add your first activity below to initialize this week."
                                    else "Status: ${plan.status.label} • Revision ${plan.revisionNumber} • All 7 days editable here",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (plan != null && plan.status == WeeklyPlanStatus.DRAFT) {
                                Button(onClick = { viewModel.publishPlan(plan) }) {
                                    Text("Publish")
                                }
                            }
                        }
                    }
                }
            }

            // Deterministic Capacity + AI Realism Evaluation Card
            state.evaluation?.let { eval ->
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Capacity & Plan Evaluation", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                val badgeColor = when (eval.verdict) {
                                    PlanSufficiencyVerdict.APPROPRIATE -> novaColors.success
                                    PlanSufficiencyVerdict.UNREALISTIC, PlanSufficiencyVerdict.INSUFFICIENT -> novaColors.danger
                                    else -> novaColors.warning
                                }
                                Text(
                                    text = "${eval.verdict.name.replace('_', ' ')} (${eval.scorePercent}%)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Planned: ${eval.totalPlannedMinutes / 60}h ${eval.totalPlannedMinutes % 60}m vs Usable Capacity: ${eval.confirmedWeeklyCapacityMinutes / 60}h ${eval.confirmedWeeklyCapacityMinutes % 60}m",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (eval.hasUnconfirmedScheduleDefaults) {
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = novaColors.warningSubtle,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Fixed schedule blocks unconfirmed — using profile estimate conservatively.",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = onOpenScheduleBlocks) {
                                            Text("Set Blocks")
                                        }
                                    }
                                }
                            }

                            if (eval.deterministicFindings.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                eval.deterministicFindings.forEach { finding ->
                                    Text("• $finding", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            if (eval.subjectDistributionMinutes.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    eval.subjectDistributionMinutes.forEach { (subj, mins) ->
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = "$subj: ${mins}m",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            when (val aiState = aiFeedback) {
                                UiState.Idle -> {
                                    OutlinedButton(
                                        onClick = { viewModel.evaluateActivePlanWithAi() },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("evaluate_weekly_plan_button")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Run NOVA AI Plan Evaluation")
                                    }
                                }
                                UiState.Loading -> {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("NOVA is auditing your weekly workload...", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                is UiState.Error -> {
                                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = novaColors.danger)
                                }
                                is UiState.Success -> {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("NOVA Critique", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            Text(aiState.data.summary, style = MaterialTheme.typography.bodySmall)
                                            aiState.data.recommendations.forEach { rec ->
                                                Text("→ $rec", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Adaptive Scheduling Engine Proposals (Explicit Approval Required)
            if (state.adaptiveProposals.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard(containerColor = novaColors.cyanSubtle.copy(alpha = 0.4f)) {
                            Text(
                                text = "Adaptive Schedule Suggestions (Approval Required)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = novaColors.cyan
                            )
                            Spacer(Modifier.height(6.dp))
                            state.adaptiveProposals.forEach { proposal ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(proposal.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(proposal.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { viewModel.acceptAdaptiveProposal(proposal) }) {
                                                Text("Accept")
                                            }
                                            OutlinedButton(onClick = { viewModel.dismissAdaptiveProposal(proposal.id) }) {
                                                Text("Dismiss")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Full 7-day Sat -> Fri sections (editable even for future dates)
            items(state.dayPlans, key = { it.plannedDate }) { day ->
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${PlannerDateUtils.studyDayLabel(day.dayOfWeek)} • ${PlannerDateUtils.formatDisplayDate(day.plannedDate)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${day.totalEstimatedMinutes}m planned / ${day.availableCapacityMinutes}m usable",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (day.totalEstimatedMinutes > day.availableCapacityMinutes) novaColors.danger else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = {
                                    editingActivity = null
                                    editorDialogDate = day.plannedDate
                                },
                                modifier = Modifier.testTag("week_add_${day.dayOfWeek.name.lowercase()}")
                            ) {
                                Text("+ Add")
                            }
                        }

                        if (day.activities.isEmpty()) {
                            Text(
                                text = if (day.isFridayExam) "No Friday Weekly Exam session planned yet." else "No activities scheduled.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                            day.activities.forEach { act ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(act.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${act.subjectName} • ${act.activityType.label} • ${act.estimatedDurationMinutes}m • ${act.priority.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row {
                                            TextButton(onClick = {
                                                editingActivity = act
                                                editorDialogDate = act.plannedDate
                                            }) { Text("Edit") }
                                            IconButton(onClick = { viewModel.deleteActivity(act.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Activity")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Revision History
            if (state.revisions.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Plan Revisions (${state.revisions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(6.dp))
                            state.revisions.take(5).forEach { rev ->
                                Text(
                                    text = "Rev ${rev.revisionNumber}: ${rev.reason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editorDialogDate?.let { defaultDate ->
        ActivityEditorDialog(
            weekStart = state.selectedWeekStart,
            initialDate = defaultDate,
            subjects = state.subjects,
            existing = editingActivity,
            onDismiss = {
                editorDialogDate = null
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
                editorDialogDate = null
                editingActivity = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityEditorDialog(
    weekStart: String,
    initialDate: String,
    subjects: List<Subject>,
    existing: AcademicActivity?,
    onDismiss: () -> Unit,
    onSave: (
        plannedDate: String,
        title: String,
        subject: Subject?,
        customSubjectName: String,
        chapterOrTopic: String,
        activityType: ActivityType,
        priority: ActivityPriority,
        estimatedMinutes: Int,
        preferredTimeSlot: String?
    ) -> Unit
) {
    var selectedDate by remember { mutableStateOf(existing?.plannedDate ?: initialDate) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var selectedSubject by remember {
        mutableStateOf(subjects.firstOrNull { it.id == existing?.subjectId || it.name == existing?.subjectName })
    }
    var customSubject by remember { mutableStateOf(existing?.subjectName ?: subjects.firstOrNull()?.name ?: "Physics 1st Paper") }
    var chapter by remember { mutableStateOf(existing?.chapterOrTopic ?: "") }
    var activityType by remember {
        mutableStateOf(
            existing?.activityType ?: if (PlannerDateUtils.dayOfWeekForDate(initialDate) == StudyDayOfWeek.FRIDAY_EXAM) {
                ActivityType.FRIDAY_EXAM
            } else {
                ActivityType.NEW_CHAPTER
            }
        )
    }
    var priority by remember { mutableStateOf(existing?.priority ?: ActivityPriority.MEDIUM) }
    var minutesRaw by remember { mutableStateOf((existing?.estimatedDurationMinutes ?: 45).toString()) }
    var timeSlot by remember { mutableStateOf(existing?.preferredTimeSlot ?: "") }
    var subjectMenu by remember { mutableStateOf(false) }

    val weekDays = remember(weekStart) { PlannerDateUtils.sevenDaysOfWeek(weekStart) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Study Activity" else "Edit Activity") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Activity Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("activity_dialog_title_input")
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedSubject?.name ?: customSubject,
                        onValueChange = {
                            selectedSubject = null
                            customSubject = it
                        },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (subjects.isNotEmpty()) {
                        TextButton(
                            onClick = { subjectMenu = true },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) { Text("Pick") }
                        DropdownMenu(expanded = subjectMenu, onDismissRequest = { subjectMenu = false }) {
                            subjects.forEach { subj ->
                                DropdownMenuItem(
                                    text = { Text(subj.name) },
                                    onClick = {
                                        selectedSubject = subj
                                        customSubject = subj.name
                                        subjectMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minutesRaw,
                        onValueChange = { minutesRaw = it.filter(Char::isDigit).take(3) },
                        label = { Text("Est Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("activity_dialog_minutes_input")
                    )
                    OutlinedTextField(
                        value = timeSlot,
                        onValueChange = { timeSlot = it },
                        label = { Text("Time (e.g. 19:00-20:00)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }

                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("Chapter / Topic (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Day (Sat–Fri)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekDays.forEach { (day, dateStr) ->
                        FilterChip(
                            selected = selectedDate == dateStr,
                            onClick = { selectedDate = dateStr },
                            label = { Text(PlannerDateUtils.studyDayShortLabel(day)) }
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActivityPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mins = (minutesRaw.toIntOrNull() ?: 45).coerceIn(5, 720)
                    onSave(selectedDate, title, selectedSubject, customSubject, chapter, activityType, priority, mins, timeSlot)
                },
                enabled = title.trim().length >= 2,
                modifier = Modifier.testTag("activity_dialog_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
