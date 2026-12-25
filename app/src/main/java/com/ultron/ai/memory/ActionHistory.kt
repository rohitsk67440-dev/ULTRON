package com.ultron.ai.memory

import com.ultron.ai.model.ActionHistoryItem
import com.ultron.ai.model.IntentType
import com.ultron.ai.model.SystemLogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks executed phone actions and concise HUD system telemetry logs.
 */
class ActionHistory(private val maxEntries: Int = 50) {
    private val _history = MutableStateFlow<List<ActionHistoryItem>>(emptyList())
    val history: StateFlow<List<ActionHistoryItem>> = _history.asStateFlow()

    private val _logs = MutableStateFlow<List<SystemLogEntry>>(
        listOf(
            SystemLogEntry(tag = "CORE", message = "INITIALIZING ULTRON OS v7.0..."),
            SystemLogEntry(tag = "SYSTEM", message = "VOICE-FIRST PIPELINE ONLINE"),
            SystemLogEntry(tag = "SAFETY", message = "PRIVACY & PERMISSION GUARD ACTIVE")
        )
    )
    val logs: StateFlow<List<SystemLogEntry>> = _logs.asStateFlow()

    fun recordAction(
        intentType: IntentType,
        commandSummary: String,
        outcome: String,
        succeeded: Boolean
    ) {
        val item = ActionHistoryItem(
            intentType = intentType,
            commandSummary = commandSummary,
            outcome = outcome,
            succeeded = succeeded
        )
        _history.value = (listOf(item) + _history.value).take(maxEntries)
        addLog(
            tag = if (succeeded) "ACTION" else "WARN",
            message = "$commandSummary -> $outcome",
            isError = !succeeded
        )
    }

    fun addLog(tag: String, message: String, isError: Boolean = false) {
        val entry = SystemLogEntry(tag = tag, message = message.uppercase(), isError = isError)
        _logs.value = (_logs.value + entry).takeLast(maxEntries)
    }

    fun clearAll() {
        _history.value = emptyList()
        _logs.value = listOf(
            SystemLogEntry(tag = "PRIVACY", message = "MEMORY & ACTION HISTORY WIPED")
        )
    }
}
