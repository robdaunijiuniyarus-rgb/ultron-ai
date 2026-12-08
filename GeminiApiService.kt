package com.ultron.assistant.data.remote

import android.graphics.Bitmap
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.Content
import com.google.ai.client.generativeai.type.GoogleSearchRetrieval
import com.google.ai.client.generativeai.type.Tool
import com.google.ai.client.generativeai.type.content
import com.google.ai.client.generativeai.type.generationConfig
import com.ultron.assistant.data.local.ChatMessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AiResponseResult(
    val text: String,
    val sources: List<Pair<String, String>> = emptyList(),
    val isError: Boolean = false
)

class GeminiApiService {

    suspend fun testConnection(apiKey: String, modelName: String): Result<String> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("API Key खाली है। कृपया पहले API Key दर्ज करें।"))
            }
            try {
                val model = GenerativeModel(
                    modelName = modelName,
                    apiKey = apiKey
                )
                val response = model.generateContent("Reply with only: OK")
                if (!response.text.isNullOrBlank()) {
                    Result.success("कनेक्शन सफल! मॉडल ($modelName) सक्रिय है।")
                } else {
                    Result.failure(Exception("API से खाली जवाब मिला।"))
                }
            } catch (e: Exception) {
                Result.failure(Exception(parseGeminiError(e)))
            }
        }

    suspend fun generateAssistantResponse(
        apiKey: String,
        modelName: String,
        history: List<ChatMessageEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap? = null,
        locationContext: String? = null,
        enableSearchGrounding: Boolean = true,
        preferredLanguage: String = "Hindi"
    ): AiResponseResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext AiResponseResult(
                text = "Gemini API Key सेट नहीं है। कृपया Settings > Gemini API Settings में जाकर अपनी API Key जोड़ें।",
                isError = true
            )
        }

        try {
            val systemInstructionText = buildString {
                append("You are Ultron, an intelligent, helpful, and concise personal AI Assistant on Android. ")
                append("Respond naturally in $preferredLanguage unless the user asks in another language. ")
                append("Keep spoken-friendly formatting clear and structured. ")
                if (!locationContext.isNullOrBlank()) {
                    append("\nUser's current verified context (provided with user permission): $locationContext")
                }
            }

            val tools = if (enableSearchGrounding && attachedBitmap == null) {
                listOf(Tool(googleSearchRetrieval = GoogleSearchRetrieval()))
            } else {
                emptyList()
            }

            val model = GenerativeModel(
                modelName = modelName,
                apiKey = apiKey,
                generationConfig = generationConfig {
                    temperature = 0.7f
                    topK = 40
                    topP = 0.95f
                    maxOutputTokens = 2048
                },
                systemInstruction = content { text(systemInstructionText) },
                tools = tools
            )

            val chatHistoryContent: List<Content> = history.takeLast(12).map { msg ->
                content(role = if (msg.role == "user") "user" else "model") {
                    text(msg.content)
                }
            }

            val chat = model.startChat(history = chatHistoryContent)

            val inputContent = content {
                if (attachedBitmap != null) {
                    image(attachedBitmap)
                }
                text(userPrompt)
            }

            val response = chat.sendMessage(inputContent)
            val replyText = response.text ?: "माफ़ कीजिए, कोई उत्तर तैयार नहीं हो सका।"

            val extractedSources = mutableListOf<Pair<String, String>>()
            response.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { chunk ->
                val web = chunk.web
                if (web != null && !web.uri.isNullOrBlank()) {
                    extractedSources.add((web.title ?: web.uri!!) to web.uri!!)
                }
            }

            AiResponseResult(
                text = replyText,
                sources = extractedSources.distinctBy { it.second },
                isError = false
            )
        } catch (e: Exception) {
            AiResponseResult(
                text = parseGeminiError(e),
                isError = true
            )
        }
    }

    private fun parseGeminiError(e: Exception): String {
        val msg = e.message ?: "अज्ञात त्रुटि"
        return when {
            msg.contains("API_KEY_INVALID", ignoreCase = true) || msg.contains("400") ->
                "अमान्य API Key। कृपया Settings में जाकर सही Gemini API Key जाँचें।"
            msg.contains("429") || msg.contains("quota", ignoreCase = true) ->
                "API कोटा या रेट लिमिट पूरी हो गई है। कृपया थोड़ी देर बाद प्रयास करें।"
            msg.contains("Unable to resolve host", ignoreCase = true) || msg.contains("timeout", ignoreCase = true) ->
                "इंटरनेट कनेक्शन उपलब्ध नहीं है या सर्वर से संपर्क नहीं हो पा रहा है।"
            else -> "AI त्रुटि: $msg"
        }
    }
}
