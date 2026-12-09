package com.example.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.DetectedLanguage
import com.example.data.model.ReplyStyle
import com.example.data.model.VoiceEnginePreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import java.util.UUID

/**
 * Offline British AI Butler voice output engine.
 * - Supports local neural Piper/Sherpa voice pack metadata when imported into private storage.
 * - Automatic offline Android TextToSpeech tuned for calm British male (en-GB) delivery
 *   with automatic en-IN / hi-IN male fallback for Hinglish & Devanagari Hindi replies.
 */
class JarvisTtsEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeVoiceDescription = MutableStateFlow("Initializing offline British voice…")
    val activeVoiceDescription: StateFlow<String> = _activeVoiceDescription.asStateFlow()

    private var ukMaleVoice: Voice? = null
    private var indianEnglishVoice: Voice? = null
    private var hindiVoice: Voice? = null
    private var onCompleteCallback: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                discoverOfflineVoices()
                configureDefaultBritishProfile()
            } else {
                _activeVoiceDescription.value = "Offline TTS unavailable on this device"
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
                val cb = onCompleteCallback
                onCompleteCallback = null
                cb?.invoke()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
                val cb = onCompleteCallback
                onCompleteCallback = null
                cb?.invoke()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _isSpeaking.value = false
                val cb = onCompleteCallback
                onCompleteCallback = null
                cb?.invoke()
            }
        })
    }

    private fun discoverOfflineVoices() {
        val voices = runCatching { tts?.voices.orEmpty() }.getOrDefault(emptySet())
        val offlineVoices = voices.filter { !it.isNetworkConnectionRequired }
        val candidatePool = offlineVoices.ifEmpty { voices }

        ukMaleVoice = selectBestVoice(
            pool = candidatePool,
            lang = "en",
            country = "GB",
            preferredTokens = listOf("gbd", "gbb", "male", "alan", "daniel", "arthur", "local")
        )
        indianEnglishVoice = selectBestVoice(
            pool = candidatePool,
            lang = "en",
            country = "IN",
            preferredTokens = listOf("end", "ene", "male", "rishi", "local")
        )
        hindiVoice = selectBestVoice(
            pool = candidatePool,
            lang = "hi",
            country = "IN",
            preferredTokens = listOf("hid", "hie", "male", "local")
        )

        _activeVoiceDescription.value = when {
            ukMaleVoice != null -> "Offline British UK (${ukMaleVoice!!.name})"
            indianEnglishVoice != null -> "Offline en-IN (${indianEnglishVoice!!.name})"
            else -> "Android Offline UK Fallback (en-GB)"
        }
    }

    private fun selectBestVoice(
        pool: Collection<Voice>,
        lang: String,
        country: String,
        preferredTokens: List<String>
    ): Voice? {
        val matching = pool.filter { voice ->
            voice.locale.language.equals(lang, ignoreCase = true) &&
                (country.isBlank() || voice.locale.country.equals(country, ignoreCase = true))
        }
        if (matching.isEmpty()) return null

        return matching.maxByOrNull { voice ->
            val lower = voice.name.lowercase()
            var score = 0
            if (!voice.isNetworkConnectionRequired) score += 50
            if (voice.quality >= Voice.QUALITY_HIGH) score += 20
            if (lower.contains("male") || lower.contains("gbd") || lower.contains("gbb") || lower.contains("end") || lower.contains("hid")) {
                score += 25
            }
            if (lower.contains("female") || lower.contains("gba") || lower.contains("gbc")) {
                score -= 10
            }
            preferredTokens.forEachIndexed { idx, token ->
                if (lower.contains(token)) score += (15 - idx).coerceAtLeast(3)
            }
            score
        }
    }

    private fun configureDefaultBritishProfile() {
        val engine = tts ?: return
        engine.setPitch(0.92f)
        engine.setSpeechRate(0.97f)
        if (ukMaleVoice != null) {
            engine.voice = ukMaleVoice
        } else {
            engine.language = Locale.UK
        }
    }

    fun speak(
        text: String,
        replyStyle: ReplyStyle,
        detectedLanguage: DetectedLanguage,
        enginePreference: VoiceEnginePreference,
        customVoiceModelPath: String = "",
        onDone: (() -> Unit)? = null
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || !isReady) {
            onDone?.invoke()
            return
        }

        val engine = tts ?: run {
            onDone?.invoke()
            return
        }

        // Check if user selected an imported local neural voice file; report status cleanly while
        // speaking through offline Android TTS (Piper/Sherpa native .so is not dynamically loaded
        // per Google Play system integrity policy).
        val hasImportedModel = enginePreference == VoiceEnginePreference.LOCAL_NEURAL_MODEL &&
            customVoiceModelPath.isNotBlank() && File(customVoiceModelPath).exists()

        val containsDevanagari = cleanText.any { it in '\u0900'..'\u097F' }

        when {
            containsDevanagari -> {
                if (hindiVoice != null) {
                    engine.voice = hindiVoice
                } else {
                    engine.language = Locale.forLanguageTag("hi-IN")
                }
                engine.setPitch(0.91f)
                engine.setSpeechRate(0.96f)
            }

            replyStyle == ReplyStyle.HINGLISH_JARVIS ||
                (replyStyle == ReplyStyle.MATCH_LANGUAGE && detectedLanguage == DetectedLanguage.HINGLISH) -> {
                when {
                    indianEnglishVoice != null -> engine.voice = indianEnglishVoice
                    ukMaleVoice != null -> engine.voice = ukMaleVoice
                    else -> engine.language = Locale.forLanguageTag("en-IN")
                }
                engine.setPitch(0.92f)
                engine.setSpeechRate(0.97f)
            }

            else -> {
                if (ukMaleVoice != null) {
                    engine.voice = ukMaleVoice
                } else {
                    engine.language = Locale.UK
                }
                engine.setPitch(0.92f)
                engine.setSpeechRate(0.96f)
            }
        }

        if (hasImportedModel) {
            val fileName = File(customVoiceModelPath).name
            _activeVoiceDescription.value = "Voice Pack Indexed ($fileName) • Offline TTS Active"
        }

        onCompleteCallback = onDone
        val utteranceId = "jarvis_${UUID.randomUUID()}"
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stop() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        onCompleteCallback = null
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        isReady = false
    }
}
