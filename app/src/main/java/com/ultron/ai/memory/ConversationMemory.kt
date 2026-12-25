package com.ultron.ai.memory

import com.ultron.ai.model.IntentType
import com.ultron.ai.model.MemoryTurn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local-only short-term spoken conversation memory.
 * Never transmits data externally; supports instant deletion for privacy.
 */
class ConversationMemory(private val maxTurns: Int = 20) {
    private val _turns = MutableStateFlow<List<MemoryTurn>>(emptyList())
    val turns: StateFlow<List<MemoryTurn>> = _turns.asStateFlow()

    fun recordTurn(spokenInput: String, intentType: IntentType, spokenResponse: String) {
        val updated = (_turns.value + MemoryTurn(
            spokenInput = spokenInput,
            intentType = intentType,
            spokenResponse = spokenResponse
        )).takeLast(maxTurns)
        _turns.value = updated
    }

    fun getRecentContext(limit: Int = 5): List<MemoryTurn> = _turns.value.takeLast(limit)

    fun clear() {
        _turns.value = emptyList()
    }
}
