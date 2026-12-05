package com.example.feature.profile

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.data.remote.AuthManager
import com.example.domain.model.AccountabilityMode
import com.example.domain.model.CommunicationStyle
import com.example.domain.model.LanguageOption
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsPrivacyScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    onBeforeSignOutExtra: () -> Unit = {},
    onDeleteAllExtra: suspend () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val data by viewModel.uiData.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val prefs = data.preferences ?: UserPreferences(userId = "")
    val novaColors = LocalNovaColors.current

    var showDeleteStepOne by remember { mutableStateOf(false) }
    var showDeleteStepTwo by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.exportJson()
                val written = writeTextToUri(context, uri, json)
                exportMessage = if (written) {
                    "Academic data exported to JSON."
                } else {
                    "Could not write export file."
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_privacy_screen")
    ) {
        TopAppBar(
            title = { Text("Settings & Privacy") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val notice = exportMessage ?: statusMessage
            if (notice != null) {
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
                            Text(notice, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                exportMessage = null
                                viewModel.clearStatusMessage()
                            }) { Text("OK") }
                        }
                    }
                }
            }

            // Language & Theme
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        Text("Language & Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Language (ভাষা)", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LanguageOption.entries.forEach { lang ->
                                FilterChip(
                                    selected = prefs.preferredLanguage == lang,
                                    onClick = { viewModel.updatePreferences(prefs.copy(preferredLanguage = lang)) },
                                    label = { Text(lang.displayLabel) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Theme Mode", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.themeMode == mode,
                                    onClick = { viewModel.updatePreferences(prefs.copy(themeMode = mode)) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }

            // NOVA Accountability & Motion
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        Text("NOVA Behaviour & Motion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Accountability Intensity", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AccountabilityMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.accountabilityMode == mode,
                                    onClick = { viewModel.updatePreferences(prefs.copy(accountabilityMode = mode)) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Communication Style", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CommunicationStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = prefs.communicationStyle == style,
                                    onClick = { viewModel.updatePreferences(prefs.copy(communicationStyle = style)) },
                                    label = { Text(style.label) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        SettingSwitchRow(
                            title = "Reduced Motion Mode",
                            subtitle = "Minimizes spring bounces and continuous floating loops on NOVA scenes.",
                            checked = prefs.novaReducedMotion,
                            onCheckedChange = { viewModel.updatePreferences(prefs.copy(novaReducedMotion = it)) }
                        )
                        SettingSwitchRow(
                            title = "Interactive Tap Reactions",
                            subtitle = "Tap NOVA avatar on Home and full-screen scenes to trigger reactions.",
                            checked = prefs.novaInteractionEnabled,
                            onCheckedChange = { viewModel.updatePreferences(prefs.copy(novaInteractionEnabled = it)) }
                        )
                        SettingSwitchRow(
                            title = "NOVA Sound Feedback",
                            subtitle = "Off by default for quiet study environments.",
                            checked = prefs.novaSoundEnabled,
                            onCheckedChange = { viewModel.updatePreferences(prefs.copy(novaSoundEnabled = it)) }
                        )
                        SettingSwitchRow(
                            title = "Exam & Weekly Report Reminders",
                            subtitle = "Quiet hours: ${prefs.reminderQuietHours.ifBlank { "11:30 PM - 5:30 AM" }}",
                            checked = prefs.examRemindersEnabled && prefs.weeklyReportRemindersEnabled,
                            onCheckedChange = {
                                viewModel.updatePreferences(
                                    prefs.copy(examRemindersEnabled = it, weeklyReportRemindersEnabled = it)
                                )
                            }
                        )
                    }
                }
            }

            // Data Ownership, Sync & Permissions Transparency
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    NovaCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Data Ownership & Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Profile and Exam Sheet uploads use Android's zero-permission Photo Picker & document picker. Camera permission is requested only when you tap Take Photo in Planner. Focus Shield Usage Access (Part 3) remains inactive until enabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.retryCloudSync() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sync (${data.syncSummary.pendingCount + data.syncSummary.failedCount})")
                            }
                            OutlinedButton(
                                onClick = { exportLauncher.launch("nova_study_export.json") },
                                modifier = Modifier.weight(1f).testTag("export_json_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export JSON")
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showDeleteStepOne = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = novaColors.danger),
                                modifier = Modifier.weight(1f).testTag("delete_all_data_button")
                            ) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete Vault")
                            }
                            OutlinedButton(
                                onClick = {
                                    AuthManager.signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeSignOut = {
                                            viewModel.repository.stopRemoteSync()
                                            onBeforeSignOutExtra()
                                        },
                                        onSignOutComplete = onSignedOut
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteStepOne) {
        AlertDialog(
            onDismissRequest = { showDeleteStepOne = false },
            title = { Text("Delete All Academic Data?") },
            text = {
                Text("This permanently erases your academic profile, subjects, Know Me memories, and exam records from this device and Firestore.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteStepOne = false
                    showDeleteStepTwo = true
                }) { Text("Continue", color = novaColors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteStepOne = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteStepTwo) {
        AlertDialog(
            onDismissRequest = { showDeleteStepTwo = false },
            title = { Text("Final Confirmation") },
            text = { Text("Type nothing—just confirm you truly want to wipe your entire NOVA academic vault.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteStepTwo = false
                    scope.launch {
                        onDeleteAllExtra()
                        viewModel.deleteAllData { onBack() }
                    }
                }) { Text("Permanently Delete", color = novaColors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteStepTwo = false }) { Text("Keep Data") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private suspend fun writeTextToUri(context: Context, uri: android.net.Uri, text: String): Boolean =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            true
        } catch (_: Exception) {
            false
        }
    }
