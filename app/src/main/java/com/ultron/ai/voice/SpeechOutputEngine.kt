package com.ultron.ai.voice

import android.content.Context
import com.ultron.ai.model.SupportedLanguage
import kotlinx.coroutines.flow.StateFlow

/**
 * Delegates speech synthesis to VoiceEngineManager (24-year-old male tuned TTS).
 */
class SpeechOutputEngine(context: Context) {

    val voiceEngineManager = VoiceEngineManager(context)
    val isSpeaking: StateFlow<Boolean> = voiceEngineManager.isSpeaking
    val activeVoiceLabel: StateFlow<String> = voiceEngineManager.activeVoiceLabel

    fun speak(
        text: String,
        language: SupportedLanguage,
        onComplete: (() -> Unit)? = null
    ) {
        voiceEngineManager.speak(text, language, onComplete)
    }

    fun interrupt() {
        voiceEngineManager.interrupt()
    }

    fun destroy() {
        voiceEngineManager.destroy()
    }
}
