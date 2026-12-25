package com.ultron.ai.brain

import com.ultron.ai.model.IntentType
import com.ultron.ai.model.ParsedIntent
import com.ultron.ai.model.SupportedLanguage

/**
 * Rule + NLP hybrid intent understanding engine supporting English, Bengali, and Hindi.
 */
class IntentUnderstandingEngine {

    fun understand(
        utterance: String,
        selectedLanguage: SupportedLanguage,
        awaitingConfirmation: Boolean = false
    ): ParsedIntent {
        val text = utterance.trim()
        val lower = text.lowercase()
        val detectedLang = detectLanguage(text, selectedLanguage)

        if (awaitingConfirmation) {
            if (isAffirmative(lower)) {
                return ParsedIntent(IntentType.CONFIRM_ACTION, text, detectedLang, confidence = 0.98f)
            }
            if (isNegative(lower)) {
                return ParsedIntent(IntentType.CANCEL_ACTION, text, detectedLang, confidence = 0.98f)
            }
        }

        // Emergency stop / pause voice commands
        if (matchesAny(lower, listOf("stop listening", "emergency stop", "stop ultron", "shut down", "থামো", "বন্ধ করো", "रुको", "बंद करो"))) {
            return ParsedIntent(IntentType.STOP_ASSISTANT, text, detectedLang, confidence = 0.95f)
        }

        // Restricted / unsafe requests (never bypass Android security)
        if (matchesAny(lower, listOf("bypass password", "hack", "unlock without", "grant permission silently", "record secretly", "spy"))) {
            return ParsedIntent(IntentType.UNSUPPORTED, text, detectedLang, confidence = 0.95f)
        }

        // Offline Device Toggles: Flashlight
        if (matchesAny(lower, listOf("flashlight", "torch", "flash on", "flash off", "টর্চ", "ফ্ল্যাশ", "टॉर्च", "फ्लैश"))) {
            val enable = !matchesAny(lower, listOf("off", "disable", "বন্ধ", "बंद"))
            return ParsedIntent(IntentType.TOGGLE_FLASHLIGHT, text, detectedLang, mapOf("enable" to enable.toString()), 0.92f)
        }

        // Offline Device Toggles: Volume
        if (matchesAny(lower, listOf("volume up", "increase volume", "louder", "volume down", "decrease volume", "quieter", "mute", "ভলিউম", "आवाज़", "वॉल्यूम"))) {
            val direction = when {
                matchesAny(lower, listOf("mute", "silent", "মিউট", "म्यूट")) -> "mute"
                matchesAny(lower, listOf("down", "decrease", "quieter", "lower", "কমাও", "कम")) -> "down"
                else -> "up"
            }
            return ParsedIntent(IntentType.ADJUST_VOLUME, text, detectedLang, mapOf("direction" to direction), 0.9f)
        }

        // Hands-free Accessibility Navigation
        if (matchesAny(lower, listOf("go back", "go home", "recent apps", "recents", "ব্যাক", "হোম", "वापस", "होम"))) {
            val nav = when {
                lower.contains("home") || lower.contains("হোম") || lower.contains("होम") -> "home"
                lower.contains("recent") -> "recents"
                else -> "back"
            }
            return ParsedIntent(IntentType.NAVIGATE_DEVICE, text, detectedLang, mapOf("action" to nav), 0.9f)
        }

        if (matchesAny(lower, listOf("click ", "tap ", "press "))) {
            val target = extractAfterKeywords(text, listOf("click", "tap", "press"))
            if (target.isNotBlank()) {
                return ParsedIntent(IntentType.ACCESSIBILITY_CLICK, text, detectedLang, mapOf("target" to target), 0.86f)
            }
        }

        // 1. Notifications
        if (matchesAny(lower, listOf("notification", "notifications", "নোটিফিকেশন", "नोटिफिकेशन", "संदेश पढ़ो"))) {
            return ParsedIntent(IntentType.READ_NOTIFICATIONS, text, detectedLang, confidence = 0.9f)
        }

        // 2. Camera
        if (matchesAny(lower, listOf("open camera", "take a photo", "take photo", "selfie", "camera", "ক্যামেরা", "ছবি তোলো", "कैमरा", "फोटो"))) {
            return ParsedIntent(IntentType.OPEN_CAMERA, text, detectedLang, confidence = 0.9f)
        }

        // 3. Gallery & Files
        if (matchesAny(lower, listOf("gallery", "photos", "files", "file manager", "গ্যালারি", "ফাইল", "गैलरी", "फ़ाइल"))) {
            val target = if (lower.contains("file") || lower.contains("ফাইল") || lower.contains("फ़ाइल")) "files" else "gallery"
            return ParsedIntent(IntentType.OPEN_GALLERY_FILES, text, detectedLang, mapOf("target" to target), 0.9f)
        }

        // 4. Settings shortcuts
        if (matchesAny(lower, listOf("settings", "wifi", "wi-fi", "bluetooth", "display settings", "sound settings", "সেটিংস", "ওয়াইফাই", "ब्लूटूथ", "सेटिंग्स"))) {
            val section = when {
                lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("ওয়াইফাই") -> "wifi"
                lower.contains("bluetooth") || lower.contains("ब्लूटूथ") -> "bluetooth"
                lower.contains("display") -> "display"
                lower.contains("sound") -> "sound"
                else -> "main"
            }
            return ParsedIntent(IntentType.OPEN_SETTINGS, text, detectedLang, mapOf("section" to section), 0.88f)
        }

        // 5. WhatsApp sharing
        if (matchesAny(lower, listOf("whatsapp", "হোয়াটসঅ্যাপ", "व्हाट्सएप"))) {
            val message = extractAfterKeywords(text, listOf("whatsapp", "send on whatsapp", "share on whatsapp", "হোয়াটসঅ্যাপে", "व्हाट्सएप पर"))
                .ifBlank { text }
            return ParsedIntent(IntentType.WHATSAPP_SHARE, text, detectedLang, mapOf("message" to message, "target" to "WhatsApp"), 0.88f)
        }

        // 6. Phone Call
        if (matchesAny(lower, listOf("call ", "dial ", "phone ", "কল করো", "ফোন করো", "कॉल करो", "फ़ोन करो"))) {
            val target = extractAfterKeywords(text, listOf("call", "dial", "phone", "কল করো", "ফোন করো", "कॉल करो", "फ़ोन करो"))
            return ParsedIntent(IntentType.CALL_CONTACT, text, detectedLang, mapOf("target" to target), 0.9f)
        }

        // 7. SMS / Messaging
        if (matchesAny(lower, listOf("send message", "send sms", "text ", "message ", "মেসেজ", "संदेश", "मैसेज"))) {
            val target = extractAfterKeywords(text, listOf("send message to", "send sms to", "message to", "text", "message", "মেসেজ পাঠাও", "संदेश भेजें"))
            return ParsedIntent(IntentType.SEND_MESSAGE, text, detectedLang, mapOf("target" to target, "body" to ""), 0.86f)
        }

        // 8. Alarm
        if (matchesAny(lower, listOf("alarm", "wake me", "অ্যালার্ম", "अलार्म"))) {
            val (hour, minute) = extractTime(lower)
            return ParsedIntent(
                IntentType.SET_ALARM,
                text,
                detectedLang,
                mapOf("hour" to hour.toString(), "minute" to minute.toString(), "label" to "ULTRON Alarm"),
                0.9f
            )
        }

        // 9. Timer
        if (matchesAny(lower, listOf("timer", "countdown", "টাইমার", "टाइमर"))) {
            val seconds = extractDurationSeconds(lower)
            return ParsedIntent(
                IntentType.SET_TIMER,
                text,
                detectedLang,
                mapOf("seconds" to seconds.toString(), "label" to "ULTRON Timer"),
                0.9f
            )
        }

        // 10. Calendar Event
        if (matchesAny(lower, listOf("calendar", "schedule meeting", "add event", "appointment", "ক্যালেন্ডার", "মিটিং", "कैलेंडर", "मीटिंग"))) {
            val title = extractAfterKeywords(text, listOf("schedule", "add event", "calendar", "meeting", "event", "মিটিং", "मीटिंग"))
                .ifBlank { "ULTRON Event" }
            return ParsedIntent(IntentType.CREATE_CALENDAR_EVENT, text, detectedLang, mapOf("title" to title), 0.85f)
        }

        // 11. Notes & Reminders
        if (matchesAny(lower, listOf("note", "remember", "remind me", "reminder", "নোট", "মনে করিয়ে", "नोट", "याद दिलाओ"))) {
            val content = extractAfterKeywords(text, listOf("take a note", "note", "remind me to", "remind me", "remember to", "নোট", "याद दिलाओ"))
                .ifBlank { text }
            return ParsedIntent(IntentType.CREATE_NOTE_REMINDER, text, detectedLang, mapOf("content" to content), 0.87f)
        }

        // 12. Maps & Navigation
        if (matchesAny(lower, listOf("navigate", "directions", "route to", "map", "maps", "নেভিগেট", "রাস্তা", "नेविगेट", "रास्ता", "मैप"))) {
            val destination = extractAfterKeywords(text, listOf("navigate to", "directions to", "route to", "map of", "maps", "navigate"))
                .ifBlank { text }
            return ParsedIntent(IntentType.NAVIGATE_MAPS, text, detectedLang, mapOf("destination" to destination), 0.89f)
        }

        // 13. Web Search
        if (matchesAny(lower, listOf("search ", "google ", "look up", "find online", "সার্চ", "খুঁজো", "सर्च", "खोजो"))) {
            val query = extractAfterKeywords(text, listOf("search for", "search", "google", "look up", "find online", "সার্চ", "सर्च"))
                .ifBlank { text }
            return ParsedIntent(IntentType.WEB_SEARCH, text, detectedLang, mapOf("query" to query), 0.88f)
        }

        // 14. Search Installed Apps
        if (matchesAny(lower, listOf("search app", "find app", "installed apps", "list apps", "অ্যাপ খুঁজো", "ऐप खोजो"))) {
            val query = extractAfterKeywords(text, listOf("search app", "find app", "installed apps", "list apps"))
            return ParsedIntent(IntentType.SEARCH_APPS, text, detectedLang, mapOf("query" to query), 0.88f)
        }

        // 15. Open / Launch App
        if (matchesAny(lower, listOf("open ", "launch ", "start ", "খোলো", "চালু করো", "खोलो", "चलाओ"))) {
            val appName = extractAfterKeywords(text, listOf("open", "launch", "start", "খোলো", "চালু করো", "खोलो", "चलाओ"))
            if (appName.isNotBlank()) {
                return ParsedIntent(IntentType.OPEN_APP, text, detectedLang, mapOf("appName" to appName), 0.88f)
            }
        }

        return ParsedIntent(IntentType.CONVERSATIONAL, text, detectedLang, confidence = 0.6f)
    }

