package com.example.feature.nova

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.design.LocalNovaColors
import com.example.core.design.NovaCard
import com.example.core.design.NovaCoral
import com.example.core.design.NovaCyanAccent
import com.example.core.design.NovaCyanLight
import com.example.core.design.NovaEmerald
import com.example.core.design.NovaGold
import com.example.core.design.NovaIndigoDeep
import com.example.core.design.NovaIndigoMid
import com.example.core.design.NovaVioletBright
import com.example.core.design.NovaVioletPrimary
import com.example.domain.model.NovaExpression
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class NovaParticleMode {
    NONE,
    STARS,
    TEARS,
    THOUGHT_NODES,
    ZZZ,
    ALERT_SPARK,
    BOOKS
}

@Immutable
data class NovaChoreographySpec(
    val eyeOpenness: Float,
    val pupilOffsetX: Float,
    val pupilOffsetY: Float,
    val pupilScale: Float,
    val leftBrowAngle: Float,
    val rightBrowAngle: Float,
    val browLiftY: Float,
    val beakSmile: Float,
    val beakOpen: Float,
    val headTiltDeg: Float,
    val bobAmplitude: Float,
    val bobSpeedMs: Int,
    val swayAmplitude: Float,
    val leftWingDeg: Float,
    val rightWingDeg: Float,
    val wingFlapAmplitude: Float,
    val auraColor: Color,
    val particleMode: NovaParticleMode,
    val allowsAutoBlink: Boolean = true
)

