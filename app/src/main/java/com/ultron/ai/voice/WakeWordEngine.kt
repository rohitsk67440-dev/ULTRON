package com.ultron.ai.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Lightweight always-on "Hello Ultron" wake-word engine.
 * Uses local AudioRecord VAD energy gating so it does NOT hammer Android's cloud
 * SpeechRecognizer in a tight loop, and uses exponential backoff (1.5s -> 3s -> 6s)
 * with EXTRA_PREFER_OFFLINE when verifying the hotword.
 */
class WakeWordEngine(
    private val context: Context,
    private val onWakeWordDetected: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var vadJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var recognizer: SpeechRecognizer? = null
    private var isVerifyingHotword = false
    private var backoffMs = 1500L

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun start() {
        if (_isRunning.value) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        _isRunning.value = true
        backoffMs = 1500L

        vadJob = scope.launch {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            } catch (_: Exception) {
                _isRunning.value = false
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                _isRunning.value = false
                return@launch
            }

            audioRecord = recorder
            val buffer = ShortArray(minBuf / 2)
            try {
                recorder.startRecording()
            } catch (_: Exception) {
                recorder.release()
                _isRunning.value = false
                return@launch
            }

            while (isActive && _isRunning.value) {
                if (isVerifyingHotword) {
                    delay(300)
                    continue
                }
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val rms = computeRms(buffer, read)
                    if (rms > VAD_ENERGY_THRESHOLD) {
                        isVerifyingHotword = true
                        try {
                            recorder.stop()
                        } catch (_: Exception) {
                        }
                        triggerOfflineHotwordCheck {
                            scope.launch {
                                delay(backoffMs)
                                if (_isRunning.value) {
                                    try {
                                        recorder.startRecording()
                                    } catch (_: Exception) {
                                    }
                                }
                                isVerifyingHotword = false
                            }
                        }
                    }
                }
                delay(80)
            }

            try {
                recorder.stop()
                recorder.release()
            } catch (_: Exception) {
            }
            audioRecord = null
        }
    }

    fun stop() {
        _isRunning.value = false
        vadJob?.cancel()
        vadJob = null
        mainHandler.post {
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Exception) {
            }
            recognizer = null
        }
    }

    private fun triggerOfflineHotwordCheck(onDone: () -> Unit) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onDone()
                return@post
            }
            try {
                recognizer?.destroy()
                recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {}
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                ?.lowercase()
                                .orEmpty()
                            if (matchesWakeWord(partial)) {
                                backoffMs = 1500L
                                recognizer?.cancel()
                                onWakeWordDetected()
                                onDone()
                            }
                        }

                        override fun onResults(results: Bundle?) {
                            backoffMs = 1500L
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                            if (matches.any { matchesWakeWord(it.lowercase()) }) {
                                onWakeWordDetected()
                            }
                            onDone()
                        }

                        override fun onError(error: Int) {
                            backoffMs = (backoffMs * 2).coerceAtMost(6000L)
                            onDone()
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                }
                recognizer?.startListening(intent)
            } catch (_: Exception) {
                backoffMs = (backoffMs * 2).coerceAtMost(6000L)
                onDone()
            }
        }
    }

    private fun computeRms(samples: ShortArray, count: Int): Double {
        var sum = 0.0
        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sum += s * s
        }
        return sqrt(sum / count)
    }

    companion object {
        private const val VAD_ENERGY_THRESHOLD = 1400.0

        fun matchesWakeWord(text: String): Boolean {
            val lower = text.lowercase()
            return lower.contains("hello ultron") ||
                lower.contains("hey ultron") ||
                lower.contains("ok ultron") ||
                lower.contains("হ্যালো আল্ট্রন") ||
                lower.contains("हेलो अल्ट्रॉन")
        }
    }
}
