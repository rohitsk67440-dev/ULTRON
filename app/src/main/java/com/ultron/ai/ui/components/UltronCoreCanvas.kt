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
 * High-detail animated metallic 3D Ultron-style AI Core with layered glowing eye slits,
 * concentric rotating radar/telemetry rings, micro-tick dials, and real-time voice waveform.
 */
@Composable
fun UltronReactorCore(
    state: AssistantState,
    rmsLevel: Float,
    onCoreTap: () -> Unit,
    modifier: Modifier = Modifier,
    coreSize: Dp = 260.dp
) {
    val transition = rememberInfiniteTransition(label = "ultron_3d_core")
    val outerRot by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(20000, easing = LinearEasing)),
        label = "outer_rot"
    )
    val midRot by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label = "mid_rot"
    )
    val innerRot by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing)),
        label = "inner_rot"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val wavePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "wave_phase"
    )

    val energy = when (state) {
        AssistantState.LISTENING -> (0.58f + rmsLevel * 0.42f).coerceIn(0.45f, 1f)
        AssistantState.SPEAKING -> (0.78f + 0.22f * pulse)
        AssistantState.THINKING -> 0.94f
        AssistantState.AWAITING_CONFIRMATION -> 0.88f
        AssistantState.PAUSED -> 0.24f
        AssistantState.ERROR -> 0.42f
        AssistantState.IDLE -> 0.48f * pulse + 0.2f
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
                contentDescription = "ULTRON 3D AI Core, state ${state.name}. Tap to speak or interrupt."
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

            // Deep crimson radial reactor bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.40f * energy),
                        UltronColors.RadialCrimsonGlow.copy(alpha = 0.45f * energy),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Outer micro-tick telemetry dial
            rotate(degrees = outerRot, pivot = center) {
                drawCircle(
                    color = coreColor.copy(alpha = 0.45f),
                    radius = radius * 0.95f,
                    center = center,
                    style = Stroke(width = 1.2f)
                )
                for (i in 0 until 72) {
                    val angle = Math.toRadians((i * 5).toDouble())
                    val isMajor = i % 6 == 0
                    val inner = if (isMajor) radius * 0.87f else radius * 0.91f
                    val outer = radius * 0.95f
                    drawLine(
                        color = coreColor.copy(alpha = if (isMajor) 0.9f else 0.3f),
                        start = Offset(
                            center.x + (inner * cos(angle)).toFloat(),
                            center.y + (inner * sin(angle)).toFloat()
                        ),
                        end = Offset(
                            center.x + (outer * cos(angle)).toFloat(),
                            center.y + (outer * sin(angle)).toFloat()
                        ),
                        strokeWidth = if (isMajor) 2.2f else 1f
                    )
                }
            }

            // Counter-rotating radar arcs
            rotate(degrees = midRot, pivot = center) {
                val arcR = radius * 0.82f
                val tl = Offset(center.x - arcR, center.y - arcR)
                val sz = Size(arcR * 2f, arcR * 2f)
                for (seg in 0 until 3) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.78f * energy),
                        startAngle = seg * 120f + 10f,
                        sweepAngle = 82f,
                        useCenter = false,
                        topLeft = tl,
                        size = sz,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Butt)
                    )
                }
            }

            // Inner fast telemetry ring
            rotate(degrees = innerRot, pivot = center) {
                val arcR = radius * 0.72f
                val tl = Offset(center.x - arcR, center.y - arcR)
                val sz = Size(arcR * 2f, arcR * 2f)
                for (seg in 0 until 6) {
                    drawArc(
                        color = UltronColors.CrimsonGlow.copy(alpha = 0.45f * energy),
                        startAngle = seg * 60f + 8f,
                        sweepAngle = 32f,
                        useCenter = false,
                        topLeft = tl,
                        size = sz,
                        style = Stroke(width = 2f)
                    )
                }
            }

            // Real-time circular voice waveform
            val waveBars = 56
            val baseWaveR = radius * 0.64f
            for (i in 0 until waveBars) {
                val theta = (2.0 * PI * i / waveBars).toFloat()
                val amp = when (state) {
                    AssistantState.LISTENING -> (0.03f + rmsLevel * 0.14f) * (0.55f + 0.45f * sin(wavePhase + i * 0.45f))
                    AssistantState.SPEAKING -> 0.10f * (0.45f + 0.55f * sin(wavePhase * 1.7f + i * 0.65f))
                    AssistantState.THINKING -> 0.06f * (0.5f + 0.5f * sin(wavePhase * 2.2f + i * 0.4f))
                    else -> 0.018f
                }
                drawLine(
                    color = UltronColors.CrimsonGlow.copy(alpha = 0.88f),
                    start = Offset(center.x + baseWaveR * cos(theta), center.y + baseWaveR * sin(theta)),
                    end = Offset(
                        center.x + (baseWaveR + radius * amp) * cos(theta),
                        center.y + (baseWaveR + radius * amp) * sin(theta)
                    ),
                    strokeWidth = 2.4f,
                    cap = StrokeCap.Round
                )
            }

            // Layered 3D Metallic Ultron Core
            drawMetallicUltronCore(center = center, r = radius * 0.55f, glowColor = coreColor, energy = energy)
        }
    }
}

