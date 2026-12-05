package com.example.feature.nova

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCyanLight
import com.example.core.design.NovaGold
import com.example.core.design.NovaTactileButton
import com.example.core.design.NovaVioletPrimary
import com.example.domain.model.NovaExpression
import com.example.domain.model.NovaScenePayload
import com.example.domain.model.NovaSceneType

/**
 * Level C — Full-Screen Interactive NOVA Scene
 */
@Composable
fun NovaFullScreenScene(
    payload: NovaScenePayload,
    reducedMotion: Boolean,
    banglaMode: Boolean = false,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = payload.canDismiss) {
        onDismiss()
    }

    var entered by remember { mutableStateOf(false) }
    var tapIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(payload.sceneType) {
        entered = true
        tapIndex = 0
    }

    val cycleExpressions = remember(payload.sceneType) {
        when (payload.sceneType) {
            NovaSceneType.WELCOME -> listOf(
                payload.expression,
                NovaExpression.MOTIVATING,
                NovaExpression.SARCASTIC,
                NovaExpression.DANCING
            )
            NovaSceneType.ACHIEVEMENT -> listOf(
                NovaExpression.VICTORY,
                NovaExpression.CELEBRATING,
                NovaExpression.DANCING,
                NovaExpression.PROUD
            )
            NovaSceneType.DISAPPOINTMENT -> listOf(
                NovaExpression.CRYING,
                NovaExpression.DISAPPOINTED,
                NovaExpression.SIDE_EYE,
                NovaExpression.MOTIVATING
            )
            NovaSceneType.MOTIVATION -> listOf(
                NovaExpression.MOTIVATING,
                NovaExpression.SUSPICIOUS,
                NovaExpression.PROUD
            )
            NovaSceneType.WEEKLY_REVIEW -> listOf(
                NovaExpression.WEEKLY_REVIEW,
                NovaExpression.THINKING,
                NovaExpression.PROUD
            )
            NovaSceneType.FRIDAY_EXAM -> listOf(
                NovaExpression.STUDYING,
                NovaExpression.MOTIVATING,
                NovaExpression.SUSPICIOUS
            )
        }
    }

    val activeExpression = cycleExpressions[tapIndex % cycleExpressions.size]
    val activeReactionNote = when (tapIndex) {
        0 -> payload.message
        1 -> "No shortcuts. Consistency beats random 12-hour study bursts before exams."
        2 -> "If you open reels instead of finishing Physics chapters, I will remember it."
        else -> "Lock in your schedule and prove it with real work."
    }

    val scale by animateFloatAsState(
        targetValue = if (entered || reducedMotion) 1f else 0.82f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "scene_entrance"
    )

    val novaColors = LocalNovaColors.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        novaColors.novaBackdropTop,
                        novaColors.novaBackdropBottom,
                        Color(0xFF090D1F)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("nova_fullscreen_scene")
    ) {
        val compactHeight = maxHeight < 620.dp
        val avatarSize = if (compactHeight) 148.dp else 224.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = if (compactHeight) 10.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with scene badge and dismiss control
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = if (banglaMode) payload.sceneType.titleBn else payload.sceneType.titleEn,
                        style = MaterialTheme.typography.labelMedium,
                        color = NovaCyanLight,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                if (payload.canDismiss) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("nova_scene_skip")
                        ) {
                            Text("Skip", color = Color.White.copy(alpha = 0.78f))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss scene",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Centerpiece Interactive Character Stage
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.scale(scale)
            ) {
                payload.metricTag?.let { tag ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = NovaGold.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium,
                            color = NovaGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(if (compactHeight) 6.dp else 12.dp))
                }

                NovaAvatar(
                    expression = activeExpression,
                    size = avatarSize,
                    reducedMotion = reducedMotion,
                    onTap = { tapIndex++ },
                    modifier = Modifier.testTag("nova_scene_avatar")
                )

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tap NOVA to react (${activeExpression.label})",
                    style = MaterialTheme.typography.labelSmall,
                    color = NovaCyanLight.copy(alpha = 0.85f)
                )
            }

            // Bottom Speech Card + Primary Action
            AnimatedVisibility(
                visible = entered,
                enter = if (reducedMotion) fadeIn() else fadeIn() + slideInVertically { it / 3 }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White.copy(alpha = 0.10f)
                    ) {
                        Column(
                            modifier = Modifier.padding(if (compactHeight) 14.dp else 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = payload.headline,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = activeReactionNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    NovaTactileButton(
                        text = payload.actionLabel,
                        onClick = onPrimaryAction,
                        containerColor = NovaVioletPrimary,
                        testTag = "nova_scene_primary_cta"
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}
