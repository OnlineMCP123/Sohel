package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.AiMode
import com.example.data.model.HardwareBackend
import com.example.data.model.JarvisSettings
import com.example.data.model.ReplyStyle
import com.example.data.model.VoiceEnginePreference
import com.example.data.model.VoiceInputMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class JarvisPreferences(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<JarvisSettings> = _settings.asStateFlow()

    private val _connectorToggles = MutableStateFlow(loadConnectorToggles())
    val connectorToggles: StateFlow<Map<String, Boolean>> = _connectorToggles.asStateFlow()

    fun getSettingsSnapshot(): JarvisSettings = _settings.value

    fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        val updated = transform(_settings.value)
        saveSettings(updated)
        _settings.value = updated
    }

    fun isConnectorEnabled(connectorId: String, defaultEnabled: Boolean = true): Boolean {
        return prefs.getBoolean("$KEY_CONNECTOR_PREFIX$connectorId", defaultEnabled)
    }

    fun setConnectorEnabled(connectorId: String, enabled: Boolean) {
        prefs.edit().putBoolean("$KEY_CONNECTOR_PREFIX$connectorId", enabled).apply()
        val updated = _connectorToggles.value.toMutableMap()
        updated[connectorId] = enabled
        _connectorToggles.value = updated
    }

    private fun loadConnectorToggles(): Map<String, Boolean> {
        val map = mutableMapOf<String, Boolean>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(KEY_CONNECTOR_PREFIX) && value is Boolean) {
                map[key.removePrefix(KEY_CONNECTOR_PREFIX)] = value
            }
        }
        return map
    }

    private fun loadSettings(): JarvisSettings {
        val aiMode = runCatching {
            AiMode.valueOf(prefs.getString(KEY_AI_MODE, AiMode.QUICK_RULES_ONLY.name)!!)
        }.getOrDefault(AiMode.QUICK_RULES_ONLY)

        val backend = runCatching {
            HardwareBackend.valueOf(prefs.getString(KEY_BACKEND, HardwareBackend.CPU.name)!!)
        }.getOrDefault(HardwareBackend.CPU)

        val voiceInput = runCatching {
            VoiceInputMode.valueOf(
                prefs.getString(KEY_VOICE_INPUT, VoiceInputMode.AUTO_HINGLISH.name)!!
            )
        }.getOrDefault(VoiceInputMode.AUTO_HINGLISH)

        val replyStyle = runCatching {
            ReplyStyle.valueOf(
                prefs.getString(KEY_REPLY_STYLE, ReplyStyle.CLASSIC_BRITISH.name)!!
            )
        }.getOrDefault(ReplyStyle.CLASSIC_BRITISH)

        val voiceEngine = runCatching {
            VoiceEnginePreference.valueOf(
                prefs.getString(
                    KEY_VOICE_ENGINE,
                    VoiceEnginePreference.ANDROID_OFFLINE_UK_IN.name
                )!!
            )
        }.getOrDefault(VoiceEnginePreference.ANDROID_OFFLINE_UK_IN)

        return JarvisSettings(
            aiMode = aiMode,
            hardwareBackend = backend,
            localModelPath = prefs.getString(KEY_LOCAL_MODEL_PATH, "") ?: "",
            localModelName = prefs.getString(KEY_LOCAL_MODEL_NAME, "") ?: "",
            localhostBaseUrl = prefs.getString(KEY_LOCALHOST_URL, "http://127.0.0.1:11434")
                ?: "http://127.0.0.1:11434",
            localhostModelName = prefs.getString(KEY_LOCALHOST_MODEL, "qwen2.5:1.5b")
                ?: "qwen2.5:1.5b",
            wakeWordAlwaysOn = prefs.getBoolean(KEY_WAKE_WORD_ON, false),
            customWakeModelName = prefs.getString(KEY_WAKE_MODEL_NAME, "") ?: "",
            customWakeModelPath = prefs.getString(KEY_WAKE_MODEL_PATH, "") ?: "",
            voiceInputMode = voiceInput,
            replyStyle = replyStyle,
            voiceEnginePreference = voiceEngine,
            customVoiceModelName = prefs.getString(KEY_VOICE_MODEL_NAME, "") ?: "",
            customVoiceModelPath = prefs.getString(KEY_VOICE_MODEL_PATH, "") ?: "",
            homeAssistantUrl = prefs.getString(KEY_HA_URL, "http://192.168.1.10:8123")
                ?: "http://192.168.1.10:8123",
            homeAssistantToken = prefs.getString(KEY_HA_TOKEN, "") ?: "",
            speakRepliesAloud = prefs.getBoolean(KEY_SPEAK_REPLIES, true)
        )
    }

    private fun saveSettings(s: JarvisSettings) {
        prefs.edit()
            .putString(KEY_AI_MODE, s.aiMode.name)
            .putString(KEY_BACKEND, s.hardwareBackend.name)
            .putString(KEY_LOCAL_MODEL_PATH, s.localModelPath)
            .putString(KEY_LOCAL_MODEL_NAME, s.localModelName)
            .putString(KEY_LOCALHOST_URL, s.localhostBaseUrl)
            .putString(KEY_LOCALHOST_MODEL, s.localhostModelName)
            .putBoolean(KEY_WAKE_WORD_ON, s.wakeWordAlwaysOn)
            .putString(KEY_WAKE_MODEL_NAME, s.customWakeModelName)
            .putString(KEY_WAKE_MODEL_PATH, s.customWakeModelPath)
            .putString(KEY_VOICE_INPUT, s.voiceInputMode.name)
            .putString(KEY_REPLY_STYLE, s.replyStyle.name)
            .putString(KEY_VOICE_ENGINE, s.voiceEnginePreference.name)
            .putString(KEY_VOICE_MODEL_NAME, s.customVoiceModelName)
            .putString(KEY_VOICE_MODEL_PATH, s.customVoiceModelPath)
            .putString(KEY_HA_URL, s.homeAssistantUrl)
            .putString(KEY_HA_TOKEN, s.homeAssistantToken)
            .putBoolean(KEY_SPEAK_REPLIES, s.speakRepliesAloud)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "jarvis_local_prefs"
        private const val KEY_CONNECTOR_PREFIX = "connector_enabled_"
        private const val KEY_AI_MODE = "ai_mode"
        private const val KEY_BACKEND = "hardware_backend"
        private const val KEY_LOCAL_MODEL_PATH = "local_model_path"
        private const val KEY_LOCAL_MODEL_NAME = "local_model_name"
        private const val KEY_LOCALHOST_URL = "localhost_url"
        private const val KEY_LOCALHOST_MODEL = "localhost_model"
        private const val KEY_WAKE_WORD_ON = "wake_word_always_on"
        private const val KEY_WAKE_MODEL_NAME = "wake_model_name"
        private const val KEY_WAKE_MODEL_PATH = "wake_model_path"
        private const val KEY_VOICE_INPUT = "voice_input_mode"
        private const val KEY_REPLY_STYLE = "reply_style"
        private const val KEY_VOICE_ENGINE = "voice_engine_pref"
        private const val KEY_VOICE_MODEL_NAME = "voice_model_name"
        private const val KEY_VOICE_MODEL_PATH = "voice_model_path"
        private const val KEY_HA_URL = "home_assistant_url"
        private const val KEY_HA_TOKEN = "home_assistant_token"
        private const val KEY_SPEAK_REPLIES = "speak_replies_aloud"
    }
}
