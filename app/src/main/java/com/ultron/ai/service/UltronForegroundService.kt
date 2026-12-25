package com.ultron.ai.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.ultron.ai.MainActivity
import com.ultron.ai.R
import com.ultron.ai.voice.WakeWordEngine

/**
 * Persistent foreground microphone service for always-on "Hello Ultron" wake word detection,
 * even when the screen is off or locked.
 */
class UltronForegroundService : Service() {

    private var partialWakeLock: PowerManager.WakeLock? = null
    private var wakeWordEngine: WakeWordEngine? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildSilentNotification())

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        partialWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ULTRON::WakeWordLock").apply {
            setReferenceCounted(false)
            acquire(10 * 60 * 60 * 1000L) // 10h safety cap
        }

        wakeWordEngine = WakeWordEngine(applicationContext) {
            wakeDeviceAndLaunchHud()
        }
        wakeWordEngine?.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_SERVICE) {
            stopSelf()
            return START_NOT_STICKY
        }
        wakeWordEngine?.start()
        return START_STICKY
    }

    override fun onDestroy() {
        wakeWordEngine?.stop()
        try {
            if (partialWakeLock?.isHeld == true) {
                partialWakeLock?.release()
            }
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    @Suppress("DEPRECATION")
    private fun wakeDeviceAndLaunchHud() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val screenLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "ULTRON::ScreenWakeLock"
            )
            screenLock.acquire(5000L)
        } catch (_: Exception) {
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(EXTRA_WAKE_TRIGGERED, true)
        }
        startActivity(launchIntent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ULTRON Always-On Voice Core",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps 'Hello Ultron' wake-word detection active"
                setShowBadge(false)
                setSound(null, null)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildSilentNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ULTRON VOICE CORE ACTIVE")
            .setContentText("Listening for \"Hello Ultron\"")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "ultron_wake_channel"
        const val NOTIFICATION_ID = 7001
        const val EXTRA_WAKE_TRIGGERED = "extra_wake_triggered"
        const val ACTION_STOP_SERVICE = "com.ultron.ai.STOP_WAKE_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, UltronForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, UltronForegroundService::class.java))
        }
    }
}
