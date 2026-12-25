package com.ultron.ai.brain

import android.Manifest
import android.content.Context
import android.os.BatteryManager
import android.speech.SpeechRecognizer
import com.ultron.ai.actions.AndroidActionRouter
import com.ultron.ai.brain.provider.AIProvider
import com.ultron.ai.brain.provider.LocalDemoAIProvider
import com.ultron.ai.integrations.notifications.UltronNotificationListenerService
import com.ultron.ai.memory.ActionHistory
import com.ultron.ai.memory.ConversationMemory
import com.ultron.ai.model.ActionResult
import com.ultron.ai.model.AssistantState
import com.ultron.ai.model.IntentType
import com.ultron.ai.model.SupportedLanguage
import com.ultron.ai.model.TaskPlan
import com.ultron.ai.network.NetworkMonitor
import com.ultron.ai.permissions.PermissionManager
import com.ultron.ai.safety.ConfirmationManager
import com.ultron.ai.service.UltronForegroundService
import com.ultron.ai.voice.SpeechOutputEngine
import com.ultron.ai.voice.VoiceRecognitionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Central voice-first orchestrator:
 * VOICE IN -> AI UNDERSTANDING -> PHONE ACTION -> VOICE OUT -> AUTO-LISTEN
 * Includes Error 11 exponential backoff + offline fallback, hybrid Online/Offline awareness,
 * and always-on "Hello Ultron" wake service integration.
 */
