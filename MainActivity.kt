package com.ultron.assistant

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.ultron.assistant.service.AssistantForegroundService
import com.ultron.assistant.ui.screens.CameraCaptureScreen
import com.ultron.assistant.ui.screens.MainAssistantScreen
import com.ultron.assistant.ui.screens.SettingsScreen
import com.ultron.assistant.ui.viewmodel.AssistantViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: AssistantViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.action == AssistantForegroundService.ACTION_TRIGGER_VOICE) {
            val hasMic = ContextCompat.checkSelfPermission(
                this, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            viewModel.startVoiceInput(hasMic)
        }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var currentRoute by remember { mutableStateOf("main") }

                when (currentRoute) {
                    "main" -> MainAssistantScreen(
                        viewModel = viewModel,
                        onOpenSettings = { currentRoute = "settings" },
                        onOpenCamera = { currentRoute = "camera" }
                    )
                    "settings" -> SettingsScreen(
                        viewModel = viewModel,
                        onBack = { currentRoute = "main" }
                    )
                    "camera" -> CameraCaptureScreen(
                        onImageCaptured = { bitmap ->
                            viewModel.attachBitmap(bitmap)
                            currentRoute = "main"
                        },
                        onClose = { currentRoute = "main" }
                    )
                }
            }
        }
    }
}
