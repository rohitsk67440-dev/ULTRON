package com.ultron.ai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.ultron.ai.ui.theme.UltronColors

@Composable
fun UltronHudScreen(
    orchestrator: AIOrchestrator,
    onRequestPermission: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val state by orchestrator.state.collectAsState()
    val language by orchestrator.language.collectAsState()
    val continuousMode by orchestrator.continuousMode.collectAsState()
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
                    colors = listOf(Color(0xFF1A0508), UltronColors.VoidBlack, Color.Black),
                    radius = 1200f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Top HUD Header
        UltronTopHeader(
            state = state,
            language = language,
            micGranted = permissions.recordAudioGranted,
            onSelectLanguage = { orchestrator.setLanguage(it) }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Main HUD Content Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> CoreHudView(
                    state = state,
                    rmsLevel = rmsLevel,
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
                    onRequestPermission = onRequestPermission,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onWipeHistory = { orchestrator.clearMemoryAndHistory() }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom Sci-Fi HUD Navigation Dock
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
    onSelectLanguage: (SupportedLanguage) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.8.dp, UltronColors.CrimsonBorder, RoundedCornerShape(4.dp))
            .background(UltronColors.PanelDark, RoundedCornerShape(4.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column {
            Text(
                text = "ULTRON",
                color = UltronColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 3.sp
            )
            Text(
                text = "ARTIFICIAL INTELLIGENCE • v7.0",
                color = UltronColors.TextRed,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Language pills (EN / BN / HI)
            SupportedLanguage.entries.forEach { lang ->
                val active = lang == language
                Box(
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (active) UltronColors.CrimsonPrimary else UltronColors.CrimsonDim,
                            RoundedCornerShape(3.dp)
                        )
                        .background(
                            if (active) UltronColors.CrimsonPrimary.copy(alpha = 0.25f) else Color.Transparent,
                            RoundedCornerShape(3.dp)
                        )
                        .clickable { onSelectLanguage(lang) }
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = lang.shortCode,
                        color = if (active) Color.White else UltronColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Transparent Microphone Status Indicator
            val micActive = state == AssistantState.LISTENING
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .border(
                        1.dp,
                        if (micActive) UltronColors.CrimsonGlow else UltronColors.CrimsonDim,
                        RoundedCornerShape(12.dp)
                    )
                    .background(
                        if (micActive) UltronColors.CrimsonPrimary.copy(alpha = 0.28f) else UltronColors.Gunmetal,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (micGranted) Icons.Default.Mic else Icons.Default.MicOff,
                    contentDescription = "Microphone status",
                    tint = if (micActive) UltronColors.CrimsonGlow else UltronColors.TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (micActive) "LIVE" else state.name.take(5),
                    color = if (micActive) Color.White else UltronColors.TextSecondary,
                    fontSize = 9.sp,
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
                // Left HUD Column
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.28f)
                ) {
                    SystemStatusPanel(state = state, micGranted = micGranted)
                    AiCapabilitiesPanel()
                    SystemLogPanel(logs = logs)
                }

                // Center Reactor Core + Plaque + Controls
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.weight(0.44f)
                ) {
                    UltronReactorCore(
                        state = state,
                        rmsLevel = rmsLevel,
                        onCoreTap = onCoreTap,
                        coreSize = 240.dp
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

                // Right HUD Column
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(0.28f)
                ) {
                    MissionProtocolPanel(state = state)
                    PowerCoreGauge(rmsLevel = rmsLevel, state = state)
                }
            }
        } else {
            // Portrait Phone HUD Layout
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
                        modifier = Modifier.weight(1f)
                    )
                    PowerCoreGauge(
                        rmsLevel = rmsLevel,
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        // Minimal accessibility-friendly status plaque (NO chat bubbles)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, UltronColors.CrimsonBorder, RoundedCornerShape(4.dp))
                .background(UltronColors.PanelDark, RoundedCornerShape(4.dp))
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

        // Sensitive Action Confirmation Banner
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
                        colors = ButtonDefaults.buttonColors(containerColor = UltronColors.CrimsonPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("CONFIRM", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = onCancelPending,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("ABORT", color = UltronColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Voice Control Bar: Pause/Resume, Emergency Stop, Auto-Listen Loop
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onPauseResume,
                shape = RoundedCornerShape(4.dp),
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
                shape = RoundedCornerShape(4.dp),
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
                shape = RoundedCornerShape(4.dp),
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
                accentColor = if (item.succeeded) UltronColors.CrimsonPrimary else UltronColors.WarningAmber,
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

@Composable
private fun IntegrationsOverviewView() {
    val capabilities = listOf(
        "01. LAUNCH APPS" to "Say: \"Open YouTube\" or \"Launch Spotify\"",
        "02. SEARCH APPS" to "Say: \"Search app camera\"",
        "03. PHONE CALLS" to "Say: \"Call Mom\" (requires confirmation)",
        "04. MESSAGING" to "Say: \"Send message to Alex\" (requires confirmation)",
        "05. WHATSAPP SHARE" to "Say: \"Share on WhatsApp Hello\"",
        "06. ALARMS & TIMERS" to "Say: \"Set alarm for 7:30 AM\" / \"Set timer 5 minutes\"",
        "07. CALENDAR EVENTS" to "Say: \"Schedule meeting tomorrow\"",
        "08. NOTES & REMINDERS" to "Say: \"Remind me to buy milk\"",
        "09. WEB SEARCH" to "Say: \"Search latest space news\"",
        "10. MAPS & NAVIGATION" to "Say: \"Navigate to Airport\"",
        "11. CAMERA" to "Say: \"Open camera\"",
        "12. GALLERY & FILES" to "Say: \"Open gallery\" / \"Open files\"",
        "13. NOTIFICATIONS" to "Say: \"Read my notifications\" (opt-in)",
        "14. SYSTEM SETTINGS" to "Say: \"Open Wi-Fi settings\" / \"Open Bluetooth\""
    )
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(capabilities) { (title, example) ->
            HudPanel(title = title, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = example,
                    color = UltronColors.TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun PrivacyAndPermissionsView(
    permissions: com.ultron.ai.permissions.PermissionSnapshot,
    onRequestPermission: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onWipeHistory: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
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
        }

        HudPanel(title = "PRIVACY & DATA CONTROL", modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "ULTRON runs in Local Demo Mode. No voice transcripts or contacts are sent to external servers.",
                color = UltronColors.TextSecondary,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onWipeHistory,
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
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
        if (granted) {
            Text(
                text = "GRANTED",
                color = UltronColors.SuccessGreen,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        } else {
            OutlinedButton(onClick = onGrant) {
                Text(
                    text = "GRANT",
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
            .border(0.8.dp, UltronColors.CrimsonBorder, RoundedCornerShape(4.dp))
            .background(UltronColors.PanelDark, RoundedCornerShape(4.dp))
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
                .size(34.dp)
                .border(
                    1.dp,
                    if (selected) UltronColors.CrimsonPrimary else UltronColors.CrimsonDim,
                    CircleShape
                )
                .background(
                    if (selected) UltronColors.CrimsonPrimary.copy(alpha = 0.25f) else Color.Transparent,
                    CircleShape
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
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
