package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.BalancedJsonExtractor
import com.example.ai.JarvisPersonaFormatter
import com.example.ai.LocalLlmEngine
import com.example.ai.LocalhostLlmClient
import com.example.ai.QuickRuleMatch
import com.example.ai.TrilingualNormalizer
import com.example.ai.TrilingualQuickRulesRouter
import com.example.connectors.ConnectorRegistry
import com.example.connectors.ConnectorUiItem
import com.example.connectors.DynamicWebhookConnector
import com.example.data.local.ConversationEntryEntity
import com.example.data.local.CustomWebhookEntity
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisPreferences
import com.example.data.local.JarvisRepository
import com.example.data.local.PrivateNoteEntity
import com.example.data.model.AiMode
import com.example.data.model.AssistantState
import com.example.data.model.DetectedLanguage
import com.example.data.model.HardwareBackend
import com.example.data.model.JarvisSettings
import com.example.data.model.ModelLoadState
import com.example.data.model.ReplyStyle
import com.example.data.model.VoiceEnginePreference
import com.example.data.model.VoiceInputMode
import com.example.voice.ActivationChimePlayer
import com.example.voice.JarvisTtsEngine
import com.example.voice.JarvisWakeWordService
import com.example.voice.OfflineSttManager
import com.example.voice.WakeWordEvent
import com.example.voice.WakeWordEventBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class WebhookTestStatus(
    val isTesting: Boolean = false,
    val success: Boolean? = null,
    val message: String = ""
)

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = JarvisDatabase.getInstance(appContext)
    private val preferences = JarvisPreferences(appContext)
    private val repository = JarvisRepository(database, preferences)
    private val connectorRegistry = ConnectorRegistry(repository)

    private val localLlmEngine = LocalLlmEngine(appContext)
    private val localhostLlmClient = LocalhostLlmClient()
    private val ttsEngine = JarvisTtsEngine(appContext)

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(0f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _webhookTests = MutableStateFlow<Map<Long, WebhookTestStatus>>(emptyMap())
    val webhookTests: StateFlow<Map<Long, WebhookTestStatus>> = _webhookTests.asStateFlow()

    private val _localhostTestMessage = MutableStateFlow<String?>(null)
    val localhostTestMessage: StateFlow<String?> = _localhostTestMessage.asStateFlow()

    private val _homeAssistantTestMessage = MutableStateFlow<String?>(null)
    val homeAssistantTestMessage: StateFlow<String?> = _homeAssistantTestMessage.asStateFlow()

    val settings: StateFlow<JarvisSettings> = repository.settings
    val modelLoadState: StateFlow<ModelLoadState> = localLlmEngine.loadState
    val activeVoiceDescription: StateFlow<String> = ttsEngine.activeVoiceDescription
    val isWakeServiceRunning: StateFlow<Boolean> = WakeWordEventBus.isServiceRunning

    val conversations: StateFlow<List<ConversationEntryEntity>> = repository.conversations.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val privateNotes: StateFlow<List<PrivateNoteEntity>> = repository.privateNotes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val customWebhooks: StateFlow<List<CustomWebhookEntity>> = repository.customWebhooks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val connectors: StateFlow<List<ConnectorUiItem>> = combine(
        repository.connectorToggles,
        repository.customWebhooks
    ) { toggles, webhooks ->
        connectorRegistry.buildConnectorItems(toggles, webhooks)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val sttManager = OfflineSttManager(
        context = appContext,
        onRmsChanged = { rms -> _audioAmplitude.value = rms },
        onPartialResult = { partial -> _partialTranscript.value = partial },
        onFinalResult = { transcript ->
            _partialTranscript.value = ""
            submitCommand(transcript)
        },
        onError = { errorMsg ->
            _partialTranscript.value = ""
            _statusBanner.value = errorMsg
            restoreIdleOrStandbyState()
            WakeWordEventBus.resumeStandbyAfterTurn()
        }
    )

    init {
        observeWakeWordBus()
        autoReloadSavedLocalModelIfPresent()
    }

    private fun observeWakeWordBus() {
        viewModelScope.launch {
            WakeWordEventBus.isServiceRunning.collect { running ->
                if (running && _assistantState.value == AssistantState.IDLE) {
                    _assistantState.value = AssistantState.WAKE_STANDBY
                } else if (!running && _assistantState.value == AssistantState.WAKE_STANDBY) {
                    _assistantState.value = AssistantState.IDLE
                }
            }
        }

        viewModelScope.launch {
            WakeWordEventBus.rmsLevel.collect { rms ->
                if (_assistantState.value == AssistantState.WAKE_STANDBY) {
                    _audioAmplitude.value = rms * 0.45f
                }
            }
        }

        viewModelScope.launch {
            WakeWordEventBus.events.collect { event ->
                when (event) {
                    is WakeWordEvent.Detected -> {
                        if (event.trailingCommand.isNotBlank()) {
                            submitCommand(event.trailingCommand)
                        } else {
                            startOfflineVoiceCapture(playChime = false)
                        }
                    }

                    is WakeWordEvent.StatusMessage -> {
                        _statusBanner.value = event.message
                    }
                }
            }
        }
    }

    private fun autoReloadSavedLocalModelIfPresent() {
        val current = settings.value
        if (current.aiMode == AiMode.MEDIAPIPE_LOCAL &&
            current.localModelPath.isNotBlank() &&
            File(current.localModelPath).exists()
        ) {
            viewModelScope.launch {
                localLlmEngine.loadModel(current.localModelPath, current.hardwareBackend)
            }
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun startOfflineVoiceCapture(playChime: Boolean = true) {
        if (_assistantState.value == AssistantState.LISTENING) {
            sttManager.stopListening()
            restoreIdleOrStandbyState()
            WakeWordEventBus.resumeStandbyAfterTurn()
            return
        }
        ttsEngine.stop()
        WakeWordEventBus.pauseStandbyForActiveTurn()
        if (playChime) ActivationChimePlayer.playWakeChime()
        _statusBanner.value = null
        _partialTranscript.value = ""
        _assistantState.value = AssistantState.LISTENING
        sttManager.startListening(settings.value.voiceInputMode)
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        preferences.updateSettings { it.copy(wakeWordAlwaysOn = enabled) }
        if (enabled) {
            JarvisWakeWordService.start(appContext)
            _assistantState.value = AssistantState.WAKE_STANDBY
            _statusBanner.value = "Hands-free offline standby active — say \"Jarvis\"."
        } else {
            JarvisWakeWordService.stop(appContext)
            if (_assistantState.value == AssistantState.WAKE_STANDBY) {
                _assistantState.value = AssistantState.IDLE
            }
            _statusBanner.value = "Always-listening wake word paused to conserve battery."
        }
    }

    fun submitCommand(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            _statusBanner.value = null
            _assistantState.value = AssistantState.THINKING
            _audioAmplitude.value = 0f

            val currentSettings = settings.value
            val normalized = TrilingualNormalizer.normalize(trimmed)
            val webhooksSnapshot = repository.getCustomWebhooksSnapshot()
            val togglesSnapshot = repository.connectorToggles.value
            val enabledIds = connectorRegistry.getEnabledConnectorIds(togglesSnapshot, webhooksSnapshot)

            // Log user utterance strictly in local Room DB
            repository.addConversationEntry(
                ConversationEntryEntity(
                    role = "USER",
                    text = trimmed,
                    detectedLanguage = normalized.detectedLanguage.name
                )
            )

            var finalReply = ""
            var usedConnectorName: String? = null
            var usedActionName: String? = null
            var actionSuccess = true
            var engineTag = "QUICK_RULES"

            // 1. Try LLM brain first if configured and ready
            val useMediaPipe = currentSettings.aiMode == AiMode.MEDIAPIPE_LOCAL && localLlmEngine.isLoaded
            val useLocalhost = currentSettings.aiMode == AiMode.LOCALHOST_SERVER

            var handledByLlm = false
            if (useMediaPipe || useLocalhost) {
                val catalog = connectorRegistry.buildCompactToolCatalog(togglesSnapshot, webhooksSnapshot)
                val systemPrompt = JarvisPersonaFormatter.buildSystemPrompt(
                    toolCatalog = catalog,
                    replyStyle = currentSettings.replyStyle,
                    userLanguage = normalized.detectedLanguage
                )

                val llmResult = if (useMediaPipe) {
                    engineTag = "MEDIAPIPE"
                    localLlmEngine.generateResponse("$systemPrompt\n\nUser: ${normalized.cleaned}\nJSON:")
                } else {
                    engineTag = "LOCALHOST"
                    localhostLlmClient.generate(
                        baseUrl = currentSettings.localhostBaseUrl,
                        modelName = currentSettings.localhostModelName,
                        systemPrompt = systemPrompt,
                        userPrompt = normalized.cleaned
                    )
                }

                llmResult.onSuccess { rawLlmText ->
                    val parsed = BalancedJsonExtractor.parseToolCall(rawLlmText)
                    if (parsed != null) {
                        if (parsed.connectorId.isNotBlank() && parsed.connectorId != "none") {
                            val (cName, result) = connectorRegistry.dispatch(
                                connectorId = parsed.connectorId,
                                action = parsed.action,
                                params = parsed.params,
                                customWebhooks = webhooksSnapshot,
                                context = appContext
                            )
                            usedConnectorName = cName
                            usedActionName = parsed.action
                            actionSuccess = result.success
                            finalReply = if (result.success && parsed.reply.isNotBlank()) {
                                parsed.reply
                            } else {
                                JarvisPersonaFormatter.formatReply(
                                    replyStyle = currentSettings.replyStyle,
                                    userLanguage = normalized.detectedLanguage,
                                    english = result.spokenEnglish,
                                    hinglish = result.spokenHinglish,
                                    hindi = result.spokenHindi
                                )
                            }
                            handledByLlm = true
                        } else if (parsed.reply.isNotBlank()) {
                            finalReply = parsed.reply
                            handledByLlm = true
                        }
                    } else if (rawLlmText.isNotBlank()) {
                        // Clean fallback if local model answered directly in plain text
                        finalReply = rawLlmText.take(360)
                        handledByLlm = true
                    }
                }.onFailure { err ->
                    _statusBanner.value = "Local LLM fallback to Quick Rules: ${err.message}"
                }
            }

            // 2. Trilingual Offline Quick Rules Router (instant primary or seamless LLM fallback)
            if (!handledByLlm) {
                engineTag = "QUICK_RULES"
                val match = TrilingualQuickRulesRouter.route(
                    cmd = normalized,
                    enabledConnectorIds = enabledIds,
                    customWebhooks = webhooksSnapshot,
                    replyStyle = currentSettings.replyStyle
                )

                when (match) {
                    is QuickRuleMatch.ToolAction -> {
                        val (cName, result) = connectorRegistry.dispatch(
                            connectorId = match.connectorId,
                            action = match.action,
                            params = match.params,
                            customWebhooks = webhooksSnapshot,
                            context = appContext
                        )
                        usedConnectorName = cName
                        usedActionName = match.action
                        actionSuccess = result.success
                        finalReply = JarvisPersonaFormatter.formatReply(
                            replyStyle = currentSettings.replyStyle,
                            userLanguage = normalized.detectedLanguage,
                            english = result.spokenEnglish,
                            hinglish = result.spokenHinglish,
                            hindi = result.spokenHindi
                        )
                    }

                    is QuickRuleMatch.DirectReply -> {
                        finalReply = match.replyText
                    }

                    null -> {
                        actionSuccess = false
                        finalReply = JarvisPersonaFormatter.formatReply(
                            replyStyle = currentSettings.replyStyle,
                            userLanguage = normalized.detectedLanguage,
                            english = "I didn't match a quick rule for that yet, Sir. Try a command like battery, torch, YouTube, alarm, or load a local .task model in AI & Voice for open-ended reasoning.",
                            hinglish = "Sir, is command ke liye quick rule match nahi hua. Battery, torch, YouTube, alarm try karein — ya AI & Voice mein local .task model load karein.",
                            hindi = "सर, इसके लिए त्वरित नियम नहीं मिला। बैटरी, टॉर्च, यूट्यूब या अलार्म आज़माएँ, या सेटिंग्स में लोकल .task मॉडल लोड करें।"
                        )
                    }
                }
            }

            repository.addConversationEntry(
                ConversationEntryEntity(
                    role = "JARVIS",
                    text = finalReply,
                    detectedLanguage = normalized.detectedLanguage.name,
                    connectorName = usedConnectorName,
                    actionName = usedActionName,
                    success = actionSuccess,
                    engineUsed = engineTag
                )
            )

            if (currentSettings.speakRepliesAloud) {
                _assistantState.value = AssistantState.SPEAKING
                ttsEngine.speak(
                    text = finalReply,
                    replyStyle = currentSettings.replyStyle,
                    detectedLanguage = normalized.detectedLanguage,
                    enginePreference = currentSettings.voiceEnginePreference,
                    customVoiceModelPath = currentSettings.customVoiceModelPath
                ) {
                    restoreIdleOrStandbyState()
                    WakeWordEventBus.resumeStandbyAfterTurn()
                }
            } else {
                restoreIdleOrStandbyState()
                WakeWordEventBus.resumeStandbyAfterTurn()
            }
        }
    }

    private fun restoreIdleOrStandbyState() {
        _assistantState.value = if (WakeWordEventBus.isServiceRunning.value) {
            AssistantState.WAKE_STANDBY
        } else {
            AssistantState.IDLE
        }
    }

    fun clearConversations() {
        viewModelScope.launch {
            repository.clearConversationHistory()
        }
    }

    // --- Connector Hub Actions ---

    fun toggleConnector(connector: ConnectorUiItem, enabled: Boolean) {
        if (connector.isCustom && connector.customWebhook != null) {
            viewModelScope.launch {
                repository.setCustomWebhookEnabled(connector.customWebhook.id, enabled)
            }
        } else {
            preferences.setConnectorEnabled(connector.id, enabled)
        }
    }

    fun addCustomWebhook(
        name: String,
        description: String,
        endpointUrl: String,
        httpMethod: String,
        authHeader: String,
        triggerKeywords: String
    ) {
        viewModelScope.launch {
            repository.addCustomWebhook(
                CustomWebhookEntity(
                    name = name.trim(),
                    description = description.trim(),
                    endpointUrl = endpointUrl.trim(),
                    httpMethod = httpMethod.uppercase(),
                    authHeader = authHeader.trim(),
                    triggerKeywords = triggerKeywords.trim(),
                    enabled = true
                )
            )
        }
    }

    fun deleteCustomWebhook(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomWebhook(id)
        }
    }

    fun testCustomWebhook(webhook: CustomWebhookEntity) {
        viewModelScope.launch {
            _webhookTests.value = _webhookTests.value + (webhook.id to WebhookTestStatus(isTesting = true))
            val result = DynamicWebhookConnector.executeWebhookRequest(
                endpointUrl = webhook.endpointUrl,
                httpMethod = webhook.httpMethod,
                authHeader = webhook.authHeader,
                commandText = "JARVIS connectivity test"
            )
            val status = result.fold(
                onSuccess = { (code, ms, _) ->
                    WebhookTestStatus(
                        isTesting = false,
                        success = true,
                        message = "HTTP $code • ${ms}ms"
                    )
                },
                onFailure = { err ->
                    WebhookTestStatus(
                        isTesting = false,
                        success = false,
                        message = err.message ?: "Request failed"
                    )
                }
            )
            _webhookTests.value = _webhookTests.value + (webhook.id to status)
        }
    }

    // --- Local AI & Voice Settings Actions ---

    fun importAndLoadLocalModel(uri: Uri) {
        viewModelScope.launch {
            val copyResult = localLlmEngine.importModelFromUri(uri)
            copyResult.onSuccess { destFile ->
                preferences.updateSettings {
                    it.copy(
                        localModelPath = destFile.absolutePath,
                        localModelName = destFile.name,
                        aiMode = AiMode.MEDIAPIPE_LOCAL
                    )
                }
                localLlmEngine.loadModel(destFile.absolutePath, settings.value.hardwareBackend)
            }
        }
    }

    fun reloadLocalModel() {
        val current = settings.value
        if (current.localModelPath.isBlank()) return
        viewModelScope.launch {
            localLlmEngine.loadModel(current.localModelPath, current.hardwareBackend)
        }
    }

    fun unloadLocalModel() {
        viewModelScope.launch {
            localLlmEngine.unloadModel()
        }
    }

    fun setAiMode(mode: AiMode) {
        preferences.updateSettings { it.copy(aiMode = mode) }
        if (mode == AiMode.MEDIAPIPE_LOCAL &&
            settings.value.localModelPath.isNotBlank() &&
            !localLlmEngine.isLoaded
        ) {
            reloadLocalModel()
        }
    }

    fun setHardwareBackend(backend: HardwareBackend) {
        preferences.updateSettings { it.copy(hardwareBackend = backend) }
        val current = settings.value
        if (current.localModelPath.isNotBlank() && File(current.localModelPath).exists()) {
            viewModelScope.launch {
                localLlmEngine.loadModel(current.localModelPath, backend)
            }
        }
    }

    fun updateLocalhostConfig(url: String, model: String) {
        preferences.updateSettings {
            it.copy(localhostBaseUrl = url.trim(), localhostModelName = model.trim())
        }
    }

    fun testLocalhostServer() {
        viewModelScope.launch {
            _localhostTestMessage.value = "Testing localhost server…"
            val res = localhostLlmClient.pingServer(settings.value.localhostBaseUrl)
            _localhostTestMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { "Unreachable: ${it.message ?: "Start Ollama / llama.cpp in Termux"}" }
            )
        }
    }

    fun setVoiceInputMode(mode: VoiceInputMode) {
        preferences.updateSettings { it.copy(voiceInputMode = mode) }
    }

    fun setReplyStyle(style: ReplyStyle) {
        preferences.updateSettings { it.copy(replyStyle = style) }
    }

    fun setVoiceEnginePreference(pref: VoiceEnginePreference) {
        preferences.updateSettings { it.copy(voiceEnginePreference = pref) }
    }

    fun setSpeakRepliesAloud(enabled: Boolean) {
        preferences.updateSettings { it.copy(speakRepliesAloud = enabled) }
    }

    fun importWakeModel(uri: Uri) {
        viewModelScope.launch {
            localLlmEngine.importAuxiliaryModel(uri, "wake_models").onSuccess { file ->
                preferences.updateSettings {
                    it.copy(customWakeModelName = file.name, customWakeModelPath = file.absolutePath)
                }
                _statusBanner.value = "Imported local wake-word file: ${file.name}"
            }.onFailure { err ->
                _statusBanner.value = "Wake model import failed: ${err.message}"
            }
        }
    }

    fun importVoiceModel(uri: Uri) {
        viewModelScope.launch {
            localLlmEngine.importAuxiliaryModel(uri, "voice_models").onSuccess { file ->
                preferences.updateSettings {
                    it.copy(
                        customVoiceModelName = file.name,
                        customVoiceModelPath = file.absolutePath,
                        voiceEnginePreference = VoiceEnginePreference.LOCAL_NEURAL_MODEL
                    )
                }
                _statusBanner.value = "Imported local voice model: ${file.name}"
            }.onFailure { err ->
                _statusBanner.value = "Voice model import failed: ${err.message}"
            }
        }
    }

    fun testJarvisVoice() {
        val current = settings.value
        val sample = when (current.replyStyle) {
            ReplyStyle.CLASSIC_BRITISH ->
                "Good day, Sir. All local on-device neural subsystems are operating at peak efficiency."
            ReplyStyle.HINGLISH_JARVIS ->
                "Namaste Sir, JARVIS 100 percent local on-device mode mein ready hai. Batayein kya madad karun?"
            ReplyStyle.MATCH_LANGUAGE ->
                "At your service, Sir. Main English, Hinglish aur हिंदी teeno samajh sakta hoon."
        }
        val lang = when (current.replyStyle) {
            ReplyStyle.CLASSIC_BRITISH -> DetectedLanguage.ENGLISH
            ReplyStyle.HINGLISH_JARVIS -> DetectedLanguage.HINGLISH
            ReplyStyle.MATCH_LANGUAGE -> DetectedLanguage.HINGLISH
        }
        ttsEngine.speak(
            text = sample,
            replyStyle = current.replyStyle,
            detectedLanguage = lang,
            enginePreference = current.voiceEnginePreference,
            customVoiceModelPath = current.customVoiceModelPath
        )
    }

    fun updateHomeAssistantConfig(url: String, token: String) {
        preferences.updateSettings {
            it.copy(homeAssistantUrl = url.trim(), homeAssistantToken = token.trim())
        }
    }

    fun testHomeAssistantConnection() {
        viewModelScope.launch {
            _homeAssistantTestMessage.value = "Checking local Wi-Fi Home Assistant…"
            val s = settings.value
            val res = connectorRegistry.smartHomeConnector.testConnection(
                baseUrl = s.homeAssistantUrl,
                token = s.homeAssistantToken
            )
            _homeAssistantTestMessage.value = res.fold(
                onSuccess = { it },
                onFailure = { "Error: ${it.message ?: "Connection failed"}" }
            )
        }
    }

    override fun onCleared() {
        sttManager.destroy()
        ttsEngine.shutdown()
        localLlmEngine.closeBlocking()
        super.onCleared()
    }
}
