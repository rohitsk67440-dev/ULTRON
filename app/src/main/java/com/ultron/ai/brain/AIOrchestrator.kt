package com.ultron.ai.brain

import android.Manifest
import android.content.Context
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
import com.ultron.ai.permissions.PermissionManager
import com.ultron.ai.safety.ConfirmationManager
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
    private val taskPlanner = TaskPlanner(confirmationManager)
    private val actionRouter = AndroidActionRouter(context, permissionManager)

    private val _state = MutableStateFlow(AssistantState.IDLE)
    val state: StateFlow<AssistantState> = _state.asStateFlow()

    private val _language = MutableStateFlow(SupportedLanguage.ENGLISH)
    val language: StateFlow<SupportedLanguage> = _language.asStateFlow()

    private val _continuousMode = MutableStateFlow(true)
    val continuousMode: StateFlow<Boolean> = _continuousMode.asStateFlow()

    private val _activePlan = MutableStateFlow<TaskPlan?>(null)
    val activePlan: StateFlow<TaskPlan?> = _activePlan.asStateFlow()

    private val _statusLine = MutableStateFlow("SYSTEMS ONLINE • TAP CORE OR SPEAK")
    val statusLine: StateFlow<String> = _statusLine.asStateFlow()

    private val _lastSpokenTranscript = MutableStateFlow("")
    val lastSpokenTranscript: StateFlow<String> = _lastSpokenTranscript.asStateFlow()

    private val _permissionPromptEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val permissionPromptEvents: SharedFlow<String> = _permissionPromptEvents.asSharedFlow()

    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isSpeaking: StateFlow<Boolean> = speechEngine.isSpeaking
    val rmsLevel: StateFlow<Float> = voiceEngine.rmsLevel
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript

    private var consecutiveTimeouts = 0

    fun setLanguage(lang: SupportedLanguage) {
        _language.value = lang
        actionHistory.addLog("LANG", "LOCALE SET TO ${lang.displayName} (${lang.localeTag})")
        _statusLine.value = "LANGUAGE: ${lang.displayName.uppercase()}"
    }

    fun toggleContinuousMode() {
        _continuousMode.value = !_continuousMode.value
        actionHistory.addLog("VOICE", "CONTINUOUS LOOP: ${if (_continuousMode.value) "ON" else "OFF"}")
    }

    fun startOrInterruptVoice() {
        if (!permissionManager.isRecordAudioGranted()) {
            _statusLine.value = "MICROPHONE PERMISSION REQUIRED"
            actionHistory.addLog("PERM", "REQUESTING RECORD_AUDIO PERMISSION")
            _permissionPromptEvents.tryEmit(Manifest.permission.RECORD_AUDIO)
            return
        }

        // Barge-in: interrupt assistant speech immediately if speaking
        if (_state.value == AssistantState.SPEAKING || speechEngine.isSpeaking.value) {
            speechEngine.interrupt()
            actionHistory.addLog("VOICE", "ASSISTANT SPEECH INTERRUPTED BY USER")
        }

        if (_state.value == AssistantState.LISTENING) {
            pauseListening()
            return
        }

        consecutiveTimeouts = 0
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
        beginListeningInternal()
    }

    fun emergencyStop() {
        voiceEngine.stopListening()
        speechEngine.interrupt()
        confirmationManager.clear()
        _activePlan.value = null
        _state.value = AssistantState.IDLE
        _statusLine.value = "EMERGENCY STOP • ALL VOICE IO HALTED"
        actionHistory.addLog("STOP", "EMERGENCY STOP ACTIVATED", isError = true)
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
        _state.value = AssistantState.LISTENING
        _statusLine.value = "LISTENING (${_language.value.shortCode})..."
        voiceEngine.startListening(
            language = _language.value,
            onResult = { transcript ->
                consecutiveTimeouts = 0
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
        _statusLine.value = "ANALYZING COMMAND..."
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
                        actionHistory.addLog("GUARD", "CONFIRMATION REQUIRED: ${step.description}")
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
        actionHistory.addLog("MIC", humanMsg, isError = errorCode != SpeechRecognizer.ERROR_NO_MATCH)

        if (errorCode == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            _state.value = AssistantState.ERROR
            _statusLine.value = "MICROPHONE PERMISSION REQUIRED"
            _permissionPromptEvents.tryEmit(Manifest.permission.RECORD_AUDIO)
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

    fun destroy() {
        voiceEngine.destroy()
        speechEngine.destroy()
    }
}
