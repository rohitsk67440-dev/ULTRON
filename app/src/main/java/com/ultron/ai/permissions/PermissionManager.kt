package com.ultron.ai.permissions

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.ultron.ai.integrations.accessibility.UltronAccessibilityService
import com.ultron.ai.integrations.notifications.UltronNotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PermissionSnapshot(
    val recordAudioGranted: Boolean = false,
    val contactsGranted: Boolean = false,
    val callPhoneGranted: Boolean = false,
    val notificationAccessEnabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false
)

/**
 * Transparent permission checker. Never silently grants permissions;
 * surfaces exact permission state and launches official system prompts/settings only when requested.
 */
class PermissionManager(private val context: Context) {

    private val _snapshot = MutableStateFlow(readSnapshot())
    val snapshot: StateFlow<PermissionSnapshot> = _snapshot.asStateFlow()

    fun refresh(): PermissionSnapshot {
        val current = readSnapshot()
        _snapshot.value = current
        return current
    }

    fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun isRecordAudioGranted(): Boolean = hasPermission(Manifest.permission.RECORD_AUDIO)
    fun isContactsGranted(): Boolean = hasPermission(Manifest.permission.READ_CONTACTS)
    fun isCallPhoneGranted(): Boolean = hasPermission(Manifest.permission.CALL_PHONE)

    fun isNotificationAccessEnabled(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(context, UltronNotificationListenerService::class.java).flattenToString()
        return enabledListeners.split(":").any { it.equals(expected, ignoreCase = true) }
    }

    fun isAccessibilityEnabled(): Boolean {
        if (UltronAccessibilityService.isConnected.value) return true
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val expected = ComponentName(context, UltronAccessibilityService::class.java).flattenToString()
        return enabledServices.split(":").any { it.equals(expected, ignoreCase = true) }
    }

    fun isBatteryOptimizationIgnored(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun createNotificationAccessSettingsIntent(): Intent {
        return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createAccessibilitySettingsIntent(): Intent {
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @SuppressLint("BatteryLife")
    fun createBatteryOptimizationIntent(): Intent {
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun readSnapshot(): PermissionSnapshot {
        return PermissionSnapshot(
            recordAudioGranted = isRecordAudioGranted(),
            contactsGranted = isContactsGranted(),
            callPhoneGranted = isCallPhoneGranted(),
            notificationAccessEnabled = isNotificationAccessEnabled(),
            accessibilityEnabled = isAccessibilityEnabled(),
            batteryOptimizationIgnored = isBatteryOptimizationIgnored()
        )
    }
}
