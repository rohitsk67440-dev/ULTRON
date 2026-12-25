package com.ultron.ai.actions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import com.ultron.ai.integrations.accessibility.UltronAccessibilityService
import com.ultron.ai.integrations.apps.AppCatalogHelper
import com.ultron.ai.integrations.contacts.ContactResolver
import com.ultron.ai.integrations.notifications.UltronNotificationListenerService
import com.ultron.ai.model.ActionResult
import com.ultron.ai.model.ActionStep
import com.ultron.ai.model.IntentType
import com.ultron.ai.model.SupportedLanguage
import com.ultron.ai.permissions.PermissionManager

/**
 * Executes structured ActionSteps using official Android APIs and Intents.
 * Never bypasses Android security restrictions or silently grants permissions.
 */
class AndroidActionRouter(
    private val context: Context,
    private val permissionManager: PermissionManager,
    private val appCatalogHelper: AppCatalogHelper = AppCatalogHelper(context),
    private val contactResolver: ContactResolver = ContactResolver(context)
) {

    fun execute(step: ActionStep, language: SupportedLanguage): ActionResult {
        return when (step.intentType) {
            IntentType.OPEN_APP -> handleOpenApp(step, language)
            IntentType.SEARCH_APPS -> handleSearchApps(step, language)
            IntentType.CALL_CONTACT -> handleCallContact(step, language)
            IntentType.SEND_MESSAGE -> handleSendMessage(step, language)
            IntentType.WHATSAPP_SHARE -> handleWhatsAppShare(step, language)
            IntentType.SET_ALARM -> handleSetAlarm(step, language)
            IntentType.SET_TIMER -> handleSetTimer(step, language)
            IntentType.CREATE_CALENDAR_EVENT -> handleCreateCalendarEvent(step, language)
            IntentType.CREATE_NOTE_REMINDER -> handleCreateNote(step, language)
            IntentType.WEB_SEARCH -> handleWebSearch(step, language)
            IntentType.NAVIGATE_MAPS -> handleNavigateMaps(step, language)
            IntentType.OPEN_CAMERA -> handleOpenCamera(language)
            IntentType.OPEN_GALLERY_FILES -> handleOpenGalleryOrFiles(step, language)
            IntentType.READ_NOTIFICATIONS -> handleReadNotifications(language)
            IntentType.OPEN_SETTINGS -> handleOpenSettings(step, language)
            IntentType.TOGGLE_FLASHLIGHT -> handleToggleFlashlight(step, language)
            IntentType.ADJUST_VOLUME -> handleAdjustVolume(step, language)
            IntentType.NAVIGATE_DEVICE -> handleNavigateDevice(step, language)
            IntentType.ACCESSIBILITY_CLICK -> handleAccessibilityClick(step, language)
            else -> ActionResult(
                success = false,
                spokenResponse = localize(
                    language,
                    en = "That action is not supported on this device.",
                    bn = "এই কাজটি এই ডিভাইসে সাপোর্ট করে না।",
                    hi = "यह कार्य इस डिवाइस पर समर्थित नहीं है।"
                ),
                telemetryMessage = "UNSUPPORTED ACTION"
            )
        }
    }

    private fun handleOpenApp(step: ActionStep, language: SupportedLanguage): ActionResult {
        val appName = step.parameters["appName"].orEmpty()
        val match = appCatalogHelper.findBestMatch(appName)
            ?: return ActionResult(
                success = false,
                spokenResponse = localize(
                    language,
                    en = "I could not find an installed app matching $appName.",
                    bn = "$appName নামে কোনো ইনস্টল করা অ্যাপ খুঁজে পাইনি।",
                    hi = "$appName नाम का कोई इंस्टॉल किया हुआ ऐप नहीं मिला।"
                ),
                telemetryMessage = "APP NOT FOUND: $appName"
            )

        val launched = appCatalogHelper.launchPackage(match.packageName)
        return if (launched) {
            ActionResult(
                success = true,
                spokenResponse = localize(
                    language,
                    en = "Opening ${match.label}.",
                    bn = "${match.label} খোলা হচ্ছে।",
                    hi = "${match.label} खोला जा रहा है।"
                ),
                telemetryMessage = "LAUNCHED ${match.label}"
            )
        } else {
            ActionResult(
                success = false,
                spokenResponse = "Unable to launch ${match.label}.",
                telemetryMessage = "LAUNCH FAILED: ${match.label}"
            )
        }
    }

    private fun handleSearchApps(step: ActionStep, language: SupportedLanguage): ActionResult {
        val query = step.parameters["query"].orEmpty()
        val matches = appCatalogHelper.searchApps(query)
        return if (matches.isEmpty()) {
            ActionResult(
                success = false,
                spokenResponse = localize(
                    language,
                    en = "No installed apps matched $query.",
                    bn = "$query-এর সাথে কোনো অ্যাপ মেলেনি।",
                    hi = "$query से मेल खाने वाला कोई ऐप नहीं मिला।"
                ),
                telemetryMessage = "NO APPS MATCHED"
            )
        } else {
            val names = matches.take(5).joinToString(", ") { it.label }
            ActionResult(
                success = true,
                spokenResponse = localize(
                    language,
                    en = "Found ${matches.size} apps, including $names.",
                    bn = "${matches.size}টি অ্যাপ পাওয়া গেছে: $names।",
                    hi = "${matches.size} ऐप मिले: $names।"
                ),
                telemetryMessage = "FOUND ${matches.size} APPS"
            )
        }
    }

    private fun handleCallContact(step: ActionStep, language: SupportedLanguage): ActionResult {
        val target = step.parameters["target"].orEmpty()
        if (target.isBlank()) {
            return ActionResult(
                success = false,
                spokenResponse = localize(
                    language,
                    en = "Please say who you would like to call.",
                    bn = "কাকে কল করতে চান তা বলুন।",
                    hi = "कृपया बताएं कि आप किसे कॉल करना चाहते हैं।"
                ),
                telemetryMessage = "MISSING CALL TARGET"
            )
        }

        if (!permissionManager.isContactsGranted() && target.none { it.isDigit() }) {
            return ActionResult(
                success = false,
                spokenResponse = localize(
                    language,
                    en = "Contacts permission is needed to look up $target. Please grant it when prompted.",
                    bn = "$target-এর নম্বর খুঁজতে কন্টাক্টস পারমিশন প্রয়োজন।",
                    hi = "$target का नंबर खोजने के लिए कॉन्टैक्ट्स अनुमति आवश्यक है।"
                ),
                telemetryMessage = "CONTACTS PERMISSION NEEDED",
                requiresPermission = Manifest.permission.READ_CONTACTS
            )
        }

        val contact = contactResolver.findContactByNameOrNumber(target)
            ?: return ActionResult(
                success = false,
                spokenResponse = localize(
                    language,
                    en = "I couldn't find $target in your contacts.",
                    bn = "আপনার কন্টাক্টসে $target-কে পাওয়া যায়নি।",
                    hi = "आपके कॉन्टैक्ट्स में $target नहीं मिला।"
                ),
                telemetryMessage = "CONTACT NOT FOUND: $target"
            )

        val useDirectCall = permissionManager.isCallPhoneGranted()
        val intent = Intent(
            if (useDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL,
            Uri.parse("tel:${Uri.encode(contact.phoneNumber)}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = if (useDirectCall) "Calling ${contact.name}." else "Opening dialer for ${contact.name}.",
                bn = "${contact.name}-কে কল করা হচ্ছে।",
                hi = "${contact.name} को कॉल किया जा रहा है।"
            ),
            telemetry = "DIAL/CALL ${contact.name}"
        )
    }

    private fun handleSendMessage(step: ActionStep, language: SupportedLanguage): ActionResult {
        val target = step.parameters["target"].orEmpty()
        val body = step.parameters["body"].orEmpty()
        val number = if (target.isNotBlank() && permissionManager.isContactsGranted()) {
            contactResolver.findContactByNameOrNumber(target)?.phoneNumber ?: ""
        } else ""

        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = "Opening your messaging app.",
                bn = "মেসেজিং অ্যাপ খোলা হচ্ছে।",
                hi = "मैसेजिंग ऐप खोला जा रहा है।"
            ),
            telemetry = "OPENED SMS COMPOSER"
        )
    }

    private fun handleWhatsAppShare(step: ActionStep, language: SupportedLanguage): ActionResult {
        val message = step.parameters["message"].orEmpty()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val canResolve = intent.resolveActivity(context.packageManager) != null
        val finalIntent = if (canResolve) intent else Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            },
            "Share via"
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return startIntentSafely(
            intent = finalIntent,
            successSpeech = localize(
                language,
                en = if (canResolve) "Opening WhatsApp to share." else "WhatsApp is not installed; opening share options.",
                bn = if (canResolve) "হোয়াটসঅ্যাপে শেয়ার করা হচ্ছে।" else "হোয়াটসঅ্যাপ পাওয়া যায়নি, শেয়ার অপশন খোলা হচ্ছে।",
                hi = if (canResolve) "व्हाट्सएप पर साझा किया जा रहा है।" else "व्हाट्सएप नहीं मिला, शेयर विकल्प खोले जा रहे हैं।"
            ),
            telemetry = "WHATSAPP SHARE"
        )
    }

    private fun handleSetAlarm(step: ActionStep, language: SupportedLanguage): ActionResult {
        val hour = step.parameters["hour"]?.toIntOrNull() ?: 7
        val minute = step.parameters["minute"]?.toIntOrNull() ?: 0
        val label = step.parameters["label"] ?: "ULTRON Alarm"
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val formatted = String.format("%02d:%02d", hour, minute)
        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = "Setting alarm for $formatted.",
                bn = "$formatted-এ অ্যালার্ম সেট করা হচ্ছে।",
                hi = "$formatted के लिए अलार्म सेट किया जा रहा है।"
            ),
            telemetry = "ALARM $formatted"
        )
    }

    private fun handleSetTimer(step: ActionStep, language: SupportedLanguage): ActionResult {
        val seconds = step.parameters["seconds"]?.toIntOrNull() ?: 60
        val label = step.parameters["label"] ?: "ULTRON Timer"
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = "Starting a $seconds second timer.",
                bn = "$seconds সেকেন্ডের টাইমার চালু করা হচ্ছে।",
                hi = "$seconds सेकंड का टाइमर शुरू किया जा रहा है।"
            ),
            telemetry = "TIMER ${seconds}S"
        )
    }

    private fun handleCreateCalendarEvent(step: ActionStep, language: SupportedLanguage): ActionResult {
        val title = step.parameters["title"] ?: "ULTRON Event"
        val startMillis = System.currentTimeMillis() + 3600_000L
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 3600_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = "Opening calendar to save $title.",
                bn = "$title সেভ করতে ক্যালেন্ডার খোলা হচ্ছে।",
                hi = "$title सहेजने के लिए कैलेंडर खोला जा रहा है।"
            ),
            telemetry = "CALENDAR EVENT: $title"
        )
    }

    private fun handleCreateNote(step: ActionStep, language: SupportedLanguage): ActionResult {
        val content = step.parameters["content"].orEmpty()
        val prefs = context.getSharedPreferences("ultron_notes", Context.MODE_PRIVATE)
        val existing = prefs.getStringSet("notes", emptySet())?.toMutableSet() ?: mutableSetOf()
        existing.add("${System.currentTimeMillis()}: $content")
        prefs.edit().putStringSet("notes", existing).apply()

        return ActionResult(
            success = true,
            spokenResponse = localize(
                language,
                en = "Note saved: $content",
                bn = "নোট সেভ করা হয়েছে: $content",
                hi = "नोट सहेजा गया: $content"
            ),
            telemetryMessage = "NOTE SAVED"
        )
    }

    private fun handleWebSearch(step: ActionStep, language: SupportedLanguage): ActionResult {
        val query = step.parameters["query"].orEmpty()
        val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = "Searching the web for $query.",
                bn = "$query নিয়ে ওয়েবে সার্চ করা হচ্ছে।",
                hi = "$query के लिए वेब पर खोजा जा रहा है।"
            ),
            telemetry = "WEB SEARCH: $query"
        )
    }

    private fun handleNavigateMaps(step: ActionStep, language: SupportedLanguage): ActionResult {
        val destination = step.parameters["destination"].orEmpty()
        val navIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("google.navigation:q=${Uri.encode(destination)}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        val finalIntent = if (navIntent.resolveActivity(context.packageManager) != null) {
            navIntent
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(destination)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return startIntentSafely(
            intent = finalIntent,
            successSpeech = localize(
                language,
                en = "Launching navigation to $destination.",
                bn = "$destination-এর দিকে নেভিগেশন চালু হচ্ছে।",
                hi = "$destination के लिए नेविगेशन शुरू हो रहा है।"
            ),
            telemetry = "MAPS: $destination"
        )
    }

    private fun handleOpenCamera(language: SupportedLanguage): ActionResult {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = "Opening camera.",
                bn = "ক্যামেরা খোলা হচ্ছে।",
                hi = "कैमरा खोला जा रहा है।"
            ),
            telemetry = "CAMERA OPENED"
        )
    }

    private fun handleOpenGalleryOrFiles(step: ActionStep, language: SupportedLanguage): ActionResult {
        val target = step.parameters["target"] ?: "gallery"
        val intent = if (target == "files") {
            Intent(Intent.ACTION_VIEW).apply {
                type = "*/*"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = "Opening $target.",
                bn = "$target খোলা হচ্ছে।",
                hi = "$target खोला जा रहा है।"
            ),
            telemetry = "OPENED ${target.uppercase()}"
        )
    }

    private fun handleReadNotifications(language: SupportedLanguage): ActionResult {
        if (!permissionManager.isNotificationAccessEnabled()) {
            return ActionResult(
                success = false,
                spokenResponse = localize(
                    language,
                    en = "Notification access is disabled. Please enable ULTRON in Notification Access settings if you want me to read notifications.",
                    bn = "নোটিফিকেশন অ্যাক্সেস বন্ধ আছে। পড়তে চাইলে সেটিংস থেকে অনুমতি দিন।",
                    hi = "नोटिफिकेशन एक्सेस बंद है। पढ़ने के लिए कृपया सेटिंग्स से अनुमति दें।"
                ),
                telemetryMessage = "NOTIFICATION ACCESS OPT-IN REQUIRED",
                needsNotificationAccess = true
            )
        }

        val items = UltronNotificationListenerService.recentNotifications.value
        if (items.isEmpty()) {
            return ActionResult(
                success = true,
                spokenResponse = localize(
                    language,
                    en = "You have no unread notifications.",
                    bn = "আপনার কোনো নতুন নোটিফিকেশন নেই।",
                    hi = "आपके पास कोई नया नोटिफिकेशन नहीं है।"
                ),
                telemetryMessage = "0 NOTIFICATIONS"
            )
        }

        val summary = items.take(3).joinToString(". ") { "${it.appName}: ${it.title}" }
        return ActionResult(
            success = true,
            spokenResponse = localize(
                language,
                en = "You have ${items.size} notifications. $summary",
                bn = "আপনার ${items.size}টি নোটিফিকেশন আছে। $summary",
                hi = "आपके पास ${items.size} नोटिफिकेशन हैं। $summary"
            ),
            telemetryMessage = "READ ${items.size} NOTIFICATIONS"
        )
    }

    private fun handleOpenSettings(step: ActionStep, language: SupportedLanguage): ActionResult {
        val section = step.parameters["section"] ?: "main"
        val action = when (section) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return startIntentSafely(
            intent = intent,
            successSpeech = localize(
                language,
                en = "Opening $section settings.",
                bn = "$section সেটিংস খোলা হচ্ছে।",
                hi = "$section सेटिंग्स खोली जा रही हैं।"
            ),
            telemetry = "SETTINGS: $section"
        )
    }

    private fun handleToggleFlashlight(step: ActionStep, language: SupportedLanguage): ActionResult {
        val enable = step.parameters["enable"]?.toBooleanStrictOrNull() ?: true
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ActionResult(false, "No flashlight hardware found.", "NO FLASHLIGHT")
            cm.setTorchMode(cameraId, enable)
            val msg = if (enable) {
                localize(language, "Flashlight turned on.", "টর্চলাইট চালু করা হয়েছে।", "टॉर्च चालू कर दी गई है।")
            } else {
                localize(language, "Flashlight turned off.", "টর্চলাইট বন্ধ করা হয়েছে।", "टॉर्च बंद कर दी गई है।")
            }
            ActionResult(true, msg, "FLASHLIGHT ${if (enable) "ON" else "OFF"}")
        } catch (e: Exception) {
            ActionResult(false, "Unable to toggle flashlight.", "FLASHLIGHT ERROR: ${e.message}")
        }
    }

    private fun handleAdjustVolume(step: ActionStep, language: SupportedLanguage): ActionResult {
        val direction = step.parameters["direction"] ?: "up"
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val adj = when (direction) {
            "down" -> AudioManager.ADJUST_LOWER
            "mute" -> AudioManager.ADJUST_MUTE
            else -> AudioManager.ADJUST_RAISE
        }
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, adj, AudioManager.FLAG_SHOW_UI)
        val msg = when (direction) {
            "down" -> localize(language, "Lowering media volume.", "ভলিউম কমানো হচ্ছে।", "आवाज़ कम की जा रही है।")
            "mute" -> localize(language, "Media volume muted.", "ভলিউম মিউট করা হয়েছে।", "आवाज़ म्यूट कर दी गई है।")
            else -> localize(language, "Increasing media volume.", "ভলিউম বাড়ানো হচ্ছে।", "आवाज़ बढ़ाई जा रही है।")
        }
        return ActionResult(true, msg, "VOLUME $direction")
    }

    private fun handleNavigateDevice(step: ActionStep, language: SupportedLanguage): ActionResult {
        val service = UltronAccessibilityService.instance
            ?: return ActionResult(
                false,
                localize(
                    language,
                    "Hands-free navigation requires ULTRON Accessibility Service. Enable it in Privacy settings.",
                    "হ্যান্ডস-ফ্রি নেভিগেশনের জন্য অ্যাক্সেসিবিলিটি সার্ভিস চালু করুন।",
                    "हैंड्स-फ़्री नेविगेशन के लिए एक्सेसिबिलिटी सेवा चालू करें।"
                ),
                "ACCESSIBILITY NOT ENABLED"
            )
        val action = step.parameters["action"] ?: "back"
        val ok = when (action) {
            "home" -> service.navigateHome()
            "recents" -> service.openRecents()
            else -> service.navigateBack()
        }
        return ActionResult(ok, if (ok) "Done." else "Navigation failed.", "NAVIGATE $action")
    }

    private fun handleAccessibilityClick(step: ActionStep, language: SupportedLanguage): ActionResult {
        val target = step.parameters["target"].orEmpty()
        val service = UltronAccessibilityService.instance
            ?: return ActionResult(
                false,
                localize(
                    language,
                    "Please enable ULTRON Accessibility Service in Privacy settings to click screen buttons.",
                    "স্ক্রিন বাটনে ক্লিক করতে অ্যাক্সেসিবিলিটি সার্ভিস চালু করুন।",
                    "स्क्रीन बटन दबाने के लिए एक्सेसिबिलिटी सेवा चालू करें।"
                ),
                "ACCESSIBILITY NOT ENABLED"
            )
        val ok = service.clickNodeByText(target)
        return ActionResult(
            ok,
            if (ok) "Clicked $target." else "Could not find $target on screen.",
            "CLICK $target -> $ok"
        )
    }

    private fun startIntentSafely(
        intent: Intent,
        successSpeech: String,
        telemetry: String
    ): ActionResult {
        return try {
            context.startActivity(intent)
            ActionResult(
                success = true,
                spokenResponse = successSpeech,
                telemetryMessage = telemetry
            )
        } catch (e: Exception) {
            ActionResult(
                success = false,
                spokenResponse = "No compatible app was found on this device to complete that action.",
                telemetryMessage = "INTENT FAILED: ${e.message ?: "NO HANDLER"}"
            )
        }
    }

    private fun localize(language: SupportedLanguage, en: String, bn: String, hi: String): String {
        return when (language) {
            SupportedLanguage.ENGLISH -> en
            SupportedLanguage.BENGALI -> bn
            SupportedLanguage.HINDI -> hi
        }
    }
}
