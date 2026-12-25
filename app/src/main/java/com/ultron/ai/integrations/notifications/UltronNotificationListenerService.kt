package com.ultron.ai.integrations.notifications

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationSummary(
    val appName: String,
    val title: String,
    val text: String,
    val postTime: Long
)

/**
 * Opt-in NotificationListenerService. Only active if the user explicitly enables
 * Notification Access for ULTRON in Android System Settings.
 */
class UltronNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshActive()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshActive()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshActive()
    }

    private fun refreshActive() {
        try {
            val summaries = activeNotifications
                ?.filter { !it.isOngoing }
                ?.take(10)
                ?.mapNotNull { sbn ->
                    val extras = sbn.notification.extras
                    val title = extras.getCharSequence("android.title")?.toString().orEmpty()
                    val text = extras.getCharSequence("android.text")?.toString().orEmpty()
                    if (title.isBlank() && text.isBlank()) null
                    else NotificationSummary(
                        appName = sbn.packageName.substringAfterLast('.'),
                        title = title,
                        text = text,
                        postTime = sbn.postTime
                    )
                }
                .orEmpty()
            _recentNotifications.value = summaries
        } catch (_: Exception) {
        }
    }

    companion object {
        private val _recentNotifications = MutableStateFlow<List<NotificationSummary>>(emptyList())
        val recentNotifications: StateFlow<List<NotificationSummary>> = _recentNotifications.asStateFlow()

        fun clearCachedNotifications() {
            _recentNotifications.value = emptyList()
        }
    }
}
