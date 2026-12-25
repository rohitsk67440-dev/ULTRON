package com.ultron.ai.brain

import android.Manifest
import com.ultron.ai.model.ActionStep
import com.ultron.ai.model.IntentType
import com.ultron.ai.model.ParsedIntent
import com.ultron.ai.model.TaskPlan
import com.ultron.ai.safety.ConfirmationManager

/**
 * Converts a ParsedIntent into a structured TaskPlan with explicit confirmation
 * and permission metadata.
 */
class TaskPlanner(private val confirmationManager: ConfirmationManager) {

    fun createPlan(intent: ParsedIntent): TaskPlan {
        val requiresConfirmation = confirmationManager.requiresConfirmation(intent.type)
        val requiredPermission = when (intent.type) {
            IntentType.CALL_CONTACT -> Manifest.permission.READ_CONTACTS
            IntentType.SEND_MESSAGE -> Manifest.permission.READ_CONTACTS
            else -> null
        }

        val description = when (intent.type) {
            IntentType.OPEN_APP -> "Launch app: ${intent.entities["appName"] ?: "requested"}"
            IntentType.SEARCH_APPS -> "Search installed apps: ${intent.entities["query"] ?: "all"}"
            IntentType.CALL_CONTACT -> "Call ${intent.entities["target"] ?: "contact"}"
            IntentType.SEND_MESSAGE -> "Message ${intent.entities["target"] ?: "recipient"}"
            IntentType.WHATSAPP_SHARE -> "Share via WhatsApp"
            IntentType.SET_ALARM -> "Set alarm for ${intent.entities["hour"]}:${intent.entities["minute"]?.padStart(2, '0')}"
            IntentType.SET_TIMER -> "Start timer (${intent.entities["seconds"]}s)"
            IntentType.CREATE_CALENDAR_EVENT -> "Create calendar event: ${intent.entities["title"]}"
            IntentType.CREATE_NOTE_REMINDER -> "Save note/reminder"
            IntentType.WEB_SEARCH -> "Web search: ${intent.entities["query"]}"
            IntentType.NAVIGATE_MAPS -> "Navigate to ${intent.entities["destination"]}"
            IntentType.OPEN_CAMERA -> "Open camera"
            IntentType.OPEN_GALLERY_FILES -> "Open ${intent.entities["target"] ?: "gallery"}"
            IntentType.READ_NOTIFICATIONS -> "Read recent notifications"
            IntentType.OPEN_SETTINGS -> "Open system settings (${intent.entities["section"] ?: "main"})"
            else -> "Respond to user"
        }

        val step = ActionStep(
            intentType = intent.type,
            description = description,
            parameters = intent.entities,
            requiresConfirmation = requiresConfirmation,
            requiredPermission = requiredPermission
        )

        return TaskPlan(
            summary = description,
            steps = listOf(step),
            spokenPreAnnouncement = description
        )
    }
}
