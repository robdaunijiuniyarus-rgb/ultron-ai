package com.ultron.assistant.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecurePreferencesManager(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val securePrefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "ultron_secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private val appPrefs: SharedPreferences =
        context.getSharedPreferences("ultron_settings_prefs", Context.MODE_PRIVATE)

    // 1. Gemini API Settings
    fun saveApiKey(apiKey: String) {
        securePrefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
    }

    fun getApiKey(): String {
        return securePrefs.getString(KEY_GEMINI_API, "") ?: ""
    }

    fun clearApiKey() {
        securePrefs.edit().remove(KEY_GEMINI_API).apply()
    }

    var selectedModel: String
        get() = appPrefs.getString("gemini_model", "gemini-2.5-flash") ?: "gemini-2.5-flash"
        set(value) = appPrefs.edit().putString("gemini_model", value).apply()

    // 2. Voice Settings
    var voiceSpeed: Float
        get() = appPrefs.getFloat("voice_speed", 1.0f)
        set(value) = appPrefs.edit().putFloat("voice_speed", value).apply()

    var voiceLanguage: String
        get() = appPrefs.getString("voice_language", "hi-IN") ?: "hi-IN"
        set(value) = appPrefs.edit().putString("voice_language", value).apply()

    var autoSpeakResponses: Boolean
        get() = appPrefs.getBoolean("auto_speak", true)
        set(value) = appPrefs.edit().putBoolean("auto_speak", value).apply()

    // 4. Background Service Settings
    var backgroundServiceEnabled: Boolean
        get() = appPrefs.getBoolean("bg_service_enabled", false)
        set(value) = appPrefs.edit().putBoolean("bg_service_enabled", value).apply()

    var autoStartOnBoot: Boolean
        get() = appPrefs.getBoolean("auto_start_boot", false)
        set(value) = appPrefs.edit().putBoolean("auto_start_boot", value).apply()

    var wakeWordEnabled: Boolean
        get() = appPrefs.getBoolean("wake_word_enabled", false)
        set(value) = appPrefs.edit().putBoolean("wake_word_enabled", value).apply()

    // 5. Notifications
    var notificationsEnabled: Boolean
        get() = appPrefs.getBoolean("notifications_enabled", true)
        set(value) = appPrefs.edit().putBoolean("notifications_enabled", value).apply()

    // 6. App UI Language
    var appLanguage: String
        get() = appPrefs.getString("app_language", "Hindi") ?: "Hindi"
        set(value) = appPrefs.edit().putString("app_language", value).apply()

    // 7. Theme
    var darkThemeMode: String
        get() = appPrefs.getString("theme_mode", "AMOLED_DARK") ?: "AMOLED_DARK"
        set(value) = appPrefs.edit().putString("theme_mode", value).apply()

    // 8. Privacy & Security (Location & Internet toggles)
    var locationAccessEnabled: Boolean
        get() = appPrefs.getBoolean("privacy_location_enabled", true)
        set(value) = appPrefs.edit().putBoolean("privacy_location_enabled", value).apply()

    var internetSearchEnabled: Boolean
        get() = appPrefs.getBoolean("privacy_internet_enabled", true)
        set(value) = appPrefs.edit().putBoolean("privacy_internet_enabled", value).apply()

    fun clearAllSensitiveData() {
        securePrefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_GEMINI_API = "encrypted_gemini_api_key"
    }
}