private fun DrawScope.drawMetallicUltronCore(
    center: Offset,
    r: Float,
    glowColor: Color,
    energy: Float
) {
    // 3D Titanium outer sphere base
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF343844), Color(0xFF161820), Color(0xFF07080B)),
            center = Offset(center.x - r * 0.2f, center.y - r * 0.28f),
            radius = r * 1.15f
        ),
        radius = r,
        center = center
    )
    drawCircle(
        color = glowColor.copy(alpha = 0.65f),
        radius = r,
        center = center,
        style = Stroke(width = 2f)
    )

    // Armored brow & cheek plates (3D layered bevels)
    val leftArmor = Path().apply {
        moveTo(center.x - r * 0.06f, center.y - r * 0.92f)
        lineTo(center.x - r * 0.78f, center.y - r * 0.42f)
        lineTo(center.x - r * 0.85f, center.y + r * 0.16f)
        lineTo(center.x - r * 0.48f, center.y + r * 0.68f)
        lineTo(center.x - r * 0.10f, center.y + r * 0.28f)
        close()
    }
    val rightArmor = Path().apply {
        moveTo(center.x + r * 0.06f, center.y - r * 0.92f)
        lineTo(center.x + r * 0.78f, center.y - r * 0.42f)
        lineTo(center.x + r * 0.85f, center.y + r * 0.16f)
        lineTo(center.x + r * 0.48f, center.y + r * 0.68f)
        lineTo(center.x + r * 0.10f, center.y + r * 0.28f)
        close()
    }
    val plateBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF3E4352), Color(0xFF15171F), Color(0xFF282C36)),
        start = Offset(center.x - r, center.y - r),
        end = Offset(center.x + r, center.y + r)
    )
    drawPath(leftArmor, brush = plateBrush)
    drawPath(rightArmor, brush = plateBrush)
    drawPath(leftArmor, color = Color(0xFF52586A), style = Stroke(width = 1.2f))
    drawPath(rightArmor, color = Color(0xFF52586A), style = Stroke(width = 1.2f))

    // Central cranial energy seam
    drawLine(
        color = glowColor.copy(alpha = 0.9f * energy),
        start = Offset(center.x, center.y - r * 0.90f),
        end = Offset(center.x, center.y - r * 0.18f),
        strokeWidth = 3f,
        cap = StrokeCap.Round
    )

    // Layered glowing eye slits (outer bloom + crimson core + plasma white center)
    val leftEye = Path().apply {
        moveTo(center.x - r * 0.64f, center.y - r * 0.20f)
        lineTo(center.x - r * 0.16f, center.y - r * 0.02f)
        lineTo(center.x - r * 0.24f, center.y + r * 0.12f)
        lineTo(center.x - r * 0.68f, center.y - r * 0.04f)
        close()
    }
    val rightEye = Path().apply {
        moveTo(center.x + r * 0.64f, center.y - r * 0.20f)
        lineTo(center.x + r * 0.16f, center.y - r * 0.02f)
        lineTo(center.x + r * 0.24f, center.y + r * 0.12f)
        lineTo(center.x + r * 0.68f, center.y - r * 0.04f)
        close()
    }

    drawPath(leftEye, color = glowColor.copy(alpha = 0.45f * energy), style = Stroke(width = 7f))
    drawPath(rightEye, color = glowColor.copy(alpha = 0.45f * energy), style = Stroke(width = 7f))
    drawPath(leftEye, color = glowColor.copy(alpha = (0.75f + 0.25f * energy).coerceIn(0f, 1f)))
    drawPath(rightEye, color = glowColor.copy(alpha = (0.75f + 0.25f * energy).coerceIn(0f, 1f)))
    drawPath(leftEye, color = Color.White.copy(alpha = 0.72f * energy), style = Stroke(width = 1.4f))
    drawPath(rightEye, color = Color.White.copy(alpha = 0.72f * energy), style = Stroke(width = 1.4f))

    // Segmented harmonic reactor mouth grille (5 vertical plasma vents)
    for (i in -2..2) {
        val x = center.x + i * r * 0.13f
        val halfH = r * (0.14f - kotlin.math.abs(i) * 0.02f) * (0.7f + 0.3f * energy)
        val yMid = center.y + r * 0.48f
        drawLine(
            color = glowColor.copy(alpha = 0.9f * energy),
            start = Offset(x, yMid - halfH),
            end = Offset(x, yMid + halfH),
            strokeWidth = 4.2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.65f * energy),
            start = Offset(x, yMid - halfH * 0.55f),
            end = Offset(x, yMid + halfH * 0.55f),
            strokeWidth = 1.5f,
            cap = StrokeCap.Round
        )
    }
}
