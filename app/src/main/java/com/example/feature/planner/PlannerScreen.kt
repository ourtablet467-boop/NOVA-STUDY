package com.example.feature.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.SyncStatus
import com.example.core.design.HonestEmptyState
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.core.design.SectionHeader
import com.example.core.design.SyncStatusBadge
import com.example.domain.model.ActivityStatus
import com.example.domain.model.ImportJob
import com.example.domain.model.ImportJobState
import com.example.domain.model.NovaExpression
import com.example.domain.model.PlannerNote
import com.example.domain.planner.PlannerDateUtils
import com.example.feature.nova.NovaContextualBanner
import com.example.feature.nova.NovaFullScreenScene

@Composable
fun PlannerScreen(
    viewModel: PlannerViewModel,
    onOpenCamera: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenWritePlan: () -> Unit,
    onOpenPathway: () -> Unit,
    onOpenWeeklyPlan: () -> Unit,
    onOpenScheduleBlocks: () -> Unit,
    onOpenImportReview: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val activeScene by viewModel.activeScene.collectAsStateWithLifecycle()
    val novaColors = LocalNovaColors.current
    val bangla = state.banglaMode

    if (activeScene != null) {
        NovaFullScreenScene(
            payload = activeScene!!,
            reducedMotion = state.reducedMotion,
            banglaMode = bangla,
            onPrimaryAction = { viewModel.dismissScene() },
            onDismiss = { viewModel.dismissScene() }
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("planner_landing_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Week switcher header + sync button
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (bangla) "সাপ্তাহিক প্ল্যানার" else "Weekly Planner",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Saturday → Friday (Mandatory Exam Day)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { viewModel.retryCloudSync() },
                        modifier = Modifier.testTag("planner_sync_button")
                    ) {
                        Text("Sync")
                    }
                }

                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, novaColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.selectWeekOffset(-1) },
                            modifier = Modifier.testTag("planner_prev_week")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous Week")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = PlannerDateUtils.formatWeekRangeLabel(state.selectedWeekStart),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sat ${state.selectedWeekStart} – Fri ${PlannerDateUtils.fridayOfWeek(state.selectedWeekStart)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.selectWeekOffset(1) },
                            modifier = Modifier.testTag("planner_next_week")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next Week")
                        }
                    }
                }

                if (statusMessage != null) {
                    Spacer(Modifier.height(8.dp))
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
                            Text(statusMessage!!, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = { viewModel.clearStatusMessage() }) { Text("OK") }
                        }
                    }
                }
            }
        }

        // NOVA contextual banner reacting to live plan state
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                val bannerData = buildPlannerNovaBanner(state)
                NovaContextualBanner(
                    expression = bannerData.first,
                    headline = bannerData.second,
                    message = bannerData.third,
                    reducedMotion = state.reducedMotion
                )
            }
        }

        // THREE FIRST-CLASS INPUT METHODS (Equal visual priority)
        item {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = if (bangla) "প্ল্যান তৈরি করুন" else "Create Your Plan",
                    subtitle = "Choose any of the three first-class planning methods"
                )

                InputMethodCard(
                    title = "TAKE PHOTO",
                    subtitle = "Photograph a handwritten diary, notebook page, or whiteboard plan. OCR & AI extract structured tasks for your review.",
                    icon = Icons.Rounded.CameraAlt,
                    accentColor = MaterialTheme.colorScheme.primary,
                    accentSubtle = MaterialTheme.colorScheme.primaryContainer,
                    tag = "planner_take_photo_card",
                    onClick = {
                        viewModel.startNewCameraJob()
                        onOpenCamera()
                    }
                )

                InputMethodCard(
                    title = "UPLOAD FROM GALLERY",
                    subtitle = "Select existing photos, screenshots, study PDFs, or text notes using Android's zero-permission pickers.",
                    icon = Icons.Rounded.PhotoLibrary,
                    accentColor = novaColors.cyan,
                    accentSubtle = novaColors.cyanSubtle,
                    tag = "planner_upload_gallery_card",
                    onClick = {
                        viewModel.startNewGalleryJob()
                        onOpenGallery()
                    }
                )

                InputMethodCard(
                    title = "WRITE PLAN",
                    subtitle = "Fast Google Keep-style notes & checklists with instant local autosave. Convert into a weekly plan anytime.",
                    icon = Icons.Rounded.EditNote,
                    accentColor = novaColors.success,
                    accentSubtle = novaColors.successSubtle,
                    tag = "planner_write_plan_card",
                    onClick = {
                        viewModel.openNewNote()
                        onOpenWritePlan()
                    }
                )
            }
        }

        // Active Week Summary & 7-Day Pathway Links
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                SectionHeader(
                    title = "This Week's Execution",
                    actionLabel = "Schedule Blocks",
                    onActionClick = onOpenScheduleBlocks
                )
                Spacer(Modifier.height(8.dp))

                val activePlan = state.activePlan
                if (activePlan == null) {
                    HonestEmptyState(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "No Weekly Plan Yet for ${PlannerDateUtils.formatWeekRangeLabel(state.selectedWeekStart)}",
                        description = "Create a real Saturday–Friday plan using Take Photo, Upload from Gallery, Write Plan, or add manual activities inside the Weekly Editor.",
                        actionLabel = "Open Weekly Editor",
                        onAction = onOpenWeeklyPlan
                    )
                } else {
                    val total = state.weekActivities.size
                    val done = state.weekActivities.count { it.status == ActivityStatus.COMPLETED }
                    val plannedMin = state.weekActivities.sumOf { it.estimatedDurationMinutes }
                    NovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activePlan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${activePlan.status.label} • Rev ${activePlan.revisionNumber} • $done/$total tasks • ${plannedMin / 60}h ${plannedMin % 60}m planned",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SyncStatusBadge(status = activePlan.syncStatus)
                        }

                        if (total > 0) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { done.toFloat() / total.coerceAtLeast(1) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        state.evaluation?.let { eval ->
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Realism Verdict: ${eval.verdict.name.replace('_', ' ')}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${eval.scorePercent}/100",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NovaTactileButton(
                                text = "7-Day Pathway",
                                leadingIcon = Icons.Rounded.Route,
                                onClick = onOpenPathway,
                                testTag = "open_pathway_button",
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = onOpenWeeklyPlan,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_weekly_plan_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Review & AI")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenPathway,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Route, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sat–Fri Path")
                    }
                    OutlinedButton(
                        onClick = onOpenScheduleBlocks,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_schedule_blocks_button")
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fixed Blocks (${state.scheduleBlocks.size})")
                    }
                }
            }
        }

        // Pending / Offline Import Jobs
        if (state.importJobs.isNotEmpty()) {
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    SectionHeader(title = "Pending Plan Imports (${state.importJobs.size})")
                    Spacer(Modifier.height(8.dp))
                    state.importJobs.take(3).forEach { job ->
                        ImportJobRow(
                            job = job,
                            onResume = {
                                viewModel.resumeImportJob(job)
                                onOpenImportReview()
                            },
                            onDiscard = {
                                viewModel.resumeImportJob(job)
                                viewModel.discardActiveImportJob()
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        // Recent Keep-Style Notes
        if (state.notes.isNotEmpty()) {
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    SectionHeader(
                        title = "Saved Plan Notes (${state.notes.size})",
                        actionLabel = "New Note",
                        onActionClick = {
                            viewModel.openNewNote()
                            onOpenWritePlan()
                        }
                    )
                }
            }
            items(state.notes.take(5), key = { it.id }) { note ->
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    SavedNoteCard(
                        note = note,
                        onOpen = {
                            viewModel.openExistingNote(note)
                            onOpenWritePlan()
                        },
                        onDelete = { viewModel.deleteNote(note.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun InputMethodCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    accentSubtle: Color,
    tag: String,
    onClick: () -> Unit
) {
    NovaCard(
        modifier = Modifier.testTag(tag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentSubtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ImportJobRow(
    job: ImportJob,
    onResume: () -> Unit,
    onDiscard: () -> Unit
) {
    val novaColors = LocalNovaColors.current
    NovaCard(containerColor = novaColors.warningSubtle.copy(alpha = 0.55f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = novaColors.warning)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "${job.sourceType.label} • ${job.state.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (!job.errorMessage.isNullOrBlank()) {
                        Text(
                            text = job.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = "${job.pages.size} page(s) ready",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Row {
                Button(onClick = onResume) {
                    Text(if (job.state == ImportJobState.OFFLINE_WAITING) "Retry" else "Review")
                }
                IconButton(onClick = onDiscard) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Discard")
                }
            }
        }
    }
}

@Composable
private fun SavedNoteCard(
    note: PlannerNote,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    NovaCard(onClick = onOpen) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title.ifBlank { "Untitled Plan Note" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                val preview = note.bodyText.ifBlank {
                    note.checklistItems.joinToString(" • ") { it.text }
                }.ifBlank { "Empty draft" }
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (note.convertedPlanId != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Converted to weekly plan (note preserved)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SyncStatusBadge(status = note.syncStatus)
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Note")
                }
            }
        }
    }
}

private fun buildPlannerNovaBanner(state: PlannerUiState): Triple<NovaExpression, String, String> {
    val plan = state.activePlan
    return when {
        plan == null -> Triple(
            NovaExpression.THINKING,
            "No Saturday–Friday plan active",
            "Snap your study diary, upload a screenshot/PDF, or jot down a quick Keep note to lock in this week."
        )
        state.adaptiveProposals.isNotEmpty() -> Triple(
            NovaExpression.SUSPICIOUS,
            "${state.adaptiveProposals.size} schedule adjustment(s) suggested",
            "Open Review & AI to review overdue or overloaded tasks—I never rewrite your plan without your confirmation."
        )
        state.scheduleBlocks.none { it.isConfirmedByUser } -> Triple(
            NovaExpression.MOTIVATING,
            "Confirm your fixed daily blocks",
            "Add your real college, online class, and sleep times so my capacity check stops guessing your free hours."
        )
        else -> Triple(
            NovaExpression.STUDYING,
            "${plan.title} is live",
            "Follow your Saturday–Friday pathway and keep Friday free for timed exam evaluation."
        )
    }
}