class AIOrchestrator(
    private val context: Context,
    val permissionManager: PermissionManager = PermissionManager(context),
    val conversationMemory: ConversationMemory = ConversationMemory(),
    val actionHistory: ActionHistory = ActionHistory(),
    val confirmationManager: ConfirmationManager = ConfirmationManager(),
    private val intentEngine: IntentUnderstandingEngine = IntentUnderstandingEngine(),
    private val aiProvider: AIProvider = LocalDemoAIProvider()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val voiceEngine = VoiceRecognitionEngine(context)
    val speechEngine = SpeechOutputEngine(context)
    val networkMonitor = NetworkMonitor(context)
    private val taskPlanner = TaskPlanner(confirmationManager)
    private val actionRouter = AndroidActionRouter(context, permissionManager)

    private val _state = MutableStateFlow(AssistantState.IDLE)
    val state: StateFlow<AssistantState> = _state.asStateFlow()

    private val _language = MutableStateFlow(SupportedLanguage.ENGLISH)
    val language: StateFlow<SupportedLanguage> = _language.asStateFlow()

    private val _continuousMode = MutableStateFlow(true)
    val continuousMode: StateFlow<Boolean> = _continuousMode.asStateFlow()

    private val _wakeWordEnabled = MutableStateFlow(false)
    val wakeWordEnabled: StateFlow<Boolean> = _wakeWordEnabled.asStateFlow()

    private val _batteryPercent = MutableStateFlow(readBatteryPercent())
    val batteryPercent: StateFlow<Int> = _batteryPercent.asStateFlow()

    private val _activePlan = MutableStateFlow<TaskPlan?>(null)
    val activePlan: StateFlow<TaskPlan?> = _activePlan.asStateFlow()

    private val _statusLine = MutableStateFlow("SYSTEMS ONLINE • TAP CORE OR SAY HELLO ULTRON")
    val statusLine: StateFlow<String> = _statusLine.asStateFlow()

    private val _lastSpokenTranscript = MutableStateFlow("")
    val lastSpokenTranscript: StateFlow<String> = _lastSpokenTranscript.asStateFlow()

    private val _permissionPromptEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val permissionPromptEvents: SharedFlow<String> = _permissionPromptEvents.asSharedFlow()

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = speechEngine.isSpeaking
    val rmsLevel: StateFlow<Float> = voiceEngine.rmsLevel
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val activeVoiceLabel: StateFlow<String> = speechEngine.activeVoiceLabel

    private var consecutiveTimeouts = 0
    private var errorBackoffMs = 1500L
    private var forceOfflineSpeech = false

    fun refreshTelemetry() {
        _batteryPercent.value = readBatteryPercent()
        permissionManager.refresh()
    }

    fun setLanguage(lang: SupportedLanguage) {
        _language.value = lang
        actionHistory.addLog("LANG", "LOCALE SET TO ${lang.displayName} (${lang.localeTag})")
        _statusLine.value = "LANGUAGE: ${lang.displayName.uppercase()}"
    }

    fun toggleContinuousMode() {
        _continuousMode.value = !_continuousMode.value
        actionHistory.addLog("VOICE", "CONTINUOUS LOOP: ${if (_continuousMode.value) "ON" else "OFF"}")
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        if (enabled && !permissionManager.isRecordAudioGranted()) {
            _permissionPromptEvents.tryEmit(Manifest.permission.RECORD_AUDIO)
            return
        }
        _wakeWordEnabled.value = enabled
        if (enabled) {
            UltronForegroundService.start(context)
            actionHistory.addLog("WAKE", "ALWAYS-ON 'HELLO ULTRON' SERVICE STARTED")
        } else {
            UltronForegroundService.stop(context)
            actionHistory.addLog("WAKE", "ALWAYS-ON WAKE SERVICE STOPPED")
        }
    }

    fun onWakeTriggered() {
        actionHistory.addLog("WAKE", "HOTWORD 'HELLO ULTRON' DETECTED")
        _statusLine.value = "WAKE WORD DETECTED • LISTENING"
        if (permissionManager.isRecordAudioGranted()) {
            consecutiveTimeouts = 0
            beginListeningInternal()
        }
    }

    fun startOrInterruptVoice() {
        if (!permissionManager.isRecordAudioGranted()) {
            _statusLine.value = "MICROPHONE PERMISSION REQUIRED"
            actionHistory.addLog("ERROR", "RECORD_AUDIO PERMISSION REQUIRED", isError = true)
            _permissionPromptEvents.tryEmit(Manifest.permission.RECORD_AUDIO)
            return
        }

        if (_state.value == AssistantState.SPEAKING || speechEngine.isSpeaking.value) {
            speechEngine.interrupt()
            actionHistory.addLog("VOICE", "ASSISTANT SPEECH INTERRUPTED BY USER")
        }

        if (_state.value == AssistantState.LISTENING) {
            pauseListening()
            return
        }

        consecutiveTimeouts = 0
        errorBackoffMs = 1500L
        beginListeningInternal()
    }

    fun pauseListening() {
        voiceEngine.stopListening()
        speechEngine.interrupt()
        _state.value = AssistantState.PAUSED
        _statusLine.value = "VOICE PAUSED • TAP CORE TO RESUME"
        actionHistory.addLog("VOICE", "PAUSED BY USER")
    }

    fun resumeListening() {
        if (!permissionManager.isRecordAudioGranted()) {
            _permissionPromptEvents.tryEmit(Manifest.permission.RECORD_AUDIO)
            return
        }
        consecutiveTimeouts = 0
        errorBackoffMs = 1500L
        beginListeningInternal()
    }

    fun emergencyStop() {
        voiceEngine.stopListening()
        speechEngine.interrupt()
        confirmationManager.clear()
        _activePlan.value = null
        _state.value = AssistantState.IDLE
        _statusLine.value = "EMERGENCY STOP • ALL VOICE IO HALTED"
        actionHistory.addLog("ERROR", "EMERGENCY STOP ACTIVATED", isError = true)
    }

    fun confirmPendingManually() {
        val pending = confirmationManager.consumePending() ?: return
        scope.launch {
            executeStepAndRespond(pending.actionStep, pending.plan, _language.value)
        }
    }

    fun cancelPendingManually() {
        confirmationManager.clear()
        _activePlan.value = null
        val msg = when (_language.value) {
            SupportedLanguage.BENGALI -> "ঠিক আছে, কাজটি বাতিল করা হয়েছে।"
            SupportedLanguage.HINDI -> "ठीक है, कार्य रद्द कर दिया गया है।"
            SupportedLanguage.ENGLISH -> "Action cancelled."
        }
        speakAndAutoListen(msg, _language.value)
    }

    fun clearMemoryAndHistory() {
        conversationMemory.clear()
        actionHistory.clearAll()
        UltronNotificationListenerService.clearCachedNotifications()
        _lastSpokenTranscript.value = ""
        _activePlan.value = null
        _statusLine.value = "PRIVACY WIPE COMPLETE"
    }

    private fun beginListeningInternal() {
        _batteryPercent.value = readBatteryPercent()
        val preferOffline = forceOfflineSpeech || !networkMonitor.isOnline.value
        _state.value = AssistantState.LISTENING
        _statusLine.value = if (preferOffline) {
            "LISTENING (${_language.value.shortCode} • OFFLINE)..."
        } else {
            "LISTENING (${_language.value.shortCode})..."
        }
        voiceEngine.startListening(
            language = _language.value,
            preferOffline = preferOffline,
            onResult = { transcript ->
                consecutiveTimeouts = 0
                errorBackoffMs = 1500L
                forceOfflineSpeech = false
                handleVoiceInput(transcript)
            },
            onError = { errorCode, humanMsg ->
                handleRecognitionError(errorCode, humanMsg)
            }
        )
    }

    private fun handleVoiceInput(transcript: String) {
        _lastSpokenTranscript.value = transcript
        _state.value = AssistantState.THINKING
        _statusLine.value = "PROCESSING COMMAND..."
        actionHistory.addLog("VOICE_IN", transcript)

        scope.launch {
            val awaitingConfirmation = confirmationManager.pendingConfirmation.value != null
            val parsed = intentEngine.understand(
                utterance = transcript,
                selectedLanguage = _language.value,
                awaitingConfirmation = awaitingConfirmation
            )
            if (parsed.language != _language.value) {
                _language.value = parsed.language
            }

            when (parsed.type) {
                IntentType.STOP_ASSISTANT -> {
                    emergencyStop()
                    return@launch
                }
                IntentType.CONFIRM_ACTION -> {
                    val pending = confirmationManager.consumePending()
                    if (pending != null) {
                        executeStepAndRespond(pending.actionStep, pending.plan, parsed.language)
                    } else {
                        speakAndAutoListen("Nothing is awaiting confirmation.", parsed.language)
                    }
                    return@launch
                }
                IntentType.CANCEL_ACTION -> {
                    cancelPendingManually()
                    return@launch
                }
                IntentType.CONVERSATIONAL, IntentType.UNSUPPORTED, IntentType.UNKNOWN -> {
                    val reply = aiProvider.generateSpokenReply(
                        utterance = transcript,
                        language = parsed.language,
                        parsedIntent = parsed,
                        recentMemory = conversationMemory.getRecentContext()
                    )
                    conversationMemory.recordTurn(transcript, parsed.type, reply)
                    actionHistory.recordAction(parsed.type, transcript, "SPOKEN REPLY", true)
                    speakAndAutoListen(reply, parsed.language)
                    return@launch
                }
                else -> {
                    val plan = taskPlanner.createPlan(parsed)
                    _activePlan.value = plan
                    val step = plan.steps.first()

                    if (step.requiresConfirmation) {
                        val req = confirmationManager.requestConfirmation(step, plan, parsed.language)
                        _state.value = AssistantState.AWAITING_CONFIRMATION
                        _statusLine.value = "AWAITING CONFIRMATION"
                        actionHistory.addLog("ACTION", "CONFIRMATION REQUIRED: ${step.description}")
                        speechEngine.speak(req.spokenPrompt, parsed.language) {
                            if (_continuousMode.value && _state.value != AssistantState.PAUSED) {
                                beginListeningInternal()
                            }
                        }
                    } else {
                        executeStepAndRespond(step, plan, parsed.language, transcript)
                    }
                }
            }
        }
    }

    private fun executeStepAndRespond(
        step: com.ultron.ai.model.ActionStep,
        plan: TaskPlan,
        language: SupportedLanguage,
        rawTranscript: String = step.description
    ) {
        val result: ActionResult = actionRouter.execute(step, language)
        _activePlan.value = null
        actionHistory.recordAction(
            intentType = step.intentType,
            commandSummary = plan.summary,
            outcome = result.telemetryMessage,
            succeeded = result.success
        )
        conversationMemory.recordTurn(rawTranscript, step.intentType, result.spokenResponse)

        if (result.requiresPermission != null) {
            _permissionPromptEvents.tryEmit(result.requiresPermission)
        }

        speakAndAutoListen(result.spokenResponse, language)
    }

    private fun speakAndAutoListen(text: String, language: SupportedLanguage) {
        _state.value = AssistantState.SPEAKING
        _statusLine.value = "SPEAKING (${language.shortCode})..."
        speechEngine.speak(text, language) {
            if (_continuousMode.value && _state.value != AssistantState.PAUSED && _state.value != AssistantState.IDLE) {
                scope.launch {
                    delay(250)
                    if (_state.value != AssistantState.PAUSED && _state.value != AssistantState.IDLE) {
                        beginListeningInternal()
                    }
                }
            } else if (_state.value != AssistantState.PAUSED) {
                _state.value = AssistantState.IDLE
                _statusLine.value = "SYSTEMS ONLINE • TAP CORE TO SPEAK"
            }
        }
    }

    private fun handleRecognitionError(errorCode: Int, humanMsg: String) {
        val isError11 = errorCode == 11 || errorCode == SpeechRecognizer.ERROR_NETWORK || errorCode == SpeechRecognizer.ERROR_SERVER
        actionHistory.addLog("ERROR", humanMsg, isError = errorCode != SpeechRecognizer.ERROR_NO_MATCH)

        if (errorCode == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            _state.value = AssistantState.ERROR
            _statusLine.value = "MICROPHONE PERMISSION REQUIRED"
            _permissionPromptEvents.tryEmit(Manifest.permission.RECORD_AUDIO)
            return
        }

        if (isError11) {
            forceOfflineSpeech = true
            val delayMs = errorBackoffMs
            errorBackoffMs = (errorBackoffMs * 2).coerceAtMost(6000L)
            _statusLine.value = "OFFLINE FALLBACK RETRY IN ${delayMs / 1000.0}S"
            scope.launch {
                delay(delayMs)
                if (_state.value != AssistantState.PAUSED && _state.value != AssistantState.IDLE) {
                    beginListeningInternal()
                }
            }
            return
        }

        val isBenignTimeout = errorCode == SpeechRecognizer.ERROR_NO_MATCH ||
            errorCode == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

        if (isBenignTimeout && _continuousMode.value && consecutiveTimeouts < 2) {
            consecutiveTimeouts++
            _statusLine.value = "RE-ARMING MICROPHONE..."
            scope.launch {
                delay(350)
                if (_state.value != AssistantState.PAUSED && _state.value != AssistantState.IDLE) {
                    beginListeningInternal()
                }
            }
        } else {
            _state.value = AssistantState.IDLE
            _statusLine.value = humanMsg.uppercase()
        }
    }

    private fun readBatteryPercent(): Int {
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        } catch (_: Exception) {
            100
        }
    }

    fun destroy() {
        networkMonitor.destroy()
        voiceEngine.destroy()
        speechEngine.destroy()
    }
}
