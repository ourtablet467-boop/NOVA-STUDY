package com.example.feature.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.common.UiState
import com.example.core.design.HonestEmptyState
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.core.design.SyncStatusBadge
import com.example.domain.model.AcademicRecord
import com.example.domain.model.AcademicRecordSourceType
import com.example.domain.model.ResultSheetCandidate
import com.example.domain.validation.DomainValidators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcademicRecordsScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by viewModel.uiData.collectAsStateWithLifecycle()
    val extractState by viewModel.extractionState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val novaColors = LocalNovaColors.current

    var showEditor by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<AcademicRecord?>(null) }
    var imageReadError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            imageReadError = null
            scope.launch {
                val bitmap = decodeScaledBitmap(context, uri)
                if (bitmap != null) {
                    viewModel.extractResultSheet(bitmap)
                } else {
                    imageReadError = "Could not decode the selected image. Try another photo."
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("academic_records_screen")
    ) {
        TopAppBar(
            title = { Text("Academic Records") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        editingRecord = null
                        showEditor = true
                    },
                    modifier = Modifier.testTag("add_record_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Manual")
                }
            }
        )

        if (statusMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Photo Picker AI Import Banner
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        Text(
                            text = "Import Result Sheet Photo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Pick a clear photo or screenshot of your mark sheet via Android Photo Picker (zero storage permission required). NOVA extracts rows into an editable preview for your confirmation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        NovaTactileButton(
                            text = "Pick Result Sheet Photo",
                            leadingIcon = Icons.Rounded.PhotoLibrary,
                            enabled = extractState !is UiState.Loading && !isBusy,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            testTag = "pick_result_sheet_button"
                        )
                        if (imageReadError != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(imageReadError!!, style = MaterialTheme.typography.bodySmall, color = novaColors.danger)
                        }
                    }
                }
            }

            // Extraction Preview Pipeline
            when (val ext = extractState) {
                UiState.Idle -> Unit
                UiState.Loading -> {
                    item {
                        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                            NovaCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text("NOVA is reading your mark sheet...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                            NovaCard(containerColor = novaColors.dangerSubtle) {
                                Text(ext.message, style = MaterialTheme.typography.bodySmall, color = novaColors.danger)
                                Spacer(Modifier.height(6.dp))
                                TextButton(onClick = { viewModel.clearExtraction() }) { Text("Dismiss") }
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    item {
                        Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                            ExtractionReviewSection(
                                candidates = ext.data,
                                isBusy = isBusy,
                                onUpdate = { idx, cand -> viewModel.updateCandidate(idx, cand) },
                                onRemove = { idx -> viewModel.removeCandidate(idx) },
                                onConfirmAll = { viewModel.confirmAndSaveCandidates() },
                                onDiscard = { viewModel.clearExtraction() }
                            )
                        }
                    }
                }
            }

            // Real Academic Records List
            if (data.records.isEmpty()) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        HonestEmptyState(
                            icon = Icons.Rounded.Assignment,
                            title = "No Examination Records Logged",
                            description = "Log your real class test, half-yearly, or 1st-year marks manually or import a result sheet photo above.",
                            actionLabel = "Add Exam Result",
                            onAction = {
                                editingRecord = null
                                showEditor = true
                            }
                        )
                    }
                }
            } else {
                items(data.records, key = { it.id }) { record ->
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(record.subjectName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${record.examName} • ${record.examDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${record.marksObtained} / ${record.maxMarks}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", record.percentage) +
                                            if (record.grade.isNotBlank()) " (${record.grade})" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (record.mistakes.isNotBlank() || record.topicFeedback.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = listOfNotNull(
                                        record.topicFeedback.takeIf { it.isNotBlank() }?.let { "Topics: $it" },
                                        record.mistakes.takeIf { it.isNotBlank() }?.let { "Mistakes: $it" }
                                    ).joinToString(" | "),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    SyncStatusBadge(status = record.syncStatus)
                                    Text(
                                        text = record.sourceType.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(onClick = {
                                        editingRecord = record
                                        showEditor = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit record")
                                    }
                                    IconButton(onClick = { viewModel.deleteAcademicRecord(record.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete record")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        RecordEditorDialog(
            initial = editingRecord,
            onDismiss = { showEditor = false },
            onSave = { rec -> viewModel.saveAcademicRecord(rec) { showEditor = false } }
        )
    }
}

@Composable
private fun ExtractionReviewSection(
    candidates: List<ResultSheetCandidate>,
    isBusy: Boolean,
    onUpdate: (Int, ResultSheetCandidate) -> Unit,
    onRemove: (Int) -> Unit,
    onConfirmAll: () -> Unit,
    onDiscard: () -> Unit
) {
    val novaColors = LocalNovaColors.current
    NovaCard(borderColor = MaterialTheme.colorScheme.primary) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Review & Confirm Extracted Rows (${candidates.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onDiscard) {
                Icon(Icons.Rounded.Close, contentDescription = "Discard extraction")
            }
        }
        Text(
            text = "Verify every digit before saving. Nothing is saved to your vault until you tap Confirm & Save.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        candidates.forEachIndexed { idx, candidate ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Row ${idx + 1}", style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { onRemove(idx) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove row")
                        }
                    }
                    if (candidate.uncertaintyNote.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = novaColors.warning, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Uncertain: ${candidate.uncertaintyNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = novaColors.warning
                            )
                        }
                    }
                    OutlinedTextField(
                        value = candidate.subjectName,
                        onValueChange = { onUpdate(idx, candidate.copy(subjectName = it)) },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = candidate.examName,
                            onValueChange = { onUpdate(idx, candidate.copy(examName = it)) },
                            label = { Text("Exam") },
                            singleLine = true,
                            modifier = Modifier.weight(1.3f)
                        )
                        OutlinedTextField(
                            value = candidate.examDate,
                            onValueChange = { onUpdate(idx, candidate.copy(examDate = it)) },
                            label = { Text("Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = candidate.marksObtained.toString(),
                            onValueChange = { raw ->
                                raw.toDoubleOrNull()?.let { onUpdate(idx, candidate.copy(marksObtained = it)) }
                            },
                            label = { Text("Obtained") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = candidate.maxMarks.toString(),
                            onValueChange = { raw ->
                                raw.toDoubleOrNull()?.let { onUpdate(idx, candidate.copy(maxMarks = it)) }
                            },
                            label = { Text("Max") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = candidate.grade,
                            onValueChange = { onUpdate(idx, candidate.copy(grade = it)) },
                            label = { Text("Grade") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(1f)) {
                Text("Discard")
            }
            Button(
                onClick = onConfirmAll,
                enabled = !isBusy,
                modifier = Modifier.weight(1.5f).testTag("confirm_extracted_records_button")
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Confirm & Save")
            }
        }
    }
}

@Composable
private fun RecordEditorDialog(
    initial: AcademicRecord?,
    onDismiss: () -> Unit,
    onSave: (AcademicRecord) -> Unit
) {
    var examName by remember(initial) { mutableStateOf(initial?.examName ?: "") }
    var examDate by remember(initial) { mutableStateOf(initial?.examDate ?: "2026-08") }
    var subjectName by remember(initial) { mutableStateOf(initial?.subjectName ?: "") }
    var obtainedText by remember(initial) { mutableStateOf(initial?.marksObtained?.toString() ?: "") }
    var maxMarksText by remember(initial) { mutableStateOf(initial?.maxMarks?.toString() ?: "100") }
    var grade by remember(initial) { mutableStateOf(initial?.grade ?: "") }
    var topicFeedback by remember(initial) { mutableStateOf(initial?.topicFeedback ?: "") }
    var mistakes by remember(initial) { mutableStateOf(initial?.mistakes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Log Exam Result" else "Edit Exam Result") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = subjectName,
                    onValueChange = { subjectName = it; validationError = null },
                    label = { Text("Subject Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("record_subject_input")
                )
                OutlinedTextField(
                    value = examName,
                    onValueChange = { examName = it; validationError = null },
                    label = { Text("Exam Title * (e.g., 1st Year Final)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("record_exam_input")
                )
                OutlinedTextField(
                    value = examDate,
                    onValueChange = { examDate = it; validationError = null },
                    label = { Text("Date * (YYYY-MM or YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = obtainedText,
                        onValueChange = { obtainedText = it; validationError = null },
                        label = { Text("Marks *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("record_marks_input")
                    )
                    OutlinedTextField(
                        value = maxMarksText,
                        onValueChange = { maxMarksText = it; validationError = null },
                        label = { Text("Max Marks *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("record_max_marks_input")
                    )
                    OutlinedTextField(
                        value = grade,
                        onValueChange = { grade = it },
                        label = { Text("Grade") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = topicFeedback,
                    onValueChange = { topicFeedback = it },
                    label = { Text("Topic Strengths / Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mistakes,
                    onValueChange = { mistakes = it },
                    label = { Text("Repeated Mistakes / Gaps") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("record_validation_error")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val obtained = obtainedText.trim().toDoubleOrNull()
                    val maxMarks = maxMarksText.trim().toDoubleOrNull()
                    if (obtained == null || maxMarks == null) {
                        validationError = "Enter valid numeric marks."
                        return@TextButton
                    }
                    val candidate = AcademicRecord(
                        id = initial?.id ?: "",
                        userId = initial?.userId ?: "",
                        examName = examName.trim(),
                        examDate = examDate.trim(),
                        subjectName = subjectName.trim(),
                        marksObtained = obtained,
                        maxMarks = maxMarks,
                        grade = grade.trim(),
                        topicFeedback = topicFeedback.trim(),
                        mistakes = mistakes.trim(),
                        notes = initial?.notes ?: "",
                        sourceType = initial?.sourceType ?: AcademicRecordSourceType.USER_PROVIDED,
                        confirmedByUser = true,
                        createdAtMillis = initial?.createdAtMillis ?: 0L
                    )
                    val validation = DomainValidators.validateAcademicRecord(candidate)
                    if (!validation.isValid) {
                        validationError = validation.errorMessage
                    } else {
                        onSave(candidate)
                    }
                },
                modifier = Modifier.testTag("save_record_confirm_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private suspend fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > 1600) {
                    val scale = 1600f / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    } catch (_: Exception) {
        null
    }
}
