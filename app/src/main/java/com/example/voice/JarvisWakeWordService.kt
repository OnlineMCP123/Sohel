package com.example.voice

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.JarvisPreferences
import com.example.data.model.VoiceInputMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Persistent Foreground Service (FOREGROUND_SERVICE_MICROPHONE) that continuously listens
 * offline in low-power standby mode for the single wake word "Jarvis" (English / Indian English / Hindi).
 */
class JarvisWakeWordService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var wakeRecognizer: SpeechRecognizer? = null
    private var isDestroyed = false
    private var isLoopActive = false
    private var isPausedForActiveCommand = false
    private lateinit var preferences: JarvisPreferences

    private val restartRunnable = Runnable {
        if (!isDestroyed && !isPausedForActiveCommand) {
            startWakeSpotterCycle()
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferences = JarvisPreferences(applicationContext)
        createNotificationChannel()
        observeStandbyPauseState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                preferences.updateSettings { it.copy(wakeWordAlwaysOn = false) }
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMic) {
            WakeWordEventBus.emitStatus("Microphone permission required for wake-word standby.")
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(isActiveCommand = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        WakeWordEventBus.setServiceRunning(true)
        if (!isLoopActive) {
            isLoopActive = true
            startWakeSpotterCycle()
        }

        return START_STICKY
    }

    private fun observeStandbyPauseState() {
        serviceScope.launch {
            WakeWordEventBus.isStandbyPausedForCommand.collectLatest { paused ->
                isPausedForActiveCommand = paused
                if (paused) {
                    mainHandler.removeCallbacks(restartRunnable)
                    teardownRecognizer()
                    updateNotification(isActiveCommand = true)
                } else if (isLoopActive && !isDestroyed) {
                    updateNotification(isActiveCommand = false)
                    scheduleRestart(delayMs = 450L)
                }
            }
        }
    }

    private fun startWakeSpotterCycle() {
        if (isDestroyed || isPausedForActiveCommand) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            WakeWordEventBus.emitStatus("Offline recognizer unavailable; tap the Arc Reactor to speak.")
            return
        }

        teardownRecognizer()
        val sr = SpeechRecognizer.createSpeechRecognizer(applicationContext)
        wakeRecognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                if (!isPausedForActiveCommand) {
                    val level = ((rmsdB + 2f) / 14f).coerceIn(0f, 0.7f)
                    WakeWordEventBus.updateRms(level)
                }
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                WakeWordEventBus.updateRms(0f)
            }

            override fun onError(error: Int) {
                WakeWordEventBus.updateRms(0f)
                if (!isDestroyed && !isPausedForActiveCommand) {
                    val backoff = when (error) {
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 1100L
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            stopSelf()
                            return
                        }
                        else -> 550L
                    }
                    scheduleRestart(backoff)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val candidates = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                checkCandidatesForWakeWord(candidates, isFinal = false)
            }

            override fun onResults(results: Bundle?) {
                WakeWordEventBus.updateRms(0f)
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val triggered = checkCandidatesForWakeWord(candidates, isFinal = true)
                if (!triggered && !isDestroyed && !isPausedForActiveCommand) {
                    scheduleRestart(350L)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val mode = preferences.getSettingsSnapshot().voiceInputMode
        val listenIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 4)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, mode.localeTag)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            if (mode == VoiceInputMode.AUTO_HINGLISH) {
                putExtra(
                    "android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES",
                    arrayOf("hi-IN", "en-IN", "en-GB")
                )
            }
        }

        runCatching {
            sr.startListening(listenIntent)
        }.onFailure {
            scheduleRestart(1200L)
        }
    }

    private fun checkCandidatesForWakeWord(candidates: List<String>, isFinal: Boolean): Boolean {
        if (isPausedForActiveCommand) return false
        for (text in candidates) {
            val match = WakeWordMatcher.detect(text)
            if (match.matched) {
                // If user said "Jarvis" alone on partial result, wake immediately.
                // If user is mid-sentence ("Jarvis YouTube par..."), wait for final unless final already arrived.
                if (isFinal || match.trailingCommand.isBlank()) {
                    isPausedForActiveCommand = true
                    teardownRecognizer()
                    ActivationChimePlayer.playWakeChime()
                    WakeWordEventBus.emitWakeDetected(match.trailingCommand)
                    return true
                }
            }
        }
        return false
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun teardownRecognizer() {
        runCatching {
            wakeRecognizer?.stopListening()
            wakeRecognizer?.cancel()
            wakeRecognizer?.destroy()
        }
        wakeRecognizer = null
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.fgs_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.fgs_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(isActiveCommand: Boolean) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(isActiveCommand))
    }

    private fun buildNotification(isActiveCommand: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(this, JarvisWakeWordService::class.java).apply {
            action = ACTION_STOP
        }
        val pausePending = PendingIntent.getService(
            this,
            1,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (isActiveCommand) {
            getString(R.string.fgs_notif_active)
        } else {
            getString(R.string.fgs_notif_listening)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.fgs_notif_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.fgs_action_pause), pausePending)
            .build()
    }

    override fun onDestroy() {
        isDestroyed = true
        isLoopActive = false
        mainHandler.removeCallbacks(restartRunnable)
        teardownRecognizer()
        serviceScope.cancel()
        WakeWordEventBus.setServiceRunning(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "jarvis_wake_standby_channel"
        private const val NOTIFICATION_ID = 7001
        const val ACTION_START = "com.example.voice.ACTION_START_WAKE"
        const val ACTION_STOP = "com.example.voice.ACTION_STOP_WAKE"

        fun start(context: Context) {
            val intent = Intent(context, JarvisWakeWordService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, JarvisWakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }
}
