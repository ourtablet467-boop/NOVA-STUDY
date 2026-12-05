package com.example.feature.roadmap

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaTactileButton
import com.example.core.navigation.NovaTopLevelDestination
import com.example.domain.model.FutureModuleContracts
import com.example.domain.model.NovaExpression
import com.example.feature.nova.NovaContextualBanner

@Composable
fun UpcomingFeatureScreen(
    destination: NovaTopLevelDestination,
    reducedMotion: Boolean = false,
    onOpenHome: () -> Unit,
    onOpenKnowMe: () -> Unit
) {
    val novaColors = LocalNovaColors.current

    val spec = when (destination) {
        NovaTopLevelDestination.PLANNER -> RoadmapModuleSpec(
            partTag = "Scheduled for Part 2 • In Development",
            title = "Weekly Planner & Sat–Fri Pathway",
            novaExpression = NovaExpression.THINKING,
            novaHeadline = "Three honest ways to plan—no fake schedules yet.",
            novaMessage = "Part 2 connects directly to your Know Me profile and HSC syllabus so every weekly plan checks realism against your real targets.",
            capabilities = listOf(
                CapabilityRow(Icons.Rounded.CameraAlt, "1. Take Photo (CameraX OCR)", "Scan handwritten diaries, notebooks, or whiteboards into editable plan rows."),
                CapabilityRow(Icons.Rounded.FileUpload, "2. Upload from Gallery / PDF", "Import existing screenshots, saved photos, or study PDFs through the same confirmation pipeline."),
                CapabilityRow(Icons.Rounded.EditNote, "3. Write Plan (Keep-Style Notes)", "Fast, distraction-free notes and checklists you can convert directly into weekly tasks."),
                CapabilityRow(Icons.Rounded.CalendarMonth, "4. Saturday–Friday Pathway", "Track daily completion nodes through Thursday with Friday revision & exam milestones.")
            ),
            contractSummary = "Reserved Firestore collections: ${FutureModuleContracts.COLLECTION_WEEKLY_PLANS}, ${FutureModuleContracts.COLLECTION_DAILY_ACTIVITIES}",
            testTag = "planner_roadmap_screen"
        )
        NovaTopLevelDestination.FOCUS -> RoadmapModuleSpec(
            partTag = "Scheduled for Part 3 • In Development",
            title = "Focus Engine & Distraction Shield",
            novaExpression = NovaExpression.STUDYING,
            novaHeadline = "Verified deep study—not idle timer padding.",
            novaMessage = "Part 3 combines foreground session timers, strict distraction shielding, and cross-device Windows/Chrome activity verification.",
            capabilities = listOf(
                CapabilityRow(Icons.Rounded.CenterFocusStrong, "Persistent Study Timer", "Subject-linked timer, break logs, emergency 2-min bypass logging, and recovery challenges."),
                CapabilityRow(Icons.Rounded.Shield, "Android Focus Shield", "Optional Usage Access & overlay discipline alerts when distraction apps open mid-session."),
                CapabilityRow(Icons.Rounded.Lock, "Cross-Device Verification", "Ingests verified study vs. distraction telemetry from Windows PC & Chrome MV3 companions.")
            ),
            contractSummary = "Reserved Firestore collections: ${FutureModuleContracts.COLLECTION_FOCUS_SESSIONS}, ${FutureModuleContracts.COLLECTION_ACTIVITY_EVENTS}",
            testTag = "focus_roadmap_screen"
        )
        NovaTopLevelDestination.BATTLE -> RoadmapModuleSpec(
            partTag = "Scheduled for Part 4 • In Development",
            title = "YPT-Inspired Study Battle & Groups",
            novaExpression = NovaExpression.SUSPICIOUS,
            novaHeadline = "No fake online friends—real groups & AI rivals arrive in Part 4.",
            novaMessage = "Battle will track live study status, subject-wise study time comparisons, study groups, and weekly Friday exam readiness.",
            capabilities = listOf(
                CapabilityRow(Icons.Rounded.EmojiEvents, "Live Status & Study Groups", "See Studying / On Break / Paused states across HSC Science and subject-specific groups."),
                CapabilityRow(Icons.Rounded.Construction, "Explicitly Labeled AI Rivals", "Personal competitive sparring rivals clearly labeled as AI simulation—never disguised as fake humans.")
            ),
            contractSummary = "Reserved Firestore collections: ${FutureModuleContracts.COLLECTION_STUDY_GROUPS}, ${FutureModuleContracts.COLLECTION_BATTLE_PROFILES}",
            testTag = "battle_roadmap_screen"
        )
        NovaTopLevelDestination.LEADERBOARD -> RoadmapModuleSpec(
            partTag = "Scheduled for Part 4 • Direct Bottom Bar Tab",
            title = "Competitive Tiers & Verified Rankings",
            novaExpression = NovaExpression.MOTIVATING,
            novaHeadline = "Zero fabricated rankings—your rank begins when focus tracking launches.",
            novaMessage = "Tier progression: ${FutureModuleContracts.CompetitiveTier.entries.joinToString(" → ") { it.displayName }}.",
            capabilities = listOf(
                CapabilityRow(Icons.Rounded.Leaderboard, "Daily, Weekly & Subject Ranks", "Compares verified study duration and consistency across Iron through Infinity tiers."),
                CapabilityRow(Icons.Rounded.Shield, "Anti-Cheating Verification", "Unverified idle time and distraction spikes will be flagged and excluded from ranked scores.")
            ),
            contractSummary = "Reserved Firestore collection: ${FutureModuleContracts.COLLECTION_LEADERBOARDS}",
            testTag = "leaderboard_roadmap_screen"
        )
        else -> RoadmapModuleSpec(
            partTag = "Part 1 Foundation",
            title = "NOVA Ecosystem",
            novaExpression = NovaExpression.IDLE,
            novaHeadline = "Foundation Active",
            novaMessage = "Navigate to Home or Profile to manage your academic vault.",
            capabilities = emptyList(),
            contractSummary = "",
            testTag = "roadmap_fallback_screen"
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(spec.testTag),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = novaColors.cyanSubtle
                ) {
                    Text(
                        text = spec.partTag,
                        style = MaterialTheme.typography.labelMedium,
                        color = novaColors.cyan,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = spec.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                NovaContextualBanner(
                    expression = spec.novaExpression,
                    headline = spec.novaHeadline,
                    message = spec.novaMessage,
                    reducedMotion = reducedMotion
                )
            }
        }

        item {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                spec.capabilities.forEach { cap ->
                    NovaCard {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = cap.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cap.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(2.dp))
                                Text(cap.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                NovaCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                    Text(
                        text = "Architecture Readiness",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = spec.contractSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NovaTactileButton(
                            text = "Prepare Know Me Vault",
                            onClick = onOpenKnowMe,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private data class CapabilityRow(
    val icon: ImageVector,
    val title: String,
    val description: String
)

private data class RoadmapModuleSpec(
    val partTag: String,
    val title: String,
    val novaExpression: NovaExpression,
    val novaHeadline: String,
    val novaMessage: String,
    val capabilities: List<CapabilityRow>,
    val contractSummary: String,
    val testTag: String
)
