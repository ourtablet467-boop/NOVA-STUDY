package com.example.feature.planner.import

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.Switch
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
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.domain.model.ActivityPriority
import com.example.domain.model.ActivityType
import com.example.domain.model.ExtractedActivityDraft
import com.example.domain.model.ImportJobState
import com.example.domain.planner.PlannerDateUtils
import com.example.feature.planner.PlannerViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportReviewScreen(
    viewModel: PlannerViewModel,
    onBack: () -> Unit,
    onConfirmed: () -> Unit
) {
    BackHandler(onBack = onBack)

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val job by viewModel.activeImportJob.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val novaColors = LocalNovaColors.current

    var showRawText by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("import_review_screen")
    ) {
        TopAppBar(
            title = { Text("Review Extracted Plan") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        viewModel.discardActiveImportJob()
                        onBack()
                    }
                ) {
                    Text("Discard", color = novaColors.danger)
                }
            }
        )

        val currentJob = job
        val draft = currentJob?.draft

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

            if (currentJob == null) {
                item {
                    NovaCard(modifier = Modifier.widthIn(max = 600.dp)) {
                        Text("No active import draft. Start from Take Photo, Gallery, or Write Plan.")
                    }
                }
                return@LazyColumn
            }

            if (currentJob.state == ImportJobState.OFFLINE_WAITING || currentJob.state == ImportJobState.FAILED) {
                item {
                    NovaCard(
                        containerColor = novaColors.warningSubtle,
                        modifier = Modifier.widthIn(max = 600.dp)
                    ) {
                        Text(
                            text = "${currentJob.state.label}",
                            style = MaterialTheme.typography.titleSmall,
                            color = novaColors.warning,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = currentJob.errorMessage ?: "Extraction interrupted. You can retry or add activities manually below.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (currentJob.pages.isNotEmpty()) {
                                Button(onClick = { viewModel.processActiveImageJob {} }) {
                                    Text("Retry Extraction")
                                }
                            }
                            OutlinedButton(onClick = { viewModel.addBlankDraftActivity() }) {
                                Text("Add Activity Manually")
                            }
                        }
                    }
                }
            }

            if (draft != null) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard {
                            OutlinedTextField(
                                value = draft.suggestedTitle,
                                onValueChange = { viewModel.updateDraftTitle(it) },
                                label = { Text("Weekly Plan Title") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Week: Sat ${draft.weekStartDate} – Fri ${draft.weekEndDate}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (draft.rawExtractedText.isNotBlank()) {
                                TextButton(onClick = { showRawText = !showRawText }) {
                                    Text(if (showRawText) "Hide Raw OCR / Source Text" else "View Raw OCR / Source Text")
                                }
                                if (showRawText) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = draft.rawExtractedText,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (draft.warnings.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = novaColors.warningSubtle,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = novaColors.warning, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Verify Before Confirming", style = MaterialTheme.typography.titleSmall, color = novaColors.warning, fontWeight = FontWeight.Bold)
                                    }
                                    draft.warnings.forEach { w ->
                                        Text("• ${w.message}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                items(draft.activities, key = { it.tempId }) { item ->
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        DraftActivityEditorCard(
                            item = item,
                            weekStart = draft.weekStartDate,
                            subjectNames = state.subjects.map { it.name },
                            onUpdate = { transform -> viewModel.updateDraftActivity(item.tempId, transform) },
                            onRemove = { viewModel.removeDraftActivity(item.tempId) }
                        )
                    }
                }

                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.addBlankDraftActivity() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Missing Row")
                        }

                        if (isBusy) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            }
                        } else {
                            NovaTactileButton(
                                text = "Confirm & Publish Weekly Plan",
                                leadingIcon = Icons.Rounded.CheckCircle,
                                onClick = { viewModel.confirmActiveDraft(publishImmediately = true, onConfirmed = onConfirmed) },
                                testTag = "confirm_publish_draft_button"
                            )
                            OutlinedButton(
                                onClick = { viewModel.confirmActiveDraft(publishImmediately = false, onConfirmed = onConfirmed) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("confirm_draft_only_button")
                            ) {
                                Text("Save as Unconfirmed Draft")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftActivityEditorCard(
    item: ExtractedActivityDraft,
    weekStart: String,
    subjectNames: List<String>,
    onUpdate: ((ExtractedActivityDraft) -> ExtractedActivityDraft) -> Unit,
    onRemove: () -> Unit
) {
    val novaColors = LocalNovaColors.current
    val sevenDays = remember(weekStart) { PlannerDateUtils.sevenDaysOfWeek(weekStart) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }

    NovaCard(
        borderColor = if (item.requiresManualClarification) novaColors.warning else novaColors.cardBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = item.isIncluded,
                    onCheckedChange = { checked -> onUpdate { it.copy(isIncluded = checked) } }
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Confidence: ${item.confidence.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.requiresManualClarification) novaColors.warning else novaColors.success,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove Draft Row")
            }
        }

        if (item.uncertaintyNote.isNotBlank()) {
            Surface(
                color = novaColors.warningSubtle,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Text(
                    text = item.uncertaintyNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = novaColors.warning,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        OutlinedTextField(
            value = item.title,
            onValueChange = { val t = it; onUpdate { cur -> cur.copy(title = t) } },
            label = { Text("Activity Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = item.matchedSubjectName.ifBlank { item.subjectRaw },
                    onValueChange = { txt -> onUpdate { it.copy(matchedSubjectName = txt, subjectRaw = txt, matchedSubjectId = null) } },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (subjectNames.isNotEmpty()) {
                    TextButton(
                        onClick = { subjectMenuExpanded = true },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) { Text("Pick") }
                    DropdownMenu(
                        expanded = subjectMenuExpanded,
                        onDismissRequest = { subjectMenuExpanded = false }
                    ) {
                        subjectNames.forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    onUpdate { it.copy(matchedSubjectName = name, subjectRaw = name) }
                                    subjectMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = item.estimatedDurationMinutes?.toString() ?: "",
                onValueChange = { raw ->
                    val mins = raw.filter(Char::isDigit).take(3).toIntOrNull()
                    onUpdate { it.copy(estimatedDurationMinutes = mins) }
                },
                label = { Text("Min") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(84.dp)
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = if (item.plannedDate == null) "Assign Day (Required — date was not clear):" else "Day (${item.plannedDate}):",
            style = MaterialTheme.typography.labelMedium,
            color = if (item.plannedDate == null) novaColors.danger else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            sevenDays.forEach { (studyDay, dateStr) ->
                FilterChip(
                    selected = item.plannedDate == dateStr,
                    onClick = {
                        onUpdate {
                            it.copy(
                                plannedDate = dateStr,
                                activityType = if (studyDay == com.example.domain.model.FutureModuleContracts.StudyDayOfWeek.FRIDAY_EXAM && it.activityType == ActivityType.CUSTOM) {
                                    ActivityType.FRIDAY_EXAM
                                } else {
                                    it.activityType
                                }
                            )
                        }
                    },
                    label = { Text(PlannerDateUtils.studyDayShortLabel(studyDay)) }
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ActivityPriority.entries.forEach { p ->
                FilterChip(
                    selected = item.priority == p,
                    onClick = { onUpdate { it.copy(priority = p) } },
                    label = { Text(p.label) }
                )
            }
        }
    }
}
