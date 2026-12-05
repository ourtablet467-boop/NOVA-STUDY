package com.example.feature.profile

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.SyncStatus
import com.example.core.design.HonestEmptyState
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.core.design.SyncStatusBadge
import com.example.domain.model.AcademicProfile
import com.example.domain.model.LanguageOption
import com.example.domain.model.NovaExpression
import com.example.domain.model.RevisionStatus
import com.example.domain.model.ScheduleProfile
import com.example.domain.model.Subject
import com.example.domain.model.SubjectDifficulty
import com.example.domain.model.SubjectPresets
import com.example.feature.nova.NovaAvatar
import kotlin.math.roundToInt

@Composable
fun ProfileHubScreen(
    viewModel: ProfileViewModel,
    onOpenKnowMe: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenSubjects: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditIdentity: () -> Unit
) {
    val data by viewModel.uiData.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val reducedMotion = data.preferences?.novaReducedMotion == true
    val banglaMode = data.preferences?.preferredLanguage == LanguageOption.BANGLA

    val overallSync = when {
        data.syncSummary.failedCount > 0 -> SyncStatus.SYNC_FAILED
        data.syncSummary.pendingCount > 0 -> SyncStatus.PENDING_SYNC
        data.syncSummary.syncedCount > 0 -> SyncStatus.SYNCED
        else -> SyncStatus.LOCAL_ONLY
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("profile_hub_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                NovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NovaAvatar(
                            expression = NovaExpression.PROUD,
                            size = 64.dp,
                            reducedMotion = reducedMotion
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = data.profile?.displayName?.ifBlank { "HSC Student" } ?: "HSC Student",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${data.profile?.academicLevel ?: "HSC"} ${data.profile?.academicGroup ?: "Science"} • ${data.profile?.examYear ?: 2027} (${data.profile?.educationBoard ?: "Dhaka"})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = viewModel.userEmail.ifBlank { "Google Account Active" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onEditIdentity,
                            modifier = Modifier.testTag("edit_identity_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit academic identity")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Profile Completeness: ${data.completeness.percent}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        SyncStatusBadge(status = overallSync)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { data.completeness.percent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!data.profile?.mainTarget.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Target: ${data.profile?.mainTarget}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (data.schedule != null) {
                        Text(
                            text = "Self-study target: ${data.schedule?.dailyAvailableHours} hrs/day • College: ${data.schedule?.collegeHours?.ifBlank { "Not set" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (statusMessage != null) {
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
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

        item {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val unconfirmed = data.memories.count { !it.confirmedByUser && it.active }
                HubMenuTile(
                    icon = Icons.Rounded.Psychology,
                    title = if (banglaMode) "আমার তথ্য (Know Me)" else "Know Me Personal Memory",
                    subtitle = "${data.memories.count { it.confirmedByUser && it.active }} confirmed facts" +
                        if (unconfirmed > 0) " • $unconfirmed pending review" else "",
                    testTag = "hub_know_me_card",
                    onClick = onOpenKnowMe
                )
                HubMenuTile(
                    icon = Icons.Rounded.MenuBook,
                    title = if (banglaMode) "বিষয় ও সিলেবাস" else "HSC Subjects & Syllabus",
                    subtitle = "${data.subjects.size} active subjects • ${data.subjects.sumOf { it.completedChapters }}/${data.subjects.sumOf { it.totalChapters }} chapters",
                    testTag = "hub_subjects_card",
                    onClick = onOpenSubjects
                )
                HubMenuTile(
                    icon = Icons.Rounded.Assignment,
                    title = if (banglaMode) "পরীক্ষার ফলাফল" else "Academic Records & Mark Sheets",
                    subtitle = "${data.records.size} verified examination record(s)",
                    testTag = "hub_records_card",
                    onClick = onOpenRecords
                )
                HubMenuTile(
                    icon = Icons.Rounded.Settings,
                    title = if (banglaMode) "সেটিংস ও প্রাইভেসি" else "Settings, Export & Privacy",
                    subtitle = "${data.preferences?.accountabilityMode?.label ?: "Strict"} • ${data.preferences?.preferredLanguage?.displayLabel ?: "Bilingual"}",
                    testTag = "hub_settings_card",
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun HubMenuTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    NovaCard(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubjectsSyllabusScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val data by viewModel.uiData.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<Subject?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("subjects_screen")
    ) {
        TopAppBar(
            title = { Text("HSC Subjects & Syllabus") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        editingSubject = null
                        showAddDialog = true
                    },
                    modifier = Modifier.testTag("add_subject_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        )

        if (statusMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(statusMessage!!, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.clearStatusMessage() }) { Text("OK") }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (data.subjects.isEmpty()) {
                item {
                    HonestEmptyState(
                        icon = Icons.Rounded.MenuBook,
                        title = "No Subjects Added Yet",
                        description = "Add your HSC Science subjects so NOVA can track chapter mastery and weak areas.",
                        actionLabel = "Add First Subject",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                items(data.subjects, key = { it.id }) { subject ->
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(subject.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Code ${subject.code.ifBlank { "N/A" }} • ${subject.difficulty.label} • Understanding ${subject.understandingLevel}/5",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SyncStatusBadge(status = subject.syncStatus)
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { subject.completionFraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${subject.completedChapters}/${subject.totalChapters} chapters (${(subject.completionFraction * 100).roundToInt()}%)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { viewModel.adjustSubjectChapters(subject, -1) }) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease completed chapter")
                                    }
                                    IconButton(onClick = { viewModel.adjustSubjectChapters(subject, +1) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase completed chapter")
                                    }
                                    IconButton(onClick = {
                                        editingSubject = subject
                                        showAddDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit subject")
                                    }
                                    IconButton(onClick = { viewModel.deleteSubject(subject.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete subject")
                                    }
                                }
                            }
                            if (subject.confirmedWeaknesses.isNotBlank()) {
                                Text(
                                    text = "Weak spots: ${subject.confirmedWeaknesses}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        SubjectEditorDialog(
            initial = editingSubject,
            onDismiss = { showAddDialog = false },
            onSave = { subj ->
                viewModel.saveSubject(subj) { showAddDialog = false }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectEditorDialog(
    initial: Subject?,
    onDismiss: () -> Unit,
    onSave: (Subject) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var code by remember(initial) { mutableStateOf(initial?.code ?: "") }
    var totalChapters by remember(initial) { mutableStateOf((initial?.totalChapters ?: 10).toString()) }
    var completedChapters by remember(initial) { mutableStateOf((initial?.completedChapters ?: 0).toString()) }
    var understanding by remember(initial) { mutableIntStateOf(initial?.understandingLevel ?: 3) }
    var difficulty by remember(initial) { mutableStateOf(initial?.difficulty ?: SubjectDifficulty.MODERATE) }
    var strengths by remember(initial) { mutableStateOf(initial?.confirmedStrengths ?: "") }
    var weaknesses by remember(initial) { mutableStateOf(initial?.confirmedWeaknesses ?: "") }
    var revision by remember(initial) { mutableStateOf(initial?.revisionStatus ?: RevisionStatus.NOT_STARTED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Subject" else "Edit ${initial.name}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = completedChapters,
                        onValueChange = { completedChapters = it.filter(Char::isDigit) },
                        label = { Text("Done Ch") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = totalChapters,
                        onValueChange = { totalChapters = it.filter(Char::isDigit) },
                        label = { Text("Total Ch") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Understanding ($understanding/5)", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = understanding.toFloat(),
                    onValueChange = { understanding = it.roundToInt().coerceIn(1, 5) },
                    valueRange = 1f..5f,
                    steps = 3
                )
                Text("Difficulty", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SubjectDifficulty.entries.forEach { d ->
                        FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d.label) })
                    }
                }
                Text("Revision Status", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RevisionStatus.entries.forEach { r ->
                        FilterChip(selected = revision == r, onClick = { revision = r }, label = { Text(r.label) })
                    }
                }
                OutlinedTextField(
                    value = strengths,
                    onValueChange = { strengths = it },
                    label = { Text("Confirmed Strengths") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = weaknesses,
                    onValueChange = { weaknesses = it },
                    label = { Text("Confirmed Weaknesses") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    Subject(
                        id = initial?.id ?: "",
                        userId = initial?.userId ?: "",
                        name = name.trim(),
                        code = code.trim(),
                        totalChapters = totalChapters.toIntOrNull() ?: 10,
                        completedChapters = completedChapters.toIntOrNull() ?: 0,
                        understandingLevel = understanding,
                        difficulty = difficulty,
                        confirmedStrengths = strengths.trim(),
                        confirmedWeaknesses = weaknesses.trim(),
                        revisionStatus = revision,
                        createdAtMillis = initial?.createdAtMillis ?: 0L
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditIdentityScheduleScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val data by viewModel.uiData.collectAsStateWithLifecycle()
    val p = data.profile ?: AcademicProfile(userId = "")
    val s = data.schedule ?: ScheduleProfile(userId = "")

    var displayName by remember(p) { mutableStateOf(p.displayName) }
    var board by remember(p) { mutableStateOf(p.educationBoard) }
    var institution by remember(p) { mutableStateOf(p.institution) }
    var examYear by remember(p) { mutableStateOf(p.examYear.toString()) }
    var mainTarget by remember(p) { mutableStateOf(p.mainTarget) }
    var universityTarget by remember(p) { mutableStateOf(p.universityTarget) }
    var targetExamDate by remember(p) { mutableStateOf(p.targetExamDate) }

    var collegeHours by remember(s) { mutableStateOf(s.collegeHours) }
    var onlineHours by remember(s) { mutableStateOf(s.onlineClassHours) }
    var dailyHours by remember(s) { mutableStateOf(s.dailyAvailableHours.toFloat()) }
    var sleepSchedule by remember(s) { mutableStateOf(s.sleepSchedule) }
    var breakPrefs by remember(s) { mutableStateOf(s.breakPreferences) }
    var responsibilities by remember(s) { mutableStateOf(s.recurringResponsibilities) }
    var windows by remember(s) { mutableStateOf(s.preferredStudyWindows.toSet()) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Edit Academic Identity & Schedule") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NovaCard {
                    Text("Academic Identity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = institution,
                        onValueChange = { institution = it },
                        label = { Text("College / School") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = examYear,
                        onValueChange = { examYear = it.filter(Char::isDigit) },
                        label = { Text("Exam Year (e.g., 2027)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Education Board", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubjectPresets.bangladeshBoards.forEach { b ->
                            FilterChip(selected = board == b, onClick = { board = b }, label = { Text(b) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = mainTarget,
                        onValueChange = { mainTarget = it },
                        label = { Text("Primary HSC Target") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = universityTarget,
                        onValueChange = { universityTarget = it },
                        label = { Text("University Admission Goal") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = targetExamDate,
                        onValueChange = { targetExamDate = it },
                        label = { Text("Target Exam Month (YYYY-MM)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                NovaCard {
                    Text("Daily Schedule & Constraints", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = collegeHours,
                        onValueChange = { collegeHours = it },
                        label = { Text("College Hours") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = onlineHours,
                        onValueChange = { onlineHours = it },
                        label = { Text("Online / Coaching Hours") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Daily Self-Study Capacity: ${(dailyHours * 10).roundToInt() / 10.0} hrs", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = dailyHours,
                        onValueChange = { dailyHours = it },
                        valueRange = 1f..14f
                    )
                    val windowOptions = listOf("Early Morning", "Morning", "Afternoon", "Evening", "Night", "Late Night")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        windowOptions.forEach { w ->
                            FilterChip(
                                selected = w in windows,
                                onClick = { windows = if (w in windows) windows - w else windows + w },
                                label = { Text(w) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = sleepSchedule,
                        onValueChange = { sleepSchedule = it },
                        label = { Text("Sleep Schedule") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = breakPrefs,
                        onValueChange = { breakPrefs = it },
                        label = { Text("Break Preferences") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = responsibilities,
                        onValueChange = { responsibilities = it },
                        label = { Text("Personal / Religious / Family Commitments") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                NovaTactileButton(
                    text = "Save Identity & Schedule",
                    onClick = {
                        viewModel.saveIdentityAndSchedule(
                            profile = p.copy(
                                displayName = displayName.trim(),
                                educationBoard = board,
                                institution = institution.trim(),
                                examYear = examYear.toIntOrNull() ?: 2027,
                                mainTarget = mainTarget.trim(),
                                universityTarget = universityTarget.trim(),
                                targetExamDate = targetExamDate.trim()
                            ),
                            schedule = s.copy(
                                collegeHours = collegeHours.trim(),
                                onlineClassHours = onlineHours.trim(),
                                dailyAvailableHours = ((dailyHours * 10).roundToInt() / 10.0),
                                preferredStudyWindows = windows.toList(),
                                sleepSchedule = sleepSchedule.trim(),
                                breakPreferences = breakPrefs.trim(),
                                recurringResponsibilities = responsibilities.trim()
                            ),
                            onSuccess = onBack
                        )
                    }
                )
            }
        }
    }
}