fun choreographyFor(expression: NovaExpression): NovaChoreographySpec = when (expression) {
    NovaExpression.IDLE -> NovaChoreographySpec(
        eyeOpenness = 0.92f, pupilOffsetX = 0f, pupilOffsetY = 0f, pupilScale = 1f,
        leftBrowAngle = -4f, rightBrowAngle = 4f, browLiftY = 0f,
        beakSmile = 0.25f, beakOpen = 0.05f, headTiltDeg = 0f,
        bobAmplitude = 0.018f, bobSpeedMs = 2200, swayAmplitude = 0f,
        leftWingDeg = 8f, rightWingDeg = -8f, wingFlapAmplitude = 3f,
        auraColor = NovaCyanAccent, particleMode = NovaParticleMode.NONE
    )
    NovaExpression.BLINK -> NovaChoreographySpec(
        eyeOpenness = 0.08f, pupilOffsetX = 0f, pupilOffsetY = 0f, pupilScale = 1f,
        leftBrowAngle = 0f, rightBrowAngle = 0f, browLiftY = 2f,
        beakSmile = 0.2f, beakOpen = 0f, headTiltDeg = 2f,
        bobAmplitude = 0.01f, bobSpeedMs = 1800, swayAmplitude = 0f,
        leftWingDeg = 10f, rightWingDeg = -10f, wingFlapAmplitude = 2f,
        auraColor = NovaCyanAccent, particleMode = NovaParticleMode.NONE,
        allowsAutoBlink = false
    )
    NovaExpression.LOOKING_AROUND -> NovaChoreographySpec(
        eyeOpenness = 0.95f, pupilOffsetX = 0.35f, pupilOffsetY = -0.05f, pupilScale = 0.95f,
        leftBrowAngle = -8f, rightBrowAngle = 2f, browLiftY = -3f,
        beakSmile = 0.05f, beakOpen = 0.05f, headTiltDeg = -6f,
        bobAmplitude = 0.015f, bobSpeedMs = 1700, swayAmplitude = 0.025f,
        leftWingDeg = 14f, rightWingDeg = -6f, wingFlapAmplitude = 4f,
        auraColor = NovaCyanLight, particleMode = NovaParticleMode.NONE
    )
    NovaExpression.GREETING -> NovaChoreographySpec(
        eyeOpenness = 1.0f, pupilOffsetX = 0f, pupilOffsetY = -0.05f, pupilScale = 1.08f,
        leftBrowAngle = -10f, rightBrowAngle = 10f, browLiftY = -4f,
        beakSmile = 0.75f, beakOpen = 0.35f, headTiltDeg = 7f,
        bobAmplitude = 0.03f, bobSpeedMs = 1100, swayAmplitude = 0.015f,
        leftWingDeg = 12f, rightWingDeg = -65f, wingFlapAmplitude = 18f,
        auraColor = NovaCyanAccent, particleMode = NovaParticleMode.STARS
    )
    NovaExpression.THINKING -> NovaChoreographySpec(
        eyeOpenness = 0.8f, pupilOffsetX = 0.32f, pupilOffsetY = -0.28f, pupilScale = 0.9f,
        leftBrowAngle = -12f, rightBrowAngle = 14f, browLiftY = -4f,
        beakSmile = -0.1f, beakOpen = 0.05f, headTiltDeg = 11f,
        bobAmplitude = 0.012f, bobSpeedMs = 2400, swayAmplitude = 0.01f,
        leftWingDeg = 28f, rightWingDeg = -45f, wingFlapAmplitude = 3f,
        auraColor = NovaVioletBright, particleMode = NovaParticleMode.THOUGHT_NODES
    )
    NovaExpression.STUDYING -> NovaChoreographySpec(
        eyeOpenness = 0.85f, pupilOffsetX = 0f, pupilOffsetY = 0.25f, pupilScale = 0.92f,
        leftBrowAngle = 10f, rightBrowAngle = -10f, browLiftY = 2f,
        beakSmile = 0.1f, beakOpen = 0f, headTiltDeg = -4f,
        bobAmplitude = 0.012f, bobSpeedMs = 2000, swayAmplitude = 0.008f,
        leftWingDeg = 32f, rightWingDeg = -32f, wingFlapAmplitude = 4f,
        auraColor = NovaCyanAccent, particleMode = NovaParticleMode.BOOKS
    )
    NovaExpression.HAPPY -> NovaChoreographySpec(
        eyeOpenness = 0.92f, pupilOffsetX = 0f, pupilOffsetY = -0.08f, pupilScale = 1.12f,
        leftBrowAngle = -12f, rightBrowAngle = 12f, browLiftY = -5f,
        beakSmile = 0.85f, beakOpen = 0.4f, headTiltDeg = 5f,
        bobAmplitude = 0.035f, bobSpeedMs = 900, swayAmplitude = 0.02f,
        leftWingDeg = 28f, rightWingDeg = -28f, wingFlapAmplitude = 12f,
        auraColor = NovaEmerald, particleMode = NovaParticleMode.STARS
    )
    NovaExpression.PROUD -> NovaChoreographySpec(
        eyeOpenness = 0.88f, pupilOffsetX = 0f, pupilOffsetY = -0.1f, pupilScale = 1.05f,
        leftBrowAngle = -10f, rightBrowAngle = 10f, browLiftY = -4f,
        beakSmile = 0.65f, beakOpen = 0.15f, headTiltDeg = -5f,
        bobAmplitude = 0.025f, bobSpeedMs = 1500, swayAmplitude = 0f,
        leftWingDeg = 22f, rightWingDeg = -22f, wingFlapAmplitude = 6f,
        auraColor = NovaGold, particleMode = NovaParticleMode.STARS
    )
    NovaExpression.DISAPPOINTED -> NovaChoreographySpec(
        eyeOpenness = 0.58f, pupilOffsetX = -0.12f, pupilOffsetY = 0.25f, pupilScale = 0.85f,
        leftBrowAngle = 16f, rightBrowAngle = -16f, browLiftY = 4f,
        beakSmile = -0.7f, beakOpen = 0.08f, headTiltDeg = -9f,
        bobAmplitude = 0.01f, bobSpeedMs = 2800, swayAmplitude = 0.008f,
        leftWingDeg = -14f, rightWingDeg = 14f, wingFlapAmplitude = 2f,
        auraColor = NovaCoral, particleMode = NovaParticleMode.TEARS
    )
    NovaExpression.CRYING -> NovaChoreographySpec(
        eyeOpenness = 0.35f, pupilOffsetX = 0f, pupilOffsetY = 0.2f, pupilScale = 0.82f,
        leftBrowAngle = 22f, rightBrowAngle = -22f, browLiftY = 5f,
        beakSmile = -0.95f, beakOpen = 0.5f, headTiltDeg = -10f,
        bobAmplitude = 0.028f, bobSpeedMs = 700, swayAmplitude = 0.02f,
        leftWingDeg = -25f, rightWingDeg = 25f, wingFlapAmplitude = 8f,
        auraColor = Color(0xFF38BDF8), particleMode = NovaParticleMode.TEARS,
        allowsAutoBlink = false
    )
    NovaExpression.FRUSTRATED -> NovaChoreographySpec(
        eyeOpenness = 0.62f, pupilOffsetX = 0f, pupilOffsetY = 0f, pupilScale = 0.8f,
        leftBrowAngle = 24f, rightBrowAngle = -24f, browLiftY = 6f,
        beakSmile = -0.85f, beakOpen = 0.45f, headTiltDeg = 6f,
        bobAmplitude = 0.032f, bobSpeedMs = 600, swayAmplitude = 0.03f,
        leftWingDeg = 42f, rightWingDeg = -42f, wingFlapAmplitude = 14f,
        auraColor = NovaCoral, particleMode = NovaParticleMode.ALERT_SPARK
    )
    NovaExpression.SUSPICIOUS -> NovaChoreographySpec(
        eyeOpenness = 0.48f, pupilOffsetX = 0.25f, pupilOffsetY = 0f, pupilScale = 0.78f,
        leftBrowAngle = 14f, rightBrowAngle = 14f, browLiftY = 2f,
        beakSmile = -0.25f, beakOpen = 0f, headTiltDeg = -8f,
        bobAmplitude = 0.008f, bobSpeedMs = 2600, swayAmplitude = 0.01f,
        leftWingDeg = 26f, rightWingDeg = -18f, wingFlapAmplitude = 2f,
        auraColor = NovaGold, particleMode = NovaParticleMode.NONE
    )
    NovaExpression.SIDE_EYE -> NovaChoreographySpec(
        eyeOpenness = 0.65f, pupilOffsetX = 0.48f, pupilOffsetY = 0.02f, pupilScale = 0.85f,
        leftBrowAngle = -4f, rightBrowAngle = 18f, browLiftY = -2f,
        beakSmile = -0.18f, beakOpen = 0f, headTiltDeg = -6f,
        bobAmplitude = 0.01f, bobSpeedMs = 2200, swayAmplitude = 0f,
        leftWingDeg = 16f, rightWingDeg = -16f, wingFlapAmplitude = 2f,
        auraColor = NovaVioletBright, particleMode = NovaParticleMode.NONE
    )
    NovaExpression.SARCASTIC -> NovaChoreographySpec(
        eyeOpenness = 0.68f, pupilOffsetX = -0.35f, pupilOffsetY = -0.08f, pupilScale = 0.86f,
        leftBrowAngle = -18f, rightBrowAngle = 12f, browLiftY = -3f,
        beakSmile = 0.35f, beakOpen = 0.12f, headTiltDeg = 10f,
        bobAmplitude = 0.014f, bobSpeedMs = 1900, swayAmplitude = 0.015f,
        leftWingDeg = 24f, rightWingDeg = -34f, wingFlapAmplitude = 5f,
        auraColor = NovaVioletBright, particleMode = NovaParticleMode.THOUGHT_NODES
    )
    NovaExpression.MOTIVATING -> NovaChoreographySpec(
        eyeOpenness = 1.0f, pupilOffsetX = 0f, pupilOffsetY = -0.04f, pupilScale = 1.1f,
        leftBrowAngle = 12f, rightBrowAngle = -12f, browLiftY = -2f,
        beakSmile = 0.55f, beakOpen = 0.28f, headTiltDeg = 0f,
        bobAmplitude = 0.032f, bobSpeedMs = 950, swayAmplitude = 0.01f,
        leftWingDeg = 48f, rightWingDeg = -48f, wingFlapAmplitude = 16f,
        auraColor = NovaCyanLight, particleMode = NovaParticleMode.ALERT_SPARK
    )
    NovaExpression.DANCING -> NovaChoreographySpec(
        eyeOpenness = 0.9f, pupilOffsetX = 0.15f, pupilOffsetY = -0.1f, pupilScale = 1.15f,
        leftBrowAngle = -14f, rightBrowAngle = 14f, browLiftY = -5f,
        beakSmile = 0.9f, beakOpen = 0.45f, headTiltDeg = 12f,
        bobAmplitude = 0.05f, bobSpeedMs = 550, swayAmplitude = 0.06f,
        leftWingDeg = 55f, rightWingDeg = -55f, wingFlapAmplitude = 28f,
        auraColor = NovaVioletBright, particleMode = NovaParticleMode.STARS
    )
    NovaExpression.CELEBRATING -> NovaChoreographySpec(
        eyeOpenness = 1.0f, pupilOffsetX = 0f, pupilOffsetY = -0.12f, pupilScale = 1.18f,
        leftBrowAngle = -16f, rightBrowAngle = 16f, browLiftY = -6f,
        beakSmile = 1.0f, beakOpen = 0.6f, headTiltDeg = -6f,
        bobAmplitude = 0.055f, bobSpeedMs = 620, swayAmplitude = 0.04f,
        leftWingDeg = 68f, rightWingDeg = -68f, wingFlapAmplitude = 24f,
        auraColor = NovaGold, particleMode = NovaParticleMode.STARS
    )
    NovaExpression.SLEEPING -> NovaChoreographySpec(
        eyeOpenness = 0.05f, pupilOffsetX = 0f, pupilOffsetY = 0f, pupilScale = 1f,
        leftBrowAngle = 4f, rightBrowAngle = -4f, browLiftY = 5f,
        beakSmile = 0.1f, beakOpen = 0.12f, headTiltDeg = 12f,
        bobAmplitude = 0.015f, bobSpeedMs = 3000, swayAmplitude = 0f,
        leftWingDeg = -18f, rightWingDeg = 18f, wingFlapAmplitude = 2f,
        auraColor = NovaIndigoMid, particleMode = NovaParticleMode.ZZZ,
        allowsAutoBlink = false
    )
    NovaExpression.WELCOME_BACK -> NovaChoreographySpec(
        eyeOpenness = 1.0f, pupilOffsetX = 0f, pupilOffsetY = -0.06f, pupilScale = 1.12f,
        leftBrowAngle = -12f, rightBrowAngle = 12f, browLiftY = -4f,
        beakSmile = 0.8f, beakOpen = 0.42f, headTiltDeg = 6f,
        bobAmplitude = 0.036f, bobSpeedMs = 950, swayAmplitude = 0.025f,
        leftWingDeg = 20f, rightWingDeg = -62f, wingFlapAmplitude = 20f,
        auraColor = NovaCyanLight, particleMode = NovaParticleMode.STARS
    )
    NovaExpression.VICTORY -> NovaChoreographySpec(
        eyeOpenness = 1.0f, pupilOffsetX = 0f, pupilOffsetY = -0.1f, pupilScale = 1.2f,
        leftBrowAngle = -18f, rightBrowAngle = 18f, browLiftY = -6f,
        beakSmile = 1.0f, beakOpen = 0.55f, headTiltDeg = 0f,
        bobAmplitude = 0.05f, bobSpeedMs = 680, swayAmplitude = 0.03f,
        leftWingDeg = 72f, rightWingDeg = -72f, wingFlapAmplitude = 20f,
        auraColor = NovaGold, particleMode = NovaParticleMode.STARS
    )
    NovaExpression.ACADEMIC_SETBACK -> NovaChoreographySpec(
        eyeOpenness = 0.55f, pupilOffsetX = 0f, pupilOffsetY = 0.25f, pupilScale = 0.84f,
        leftBrowAngle = 18f, rightBrowAngle = -18f, browLiftY = 4f,
        beakSmile = -0.75f, beakOpen = 0.15f, headTiltDeg = -7f,
        bobAmplitude = 0.015f, bobSpeedMs = 2000, swayAmplitude = 0.01f,
        leftWingDeg = -10f, rightWingDeg = 10f, wingFlapAmplitude = 3f,
        auraColor = NovaCoral, particleMode = NovaParticleMode.ALERT_SPARK
    )
    NovaExpression.WEEKLY_REVIEW -> NovaChoreographySpec(
        eyeOpenness = 0.9f, pupilOffsetX = 0.15f, pupilOffsetY = 0.1f, pupilScale = 1.0f,
        leftBrowAngle = -6f, rightBrowAngle = 8f, browLiftY = -1f,
        beakSmile = 0.3f, beakOpen = 0.2f, headTiltDeg = 5f,
        bobAmplitude = 0.02f, bobSpeedMs = 1500, swayAmplitude = 0.012f,
        leftWingDeg = 28f, rightWingDeg = -38f, wingFlapAmplitude = 6f,
        auraColor = NovaVioletBright, particleMode = NovaParticleMode.BOOKS
    )
}

