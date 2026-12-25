package com.ultron.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultron.ai.model.AssistantState
import com.ultron.ai.model.SystemLogEntry
import com.ultron.ai.ui.theme.ChamferedHudShape
import com.ultron.ai.ui.theme.UltronColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HudPanel(
    title: String,
    modifier: Modifier = Modifier,
    accentColor: Color = UltronColors.CrimsonPrimary,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = ChamferedHudShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(UltronColors.GlassCard, shape)
            .border(1.dp, accentColor.copy(alpha = 0.72f), shape)
            .padding(11.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                color = UltronColors.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.5.sp
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        content()
    }
}

@Composable
fun SystemStatusPanel(
    state: AssistantState,
    micGranted: Boolean,
    isOnline: Boolean,
    batteryPercent: Int,
    modifier: Modifier = Modifier
) {
    HudPanel(title = "SYSTEM STATUS", modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Canvas(modifier = Modifier.size(40.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension / 2f
                drawCircle(UltronColors.CrimsonPrimary.copy(alpha = 0.7f), r, c, style = Stroke(1.5f))
                drawCircle(UltronColors.CrimsonPrimary.copy(alpha = 0.35f), r * 0.58f, c, style = Stroke(1f))
                drawLine(UltronColors.CrimsonPrimary, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1f)
                drawLine(UltronColors.CrimsonPrimary, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1f)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HudKeyValue("POWER CORE", "$batteryPercent%")
                HudKeyValue("SYSTEMS", if (state == AssistantState.PAUSED) "PAUSED" else "ONLINE")
                HudKeyValue("NETWORK", if (isOnline) "ONLINE" else "OFFLINE")
                HudKeyValue("THREATS", "NONE")
                HudKeyValue("MIC", if (micGranted) "AUTHORIZED" else "LOCKED")
                HudKeyValue("STATE", state.name)
            }
        }
    }
}

@Composable
private fun HudKeyValue(key: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = key,
            color = UltronColors.TextSecondary,
            fontSize = 8.5.sp,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = value,
            color = UltronColors.TextRed,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun AiCapabilitiesPanel(modifier: Modifier = Modifier) {
    HudPanel(title = "AI CAPABILITIES", modifier = modifier) {
        CapabilityBar("INTENT ENGINE", 1.0f)
        CapabilityBar("ACTION ROUTER", 1.0f)
        CapabilityBar("MALE VOICE", 0.98f)
        CapabilityBar("WAKE GUARD", 0.95f)
    }
}

@Composable
private fun CapabilityBar(label: String, progress: Float) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = UltronColors.TextSecondary,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(84.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .background(UltronColors.Gunmetal)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(4.dp)
                    .background(UltronColors.CrimsonPrimary)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "${(progress * 100).toInt()}%",
            color = UltronColors.TextPrimary,
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun MissionProtocolPanel(
    state: AssistantState,
    modifier: Modifier = Modifier
) {
    HudPanel(title = "MISSION PROTOCOL", modifier = modifier) {
        ProtocolStep("→ LISTEN", state == AssistantState.LISTENING)
        ProtocolStep("→ UNDERSTAND", state == AssistantState.THINKING)
        ProtocolStep("→ ACTIVATE", state == AssistantState.AWAITING_CONFIRMATION)
        ProtocolStep("→ RESPOND", state == AssistantState.SPEAKING)
    }
}

@Composable
private fun ProtocolStep(label: String, active: Boolean) {
    Text(
        text = label,
        color = if (active) UltronColors.CrimsonGlow else UltronColors.TextSecondary,
        fontSize = 9.sp,
        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.padding(vertical = 1.dp)
    )
}

@Composable
fun PowerCoreGauge(
    rmsLevel: Float,
    batteryPercent: Int,
    state: AssistantState,
    modifier: Modifier = Modifier
) {
    HudPanel(title = "POWER CORE", modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            Canvas(modifier = Modifier.size(80.dp)) {
                val stroke = 7.dp.toPx()
                val segments = 12
                val sweep = 22f
                val gap = (360f / segments) - sweep
                val filledSegments = ((batteryPercent / 100f) * segments).toInt().coerceIn(1, segments)
                for (i in 0 until segments) {
                    val active = state != AssistantState.PAUSED && i < filledSegments
                    drawArc(
                        color = if (active) UltronColors.CrimsonPrimary else UltronColors.CrimsonDim.copy(alpha = 0.45f),
                        startAngle = i * (sweep + gap) - 90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (state == AssistantState.PAUSED) "HOLD" else "$batteryPercent%",
                    color = UltronColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "RMS ${(rmsLevel * 100).toInt()}%",
                    color = UltronColors.TextRed,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
fun SystemLogPanel(
    logs: List<SystemLogEntry>,
    modifier: Modifier = Modifier
) {
    val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    HudPanel(title = "SYSTEM TELEMETRY", modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            logs.takeLast(5).forEach { entry ->
                val time = formatter.format(Date(entry.timestampMillis))
                val tagColor = when (entry.tag) {
                    "WAKE" -> UltronColors.WarningAmber
                    "VOICE_IN" -> UltronColors.CyanTelemetry
                    "ACTION" -> UltronColors.SuccessGreen
                    "ERROR", "WARN" -> UltronColors.CrimsonGlow
                    else -> UltronColors.TextRed
                }
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = UltronColors.TextSecondary)) {
                            append("$time ")
                        }
                        withStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.Bold)) {
                            append("[${entry.tag}] ")
                        }
                        withStyle(SpanStyle(color = if (entry.isError) UltronColors.CrimsonGlow else UltronColors.TextPrimary)) {
                            append(entry.message)
                        }
                    },
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
