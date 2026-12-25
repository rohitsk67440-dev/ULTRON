package com.ultron.ai.brain.provider

import com.ultron.ai.model.IntentType
import com.ultron.ai.model.MemoryTurn
import com.ultron.ai.model.ParsedIntent
import com.ultron.ai.model.SupportedLanguage

/**
 * Offline local demo AI provider. Responds naturally in English, Bengali, or Hindi
 * without transmitting any private data to external servers.
 */
class LocalDemoAIProvider : AIProvider {
    override val providerName: String = "ULTRON LOCAL CORE v7.0"
    override val isLocalDemo: Boolean = true

    override suspend fun generateSpokenReply(
        utterance: String,
        language: SupportedLanguage,
        parsedIntent: ParsedIntent,
        recentMemory: List<MemoryTurn>
    ): String {
        val lower = utterance.lowercase()
        return when (parsedIntent.type) {
            IntentType.UNSUPPORTED -> when (language) {
                SupportedLanguage.BENGALI ->
                    "দুঃখিত, অ্যান্ড্রয়েডের নিরাপত্তা নীতির কারণে আমি এই কাজটি করতে পারব না। অন্য কোনো কমান্ড বলুন।"
                SupportedLanguage.HINDI ->
                    "क्षमा करें, एंड्रॉइड सुरक्षा नीति के कारण मैं यह कार्य नहीं कर सकता। कृपया कोई अन्य कमांड बोलें।"
                SupportedLanguage.ENGLISH ->
                    "That action is restricted by Android security policies, so I cannot perform it automatically."
            }
            IntentType.CONVERSATIONAL -> when {
                lower.contains("who are you") || lower.contains("what are you") || lower.contains("তুমি কে") || lower.contains("तुम कौन") ->
                    when (language) {
                        SupportedLanguage.BENGALI -> "আমি আল্ট্রন, আপনার ভয়েস-চালিত ব্যক্তিগত ফোন অ্যাসিস্ট্যান্ট।"
                        SupportedLanguage.HINDI -> "मैं अल्ट्रॉन हूँ, आपका वॉयस-नियंत्रित व्यक्तिगत फ़ोन असिस्टेंट।"
                        SupportedLanguage.ENGLISH -> "I am ULTRON, your voice-first personal Android assistant."
                    }
                lower.contains("time") || lower.contains("সময়") || lower.contains("समय") -> {
                    val now = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(java.util.Date())
                    when (language) {
                        SupportedLanguage.BENGALI -> "এখন সময় $now।"
                        SupportedLanguage.HINDI -> "अभी समय $now है।"
                        SupportedLanguage.ENGLISH -> "The current time is $now."
                    }
                }
                lower.contains("date") || lower.contains("today") || lower.contains("তারিখ") || lower.contains("आज") -> {
                    val today = java.text.SimpleDateFormat("EEEE, MMMM d", java.util.Locale.getDefault()).format(java.util.Date())
                    when (language) {
                        SupportedLanguage.BENGALI -> "আজ $today।"
                        SupportedLanguage.HINDI -> "आज $today है।"
                        SupportedLanguage.ENGLISH -> "Today is $today."
                    }
                }
                lower.contains("hello") || lower.contains("hi") || lower.contains("hey") || lower.contains("হ্যালো") || lower.contains("नमस्ते") ->
                    when (language) {
                        SupportedLanguage.BENGALI -> "হ্যালো। আমি শুনছি, আপনার ফোনে কী কাজ করতে হবে বলুন।"
                        SupportedLanguage.HINDI -> "नमस्ते। मैं सुन रहा हूँ, बताइए आपके फ़ोन पर क्या करना है।"
                        SupportedLanguage.ENGLISH -> "Systems online. Tell me what you want to do on your phone."
                    }
                else -> when (language) {
                    SupportedLanguage.BENGALI -> "আমি শুনেছি। অ্যাপ খোলা, কল করা, অ্যালার্ম সেট করা বা নেভিগেশনের জন্য কমান্ড দিন।"
                    SupportedLanguage.HINDI -> "मैंने सुना। ऐप खोलने, कॉल करने, अलार्म सेट करने या नेविगेशन के लिए बोलें।"
                    SupportedLanguage.ENGLISH -> "Standing by. You can ask me to open apps, place calls, set alarms, search the web, or navigate."
                }
            }
            else -> when (language) {
                SupportedLanguage.BENGALI -> "ঠিক আছে, আমি বিষয়টি প্রসেস করছি।"
                SupportedLanguage.HINDI -> "ठीक है, मैं इसे प्रोसेस कर रहा हूँ।"
                SupportedLanguage.ENGLISH -> "Understood. Processing your command."
            }
        }
    }
}
