package com.ultron.ai

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.ultron.ai.brain.AIOrchestrator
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
            orchestrator.actionHistory.addLog("PERM", "PERMISSION DENIED BY USER", isError = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        orchestrator = AIOrchestrator(applicationContext)

        lifecycleScope.launch {
            orchestrator.permissionPromptEvents.collect { permission ->
                permissionLauncher.launch(permission)
            }
        }

        setContent {
            UltronTheme {
                UltronHudScreen(
                    orchestrator = orchestrator,
                    onRequestPermission = { permission ->
                        permissionLauncher.launch(permission)
                    },
                    onOpenNotificationSettings = {
                        startActivity(orchestrator.permissionManager.createNotificationAccessSettingsIntent())
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        orchestrator.permissionManager.refresh()
    }

    override fun onDestroy() {
        super.onDestroy()
        orchestrator.destroy()
    }
}