@Composable
fun NovaAvatar(
    expression: NovaExpression,
    size: Dp = 140.dp,
    reducedMotion: Boolean = false,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val spec = remember(expression) { choreographyFor(expression) }

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(expression, reducedMotion) {
        if (reducedMotion || !spec.allowsAutoBlink) {
            isBlinking = false
            return@LaunchedEffect
        }
        while (true) {
            delay(3400L)
            isBlinking = true
            delay(140L)
            isBlinking = false
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "nova_idle_loop")
    val bobPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = spec.bobSpeedMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bob_phase"
    )
    val particlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )

    val springSpec = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    val animEyeOpen by animateFloatAsState(
        targetValue = if (isBlinking) 0.06f else spec.eyeOpenness,
        animationSpec = tween(durationMillis = if (isBlinking) 70 else 220),
        label = "eye_open"
    )
    val animPupilX by animateFloatAsState(spec.pupilOffsetX, springSpec, label = "pupil_x")
    val animPupilY by animateFloatAsState(spec.pupilOffsetY, springSpec, label = "pupil_y")
    val animPupilScale by animateFloatAsState(spec.pupilScale, springSpec, label = "pupil_scale")
    val animLeftBrow by animateFloatAsState(spec.leftBrowAngle, springSpec, label = "left_brow")
    val animRightBrow by animateFloatAsState(spec.rightBrowAngle, springSpec, label = "right_brow")
    val animBrowLift by animateFloatAsState(spec.browLiftY, springSpec, label = "brow_lift")
    val animSmile by animateFloatAsState(spec.beakSmile, springSpec, label = "beak_smile")
    val animBeakOpen by animateFloatAsState(spec.beakOpen, springSpec, label = "beak_open")
    val animTilt by animateFloatAsState(spec.headTiltDeg, springSpec, label = "head_tilt")
    val animLeftWing by animateFloatAsState(spec.leftWingDeg, springSpec, label = "left_wing")
    val animRightWing by animateFloatAsState(spec.rightWingDeg, springSpec, label = "right_wing")
    val animAura by animateColorAsState(spec.auraColor, tween(350), label = "aura_color")

    val liveBobY = if (reducedMotion) 0f else sin(bobPhase) * spec.bobAmplitude
    val liveSwayX = if (reducedMotion) 0f else cos(bobPhase) * spec.swayAmplitude
    val liveWingFlap = if (reducedMotion) 0f else sin(bobPhase * 1.5f) * spec.wingFlapAmplitude
    val liveParticlePhase = if (reducedMotion) 0.45f else particlePhase

    val interactiveModifier = modifier
        .size(size)
        .semantics { contentDescription = "NOVA companion showing ${expression.label} expression" }
        .then(
            if (onTap != null) {
                Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onTap
                )
            } else {
                Modifier
            }
        )

    Canvas(modifier = interactiveModifier) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * (0.5f + liveSwayX)
        val cy = h * (0.54f + liveBobY)
        val unit = minOf(w, h)

        // Cosmic halo / aura behind NOVA
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animAura.copy(alpha = 0.34f), Color.Transparent),
                center = Offset(cx, cy),
                radius = unit * 0.48f
            ),
            center = Offset(cx, cy),
            radius = unit * 0.48f
        )

        // Ground shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.16f),
            topLeft = Offset(cx - unit * 0.24f, h * 0.87f),
            size = Size(unit * 0.48f, unit * 0.06f)
        )

        rotate(degrees = animTilt, pivot = Offset(cx, cy)) {
            // Left Wing / Arm
            drawWing(
                pivot = Offset(cx - unit * 0.25f, cy + unit * 0.02f),
                angleDeg = -(animLeftWing + liveWingFlap),
                unit = unit,
                isLeft = true,
                accentColor = animAura
            )
            // Right Wing / Arm
            drawWing(
                pivot = Offset(cx + unit * 0.25f, cy + unit * 0.02f),
                angleDeg = -(animRightWing - liveWingFlap),
                unit = unit,
                isLeft = false,
                accentColor = animAura
            )

            // Sculpted Vanguard Owl Body (rounded shield-torso)
            val bodyW = unit * 0.54f
            val bodyH = unit * 0.56f
            val bodyTop = cy - unit * 0.24f
            val bodyLeft = cx - bodyW / 2f

            val bodyPath = Path().apply {
                // Sleek angular brow-tufts + rounded crown + tapered chest
                moveTo(cx - bodyW * 0.46f, bodyTop + bodyH * 0.16f)
                lineTo(cx - bodyW * 0.54f, bodyTop - bodyH * 0.10f) // left ear tuft
                lineTo(cx - bodyW * 0.20f, bodyTop + bodyH * 0.02f)
                quadraticTo(cx, bodyTop - bodyH * 0.05f, cx + bodyW * 0.20f, bodyTop + bodyH * 0.02f)
                lineTo(cx + bodyW * 0.54f, bodyTop - bodyH * 0.10f) // right ear tuft
                lineTo(cx + bodyW * 0.46f, bodyTop + bodyH * 0.16f)
                cubicTo(
                    bodyLeft + bodyW * 1.06f, bodyTop + bodyH * 0.48f,
                    bodyLeft + bodyW * 0.96f, bodyTop + bodyH * 0.88f,
                    cx, bodyTop + bodyH * 1.02f
                )
                cubicTo(
                    bodyLeft + bodyW * 0.04f, bodyTop + bodyH * 0.88f,
                    bodyLeft - bodyW * 0.06f, bodyTop + bodyH * 0.48f,
                    cx - bodyW * 0.46f, bodyTop + bodyH * 0.16f
                )
                close()
            }

            drawPath(
                path = bodyPath,
                brush = Brush.verticalGradient(
                    colors = listOf(NovaIndigoMid, NovaIndigoDeep),
                    startY = bodyTop,
                    endY = bodyTop + bodyH
                )
            )
            drawPath(
                path = bodyPath,
                color = animAura.copy(alpha = 0.7f),
                style = Stroke(width = unit * 0.018f, join = StrokeJoin.Round)
            )

            // Chest emblem plate + 4-point NOVA star
            drawRoundRect(
                color = NovaVioletPrimary.copy(alpha = 0.45f),
                topLeft = Offset(cx - unit * 0.15f, cy + unit * 0.12f),
                size = Size(unit * 0.30f, unit * 0.14f),
                cornerRadius = CornerRadius(unit * 0.06f, unit * 0.06f)
            )
            drawFourPointStar(
                center = Offset(cx, cy + unit * 0.19f),
                radius = unit * 0.048f,
                color = NovaGold
            )

            // Face Visor Plate
            val visorW = unit * 0.44f
            val visorH = unit * 0.24f
            drawRoundRect(
                color = Color(0xFF0E0E32),
                topLeft = Offset(cx - visorW / 2f, cy - unit * 0.16f),
                size = Size(visorW, visorH),
                cornerRadius = CornerRadius(unit * 0.11f, unit * 0.11f)
            )

            // Eyes
            val eyeSpacing = unit * 0.105f
            val eyeY = cy - unit * 0.045f
            val eyeRadius = unit * 0.072f
            drawNovaEye(
                center = Offset(cx - eyeSpacing, eyeY),
                radius = eyeRadius,
                openness = animEyeOpen,
                pupilOffsetX = animPupilX,
                pupilOffsetY = animPupilY,
                pupilScale = animPupilScale,
                irisColor = if (expression == NovaExpression.FRUSTRATED || expression == NovaExpression.ACADEMIC_SETBACK) NovaCoral else NovaCyanLight,
                isSparkle = expression == NovaExpression.CELEBRATING || expression == NovaExpression.VICTORY
            )
            drawNovaEye(
                center = Offset(cx + eyeSpacing, eyeY),
                radius = eyeRadius,
                openness = animEyeOpen,
                pupilOffsetX = animPupilX,
                pupilOffsetY = animPupilY,
                pupilScale = animPupilScale,
                irisColor = if (expression == NovaExpression.FRUSTRATED || expression == NovaExpression.ACADEMIC_SETBACK) NovaCoral else NovaCyanLight,
                isSparkle = expression == NovaExpression.CELEBRATING || expression == NovaExpression.VICTORY
            )

            // Articulated Eyebrows
            val browY = eyeY - eyeRadius * 1.18f + (animBrowLift * unit * 0.008f)
            drawBrow(
                center = Offset(cx - eyeSpacing, browY),
                length = eyeRadius * 1.75f,
                angleDeg = animLeftBrow,
                strokeWidth = unit * 0.022f,
                color = Color.White
            )
            drawBrow(
                center = Offset(cx + eyeSpacing, browY),
                length = eyeRadius * 1.75f,
                angleDeg = animRightBrow,
                strokeWidth = unit * 0.022f,
                color = Color.White
            )

            // Articulated Beak / Mouth
            val beakCenter = Offset(cx, cy + unit * 0.045f)
            drawNovaBeak(
                center = beakCenter,
                unit = unit,
                smile = animSmile,
                openness = animBeakOpen
            )
        }

        // Environmental Particles (outside head tilt for crisp falling/floating physics)
        drawParticles(
            mode = spec.particleMode,
            cx = cx,
            cy = cy,
            unit = unit,
            phase = liveParticlePhase,
            accentColor = animAura
        )
    }
}

