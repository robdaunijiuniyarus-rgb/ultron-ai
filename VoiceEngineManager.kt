package com.ultron.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import java.util.UUID

enum class AssistantState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

class VoiceEngineManager(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState

    private val _partialSpeechText = MutableStateFlow("")
    val partialSpeechText: StateFlow<String> = _partialSpeechText

    private val _soundLevelDb = MutableStateFlow(0f)
    val soundLevelDb: StateFlow<Float> = _soundLevelDb

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted

    private var currentLanguageTag = "hi-IN"
    private var currentSpeechRate = 1.0f

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                applyVoiceSettings(currentLanguageTag, currentSpeechRate)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _assistantState.value = AssistantState.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        _assistantState.value = AssistantState.IDLE
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _assistantState.value = AssistantState.IDLE
                    }
                })
            }
        }
    }

    fun applyVoiceSettings(languageTag: String, speed: Float) {
        currentLanguageTag = languageTag
        currentSpeechRate = speed
        if (isTtsReady) {
            tts?.language = Locale.forLanguageTag(languageTag)
            tts?.setSpeechRate(speed)
        }
    }

    fun startListening(
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        stopSpeaking()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("इस डिवाइस पर Speech Recognition उपलब्ध नहीं है।")
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _assistantState.value = AssistantState.LISTENING
                    _partialSpeechText.value = ""
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    _soundLevelDb.value = rmsdB.coerceAtLeast(0f)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _soundLevelDb.value = 0f
                }

                override fun onError(error: Int) {
                    _assistantState.value = AssistantState.IDLE
                    _soundLevelDb.value = 0f
                    val errorMsg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "ऑडियो रिकॉर्डिंग त्रुटि"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "माइक्रोफ़ोन अनुमति नहीं मिली"
                        SpeechRecognizer.ERROR_NETWORK -> "वॉयस पहचान के लिए इंटरनेट आवश्यक है"
                        SpeechRecognizer.ERROR_NO_MATCH -> "आवाज़ समझ नहीं आई, कृपया दोबारा बोलें"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "कोई आवाज़ सुनाई नहीं दी"
                        else -> "वॉयस इनपुट त्रुटि ($error)"
                    }
                    onError(errorMsg)
                }

                override fun onResults(results: Bundle?) {
                    _assistantState.value = AssistantState.IDLE
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val finalText = matches?.firstOrNull().orEmpty()
                    _partialSpeechText.value = ""
                    if (finalText.isNotBlank()) {
                        onFinalResult(finalText)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    _partialSpeechText.value = partial
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        _assistantState.value = AssistantState.IDLE
        _soundLevelDb.value = 0f
    }

    fun setThinkingState() {
        _assistantState.value = AssistantState.THINKING
    }

    fun setIdleState() {
        _assistantState.value = AssistantState.IDLE
    }

    fun speak(text: String) {
        if (_isMuted.value || !isTtsReady || text.isBlank()) {
            _assistantState.value = AssistantState.IDLE
            return
        }
        val cleanText = text
            .replace(Regex("[*#`_]"), "")
            .replace(Regex("https?://\S+"), "")
            .trim()

        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        if (tts?.isSpeaking == true) {
            tts?.stop()
        }
        _assistantState.value = AssistantState.IDLE
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
        if (_isMuted.value) {
            stopSpeaking()
        }
    }

    fun release() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
    }
}
