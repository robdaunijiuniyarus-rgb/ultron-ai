package com.ultron.assistant.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ultron.assistant.data.local.AppDatabase
import com.ultron.assistant.data.local.ChatMessageEntity
import com.ultron.assistant.data.local.ChatSessionEntity
import com.ultron.assistant.data.local.SecurePreferencesManager
import com.ultron.assistant.data.remote.GeminiApiService
import com.ultron.assistant.data.repository.LocationWeatherRepository
import com.ultron.assistant.service.AssistantForegroundService
import com.ultron.assistant.voice.VoiceEngineManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    val prefs = SecurePreferencesManager(application)
    private val dao = AppDatabase.getDatabase(application).chatDao()
    private val geminiService = GeminiApiService()
    private val locationWeatherRepo = LocationWeatherRepository(application)
    val voiceEngine = VoiceEngineManager(application)

    val sessions: StateFlow<List<ChatSessionEntity>> = dao.getAllSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentSessionId = MutableStateFlow<Long?>(null)
    val currentSessionId: StateFlow<Long?> = _currentSessionId

    val currentMessages: StateFlow<List<ChatMessageEntity>> = _currentSessionId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else dao.getMessagesForSession(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _attachedBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedBitmap: StateFlow<Bitmap?> = _attachedBitmap

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage

    private val _apiTestStatus = MutableStateFlow<String?>(null)
    val apiTestStatus: StateFlow<String?> = _apiTestStatus

    init {
        voiceEngine.applyVoiceSettings(prefs.voiceLanguage, prefs.voiceSpeed)
        if (prefs.backgroundServiceEnabled) {
            AssistantForegroundService.start(application)
        }
    }

    fun startNewChat() {
        voiceEngine.stopSpeaking()
        _currentSessionId.value = null
        _attachedBitmap.value = null
        _statusBannerMessage.value = null
    }

    fun selectSession(sessionId: Long) {
        voiceEngine.stopSpeaking()
        _currentSessionId.value = sessionId
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            dao.deleteSession(sessionId)
            if (_currentSessionId.value == sessionId) {
                _currentSessionId.value = null
            }
        }
    }

    fun attachBitmap(bitmap: Bitmap?) {
        _attachedBitmap.value = bitmap
    }

    fun clearBanner() {
        _statusBannerMessage.value = null
    }

    fun showBanner(message: String) {
        _statusBannerMessage.value = message
    }

    fun startVoiceInput(hasAudioPermission: Boolean) {
        if (!hasAudioPermission) {
            _statusBannerMessage.value = "माइक्रोफ़ोन की अनुमति आवश्यक है। कृपया Settings में जाकर अनुमति दें।"
            return
        }
        voiceEngine.startListening(
            onFinalResult = { spokenText ->
                sendMessage(spokenText, isVoiceInput = true)
            },
            onError = { errorMsg ->
                _statusBannerMessage.value = errorMsg
            }
        )
    }

    fun sendMessage(
        text: String,
        isVoiceInput: Boolean = false,
        hasLocationPermission: Boolean = false
    ) {
        val trimmed = text.trim()
        val imageToSend = _attachedBitmap.value
        if (trimmed.isBlank() && imageToSend == null) return

        val promptToUse = if (trimmed.isBlank() && imageToSend != null) {
            "इस तस्वीर में क्या है? विस्तार से समझाएँ।"
        } else {
            trimmed
        }

        _attachedBitmap.value = null

        viewModelScope.launch {
            val sessionId = _currentSessionId.value ?: run {
                val title = promptToUse.take(36)
                val newId = dao.insertSession(ChatSessionEntity(title = title))
                _currentSessionId.value = newId
                newId
            }

            dao.insertMessage(
                ChatMessageEntity(
                    sessionId = sessionId,
                    role = "user",
                    content = promptToUse
                )
            )
            dao.updateSession(sessionId, promptToUse.take(36))

            voiceEngine.setThinkingState()

            val locationWeatherInfo = if (prefs.locationAccessEnabled && hasLocationPermission) {
                locationWeatherRepo.getCurrentLocationAndWeather()
            } else {
                null
            }

            val historySnapshot = dao.getMessagesSnapshot(sessionId).dropLast(1)

            val aiResult = geminiService.generateAssistantResponse(
                apiKey = prefs.getApiKey(),
                modelName = prefs.selectedModel,
                history = historySnapshot,
                userPrompt = promptToUse,
                attachedBitmap = imageToSend,
                locationContext = locationWeatherInfo,
                enableSearchGrounding = prefs.internetSearchEnabled,
                preferredLanguage = prefs.appLanguage
            )

            val sourcesString = if (aiResult.sources.isNotEmpty()) {
                aiResult.sources.joinToString("\n") { "${it.first}|${it.second}" }
            } else null

            dao.insertMessage(
                ChatMessageEntity(
                    sessionId = sessionId,
                    role = "model",
                    content = aiResult.text,
                    sourcesJson = sourcesString
                )
            )

            if (!aiResult.isError && (isVoiceInput || prefs.autoSpeakResponses)) {
                voiceEngine.speak(aiResult.text)
            } else {
                voiceEngine.setIdleState()
            }
        }
    }

    fun testGeminiApiConnection(apiKeyToTest: String) {
        viewModelScope.launch {
            _apiTestStatus.value = "कनेक्शन जाँचा जा रहा है..."
            val result = geminiService.testConnection(apiKeyToTest, prefs.selectedModel)
            _apiTestStatus.value = result.fold(
                onSuccess = { "✅ $it" },
                onFailure = { "❌ ${it.message}" }
            )
        }
    }

    fun toggleBackgroundService(enable: Boolean) {
        prefs.backgroundServiceEnabled = enable
        val ctx = getApplication<Application>()
        if (enable) {
            AssistantForegroundService.start(ctx)
        } else {
            AssistantForegroundService.stop(ctx)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }
}