private fun DrawScope.drawWing(
    pivot: Offset,
    angleDeg: Float,
    unit: Float,
    isLeft: Boolean,
    accentColor: Color
) {
    rotate(degrees = angleDeg, pivot = pivot) {
        val dir = if (isLeft) -1f else 1f
        val path = Path().apply {
            moveTo(pivot.x, pivot.y - unit * 0.05f)
            quadraticTo(
                pivot.x + dir * unit * 0.16f, pivot.y + unit * 0.02f,
                pivot.x + dir * unit * 0.13f, pivot.y + unit * 0.18f
            )
            quadraticTo(
                pivot.x + dir * unit * 0.03f, pivot.y + unit * 0.14f,
                pivot.x, pivot.y + unit * 0.06f
            )
            close()
        }
        drawPath(path, color = NovaVioletPrimary)
        drawPath(path, color = accentColor.copy(alpha = 0.7f), style = Stroke(width = unit * 0.014f))
    }
}

private fun DrawScope.drawNovaEye(
    center: Offset,
    radius: Float,
    openness: Float,
    pupilOffsetX: Float,
    pupilOffsetY: Float,
    pupilScale: Float,
    irisColor: Color,
    isSparkle: Boolean
) {
    if (openness <= 0.12f) {
        // Sleek closed-eye arc
        val arcPath = Path().apply {
            moveTo(center.x - radius * 0.85f, center.y)
            quadraticTo(center.x, center.y + radius * 0.38f, center.x + radius * 0.85f, center.y)
        }
        drawPath(
            path = arcPath,
            color = irisColor,
            style = Stroke(width = radius * 0.28f, cap = StrokeCap.Round)
        )
        return
    }

    // Sclera oval scaled vertically by openness
    val h = radius * 2f * openness.coerceIn(0.2f, 1.05f)
    drawOval(
        color = Color.White,
        topLeft = Offset(center.x - radius, center.y - h / 2f),
        size = Size(radius * 2f, h)
    )

    val maxShift = radius * 0.32f
    val pupilCenter = Offset(
        x = center.x + pupilOffsetX * maxShift,
        y = center.y + pupilOffsetY * (h * 0.25f)
    )
    val irisRadius = (radius * 0.62f * pupilScale).coerceAtMost(h * 0.46f)
    drawCircle(color = irisColor, radius = irisRadius, center = pupilCenter)
    drawCircle(color = NovaIndigoDeep, radius = irisRadius * 0.56f, center = pupilCenter)

    if (isSparkle) {
        drawFourPointStar(
            center = Offset(pupilCenter.x - irisRadius * 0.25f, pupilCenter.y - irisRadius * 0.25f),
            radius = irisRadius * 0.35f,
            color = Color.White
        )
    } else {
        drawCircle(
            color = Color.White,
            radius = irisRadius * 0.24f,
            center = Offset(pupilCenter.x - irisRadius * 0.28f, pupilCenter.y - irisRadius * 0.28f)
        )
    }
}

