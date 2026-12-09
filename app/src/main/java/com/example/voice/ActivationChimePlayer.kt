package com.example.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes a subtle, refined futuristic harmonic activation chime locally in PCM memory
 * without requiring external audio assets or cloud dependencies.
 */
object ActivationChimePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun playWakeChime() {
        scope.launch {
            playDualHarmonicTone(
                startFreqHz = 587.33, // D5
                endFreqHz = 880.0,    // A5
                durationMs = 210,
                volume = 0.28
            )
        }
    }

    fun playAcknowledgeTone() {
        scope.launch {
            playDualHarmonicTone(
                startFreqHz = 783.99, // G5
                endFreqHz = 659.25,   // E5
                durationMs = 140,
                volume = 0.20
            )
        }
    }

    private fun playDualHarmonicTone(
        startFreqHz: Double,
        endFreqHz: Double,
        durationMs: Int,
        volume: Double
    ) {
        val sampleRate = 24000
        val numSamples = (sampleRate * durationMs) / 1000
        val samples = ShortArray(numSamples)

        var phase1 = 0.0
        var phase2 = 0.0
        for (i in 0 until numSamples) {
            val t = i.toDouble() / numSamples
            // Smooth exponential glide between two crystalline tones
            val freq = startFreqHz + (endFreqHz - startFreqHz) * (t * t)
            val harmonicFreq = freq * 1.5 // Perfect fifth overtone for Arc Reactor shimmer

            val attack = (t / 0.08).coerceAtMost(1.0)
            val decay = exp(-3.8 * t)
            val envelope = attack * decay * volume

            phase1 += 2.0 * PI * freq / sampleRate
            phase2 += 2.0 * PI * harmonicFreq / sampleRate

            val sampleVal = (sin(phase1) * 0.72 + sin(phase2) * 0.28) * envelope
            samples[i] = (sampleVal * Short.MAX_VALUE).toInt().coerceIn(
                Short.MIN_VALUE.toInt(),
                Short.MAX_VALUE.toInt()
            ).toShort()
        }

        runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val byteLength = samples.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, byteLength))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 60L)
            track.stop()
            track.release()
        }
    }
}
