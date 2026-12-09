package com.example.data.model

enum class AiMode(val label: String, val subtitle: String) {
    MEDIAPIPE_LOCAL(
        label = "On-Device MediaPipe",
        subtitle = "Runs quantized .task / .litertlm / .bin LLM locally"
    ),
    LOCALHOST_SERVER(
        label = "Localhost Server",
        subtitle = "Connects to on-phone Termux Ollama / llama.cpp (127.0.0.1)"
    ),
    QUICK_RULES_ONLY(
        label = "Quick Rules",
        subtitle = "Instant zero-latency trilingual offline command router"
    )
}

enum class HardwareBackend(val label: String) {
    CPU("CPU (Universal)"),
    GPU("GPU (OpenCL)")
}

enum class VoiceInputMode(val label: String, val localeTag: String) {
    AUTO_HINGLISH("Auto Hinglish (Hindi + English Mixed)", "en-IN"),
    HINDI_IN("Hindi (hi-IN)", "hi-IN"),
    ENGLISH_IN("English (en-IN)", "en-IN")
}

enum class ReplyStyle(val label: String, val example: String) {
    CLASSIC_BRITISH(
        label = "Classic British Jarvis",
        example = "\"Right away, Sir. Opening YouTube.\""
    ),
    HINGLISH_JARVIS(
        label = "Hinglish Jarvis",
        example = "\"Bilkul Sir, YouTube open kar raha hoon.\""
    ),
    MATCH_LANGUAGE(
        label = "Match User Language",
        example = "Matches English, Hinglish, or Hindi while keeping \"Sir\""
    )
}

enum class VoiceEnginePreference(val label: String, val subtitle: String) {
    ANDROID_OFFLINE_UK_IN(
        label = "Built-in Offline UK / IN TTS",
        subtitle = "Zero-setup offline British male & Indian voices"
    ),
    LOCAL_NEURAL_MODEL(
        label = "Local Neural Voice Pack (Piper / Sherpa)",
        subtitle = "Uses imported local .onnx voice model with offline fallback"
    )
}

enum class DetectedLanguage {
    ENGLISH,
    HINGLISH,
    HINDI
}

enum class AssistantState {
    IDLE,
    WAKE_STANDBY,
    LISTENING,
    THINKING,
    SPEAKING
}

sealed class ModelLoadState {
    data object Unloaded : ModelLoadState()
    data class Copying(val fileName: String, val progressPercent: Int = 0) : ModelLoadState()
    data class Loading(val fileName: String, val backend: HardwareBackend) : ModelLoadState()
    data class Loaded(
        val fileName: String,
        val filePath: String,
        val sizeMb: Long,
        val backend: HardwareBackend
    ) : ModelLoadState()

    data class Error(val message: String) : ModelLoadState()
}

data class JarvisSettings(
    val aiMode: AiMode = AiMode.QUICK_RULES_ONLY,
    val hardwareBackend: HardwareBackend = HardwareBackend.CPU,
    val localModelPath: String = "",
    val localModelName: String = "",
    val localhostBaseUrl: String = "http://127.0.0.1:11434",
    val localhostModelName: String = "qwen2.5:1.5b",
    val wakeWordAlwaysOn: Boolean = false,
    val customWakeModelName: String = "",
    val customWakeModelPath: String = "",
    val voiceInputMode: VoiceInputMode = VoiceInputMode.AUTO_HINGLISH,
    val replyStyle: ReplyStyle = ReplyStyle.CLASSIC_BRITISH,
    val voiceEnginePreference: VoiceEnginePreference = VoiceEnginePreference.ANDROID_OFFLINE_UK_IN,
    val customVoiceModelName: String = "",
    val customVoiceModelPath: String = "",
    val homeAssistantUrl: String = "http://192.168.1.10:8123",
    val homeAssistantToken: String = "",
    val speakRepliesAloud: Boolean = true
)
