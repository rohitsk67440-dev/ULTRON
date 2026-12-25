package com.ultron.ai.safety

import com.ultron.ai.model.ActionStep
import com.ultron.ai.model.ConfirmationRequest
import com.ultron.ai.model.IntentType
import com.ultron.ai.model.SupportedLanguage
import com.ultron.ai.model.TaskPlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ensures sensitive actions (calling, sending SMS, sharing on WhatsApp)
 * never execute without explicit user confirmation.
 */
class ConfirmationManager {
    private val _pendingConfirmation = MutableStateFlow<ConfirmationRequest?>(null)
    val pendingConfirmation: StateFlow<ConfirmationRequest?> = _pendingConfirmation.asStateFlow()

    fun requiresConfirmation(intentType: IntentType): Boolean {
        return when (intentType) {
            IntentType.CALL_CONTACT,
            IntentType.SEND_MESSAGE,
            IntentType.WHATSAPP_SHARE -> true
            else -> false
        }
    }

    fun requestConfirmation(step: ActionStep, plan: TaskPlan, language: SupportedLanguage): ConfirmationRequest {
        val prompt = buildConfirmationPrompt(step, language)
        val request = ConfirmationRequest(
            title = step.description,
            spokenPrompt = prompt,
            actionStep = step,
            plan = plan
        )
        _pendingConfirmation.value = request
        return request
    }

    fun consumePending(): ConfirmationRequest? {
        val current = _pendingConfirmation.value
        _pendingConfirmation.value = null
        return current
    }

    fun clear() {
        _pendingConfirmation.value = null
    }

    private fun buildConfirmationPrompt(step: ActionStep, language: SupportedLanguage): String {
        val target = step.parameters["target"] ?: step.parameters["recipient"] ?: ""
        return when (language) {
            SupportedLanguage.BENGALI -> when (step.intentType) {
                IntentType.CALL_CONTACT -> "আপনি কি $target-কে কল করতে চান? হ্যাঁ বা না বলুন।"
                IntentType.SEND_MESSAGE -> "আপনি কি $target-কে মেসেজ পাঠাতে চান? হ্যাঁ বা না বলুন।"
                IntentType.WHATSAPP_SHARE -> "আপনি কি হোয়াটসঅ্যাপে এটি শেয়ার করতে চান? হ্যাঁ বা না বলুন।"
                else -> "আপনি কি এই কাজটি নিশ্চিত করতে চান? হ্যাঁ বা না বলুন।"
            }
            SupportedLanguage.HINDI -> when (step.intentType) {
                IntentType.CALL_CONTACT -> "क्या आप $target को कॉल करना चाहते हैं? हाँ या नहीं बोलें।"
                IntentType.SEND_MESSAGE -> "क्या आप $target को संदेश भेजना चाहते हैं? हाँ या नहीं बोलें।"
                IntentType.WHATSAPP_SHARE -> "क्या आप इसे व्हाट्सएप पर साझा करना चाहते हैं? हाँ या नहीं बोलें।"
                else -> "क्या आप इस कार्य की पुष्टि करते हैं? हाँ या नहीं बोलें।"
            }
            SupportedLanguage.ENGLISH -> when (step.intentType) {
                IntentType.CALL_CONTACT -> "Confirming call to $target. Should I proceed? Say yes or no."
                IntentType.SEND_MESSAGE -> "Confirming message to $target. Should I open messaging? Say yes or no."
                IntentType.WHATSAPP_SHARE -> "Confirming WhatsApp share. Should I proceed? Say yes or no."
                else -> "Please confirm: ${step.description}. Say yes or no."
            }
        }
    }
}
