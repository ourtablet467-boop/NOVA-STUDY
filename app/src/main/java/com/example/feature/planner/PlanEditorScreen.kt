package com.example.feature.planner

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.domain.model.ChecklistLine
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanEditorScreen(
    viewModel: PlannerViewModel,
    onBack: () -> Unit,
    onConvertedToReview: () -> Unit
) {
    BackHandler(onBack = onBack)

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val note by viewModel.activeNote.collectAsStateWithLifecycle()
    val saveIndicator by viewModel.noteSaveIndicator.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var newChecklistText by remember { mutableStateOf("") }
    var newChecklistMins by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("write_plan_editor_screen")
    ) {
        TopAppBar(
            title = {
                Column {
                    Text("Write Plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(saveIndicator, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(
                    onClick = { viewModel.updateActiveNoteDraft(note.copy(isPinned = !note.isPinned), immediateSync = true) }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pin Note",
                        tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.openNewNote() }) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = "New Note")
                }
                IconButton(
                    onClick = { viewModel.updateActiveNoteDraft(note, immediateSync = true) },
                    modifier = Modifier.testTag("write_plan_save_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save Note")
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("write_plan_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (statusMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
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

            // Saved notes switcher strip
            if (state.notes.isNotEmpty()) {
                item {
                    LazyRow(
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.notes.take(8), key = { it.id }) { existing ->
                            FilterChip(
                                selected = existing.id == note.id,
                                onClick = { viewModel.openExistingNote(existing) },
                                label = { Text(existing.title.ifBlank { "Untitled" }.take(20)) }
                            )
                        }
                    }
                }
            }

            // Immediate Keep-style canvas
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        OutlinedTextField(
                            value = note.title,
                            onValueChange = { viewModel.updateActiveNoteDraft(note.copy(title = it)) },
                            label = { Text("Plan Title (e.g., Week 1 Chemistry & Math)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("write_plan_title_input")
                        )

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = note.isChecklistMode,
                                onClick = {
                                    viewModel.updateActiveNoteDraft(note.copy(isChecklistMode = !note.isChecklistMode))
                                },
                                leadingIcon = { Icon(Icons.Rounded.CheckBox, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(if (note.isChecklistMode) "Checklist Mode ON" else "Enable Checklist") },
                                modifier = Modifier.testTag("write_plan_checklist_toggle")
                            )
                            Text(
                                text = "Free-form notes never require AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = note.bodyText,
                            onValueChange = { viewModel.updateActiveNoteDraft(note.copy(bodyText = it)) },
                            label = { Text("Write tasks, chapters, Saturday–Friday notes freely...") },
                            minLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("write_plan_body_input")
                        )

                        if (note.isChecklistMode || note.checklistItems.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text("Checklist Items", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))

                            note.checklistItems.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = item.checked,
                                        onCheckedChange = { checked ->
                                            val updated = note.checklistItems.map {
                                                if (it.id == item.id) it.copy(checked = checked) else it
                                            }
                                            viewModel.updateActiveNoteDraft(note.copy(checklistItems = updated))
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            textDecoration = if (item.checked) TextDecoration.LineThrough else null
                                        )
                                        item.estimatedMinutes?.let { mins ->
                                            Text(
                                                text = "$mins min",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    IconButton(onClick = {
                                        viewModel.updateActiveNoteDraft(
                                            note.copy(checklistItems = note.checklistItems.filterNot { it.id == item.id })
                                        )
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove Item")
                                    }
                                }
                            }

                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = newChecklistText,
                                    onValueChange = { newChecklistText = it },
                                    label = { Text("Checklist task") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("write_plan_checklist_item_input")
                                )
                                OutlinedTextField(
                                    value = newChecklistMins,
                                    onValueChange = { newChecklistMins = it.filter(Char::isDigit).take(3) },
                                    label = { Text("Min") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.width(76.dp)
                                )
                                Button(
                                    onClick = {
                                        if (newChecklistText.isNotBlank()) {
                                            val newLine = ChecklistLine(
                                                id = "chk_${UUID.randomUUID().toString().take(8)}",
                                                text = newChecklistText.trim(),
                                                estimatedMinutes = newChecklistMins.toIntOrNull()?.takeIf { it > 0 }
                                            )
                                            viewModel.updateActiveNoteDraft(
                                                note.copy(
                                                    isChecklistMode = true,
                                                    checklistItems = note.checklistItems + newLine
                                                )
                                            )
                                            newChecklistText = ""
                                            newChecklistMins = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("write_plan_add_checklist_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add Checklist Item")
                                }
                            }
                        }
                    }
                }
            }

            // Explicit non-destructive conversion trigger
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
                        Text(
                            text = "Ready to Structure Your Week?",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Converting creates an editable Saturday–Friday draft for review while keeping this note intact.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        if (isBusy) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Structuring your note into activities...", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            NovaTactileButton(
                                text = "CONVERT TO WEEKLY PLAN",
                                leadingIcon = Icons.Rounded.AutoAwesome,
                                onClick = { viewModel.convertActiveNoteToWeeklyPlan(onConvertedToReview) },
                                testTag = "convert_note_to_plan_button"
                            )
                        }
                        if (note.convertedPlanId != null) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = onBack,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Original note preserved • Back to Planner")
                            }
                        }
                    }
                }
            }
        }
    }
}