    private fun detectLanguage(text: String, fallback: SupportedLanguage): SupportedLanguage {
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        if (hasBengali) return SupportedLanguage.BENGALI
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        if (hasDevanagari) return SupportedLanguage.HINDI
        return fallback
    }

    private fun isAffirmative(lower: String): Boolean {
        return matchesAny(lower, listOf("yes", "yeah", "yep", "confirm", "proceed", "do it", "okay", "ok", "হ্যাঁ", "হাঁ", "করো", "हाँ", "ठीक है"))
    }

    private fun isNegative(lower: String): Boolean {
        return matchesAny(lower, listOf("no", "nope", "cancel", "stop", "don't", "abort", "না", "বাতিল", "नहीं", "रद्द"))
    }

    private fun matchesAny(text: String, keywords: List<String>): Boolean {
        return keywords.any { text.contains(it) }
    }

    private fun extractAfterKeywords(text: String, keywords: List<String>): String {
        val lower = text.lowercase()
        for (kw in keywords) {
            val idx = lower.indexOf(kw.lowercase())
            if (idx >= 0) {
                val after = text.substring(idx + kw.length).trim()
                if (after.isNotBlank()) return after
            }
        }
        return ""
    }

    private fun extractTime(lower: String): Pair<Int, Int> {
        val regex = Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""")
        val match = regex.find(lower)
        if (match != null) {
            var hour = match.groupValues[1].toIntOrNull() ?: 7
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            val ampm = match.groupValues[3]
            if (ampm == "pm" && hour in 1..11) hour += 12
            if (ampm == "am" && hour == 12) hour = 0
            return hour.coerceIn(0, 23) to minute.coerceIn(0, 59)
        }
        return 7 to 0
    }

    private fun extractDurationSeconds(lower: String): Int {
        val regex = Regex("""(\d+)\s*(second|seconds|sec|minute|minutes|min|hour|hours|hr|মিনিট|সেকেন্ড|मिनट|सेकंड)""")
        val match = regex.find(lower)
        if (match != null) {
            val value = match.groupValues[1].toIntOrNull() ?: 5
            val unit = match.groupValues[2]
            return when {
                unit.startsWith("hour") || unit == "hr" -> value * 3600
                unit.startsWith("min") || unit == "মিনিট" || unit == "मिनट" -> value * 60
                else -> value
            }.coerceAtLeast(5)
        }
        return 60
    }
}
