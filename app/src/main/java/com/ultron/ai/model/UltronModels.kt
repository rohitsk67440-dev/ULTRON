package com.ultron.ai.model

import java.util.UUID

enum class AssistantState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    AWAITING_CONFIRMATION,
    PAUSED,
    ERROR
}

enum class SupportedLanguage(
    val localeTag: String,
    val displayName: String,
    val shortCode: String
) {
    ENGLISH("en-US", "English", "EN"),
    BENGALI("bn-BD", "বাংলা", "BN"),
    HINDI("hi-IN", "हिन्दी", "HI")
}

enum class IntentType {
    OPEN_APP,
    SEARCH_APPS,
    CALL_CONTACT,
    SEND_MESSAGE,
    WHATSAPP_SHARE,
    SET_ALARM,
    SET_TIMER,
    CREATE_CALENDAR_EVENT,
    CREATE_NOTE_REMINDER,
    WEB_SEARCH,
    NAVIGATE_MAPS,
    OPEN_CAMERA,
    OPEN_GALLERY_FILES,
    READ_NOTIFICATIONS,
    OPEN_SETTINGS,
    TOGGLE_FLASHLIGHT,
    ADJUST_VOLUME,
    NAVIGATE_DEVICE,
    ACCESSIBILITY_CLICK,
    CONFIRM_ACTION,
    CANCEL_ACTION,
    STOP_ASSISTANT,
    CONVERSATIONAL,
    UNSUPPORTED,
    UNKNOWN
}

data class ParsedIntent(
    val type: IntentType,
    val rawUtterance: String,
    val language: SupportedLanguage,
    val entities: Map<String, String> = emptyMap(),
    val confidence: Float = 0.0f
)

data class ActionStep(
    val id: String = UUID.randomUUID().toString(),
    val intentType: IntentType,
    val description: String,
    val parameters: Map<String, String> = emptyMap(),
    val requiresConfirmation: Boolean = false,
    val requiredPermission: String? = null
)

data class TaskPlan(
    val id: String = UUID.randomUUID().toString(),
    val summary: String,
    val steps: List<ActionStep>,
    val spokenPreAnnouncement: String
)

data class ConfirmationRequest(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val spokenPrompt: String,
    val actionStep: ActionStep,
    val plan: TaskPlan
)

data class ActionResult(
    val success: Boolean,
    val spokenResponse: String,
    val telemetryMessage: String,
    val requiresPermission: String? = null,
    val needsNotificationAccess: Boolean = false
)

data class SystemLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val tag: String,
    val message: String,
    val isError: Boolean = false
)

data class ActionHistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val intentType: IntentType,
    val commandSummary: String,
    val outcome: String,
    val succeeded: Boolean
)

data class MemoryTurn(
    val timestampMillis: Long = System.currentTimeMillis(),
    val spokenInput: String,
    val intentType: IntentType,
    val spokenResponse: String
)
