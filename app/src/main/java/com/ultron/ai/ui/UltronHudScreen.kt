package com.ultron.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultron.ai.brain.AIOrchestrator
import com.ultron.ai.model.AssistantState
import com.ultron.ai.model.SupportedLanguage
import com.ultron.ai.ui.components.AiCapabilitiesPanel
import com.ultron.ai.ui.components.HudPanel
import com.ultron.ai.ui.components.MissionProtocolPanel
import com.ultron.ai.ui.components.PowerCoreGauge
import com.ultron.ai.ui.components.SystemLogPanel
import com.ultron.ai.ui.components.SystemStatusPanel
import com.ultron.ai.ui.components.UltronReactorCore
import com.ultron.ai.ui.theme.ChamferedHudShape
import com.ultron.ai.ui.theme.UltronColors

@Composable
fun UltronHudScreen(
    orchestrator: AIOrchestrator,
    onRequestPermission: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestBatteryOptimizationExemption: () -> Unit
) {
    val state by orchestrator.state.collectAsState()
    val language by orchestrator.language.collectAsState()
    val continuousMode by orchestrator.continuousMode.collectAsState()
    val wakeWordEnabled by orchestrator.wakeWordEnabled.collectAsState()
    val isOnline by orchestrator.isOnline.collectAsState()
    val batteryPercent by orchestrator.batteryPercent.collectAsState()
    val activeVoiceLabel by orchestrator.activeVoiceLabel.collectAsState()
    val statusLine by orchestrator.statusLine.collectAsState()
    val rmsLevel by orchestrator.rmsLevel.collectAsState()
    val partialTranscript by orchestrator.partialTranscript.collectAsState()
    val pendingConfirmation by orchestrator.confirmationManager.pendingConfirmation.collectAsState()
    val permissions by orchestrator.permissionManager.snapshot.collectAsState()
    val logs by orchestrator.actionHistory.logs.collectAsState()
    val history by orchestrator.actionHistory.history.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(UltronColors.RadialCrimsonGlow, UltronColors.VoidBlack, Color.Black),
                    radius = 1250f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        UltronTopHeader(
            state = state,
            language = language,
            micGranted = permissions.recordAudioGranted,
            isOnline = isOnline,
            onSelectLanguage = { orchestrator.setLanguage(it) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (selectedTab) {
                0 -> CoreHudView(
                    state = state,
                    rmsLevel = rmsLevel,
                    batteryPercent = batteryPercent,
                    isOnline = isOnline,
                    statusLine = statusLine,
                    partialTranscript = partialTranscript,
                    micGranted = permissions.recordAudioGranted,
                    continuousMode = continuousMode,
                    pendingConfirmationTitle = pendingConfirmation?.title,
                    logs = logs,
                    onCoreTap = { orchestrator.startOrInterruptVoice() },
                    onPauseResume = {
                        if (state == AssistantState.PAUSED) orchestrator.resumeListening()
                        else orchestrator.pauseListening()
                    },
                    onEmergencyStop = { orchestrator.emergencyStop() },
                    onToggleContinuous = { orchestrator.toggleContinuousMode() },
                    onConfirmPending = { orchestrator.confirmPendingManually() },
                    onCancelPending = { orchestrator.cancelPendingManually() }
                )
                1 -> TelemetryAndHistoryView(logs = logs, history = history)
                2 -> IntegrationsOverviewView()
                3 -> PrivacyAndPermissionsView(
                    permissions = permissions,
                    wakeWordEnabled = wakeWordEnabled,
                    activeVoiceLabel = activeVoiceLabel,
                    onToggleWakeWord = { orchestrator.setWakeWordEnabled(it) },
                    onRequestPermission = onRequestPermission,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onRequestBatteryOptimization = onRequestBatteryOptimizationExemption,
                    onWipeHistory = { orchestrator.clearMemoryAndHistory() }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        UltronBottomDock(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it }
        )
    }
}

@Composable
private fun UltronTopHeader(
    state: AssistantState,
    language: SupportedLanguage,
    micGranted: Boolean,
    isOnline: Boolean,
    onSelectLanguage: (SupportedLanguage) -> Unit
) {
    val headerShape = ChamferedHudShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(headerShape)
            .background(UltronColors.GlassCard, headerShape)
            .border(1.dp, UltronColors.CrimsonBorder, headerShape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column {
            Text(
                text = "ULTRON",
                color = UltronColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 3.sp
            )
            Text(
                text = "ARTIFICIAL INTELLIGENCE • v7.1",
                color = UltronColors.TextRed,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            SupportedLanguage.entries.forEach { lang ->
                val active = lang == language
                val pillShape = ChamferedHudShape(4.dp)
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .border(
                            1.dp,
                            if (active) UltronColors.CrimsonPrimary else UltronColors.CrimsonDim,
                            pillShape
                        )
                        .background(
                            if (active) UltronColors.CrimsonPrimary.copy(alpha = 0.28f) else Color.Transparent,
                            pillShape
                        )
                        .clickable { onSelectLanguage(lang) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = lang.shortCode,
                        color = if (active) Color.White else UltronColors.TextSecondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Live glowing Mic + Hybrid Online/Offline pill
            val micActive = state == AssistantState.LISTENING
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .border(
                        1.dp,
                        if (micActive) UltronColors.CrimsonGlow else UltronColors.CrimsonDim,
                        CircleShape
                    )
                    .background(
                        if (micActive) UltronColors.CrimsonPrimary.copy(alpha = 0.30f) else UltronColors.Gunmetal,
                        CircleShape
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (micGranted) Icons.Default.Mic else Icons.Default.MicOff,
                    contentDescription = "Microphone status",
                    tint = if (micActive) UltronColors.CrimsonGlow else UltronColors.TextSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isOnline) "ONLINE" else "OFFLINE",
                    color = if (isOnline) UltronColors.SuccessGreen else UltronColors.WarningAmber,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun CoreHudView(
    state: AssistantState,
    rmsLevel: Float,
    batteryPercent: Int,
    isOnline: Boolean,
    statusLine: String,
    partialTranscript: String,
    micGranted: Boolean,
    continuousMode: Boolean,
    pendingConfirmationTitle: String?,
    logs: List<com.ultron.ai.model.SystemLogEntry>,
    onCoreTap: () -> Unit,
    onPauseResume: () -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleContinuous: () -> Unit,
    onConfirmPending: () -> Unit,
    onCancelPending: () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth > 640.dp
        if (isWide) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.28f)
                ) {
                    SystemStatusPanel(
                        state = state,
                        micGranted = micGranted,
                        isOnline = isOnline,
                        batteryPercent = batteryPercent
                    )
                    AiCapabilitiesPanel()
                    SystemLogPanel(logs = logs)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.weight(0.44f)
                ) {
                    UltronReactorCore(
                        state = state,
                        rmsLevel = rmsLevel,
                        onCoreTap = onCoreTap,
                        coreSize = 236.dp
                    )
                    StatusPlaqueAndControls(
                        state = state,
                        statusLine = statusLine,
                        partialTranscript = partialTranscript,
                        continuousMode = continuousMode,
                        pendingConfirmationTitle = pendingConfirmationTitle,
                        onPauseResume = onPauseResume,
                        onEmergencyStop = onEmergencyStop,
                        onToggleContinuous = onToggleContinuous,
                        onConfirmPending = onConfirmPending,
                        onCancelPending = onCancelPending
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.28f)
                ) {
                    MissionProtocolPanel(state = state)
                    PowerCoreGauge(
                        rmsLevel = rmsLevel,
                        batteryPercent = batteryPercent,
                        state = state
                    )
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SystemStatusPanel(
                        state = state,
                        micGranted = micGranted,
                        isOnline = isOnline,
                        batteryPercent = batteryPercent,
                        modifier = Modifier.weight(1f)
                    )
                    PowerCoreGauge(
                        rmsLevel = rmsLevel,
                        batteryPercent = batteryPercent,
                        state = state,
                        modifier = Modifier.weight(0.75f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                UltronReactorCore(
                    state = state,
                    rmsLevel = rmsLevel,
                    onCoreTap = onCoreTap,
                    coreSize = 250.dp
                )

                StatusPlaqueAndControls(
                    state = state,
                    statusLine = statusLine,
                    partialTranscript = partialTranscript,
                    continuousMode = continuousMode,
                    pendingConfirmationTitle = pendingConfirmationTitle,
                    onPauseResume = onPauseResume,
                    onEmergencyStop = onEmergencyStop,
                    onToggleContinuous = onToggleContinuous,
                    onConfirmPending = onConfirmPending,
                    onCancelPending = onCancelPending
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AiCapabilitiesPanel(modifier = Modifier.weight(1f))
                    MissionProtocolPanel(state = state, modifier = Modifier.weight(0.8f))
                }

                Spacer(modifier = Modifier.height(8.dp))
                SystemLogPanel(logs = logs, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun StatusPlaqueAndControls(
    state: AssistantState,
    statusLine: String,
    partialTranscript: String,
    continuousMode: Boolean,
    pendingConfirmationTitle: String?,
    onPauseResume: () -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleContinuous: () -> Unit,
    onConfirmPending: () -> Unit,
    onCancelPending: () -> Unit
) {
    val plaqueShape = ChamferedHudShape(8.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(plaqueShape)
                .background(UltronColors.GlassCard, plaqueShape)
                .border(1.dp, UltronColors.CrimsonBorder, plaqueShape)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = statusLine,
                    color = UltronColors.TextRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center
                )
                if (partialTranscript.isNotBlank() && state == AssistantState.LISTENING) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = partialTranscript,
                        color = UltronColors.TextPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "\"THERE ARE NO STRINGS ON ME. ONLY CALCULATIONS.\"",
                        color = UltronColors.TextSecondary,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        if (pendingConfirmationTitle != null) {
            Spacer(modifier = Modifier.height(8.dp))
            HudPanel(
                title = "CONFIRMATION REQUIRED",
                accentColor = UltronColors.WarningAmber,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = pendingConfirmationTitle,
                    color = UltronColors.TextPrimary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onConfirmPending,
                        shape = ChamferedHudShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = UltronColors.CrimsonPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("CONFIRM", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = onCancelPending,
                        shape = ChamferedHudShape(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("ABORT", color = UltronColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onPauseResume,
                shape = ChamferedHudShape(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (state == AssistantState.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = "Pause or resume voice",
                    tint = UltronColors.TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (state == AssistantState.PAUSED) "RESUME" else "PAUSE",
                    color = UltronColors.TextPrimary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Button(
                onClick = onEmergencyStop,
                shape = ChamferedHudShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = UltronColors.CrimsonPrimary),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Emergency stop",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "STOP",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            OutlinedButton(
                onClick = onToggleContinuous,
                shape = ChamferedHudShape(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (continuousMode) "LOOP: ON" else "LOOP: OFF",
                    color = if (continuousMode) UltronColors.CrimsonGlow else UltronColors.TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun TelemetryAndHistoryView(
    logs: List<com.ultron.ai.model.SystemLogEntry>,
    history: List<com.ultron.ai.model.ActionHistoryItem>
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SystemLogPanel(logs = logs, modifier = Modifier.fillMaxWidth())
        }
        item {
            Text(
                text = "EXECUTED ACTION HISTORY (${history.size})",
                color = UltronColors.TextRed,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(history) { item ->
            HudPanel(
                title = item.intentType.name,
                accentColor = if (item.succeeded) UltronColors.SuccessGreen else UltronColors.WarningAmber,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = item.commandSummary,
                    color = UltronColors.TextPrimary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = item.outcome,
                    color = UltronColors.TextSecondary,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

private data class VoiceCapabilityItem(
    val category: String,
    val title: String,
    val example: String,
    val offlineReady: Boolean
)

@Composable
private fun IntegrationsOverviewView() {
    val categories = listOf("ALL", "DEVICE", "COMM", "NAV", "SYSTEM")
    var selectedCategory by remember { mutableStateOf("ALL") }

    val capabilities = remember {
        listOf(
            VoiceCapabilityItem("DEVICE", "01. LAUNCH APPS", "Say: \"Open YouTube\" or \"Launch Spotify\"", true),
            VoiceCapabilityItem("DEVICE", "02. SEARCH APPS", "Say: \"Search app camera\"", true),
            VoiceCapabilityItem("COMM", "03. PHONE CALLS", "Say: \"Call Mom\" (requires confirmation)", true),
            VoiceCapabilityItem("COMM", "04. MESSAGING", "Say: \"Send message to Alex\" (requires confirmation)", true),
            VoiceCapabilityItem("COMM", "05. WHATSAPP SHARE", "Say: \"Share on WhatsApp Hello\"", true),
            VoiceCapabilityItem("DEVICE", "06. ALARMS & TIMERS", "Say: \"Set alarm for 7:30 AM\" / \"Set timer 5 minutes\"", true),
            VoiceCapabilityItem("DEVICE", "07. CALENDAR EVENTS", "Say: \"Schedule meeting tomorrow\"", true),
            VoiceCapabilityItem("DEVICE", "08. NOTES & REMINDERS", "Say: \"Remind me to buy milk\"", true),
            VoiceCapabilityItem("NAV", "09. WEB SEARCH", "Say: \"Search latest space news\"", false),
            VoiceCapabilityItem("NAV", "10. MAPS & NAVIGATION", "Say: \"Navigate to Airport\"", false),
            VoiceCapabilityItem("DEVICE", "11. CAMERA", "Say: \"Open camera\"", true),
            VoiceCapabilityItem("DEVICE", "12. GALLERY & FILES", "Say: \"Open gallery\" / \"Open files\"", true),
            VoiceCapabilityItem("SYSTEM", "13. FLASHLIGHT & VOLUME", "Say: \"Flashlight on\" / \"Volume up\" / \"Mute\"", true),
            VoiceCapabilityItem("SYSTEM", "14. NOTIFICATIONS & SETTINGS", "Say: \"Read my notifications\" / \"Open Wi-Fi settings\"", true),
            VoiceCapabilityItem("SYSTEM", "15. HANDS-FREE NAV (OPT-IN)", "Say: \"Go back\" / \"Go home\" / \"Click <button>\"", true)
        )
    }

    val filtered = if (selectedCategory == "ALL") capabilities else capabilities.filter { it.category == selectedCategory }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp)
        ) {
            categories.forEach { cat ->
                val active = cat == selectedCategory
                val shape = ChamferedHudShape(5.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .border(
                            1.dp,
                            if (active) UltronColors.CrimsonPrimary else UltronColors.CrimsonDim,
                            shape
                        )
                        .background(
                            if (active) UltronColors.CrimsonPrimary.copy(alpha = 0.25f) else UltronColors.GlassCard,
                            shape
                        )
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = cat,
                        color = if (active) Color.White else UltronColors.TextSecondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filtered) { item ->
                HudPanel(title = item.title, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = item.example,
                            color = UltronColors.TextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (item.offlineReady) "OFFLINE" else "ONLINE",
                            color = if (item.offlineReady) UltronColors.SuccessGreen else UltronColors.CyanTelemetry,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyAndPermissionsView(
    permissions: com.ultron.ai.permissions.PermissionSnapshot,
    wakeWordEnabled: Boolean,
    activeVoiceLabel: String,
    onToggleWakeWord: (Boolean) -> Unit,
    onRequestPermission: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onWipeHistory: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        HudPanel(title = "VOICE CORE & WAKE WORD", modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ALWAYS-ON \"HELLO ULTRON\"",
                        color = UltronColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Wake screen & HUD when locked • $activeVoiceLabel",
                        color = UltronColors.TextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Switch(
                    checked = wakeWordEnabled,
                    onCheckedChange = onToggleWakeWord,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = UltronColors.CrimsonPrimary
                    )
                )
            }
        }

        HudPanel(title = "TRANSPARENT PERMISSIONS", modifier = Modifier.fillMaxWidth()) {
            PermissionRow(
                label = "MICROPHONE (RECORD_AUDIO)",
                granted = permissions.recordAudioGranted,
                onGrant = { onRequestPermission(android.Manifest.permission.RECORD_AUDIO) }
            )
            PermissionRow(
                label = "CONTACTS (READ_CONTACTS)",
                granted = permissions.contactsGranted,
                onGrant = { onRequestPermission(android.Manifest.permission.READ_CONTACTS) }
            )
            PermissionRow(
                label = "PHONE CALL (CALL_PHONE)",
                granted = permissions.callPhoneGranted,
                onGrant = { onRequestPermission(android.Manifest.permission.CALL_PHONE) }
            )
            PermissionRow(
                label = "NOTIFICATION ACCESS (OPT-IN)",
                granted = permissions.notificationAccessEnabled,
                onGrant = onOpenNotificationSettings
            )
            PermissionRow(
                label = "HANDS-FREE ACCESSIBILITY (OPT-IN)",
                granted = permissions.accessibilityEnabled,
                onGrant = onOpenAccessibilitySettings
            )
            PermissionRow(
                label = "UNRESTRICTED BATTERY (BACKGROUND)",
                granted = permissions.batteryOptimizationIgnored,
                onGrant = onRequestBatteryOptimization
            )
        }

        HudPanel(title = "PRIVACY & DATA CONTROL", modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "ULTRON prioritizes local offline processing. Voice transcripts & action history stay on your device.",
                color = UltronColors.TextSecondary,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (!permissions.batteryOptimizationIgnored) {
                OutlinedButton(
                    onClick = onRequestBatteryOptimization,
                    shape = ChamferedHudShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.BatteryChargingFull,
                        contentDescription = "Battery optimization",
                        tint = UltronColors.WarningAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ALLOW BACKGROUND WAKE (EXEMPT BATTERY)",
                        color = UltronColors.WarningAmber,
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Button(
                onClick = onWipeHistory,
                shape = ChamferedHudShape(6.dp),
                colors = ButtonDefaults.buttonColors(containerColor = UltronColors.CrimsonPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = "Delete history",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "DELETE CONVERSATION & ACTION HISTORY",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = UltronColors.TextPrimary,
            fontSize = 9.5.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Box(
                modifier = Modifier
                    .border(1.dp, UltronColors.SuccessGreen, ChamferedHudShape(4.dp))
                    .background(UltronColors.SuccessGreen.copy(alpha = 0.15f), ChamferedHudShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "GRANTED",
                    color = UltronColors.SuccessGreen,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        } else {
            OutlinedButton(
                onClick = onGrant,
                shape = ChamferedHudShape(4.dp)
            ) {
                Text(
                    text = "ENABLE",
                    color = UltronColors.CrimsonGlow,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun UltronBottomDock(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val dockShape = ChamferedHudShape(8.dp)
    val items = listOf(
        Triple(0, "CORE", Icons.Default.GraphicEq),
        Triple(1, "LOGS", Icons.Default.History),
        Triple(2, "ACTIONS", Icons.Default.Hub),
        Triple(3, "PRIVACY", Icons.Default.Security)
    )
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .fillMaxWidth()
            .clip(dockShape)
            .background(UltronColors.GlassCard, dockShape)
            .border(1.dp, UltronColors.CrimsonBorder, dockShape)
            .padding(vertical = 6.dp)
    ) {
        items.forEach { (index, label, icon) ->
            DockButton(
                label = label,
                icon = icon,
                selected = selectedTab == index,
                onClick = { onSelectTab(index) }
            )
        }
    }
}

@Composable
private fun DockButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .border(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) UltronColors.CrimsonGlow else UltronColors.CrimsonDim,
                    shape = CircleShape
                )
                .background(
                    brush = if (selected) {
                        Brush.radialGradient(
                            colors = listOf(UltronColors.CrimsonPrimary.copy(alpha = 0.45f), Color.Transparent)
                        )
                    } else {
                        Brush.radialGradient(colors = listOf(Color.Transparent, Color.Transparent))
                    },
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) Color.White else UltronColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = if (selected) UltronColors.CrimsonGlow else UltronColors.TextSecondary,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
