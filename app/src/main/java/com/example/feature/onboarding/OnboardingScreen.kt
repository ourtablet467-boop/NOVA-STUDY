package com.example.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.domain.model.AccountabilityMode
import com.example.domain.model.CommunicationStyle
import com.example.domain.model.LanguageOption
import com.example.domain.model.NovaExpression
import com.example.domain.model.NovaScenePayload
import com.example.domain.model.NovaSceneType
import com.example.domain.model.SubjectPresets
import com.example.feature.nova.NovaContextualBanner
import com.example.feature.nova.NovaFullScreenScene
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onCompleted: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler(enabled = state.currentStep > 0) {
        viewModel.previousStep()
    }

    // Step 0 uses Level C Full-Screen NOVA Welcome Scene
    if (state.currentStep == 0) {
        NovaFullScreenScene(
            payload = NovaScenePayload(
                sceneType = NovaSceneType.WELCOME,
                expression = NovaExpression.WELCOME_BACK,
                headline = "Let's build your HSC 2027 battle plan.",
                message = "I'm NOVA. Tell me your real college schedule, subjects, and targets—so I can hold you accountable without guesswork.",
                actionLabel = "Start Academic Setup",
                metricTag = "Step 1 of 6 • Welcome",
                canDismiss = false
            ),
            reducedMotion = state.novaReducedMotion,
            onPrimaryAction = { viewModel.nextStep() },
            onDismiss = { viewModel.nextStep() }
        )
        return
    }

    val stepTitles = listOf(
        "Welcome",
        "Academic Identity",
        "Academic Ambitions",
        "Real Schedule",
        "Accountability & Style",
        "Confirm Your Vault"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
        ) {
            // Step header + progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { viewModel.previousStep() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Previous step"
                        )
                    }
                    Column {
                        Text(
                            text = "Step ${state.currentStep + 1} of 6",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stepTitles[state.currentStep],
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                }
                if (state.currentStep in 2..4) {
                    TextButton(onClick = { viewModel.nextStep() }) {
                        Text("Skip Optional")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (state.currentStep + 1) / 6f },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (state.currentStep) {
                    1 -> IdentityStep(state, viewModel)
                    2 -> GoalsStep(state, viewModel)
                    3 -> ScheduleStep(state, viewModel)
                    4 -> PreferencesStep(state, viewModel)
                    5 -> ConfirmationStep(state, viewModel)
                }

                if (state.errorMessage != null) {
                    Text(
                        text = state.errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalNovaColors.current.danger
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(10.dp))
            if (state.currentStep < 5) {
                NovaTactileButton(
                    text = "Continue",
                    onClick = { viewModel.nextStep() },
                    testTag = "onboarding_next_button"
                )
            } else {
                NovaTactileButton(
                    text = if (state.isSaving) "Saving Academic Vault..." else "Confirm & Enter NOVA",
                    enabled = !state.isSaving,
                    onClick = { viewModel.completeOnboarding(onCompleted) },
                    testTag = "onboarding_finish_button"
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdentityStep(state: OnboardingUiState, viewModel: OnboardingViewModel) {
    NovaContextualBanner(
        expression = NovaExpression.THINKING,
        headline = "HSC 2027 defaults loaded—verify everything.",
        message = "I pre-filled Bangladesh HSC Science defaults. Fix anything that doesn't match your real board or subjects.",
        reducedMotion = state.novaReducedMotion
    )

    NovaCard {
        OutlinedTextField(
            value = state.displayName,
            onValueChange = { viewModel.updateIdentity(displayName = it) },
            label = { Text("Your Name / Nickname *") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_name_input")
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.academicLevel,
                onValueChange = { viewModel.updateIdentity(level = it) },
                label = { Text("Level") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = state.academicGroup,
                onValueChange = { viewModel.updateIdentity(group = it) },
                label = { Text("Group") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = state.examYear.toString(),
                onValueChange = { raw ->
                    raw.toIntOrNull()?.let { viewModel.updateIdentity(examYear = it) }
                },
                label = { Text("Year") },
                singleLine = true,
                modifier = Modifier.weight(0.8f)
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.institution,
            onValueChange = { viewModel.updateIdentity(institution = it) },
            label = { Text("College / School (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Text("Education Board", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SubjectPresets.bangladeshBoards.forEach { board ->
                FilterChip(
                    selected = state.educationBoard == board,
                    onClick = { viewModel.updateIdentity(board = board) },
                    label = { Text(board) }
                )
            }
        }
    }

    NovaCard {
        Text("Subjects (${state.selectedPresetIds.size + state.customSubjects.size} selected)", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SubjectPresets.hscScienceBangladesh.forEach { preset ->
                val selected = preset.idSuffix in state.selectedPresetIds
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.togglePresetSubject(preset.idSuffix) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else null,
                    label = { Text(preset.name) }
                )
            }
            state.customSubjects.forEach { custom ->
                FilterChip(selected = true, onClick = {}, label = { Text(custom) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.customSubjectName,
                onValueChange = { viewModel.updateCustomSubjectInput(it) },
                label = { Text("Add another subject") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { viewModel.addCustomSubject() }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add subject")
            }
        }
    }
}

@Composable
private fun GoalsStep(state: OnboardingUiState, viewModel: OnboardingViewModel) {
    NovaContextualBanner(
        expression = NovaExpression.SUSPICIOUS,
        headline = "Big targets need matching daily output.",
        message = "State your real HSC and admission ambitions so I can tell you honestly when a weekly plan is too weak.",
        reducedMotion = state.novaReducedMotion
    )
    NovaCard {
        OutlinedTextField(
            value = state.mainTarget,
            onValueChange = { viewModel.updateGoals(mainTarget = it) },
            label = { Text("Main HSC 2027 Target") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.universityTarget,
            onValueChange = { viewModel.updateGoals(universityTarget = it) },
            label = { Text("University Admission Goal (e.g., BUET / DU / Medical)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.targetExamDate,
            onValueChange = { viewModel.updateGoals(targetExamDate = it) },
            label = { Text("Target Exam Month (e.g., 2027-04)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleStep(state: OnboardingUiState, viewModel: OnboardingViewModel) {
    NovaContextualBanner(
        expression = NovaExpression.STUDYING,
        headline = "College days ≠ holidays.",
        message = "Tell me your real classes and responsibilities so I never evaluate a college day and an off day unfairly.",
        reducedMotion = state.novaReducedMotion
    )
    NovaCard {
        OutlinedTextField(
            value = state.collegeHours,
            onValueChange = { viewModel.updateSchedule(collegeHours = it) },
            label = { Text("College / School Hours") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.onlineClassHours,
            onValueChange = { viewModel.updateSchedule(onlineClassHours = it) },
            label = { Text("Coaching / Online Class Hours (Optional)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Realistic Daily Self-Study Target: ${((state.dailyAvailableHours * 10).roundToInt() / 10.0)} hrs",
            style = MaterialTheme.typography.titleSmall
        )
        Slider(
            value = state.dailyAvailableHours.toFloat(),
            onValueChange = { viewModel.updateSchedule(dailyAvailableHours = it.toDouble()) },
            valueRange = 1f..12f,
            steps = 21
        )
        Spacer(Modifier.height(8.dp))
        Text("Preferred Study Windows", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        val windows = listOf("Early Morning", "Morning", "Afternoon", "Evening", "Night", "Late Night")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            windows.forEach { window ->
                FilterChip(
                    selected = window in state.preferredWindows,
                    onClick = { viewModel.toggleStudyWindow(window) },
                    label = { Text(window) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.sleepSchedule,
            onValueChange = { viewModel.updateSchedule(sleepSchedule = it) },
            label = { Text("Sleep & Recovery Window") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.recurringResponsibilities,
            onValueChange = { viewModel.updateSchedule(recurringResponsibilities = it) },
            label = { Text("Personal / Religious / Family Commitments (Optional)") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreferencesStep(state: OnboardingUiState, viewModel: OnboardingViewModel) {
    NovaContextualBanner(
        expression = NovaExpression.SARCASTIC,
        headline = "How hard should I push you?",
        message = "Pick your accountability mode. Even in Very Strict mode, I never recommend skipping sleep or meals.",
        reducedMotion = state.novaReducedMotion
    )
    NovaCard {
        Text("Language Preference (ভাষা)", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LanguageOption.entries.forEach { lang ->
                FilterChip(
                    selected = state.preferredLanguage == lang,
                    onClick = { viewModel.updatePreferences(language = lang) },
                    label = { Text(lang.displayLabel) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Accountability Intensity", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        AccountabilityMode.entries.forEach { mode ->
            FilterChip(
                selected = state.accountabilityMode == mode,
                onClick = { viewModel.updatePreferences(accountability = mode) },
                label = { Text("${mode.label} — ${mode.description}") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))
        Text("Communication Style", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CommunicationStyle.entries.forEach { style ->
                FilterChip(
                    selected = state.communicationStyle == style,
                    onClick = { viewModel.updatePreferences(style = style) },
                    label = { Text(style.label) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Reduced Motion Animations", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = state.novaReducedMotion,
                onCheckedChange = { viewModel.updatePreferences(reducedMotion = it) }
            )
        }
    }
}

@Composable
private fun ConfirmationStep(state: OnboardingUiState, viewModel: OnboardingViewModel) {
    NovaContextualBanner(
        expression = NovaExpression.PROUD,
        headline = "Review before locking in.",
        message = "Everything saved here becomes confirmed User-Provided memory in your Know Me vault.",
        reducedMotion = state.novaReducedMotion
    )
    NovaCard {
        SummaryRow("Student", state.displayName.ifBlank { "HSC Student" }) { viewModel.jumpToStep(1) }
        SummaryRow("Curriculum", "${state.academicLevel} ${state.academicGroup} (${state.educationBoard} • ${state.examYear})") { viewModel.jumpToStep(1) }
        SummaryRow("Subjects", "${state.selectedPresetIds.size + state.customSubjects.size} active subjects") { viewModel.jumpToStep(1) }
        SummaryRow("Primary Goal", state.mainTarget.ifBlank { "Not set" }) { viewModel.jumpToStep(2) }
        SummaryRow("Self-Study", "${((state.dailyAvailableHours * 10).roundToInt() / 10.0)} hrs/day (${state.preferredWindows.joinToString(", ")})") { viewModel.jumpToStep(3) }
        SummaryRow("Accountability", "${state.accountabilityMode.label} • ${state.preferredLanguage.displayLabel}") { viewModel.jumpToStep(4) }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = onEdit) {
            Text("Edit")
        }
    }
}
