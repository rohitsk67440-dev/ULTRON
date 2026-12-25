package com.ultron.ai.brain.provider

import com.ultron.ai.model.MemoryTurn
import com.ultron.ai.model.ParsedIntent
import com.ultron.ai.model.SupportedLanguage

/**
 * Modular AI provider interface.
 * Starts with LocalDemoAIProvider; future affordable remote API providers
 * can implement this interface without hardcoding API keys.
 */
interface AIProvider {
    val providerName: String
    val isLocalDemo: Boolean

    suspend fun generateSpokenReply(
        utterance: String,
        language: SupportedLanguage,
        parsedIntent: ParsedIntent,
        recentMemory: List<MemoryTurn>
    ): String
}

data class RemoteAIProviderConfig(
    val endpointUrl: String = "",
    val modelName: String = "",
    val enabled: Boolean = false
)
