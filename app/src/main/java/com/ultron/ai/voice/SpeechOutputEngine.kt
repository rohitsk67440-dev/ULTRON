package com.ultron.ai.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.ultron.ai.model.SupportedLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Natural Text-To-Speech output engine with multilingual locale support (English, Bengali, Hindi),
 * speech interruption, and completion callbacks for continuous two-way conversation.
 */
class SpeechOutputEngine(context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var onCompleteCallback: (() -> Unit)? = null
    private var pendingSpeak: Triple<String, SupportedLanguage, (() -> Unit)?>? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                tts?.setSpeechRate(1.02f)
                tts?.setPitch(0.92f)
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
        text: String,
        language: SupportedLanguage,
        onComplete: (() -> Unit)? = null
    ) {
        if (text.isBlank()) {
            onComplete?.invoke()
            return
        }

        if (!isInitialized) {
            pendingSpeak = Triple(text, language, onComplete)
            return
        }

        mainHandler.post {
            onCompleteCallback = onComplete
            applyLanguage(language)
            val utteranceId = UUID.randomUUID().toString()
            _isSpeaking.value = true
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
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

    private fun applyLanguage(language: SupportedLanguage) {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(language.localeTag)
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
    }
}
