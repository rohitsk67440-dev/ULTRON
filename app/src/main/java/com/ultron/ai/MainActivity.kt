package com.ultron.ai

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.ultron.ai.brain.AIOrchestrator
import com.ultron.ai.service.UltronForegroundService
import com.ultron.ai.ui.UltronHudScreen
import com.ultron.ai.ui.theme.UltronTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var orchestrator: AIOrchestrator

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        orchestrator.permissionManager.refresh()
        if (granted && orchestrator.permissionManager.isRecordAudioGranted()) {
            orchestrator.actionHistory.addLog("PERM", "PERMISSION GRANTED BY USER")
        } else {
            orchestrator.actionHistory.addLog("ERROR", "PERMISSION DENIED BY USER", isError = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenWake()
        enableEdgeToEdge()

        orchestrator = AIOrchestrator(applicationContext)

        lifecycleScope.launch {
            orchestrator.permissionPromptEvents.collect { permission ->
                permissionLauncher.launch(permission)
            }
        }

        handleWakeIntent(intent)

        setContent {
            UltronTheme {
                UltronHudScreen(
                    orchestrator = orchestrator,
                    onRequestPermission = { permission ->
                        permissionLauncher.launch(permission)
                    },
                    onOpenNotificationSettings = {
                        startActivity(orchestrator.permissionManager.createNotificationAccessSettingsIntent())
                    },
                    onOpenAccessibilitySettings = {
                        startActivity(orchestrator.permissionManager.createAccessibilitySettingsIntent())
                    },
                    onRequestBatteryOptimizationExemption = {
                        startActivity(orchestrator.permissionManager.createBatteryOptimizationIntent())
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWakeIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        orchestrator.refreshTelemetry()
    }

    override fun onDestroy() {
        super.onDestroy()
        orchestrator.destroy()
    }

    private fun configureLockScreenWake() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }

    private fun handleWakeIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(UltronForegroundService.EXTRA_WAKE_TRIGGERED, false) == true) {
            orchestrator.onWakeTriggered()
        }
    }
}