private fun DrawScope.drawBrow(
    center: Offset,
    length: Float,
    angleDeg: Float,
    strokeWidth: Float,
    color: Color
) {
    rotate(degrees = angleDeg, pivot = center) {
        drawLine(
            color = color,
            start = Offset(center.x - length / 2f, center.y),
            end = Offset(center.x + length / 2f, center.y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawNovaBeak(
    center: Offset,
    unit: Float,
    smile: Float,
    openness: Float
) {
    val w = unit * 0.08f
    val mouthCurve = smile * unit * 0.025f
    // Upper golden geometric beak
    val beakPath = Path().apply {
        moveTo(center.x - w * 0.65f, center.y - unit * 0.02f)
        lineTo(center.x + w * 0.65f, center.y - unit * 0.02f)
        lineTo(center.x, center.y + unit * 0.032f - mouthCurve * 0.2f)
        close()
    }
    drawPath(beakPath, color = NovaGold)

    // Expressive mouth line below beak
    val mouthY = center.y + unit * 0.042f
    val mouthPath = Path().apply {
        moveTo(center.x - w, mouthY - mouthCurve * 0.4f)
        quadraticTo(center.x, mouthY + mouthCurve, center.x + w, mouthY - mouthCurve * 0.4f)
    }
    drawPath(
        path = mouthPath,
        color = if (openness > 0.2f) Color(0xFFFCA5A5) else NovaGold,
        style = Stroke(width = unit * (0.015f + openness * 0.015f), cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.34f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawParticles(
    mode: NovaParticleMode,
    cx: Float,
    cy: Float,
    unit: Float,
    phase: Float,
    accentColor: Color
) {
    when (mode) {
        NovaParticleMode.NONE -> Unit
        NovaParticleMode.STARS -> {
            val offsets = listOf(
                Offset(-0.34f, -0.30f),
                Offset(0.35f, -0.26f),
                Offset(-0.36f, 0.16f),
                Offset(0.37f, 0.18f)
            )
            offsets.forEachIndexed { idx, rel ->
                val drift = sin((phase + idx * 0.25f) * 2f * PI.toFloat()) * unit * 0.025f
                drawFourPointStar(
                    center = Offset(cx + rel.x * unit, cy + rel.y * unit + drift),
                    radius = unit * (0.026f + (idx % 2) * 0.012f),
                    color = if (idx % 2 == 0) NovaGold else NovaCyanLight
                )
            }
        }
        NovaParticleMode.TEARS -> {
            val leftEyeX = cx - unit * 0.105f
            val rightEyeX = cx + unit * 0.105f
            val startY = cy - unit * 0.01f
            val drop1 = ((phase) % 1f) * unit * 0.22f
            val drop2 = ((phase + 0.5f) % 1f) * unit * 0.22f
            listOf(
                Offset(leftEyeX - unit * 0.01f, startY + drop1),
                Offset(rightEyeX + unit * 0.01f, startY + drop2)
            ).forEach { pos ->
                drawCircle(color = Color(0xFF38BDF8), radius = unit * 0.022f, center = pos)
            }
        }
        NovaParticleMode.THOUGHT_NODES -> {
            listOf(0.018f, 0.026f, 0.036f).forEachIndexed { i, r ->
                val floatY = sin((phase + i * 0.2f) * 2f * PI.toFloat()) * unit * 0.015f
                drawCircle(
                    color = accentColor.copy(alpha = 0.85f),
                    radius = unit * r,
                    center = Offset(cx + unit * (0.28f + i * 0.06f), cy - unit * (0.20f + i * 0.07f) + floatY)
                )
            }
        }
        NovaParticleMode.ZZZ -> {
            listOf(0, 1, 2).forEach { i ->
                val lift = ((phase + i * 0.33f) % 1f) * unit * 0.18f
                val x = cx + unit * (0.22f + i * 0.06f)
                val y = cy - unit * 0.20f - lift
                val s = unit * 0.035f
                val zPath = Path().apply {
                    moveTo(x - s, y - s)
                    lineTo(x + s, y - s)
                    lineTo(x - s, y + s)
                    lineTo(x + s, y + s)
                }
                drawPath(zPath, color = NovaCyanLight.copy(alpha = 0.85f), style = Stroke(width = unit * 0.012f, cap = StrokeCap.Round))
            }
        }
        NovaParticleMode.ALERT_SPARK -> {
            val pulse = 0.8f + 0.25f * sin(phase * 2f * PI.toFloat())
            val x = cx + unit * 0.32f
            val y = cy - unit * 0.28f
            drawLine(
                color = accentColor,
                start = Offset(x, y - unit * 0.06f * pulse),
                end = Offset(x, y + unit * 0.01f),
                strokeWidth = unit * 0.025f,
                cap = StrokeCap.Round
            )
            drawCircle(color = accentColor, radius = unit * 0.014f, center = Offset(x, y + unit * 0.045f))
        }
        NovaParticleMode.BOOKS -> {
            translate(left = cx, top = cy + unit * 0.28f) {
                drawRoundRect(
                    color = NovaCyanLight.copy(alpha = 0.9f),
                    topLeft = Offset(-unit * 0.16f, -unit * 0.03f),
                    size = Size(unit * 0.32f, unit * 0.06f),
                    cornerRadius = CornerRadius(unit * 0.02f, unit * 0.02f)
                )
            }
        }
    }
}

/**
 * Level A — Contextual inline presence
 */
@Composable
fun NovaContextualBanner(
    expression: NovaExpression,
    headline: String,
    message: String,
    reducedMotion: Boolean,
    onTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val novaColors = LocalNovaColors.current
    val borderColor = when (expression) {
        NovaExpression.DISAPPOINTED, NovaExpression.CRYING, NovaExpression.FRUSTRATED, NovaExpression.ACADEMIC_SETBACK -> novaColors.danger.copy(alpha = 0.5f)
        NovaExpression.CELEBRATING, NovaExpression.VICTORY, NovaExpression.PROUD -> novaColors.success.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    }

    NovaCard(
        modifier = modifier,
        borderColor = borderColor,
        onClick = onTap
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NovaAvatar(
                expression = expression,
                size = 64.dp,
                reducedMotion = reducedMotion
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "NOVA • ${expression.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Level B — Interactive character area
 */
@Composable
fun NovaInteractiveStage(
    expression: NovaExpression,
    headline: String,
    message: String,
    tapCount: Int,
    reducedMotion: Boolean,
    onTapNova: () -> Unit,
    onOpenFullScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val novaColors = LocalNovaColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(novaColors.novaBackdropTop, novaColors.novaBackdropBottom)
                )
            )
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "NOVA • ${expression.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NovaCyanLight,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = if (tapCount == 0) "Tap NOVA" else "Full Screen",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenFullScreen)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("nova_fullscreen_trigger")
                )
            }

            Spacer(Modifier.height(6.dp))
            NovaAvatar(
                expression = expression,
                size = 132.dp,
                reducedMotion = reducedMotion,
                onTap = onTapNova,
                modifier = Modifier.testTag("nova_interactive_avatar")
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = headline,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.86f)
            )
        }
    }
}
