package com.ultron.assistant.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ultron.assistant.ui.viewmodel.AssistantViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: AssistantViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs = viewModel.prefs

    var apiKeyInput by remember { mutableStateOf(prefs.getApiKey()) }
    var showApiKey by remember { mutableStateOf(false) }
    var selectedModel by remember { mutableStateOf(prefs.selectedModel) }
    val apiTestStatus by viewModel.apiTestStatus.collectAsState()

    var voiceSpeed by remember { mutableFloatStateOf(prefs.voiceSpeed) }
    var voiceLang by remember { mutableStateOf(prefs.voiceLanguage) }
    var autoSpeak by remember { mutableStateOf(prefs.autoSpeakResponses) }

    var bgEnabled by remember { mutableStateOf(prefs.backgroundServiceEnabled) }
    var bootAutoStart by remember { mutableStateOf(prefs.autoStartOnBoot) }
    var wakeWordEnabled by remember { mutableStateOf(prefs.wakeWordEnabled) }

    var notifEnabled by remember { mutableStateOf(prefs.notificationsEnabled) }
    var appLang by remember { mutableStateOf(prefs.appLanguage) }
    var themeMode by remember { mutableStateOf(prefs.darkThemeMode) }
    var locationEnabled by remember { mutableStateOf(prefs.locationAccessEnabled) }
    var internetEnabled by remember { mutableStateOf(prefs.internetSearchEnabled) }
    var screenCaptureStatus by remember { mutableStateOf("निष्क्रिय (अनुमति आवश्यक)") }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        screenCaptureStatus = if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            "सक्रिय (आधिकारिक Android अनुमति प्राप्त)"
        } else {
            "अनुमति अस्वीकार की गई"
        }
    }

    val multiPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    Scaffold(
        containerColor = Color(0xFF090D16),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF090D16)),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                },
                title = { Text("Ultron Settings", color = Color.White, fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsSectionCard("1. Gemini API Settings") {
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Gemini API Key") },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                "Show/Hide API Key",
                                tint = Color.White
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        prefs.saveApiKey(apiKeyInput)
                        viewModel.testGeminiApiConnection(apiKeyInput)
                    }) {
                        Text("Save & Test")
                    }
                    OutlinedButton(onClick = {
                        viewModel.testGeminiApiConnection(apiKeyInput)
                    }) {
                        Text("Test Connection")
                    }
                }
                apiTestStatus?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = Color(0xFF38BDF8), fontSize = 13.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("gemini-2.5-flash", "gemini-2.5-pro").forEach { model ->
                        FilterChip(
                            selected = selectedModel == model,
                            onClick = {
                                selectedModel = model
                                prefs.selectedModel = model
                            },
                            label = { Text(model) }
                        )
                    }
                }
            }

            SettingsSectionCard("2. Voice Settings") {
                Text("आवाज़ की गति (Speed): ${String.format("%.1f", voiceSpeed)}x", color = Color.White)
                Slider(
                    value = voiceSpeed,
                    onValueChange = {
                        voiceSpeed = it
                        prefs.voiceSpeed = it
                        viewModel.voiceEngine.applyVoiceSettings(voiceLang, it)
                    },
                    valueRange = 0.5f..2.0f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("hi-IN" to "हिन्दी", "en-IN" to "English (IN)", "en-US" to "English (US)").forEach { (tag, label) ->
                        FilterChip(
                            selected = voiceLang == tag,
                            onClick = {
                                voiceLang = tag
                                prefs.voiceLanguage = tag
                                viewModel.voiceEngine.applyVoiceSettings(tag, voiceSpeed)
                            },
                            label = { Text(label) }
                        )
                    }
                }
                SettingsSwitchRow("जवाब अपने आप बोलकर सुनाएँ (Auto-Speak)", autoSpeak) {
                    autoSpeak = it
                    prefs.autoSpeakResponses = it
                }
            }

            SettingsSectionCard("3. Permissions (App Controlled)") {
                PermissionStatusRow(context, "Microphone", Manifest.permission.RECORD_AUDIO)
                PermissionStatusRow(context, "Camera", Manifest.permission.CAMERA)
                PermissionStatusRow(context, "Location", Manifest.permission.ACCESS_FINE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionStatusRow(context, "Notifications", Manifest.permission.POST_NOTIFICATIONS)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val perms = mutableListOf(
                            Manifest.permission.RECORD_AUDIO,
                            Manifest.permission.CAMERA,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        multiPermLauncher.launch(perms.toTypedArray())
                    }) {
                        Text("अनुमतियाँ माँगें")
                    }
                    OutlinedButton(onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    }) {
                        Text("System Settings")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Screen Capture: $screenCaptureStatus", color = Color(0xFF9CA3AF), fontSize = 13.sp)
                OutlinedButton(onClick = {
                    val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    screenCaptureLauncher.launch(mpm.createScreenCaptureIntent())
                }) {
                    Text("Screen Capture अनुमति लें")
                }
            }

            SettingsSectionCard("4. Background Service") {
                SettingsSwitchRow("Background Service चालू रखें", bgEnabled) {
                    bgEnabled = it
                    viewModel.toggleBackgroundService(it)
                }
                SettingsSwitchRow("फ़ोन Restart होने पर ऑटो-स्टार्ट", bootAutoStart) {
                    bootAutoStart = it
                    prefs.autoStartOnBoot = it
                }
                SettingsSwitchRow("Voice Wake-up मोड (Notification से सक्रिय)", wakeWordEnabled) {
                    wakeWordEnabled = it
                    prefs.wakeWordEnabled = it
                }
                OutlinedButton(onClick = {
                    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                    if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    }
                }) {
                    Text("Battery Optimization छूट सेट करें")
                }
            }

            SettingsSectionCard("5. Notifications") {
                SettingsSwitchRow("Assistant Notifications सक्रिय करें", notifEnabled) {
                    notifEnabled = it
                    prefs.notificationsEnabled = it
                }
            }

            SettingsSectionCard("6. Language") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Hindi", "English", "Hinglish").forEach { lang ->
                        FilterChip(
                            selected = appLang == lang,
                            onClick = {
                                appLang = lang
                                prefs.appLanguage = lang
                            },
                            label = { Text(lang) }
                        )
                    }
                }
            }

            SettingsSectionCard("7. Theme") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AMOLED_DARK" to "AMOLED Dark", "MIDNIGHT_BLUE" to "Midnight Blue").forEach { (id, name) ->
                        FilterChip(
                            selected = themeMode == id,
                            onClick = {
                                themeMode = id
                                prefs.darkThemeMode = id
                            },
                            label = { Text(name) }
                        )
                    }
                }
            }

            SettingsSectionCard("8. Privacy and Security") {
                SettingsSwitchRow("Location और मौसम डेटा साझा करें", locationEnabled) {
                    locationEnabled = it
                    prefs.locationAccessEnabled = it
                }
                SettingsSwitchRow("Internet Search Grounding सक्रिय रखें", internetEnabled) {
                    internetEnabled = it
                    prefs.internetSearchEnabled = it
                }
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                    onClick = {
                        prefs.clearAllSensitiveData()
                        apiKeyInput = ""
                    }
                ) {
                    Text("API Key और संवेदनशील डेटा मिटाएँ")
                }
            }

            SettingsSectionCard("9. About Assistant") {
                Text("Ultron AI Assistant v1.0.0", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(
                    "Architecture: Native Android (Kotlin + Jetpack Compose) | AI Brain: Google Gemini API | All device hardware permissions are strictly controlled by this app.",
                    color = Color(0xFF9CA3AF),
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF111827)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionStatusRow(context: Context, name: String, permission: String) {
    val granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(name, color = Color.White, fontSize = 14.sp)
        Text(
            text = if (granted) "अनुमति प्राप्त (Granted)" else "अस्वीकृत (Denied)",
            color = if (granted) Color(0xFF10B981) else Color(0xFFEF4444),
            fontSize = 13.sp
        )
    }
}
