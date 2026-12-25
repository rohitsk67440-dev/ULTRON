package com.ultron.ai.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ultron.ai.model.AssistantState
import com.ultron.ai.ui.theme.UltronColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive glowing Ultron AI Reactor Core & Cybernetic Face HUD with animated voice waveform.
 * Tap to start listening, interrupt assistant speech, or pause.
 */
@Composable
fun UltronReactorCore(
    state: AssistantState,
    rmsLevel: Float,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier,
    coreSize: Dp = 260.dp
) {
    val transition = rememberInfiniteTransition(label = "ultron_core")
    val slowRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing)
        ),
        label = "slow_rot"
    )
    val counterRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11000, easing = LinearEasing)
        ),
        label = "counter_rot"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing)
        ),
        label = "wave_phase"
    )

    val energy = when (state) {
        AssistantState.LISTENING -> (0.55f + rmsLevel * 0.45f).coerceIn(0.4f, 1f)
        AssistantState.SPEAKING -> (0.75f + 0.25f * pulse)
        AssistantState.THINKING -> 0.9f
        AssistantState.AWAITING_CONFIRMATION -> 0.85f
        AssistantState.PAUSED -> 0.25f
        AssistantState.ERROR -> 0.4f
        AssistantState.IDLE -> 0.45f * pulse + 0.2f
    }

    val coreColor = when (state) {
        AssistantState.PAUSED -> Color(0xFF7F1D1D)
        AssistantState.AWAITING_CONFIRMATION -> UltronColors.WarningAmber
        else -> UltronColors.CrimsonPrimary
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(coreSize)
            .semantics {
                contentDescription = "ULTRON Voice Core, state ${state.name}. Tap to speak or interrupt."
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onCoreTap
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f

            // Ambient radial reactor aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.34f * energy),
                        UltronColors.CrimsonDim.copy(alpha = 0.14f * energy),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Outer HUD targeting ring + tick marks
            rotate(degrees = slowRotation, pivot = center) {
                drawCircle(
                    color = coreColor.copy(alpha = 0.45f),
                    radius = radius * 0.92f,
                    center = center,
                    style = Stroke(width = 1.6f)
                )
                for (i in 0 until 36) {
                    val angle = Math.toRadians((i * 10).toDouble())
                    val inner = if (i % 3 == 0) radius * 0.84f else radius * 0.88f
                    val outer = radius * 0.92f
                    drawLine(
                        color = coreColor.copy(alpha = if (i % 3 == 0) 0.85f else 0.35f),
                        start = Offset(
                            center.x + (inner * cos(angle)).toFloat(),
                            center.y + (inner * sin(angle)).toFloat()
                        ),
                        end = Offset(
                            center.x + (outer * cos(angle)).toFloat(),
                            center.y + (outer * sin(angle)).toFloat()
                        ),
                        strokeWidth = if (i % 3 == 0) 2.4f else 1.2f
                    )
                }
            }

            // Counter-rotating segmented arc ring
            rotate(degrees = counterRotation, pivot = center) {
                val arcRadius = radius * 0.78f
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                for (seg in 0 until 4) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.75f * energy),
                        startAngle = seg * 90f + 12f,
                        sweepAngle = 62f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = 4f, cap = StrokeCap.Round)
                    )
                }
            }

            // Animated circular voice waveform around the core
            val waveBars = 48
            val baseWaveRadius = radius * 0.68f
            for (i in 0 until waveBars) {
                val theta = (2.0 * PI * i / waveBars).toFloat()
                val amplitude = when (state) {
                    AssistantState.LISTENING -> (0.04f + rmsLevel * 0.14f) * (0.6f + 0.4f * sin(wavePhase + i * 0.5f))
                    AssistantState.SPEAKING -> 0.11f * (0.5f + 0.5f * sin(wavePhase * 1.6f + i * 0.7f))
                    AssistantState.THINKING -> 0.06f * (0.5f + 0.5f * sin(wavePhase * 2f + i * 0.4f))
                    else -> 0.02f
                }
                val barStart = baseWaveRadius
                val barEnd = baseWaveRadius + radius * amplitude
                drawLine(
                    color = UltronColors.CrimsonGlow.copy(alpha = 0.85f),
                    start = Offset(
                        center.x + barStart * cos(theta),
                        center.y + barStart * sin(theta)
                    ),
                    end = Offset(
                        center.x + barEnd * cos(theta),
                        center.y + barEnd * sin(theta)
                    ),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round
                )
            }

            // Cybernetic Ultron Head Silhouette & Glowing Reactor Eyes/Mouth
            drawUltronCyberCore(center = center, r = radius * 0.56f, glowColor = coreColor, energy = energy)
        }
    }
}

