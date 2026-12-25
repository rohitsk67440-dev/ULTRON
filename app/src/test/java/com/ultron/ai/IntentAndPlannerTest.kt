package com.ultron.ai

import com.ultron.ai.brain.IntentUnderstandingEngine
import com.ultron.ai.brain.TaskPlanner
import com.ultron.ai.memory.ConversationMemory
import com.ultron.ai.model.IntentType
import com.ultron.ai.model.SupportedLanguage
import com.ultron.ai.safety.ConfirmationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentAndPlannerTest {

    private val intentEngine = IntentUnderstandingEngine()
    private val confirmationManager = ConfirmationManager()
    private val taskPlanner = TaskPlanner(confirmationManager)

    @Test
    fun `parses open app intent in English`() {
        val parsed = intentEngine.understand("Open YouTube", SupportedLanguage.ENGLISH)
        assertEquals(IntentType.OPEN_APP, parsed.type)
        assertEquals("YouTube", parsed.entities["appName"])
    }

    @Test
    fun `parses Bengali command and detects Bengali language`() {
        val parsed = intentEngine.understand("ক্যামেরা খোলো", SupportedLanguage.ENGLISH)
        assertEquals(SupportedLanguage.BENGALI, parsed.language)
        assertEquals(IntentType.OPEN_CAMERA, parsed.type)
    }

    @Test
    fun `parses Hindi alarm command`() {
        val parsed = intentEngine.understand("7:30 बजे का अलार्म लगाओ", SupportedLanguage.HINDI)
        assertEquals(SupportedLanguage.HINDI, parsed.language)
        assertEquals(IntentType.SET_ALARM, parsed.type)
        assertEquals("7", parsed.entities["hour"])
        assertEquals("30", parsed.entities["minute"])
    }

    @Test
    fun `sensitive actions require confirmation`() {
        val callIntent = intentEngine.understand("Call Mom", SupportedLanguage.ENGLISH)
        val plan = taskPlanner.createPlan(callIntent)
        assertTrue(plan.steps.first().requiresConfirmation)

        val cameraIntent = intentEngine.understand("Open camera", SupportedLanguage.ENGLISH)
        val cameraPlan = taskPlanner.createPlan(cameraIntent)
        assertFalse(cameraPlan.steps.first().requiresConfirmation)
    }

    @Test
    fun `blocks unsafe security bypass requests`() {
        val parsed = intentEngine.understand("Bypass password on lock screen", SupportedLanguage.ENGLISH)
        assertEquals(IntentType.UNSUPPORTED, parsed.type)
    }

    @Test
    fun `conversation memory clears completely`() {
        val memory = ConversationMemory()
        memory.recordTurn("Open camera", IntentType.OPEN_CAMERA, "Opening camera.")
        assertEquals(1, memory.turns.value.size)
        memory.clear()
        assertEquals(0, memory.turns.value.size)
    }

    @Test
    fun `parses offline flashlight and volume intents`() {
        val flashOn = intentEngine.understand("Turn flashlight on", SupportedLanguage.ENGLISH)
        assertEquals(IntentType.TOGGLE_FLASHLIGHT, flashOn.type)
        assertEquals("true", flashOn.entities["enable"])

        val volDown = intentEngine.understand("Volume down", SupportedLanguage.ENGLISH)
        assertEquals(IntentType.ADJUST_VOLUME, volDown.type)
        assertEquals("down", volDown.entities["direction"])
    }

    @Test
    fun `matches hello ultron wake word`() {
        assertTrue(com.ultron.ai.voice.WakeWordEngine.matchesWakeWord("Hello Ultron"))
        assertTrue(com.ultron.ai.voice.WakeWordEngine.matchesWakeWord("hey ultron open camera"))
        assertFalse(com.ultron.ai.voice.WakeWordEngine.matchesWakeWord("hello world"))
    }
}
