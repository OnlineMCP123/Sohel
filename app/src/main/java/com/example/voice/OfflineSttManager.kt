package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.data.model.VoiceInputMode

/**
 * 100% offline-preferred multilingual SpeechRecognizer wrapper supporting
 * Auto Hinglish (en-IN + Hindi hints), Hindi (hi-IN), and Indian English (en-IN).
 */
class OfflineSttManager(
    private val context: Context,
    private val onRmsChanged: (Float) -> Unit,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onError: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isListening = false

    fun startListening(mode: VoiceInputMode) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError("Offline speech recognition service is unavailable on this device.")
                return@post
            }
            stopInternal()
            val sr = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    // Normalize typical Android RMS dB (-2f..10f) to 0f..1f
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRmsChanged(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    onRmsChanged(0f)
                }

                override fun onError(error: Int) {
                    isListening = false
                    onRmsChanged(0f)
                    val reason = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "I didn't quite catch that, Sir."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected, Sir."
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is currently busy."
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "Offline language pack missing. Install Hindi/English offline speech in Android Settings."
                        else -> "Offline speech capture interrupted (code $error)."
                    }
                    onError(reason)
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    onRmsChanged(0f)
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        onFinalResult(best)
                    } else {
                        onError("I didn't quite catch that, Sir.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        onPartialResult(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = buildOfflineIntent(mode)
            runCatching {
                sr.startListening(intent)
            }.onFailure { err ->
                isListening = false
                onError(err.message ?: "Unable to start offline speech recognition.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post { stopInternal() }
    }

    private fun stopInternal() {
        isListening = false
        onRmsChanged(0f)
        runCatching {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    fun destroy() {
        stopListening()
    }

    companion object {
        fun buildOfflineIntent(mode: VoiceInputMode): Intent {
            return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, mode.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, mode.localeTag)
                if (mode == VoiceInputMode.AUTO_HINGLISH) {
                    putExtra(
                        "android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES",
                        arrayOf("hi-IN", "en-IN", "en-GB")
                    )
                }
            }
        }
    }
}