private fun DrawScope.drawUltronCyberCore(
    center: Offset,
    r: Float,
    glowColor: Color,
    energy: Float
) {
    // Gunmetal armored helmet silhouette
    val headPath = Path().apply {
        moveTo(center.x, center.y - r * 0.96f)
        lineTo(center.x + r * 0.72f, center.y - r * 0.56f)
        lineTo(center.x + r * 0.82f, center.y + r * 0.12f)
        lineTo(center.x + r * 0.50f, center.y + r * 0.76f)
        lineTo(center.x, center.y + r * 0.96f)
        lineTo(center.x - r * 0.50f, center.y + r * 0.76f)
        lineTo(center.x - r * 0.82f, center.y + r * 0.12f)
        lineTo(center.x - r * 0.72f, center.y - r * 0.56f)
        close()
    }
    drawPath(
        path = headPath,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF282B34), Color(0xFF101116), Color(0xFF1C1E25)),
            startY = center.y - r,
            endY = center.y + r
        )
    )
    drawPath(
        path = headPath,
        color = glowColor.copy(alpha = 0.7f),
        style = Stroke(width = 2.5f)
    )

    // Forehead energy crest
    drawLine(
        color = glowColor.copy(alpha = 0.85f * energy),
        start = Offset(center.x, center.y - r * 0.86f),
        end = Offset(center.x, center.y - r * 0.25f),
        strokeWidth = 3.2f,
        cap = StrokeCap.Round
    )

    // Left & Right Glowing Reactor Eyes
    val leftEye = Path().apply {
        moveTo(center.x - r * 0.56f, center.y - r * 0.18f)
        lineTo(center.x - r * 0.14f, center.y + r * 0.02f)
        lineTo(center.x - r * 0.26f, center.y + r * 0.20f)
        lineTo(center.x - r * 0.62f, center.y + r * 0.04f)
        close()
    }
    val rightEye = Path().apply {
        moveTo(center.x + r * 0.56f, center.y - r * 0.18f)
        lineTo(center.x + r * 0.14f, center.y + r * 0.02f)
        lineTo(center.x + r * 0.26f, center.y + r * 0.20f)
        lineTo(center.x + r * 0.62f, center.y + r * 0.04f)
        close()
    }

    val eyeGlow = glowColor.copy(alpha = (0.7f + 0.3f * energy).coerceIn(0f, 1f))
    drawPath(leftEye, color = eyeGlow)
    drawPath(rightEye, color = eyeGlow)
    drawPath(leftEye, color = Color.White.copy(alpha = 0.65f * energy), style = Stroke(width = 1.5f))
    drawPath(rightEye, color = Color.White.copy(alpha = 0.65f * energy), style = Stroke(width = 1.5f))

    // Glowing Mouth Reactor Core
    val mouthPath = Path().apply {
        moveTo(center.x - r * 0.38f, center.y + r * 0.44f)
        lineTo(center.x, center.y + r * 0.32f)
        lineTo(center.x + r * 0.38f, center.y + r * 0.44f)
        lineTo(center.x + r * 0.28f, center.y + r * 0.62f)
        lineTo(center.x, center.y + r * 0.52f)
        lineTo(center.x - r * 0.28f, center.y + r * 0.62f)
        close()
    }
    drawPath(mouthPath, color = eyeGlow)
    drawPath(mouthPath, color = Color.White.copy(alpha = 0.55f * energy), style = Stroke(width = 1.2f))
}
