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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.HonestEmptyState
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.SyncStatusBadge
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemorySourceType
import com.example.domain.model.PersonalMemory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowMeMemoryScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val data by viewModel.uiData.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val novaColors = LocalNovaColors.current

    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var onlyUnconfirmed by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<PersonalMemory?>(null) }

    val filteredMemories = remember(data.memories, selectedCategory, onlyUnconfirmed) {
        data.memories.filter { m ->
            m.active &&
                (selectedCategory == null || m.category == selectedCategory) &&
                (!onlyUnconfirmed || !m.confirmedByUser)
        }
    }

    val unconfirmedCount = data.memories.count { it.active && !it.confirmedByUser }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("know_me_screen")
    ) {
        TopAppBar(
            title = { Text("Know Me Memory Vault") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                TextButton(
                    onClick = {
                        editingMemory = null
                        showEditor = true
                    },
                    modifier = Modifier.testTag("add_memory_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Fact")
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (unconfirmedCount > 0) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard(containerColor = novaColors.warningSubtle) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = novaColors.warning)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "$unconfirmedCount unconfirmed assumption(s) require your explicit approval before NOVA relies on them.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = novaColors.warning,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null && !onlyUnconfirmed,
                                onClick = {
                                    selectedCategory = null
                                    onlyUnconfirmed = false
                                },
                                label = { Text("All (${data.memories.count { it.active }})") }
                            )
                        }
                        item {
                            FilterChip(
                                selected = onlyUnconfirmed,
                                onClick = { onlyUnconfirmed = !onlyUnconfirmed },
                                label = { Text("Pending Review ($unconfirmedCount)") }
                            )
                        }
                        items(MemoryCategory.entries) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }
            }

            if (filteredMemories.isEmpty()) {
                item {
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        HonestEmptyState(
                            icon = Icons.Rounded.Psychology,
                            title = "No Memories in This Filter",
                            description = "Add confirmed study habits, strengths, weaknesses, or schedule realities so NOVA never guesses.",
                            actionLabel = "Add Memory Fact",
                            onAction = {
                                editingMemory = null
                                showEditor = true
                            }
                        )
                    }
                }
            } else {
                items(filteredMemories, key = { it.id }) { mem ->
                    Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                        NovaCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = mem.category.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (mem.confirmedByUser) novaColors.successSubtle else novaColors.warningSubtle
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (mem.confirmedByUser) Icons.Rounded.Verified else Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = if (mem.confirmedByUser) novaColors.success else novaColors.warning,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = if (mem.confirmedByUser) "Confirmed" else "Unconfirmed",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (mem.confirmedByUser) novaColors.success else novaColors.warning
                                            )
                                        }
                                    }
                                }
                                SyncStatusBadge(status = mem.syncStatus)
                            }

                            Spacer(Modifier.height(8.dp))
                            Text(mem.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(mem.value, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Provenance: ${mem.sourceType.label}" +
                                    (mem.sourceReference?.let { " • $it" } ?: "") +
                                    (mem.confidence?.let { " • Conf ${(it * 100).toInt()}%" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!mem.confirmedByUser) {
                                    Button(
                                        onClick = { viewModel.confirmMemory(mem) },
                                        modifier = Modifier.testTag("confirm_memory_${mem.id}")
                                    ) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Confirm Fact")
                                    }
                                } else {
                                    Spacer(Modifier.width(1.dp))
                                }

                                Row {
                                    OutlinedButton(onClick = {
                                        editingMemory = mem
                                        showEditor = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete memory")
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
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = { showEditor = false },
            onSave = { memory ->
                viewModel.saveMemory(memory) { showEditor = false }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEditorDialog(
    initial: PersonalMemory?,
    onDismiss: () -> Unit,
    onSave: (PersonalMemory) -> Unit
) {
    var category by remember(initial) { mutableStateOf(initial?.category ?: MemoryCategory.ACADEMIC) }
    var title by remember(initial) { mutableStateOf(initial?.title ?: "") }
    var value by remember(initial) { mutableStateOf(initial?.value ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Know Me Fact" else "Edit Memory Fact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Short Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("memory_title_input")
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Detailed Fact *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("memory_value_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        PersonalMemory(
                            id = initial?.id ?: "",
                            userId = initial?.userId ?: "",
                            category = category,
                            title = title.trim(),
                            value = value.trim(),
                            sourceType = initial?.sourceType ?: MemorySourceType.USER_PROVIDED,
                            sourceReference = initial?.sourceReference ?: "Manual entry in Know Me",
                            confidence = initial?.confidence,
                            confirmedByUser = true,
                            active = true,
                            createdAtMillis = initial?.createdAtMillis ?: 0L
                        )
                    )
                },
                modifier = Modifier.testTag("save_memory_confirm_button")
            ) { Text("Confirm & Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
