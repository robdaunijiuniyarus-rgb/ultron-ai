package com.ultron.assistant.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ultron.assistant.data.local.ChatMessageEntity
import com.ultron.assistant.ui.components.AnimatedAiAvatar
import com.ultron.assistant.ui.viewmodel.AssistantViewModel
import com.ultron.assistant.voice.AssistantState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAssistantScreen(
    viewModel: AssistantViewModel,
    onOpenSettings: () -> Unit,
    onOpenCamera: () -> Unit
) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val sessions by viewModel.sessions.collectAsState()
    val currentSessionId by viewModel.currentSessionId.collectAsState()
    val messages by viewModel.currentMessages.collectAsState()
    val assistantState by viewModel.voiceEngine.assistantState.collectAsState()
    val partialSpeech by viewModel.voiceEngine.partialSpeechText.collectAsState()
    val soundLevel by viewModel.voiceEngine.soundLevelDb.collectAsState()
    val isMuted by viewModel.voiceEngine.isMuted.collectAsState()
    val attachedBitmap by viewModel.attachedBitmap.collectAsState()
    val bannerMessage by viewModel.statusBannerMessage.collectAsState()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceInput(true)
        } else {
            viewModel.showBanner("माइक्रोफ़ोन अनुमति अस्वीकार की गई। वॉयस के लिए App Settings में अनुमति दें।")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onOpenCamera()
        } else {
            viewModel.showBanner("कैमरा अनुमति अस्वीकार की गई। फोटो भेजने के लिए कैमरा अनुमति आवश्यक है।")
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            context.contentResolver.openInputStream(it)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                viewModel.attachBitmap(bmp)
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF111827)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Chat History", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    FilledTonalButton(onClick = {
                        viewModel.startNewChat()
                        scope.launch { drawerState.close() }
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "New Chat")
                        Spacer(Modifier.width(4.dp))
                        Text("नया Chat")
                    }
                }
                HorizontalDivider(color = Color(0xFF1F2937))
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(sessions) { session ->
                        val isSelected = session.id == currentSessionId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) Color(0xFF1E293B) else Color.Transparent)
                                .clickable {
                                    viewModel.selectSession(session.id)
                                    scope.launch { drawerState.close() }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ChatBubbleOutline, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = session.title,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.deleteSession(session.id) }) {
                                Icon(Icons.Default.DeleteOutline, "Delete", tint = Color(0xFF9CA3AF))
                            }
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = Color(0xFF090D16),
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF090D16)),
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, "Chat History", tint = Color.White)
                        }
                    },
                    title = {
                        Column {
                            Text("ULTRON AI", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(
                                text = when (assistantState) {
                                    AssistantState.IDLE -> "तैयार (Ready)"
                                    AssistantState.LISTENING -> "सुन रहा हूँ... (Listening)"
                                    AssistantState.THINKING -> "सोच रहा हूँ... (Thinking)"
                                    AssistantState.SPEAKING -> "बोल रहा हूँ... (Speaking)"
                                },
                                color = Color(0xFF38BDF8),
                                fontSize = 12.sp
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.voiceEngine.toggleMute() }) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Mute/Unmute",
                                tint = if (isMuted) Color(0xFFEF4444) else Color.White
                            )
                        }
                        if (assistantState == AssistantState.SPEAKING) {
                            IconButton(onClick = { viewModel.voiceEngine.stopSpeaking() }) {
                                Icon(Icons.Default.StopCircle, "Stop Speaking", tint = Color(0xFFF59E0B))
                            }
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, "Settings", tint = Color.White)
                        }
                    }
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                bannerMessage?.let { msg ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF7F1D1D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(msg, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            }) {
                                Text("Settings", color = Color(0xFFFDE047))
                            }
                            IconButton(onClick = { viewModel.clearBanner() }) {
                                Icon(Icons.Default.Close, null, tint = Color.White)
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (messages.isEmpty()) 28.dp else 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedAiAvatar(
                            state = assistantState,
                            soundLevelDb = soundLevel,
                            modifier = Modifier.size(if (messages.isEmpty()) 170.dp else 96.dp)
                        )
                        if (partialSpeech.isNotBlank()) {
                            Text(
                                text = "\"$partialSpeech\"",
                                color = Color(0xFF10B981),
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { message ->
                        ChatBubbleItem(message)
                    }
                }

                attachedBitmap?.let { bmp ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached",
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("इमेज संलग्न है", color = Color(0xFF9CA3AF), modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.attachBitmap(null) }) {
                            Icon(Icons.Default.Close, "Remove Image", tint = Color.White)
                        }
                    }
                }

                Surface(
                    color = Color(0xFF111827),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) onOpenCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }) {
                            Icon(Icons.Default.CameraAlt, "Camera", tint = Color(0xFF38BDF8))
                        }

                        IconButton(onClick = { galleryLauncher.launch("image/*") }) {
                            Icon(Icons.Default.Image, "Gallery", tint = Color(0xFFA855F7))
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Ultron से पूछें...", color = Color(0xFF6B7280)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF38BDF8),
                                unfocusedBorderColor = Color(0xFF374151)
                            ),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f),
                            maxLines = 3
                        )

                        Spacer(Modifier.width(6.dp))

                        if (inputText.isNotBlank() || attachedBitmap != null) {
                            IconButton(
                                onClick = {
                                    val hasLoc = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.ACCESS_FINE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    viewModel.sendMessage(inputText, isVoiceInput = false, hasLocationPermission = hasLoc)
                                    inputText = ""
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(Color(0xFF38BDF8), CircleShape)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = Color.Black)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (assistantState == AssistantState.LISTENING) {
                                        viewModel.voiceEngine.stopListening()
                                    } else {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            viewModel.startVoiceInput(true)
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        if (assistantState == AssistantState.LISTENING) Color(0xFFEF4444) else Color(0xFF10B981),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = if (assistantState == AssistantState.LISTENING) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = "Voice Assistant",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(message: ChatMessageEntity) {
    val isUser = message.role == "user"
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isUser) Color(0xFF1D4ED8) else Color(0xFF1E293B),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(text = message.content, color = Color.White, fontSize = 15.sp)

                if (!message.sourcesJson.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = Color(0xFF334155))
                    Spacer(Modifier.height(6.dp))
                    Text("स्रोत (Sources):", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    message.sourcesJson.split("\n").forEach { entry ->
                        val parts = entry.split("|")
                        if (parts.size == 2) {
                            Text(
                                text = "🔗 ${parts[0]}",
                                color = Color(0xFF38BDF8),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .clickable {
                                        try {
                                            uriHandler.openUri(Uri.parse(parts[1]))
                                        } catch (_: Exception) {
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}
