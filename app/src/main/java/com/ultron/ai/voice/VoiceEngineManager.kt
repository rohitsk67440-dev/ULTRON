package com.ultron.ai.voice

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.ultron.ai.model.SupportedLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Optional hook for future Online HD Male Voice (Edge-TTS / ElevenLabs / OpenAI TTS).
 * Never hardcodes API keys; seamlessly falls back to local tuned male TTS when offline.
 */
interface OnlineHDVoiceProvider {
    val isConfigured: Boolean
    suspend fun synthesizeAndPlay(text: String, language: SupportedLanguage): Boolean
}

data class OnlineHDVoiceConfig(
    val providerName: String = "Local Neural Male",
    val endpointUrl: String = "",
    val enabled: Boolean = false
)

/**
 * Dedicated 24-year-old male voice engine for English (en-IN / en-US),
 * Bengali (bn-BD / bn-IN), and Hindi (hi-IN).
 *
 * Tuned for a sharp, calm, confident young-adult male timbre:
 * - pitch = 0.89f
 * - speechRate = 0.98f
 */
class VoiceEngineManager(
    context: Context,
    private val onlineProvider: OnlineHDVoiceProvider? = null
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeVoiceLabel = MutableStateFlow("24YO MALE CORE (TUNED)")
    val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

    private var onCompleteCallback: (() -> Unit)? = null
    private var pendingSpeak: Triple<String, SupportedLanguage, (() -> Unit)?>? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                tts?.setPitch(MALE_PITCH)
                tts?.setSpeechRate(MALE_SPEECH_RATE)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        mainHandler.post {
                            val cb = onCompleteCallback
                            onCompleteCallback = null
                            cb?.invoke()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        mainHandler.post {
                            val cb = onCompleteCallback
                            onCompleteCallback = null
                            cb?.invoke()
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        mainHandler.post {
                            val cb = onCompleteCallback
                            onCompleteCallback = null
                            cb?.invoke()
                        }
                    }
                })

                pendingSpeak?.let { (text, lang, cb) ->
                    pendingSpeak = null
                    speak(text, lang, cb)
                }
            }
        }
    }

    fun speak(
        rawText: String,
        language: SupportedLanguage,
        onComplete: (() -> Unit)? = null
    ) {
        val cleanedText = sanitizeForNaturalSpeech(rawText)
        if (cleanedText.isBlank()) {
            onComplete?.invoke()
            return
        }

        if (!isInitialized) {
            pendingSpeak = Triple(cleanedText, language, onComplete)
            return
        }

        mainHandler.post {
            onCompleteCallback = onComplete
            selectBestMaleVoice(language)
            tts?.setPitch(MALE_PITCH)
            tts?.setSpeechRate(MALE_SPEECH_RATE)

            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }
            val utteranceId = UUID.randomUUID().toString()
            _isSpeaking.value = true
            tts?.speak(cleanedText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }
    }

    fun interrupt() {
        mainHandler.post {
            onCompleteCallback = null
            _isSpeaking.value = false
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
        }
    }

    fun destroy() {
        mainHandler.post {
            onCompleteCallback = null
            _isSpeaking.value = false
            try {
                tts?.stop()
                tts?.shutdown()
            } catch (_: Exception) {
            }
            tts = null
        }
    }

    /**
     * Removes robotic markdown/punctuation artifacts and adds subtle conversational pacing.
     */
    fun sanitizeForNaturalSpeech(text: String): String {
        return text
            .replace(Regex("[*_`#~|<>\\[\\]{}]"), " ")
            .replace("•", ", ")
            .replace("→", ", ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun selectBestMaleVoice(language: SupportedLanguage) {
        val engine = tts ?: return
        val candidateTags = when (language) {
            SupportedLanguage.ENGLISH -> listOf("en-IN", "en-US", "en-GB")
            SupportedLanguage.BENGALI -> listOf("bn-BD", "bn-IN")
            SupportedLanguage.HINDI -> listOf("hi-IN")
        }

        val availableVoices = try {
            engine.voices.orEmpty()
        } catch (_: Exception) {
            emptySet()
        }

        val bestVoice = findBestMaleVoice(availableVoices, candidateTags)
        if (bestVoice != null) {
            engine.voice = bestVoice
            _activeVoiceLabel.value = "MALE (${bestVoice.locale.toLanguageTag()})"
            return
        }

        for (tag in candidateTags) {
            val locale = Locale.forLanguageTag(tag)
            val res = engine.setLanguage(locale)
            if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                _activeVoiceLabel.value = "MALE ($tag)"
                return
            }
        }
        engine.setLanguage(Locale("en", "IN"))
        _activeVoiceLabel.value = "MALE (FALLBACK)"
    }

    private fun findBestMaleVoice(voices: Set<Voice>, candidateTags: List<String>): Voice? {
        if (voices.isEmpty()) return null
        val maleHints = listOf("male", "iol", "iog", "iom", "rishi", "prabhat", "madhur", "bashkar", "tanmay", "guy", "ryan", "christopher", "en-in-x-ene", "en-in-x-end", "hi-in-x-hid", "bn-bd-x-bdb", "bn-in-x-bin")
        val femaleHints = listOf("female", "samantha", "lekha", "neerja", "swara", "nabanita", "tanisha", "jenny", "aria")

        for (tag in candidateTags) {
            val matching = voices.filter { v ->
                v.locale.toLanguageTag().equals(tag, ignoreCase = true) ||
                    v.locale.language.equals(tag.substringBefore("-"), ignoreCase = true)
            }
            if (matching.isEmpty()) continue

            val scored = matching.sortedByDescending { v ->
                val name = v.name.lowercase()
                var score = v.quality
                if (!v.isNetworkConnectionRequired) score += 150
                if (maleHints.any { name.contains(it) }) score += 500
                if (femaleHints.any { name.contains(it) }) score -= 400
                score
            }
            val top = scored.firstOrNull()
            if (top != null) return top
        }
        return null
    }

    companion object {
        const val MALE_PITCH = 0.89f
        const val MALE_SPEECH_RATE = 0.98f
    }
}
