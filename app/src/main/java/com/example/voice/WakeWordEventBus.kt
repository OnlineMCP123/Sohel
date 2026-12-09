package com.example.voice

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class WakeWordEvent {
    data class Detected(val trailingCommand: String) : WakeWordEvent()
    data class StatusMessage(val message: String) : WakeWordEvent()
}

object WakeWordEventBus {
    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isStandbyPausedForCommand = MutableStateFlow(false)
    val isStandbyPausedForCommand: StateFlow<Boolean> = _isStandbyPausedForCommand.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _events = MutableSharedFlow<WakeWordEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<WakeWordEvent> = _events.asSharedFlow()

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
        if (!running) {
            _rmsLevel.value = 0f
            _isStandbyPausedForCommand.value = false
        }
    }

    fun updateRms(level: Float) {
        _rmsLevel.value = level.coerceIn(0f, 1f)
    }

    fun emitWakeDetected(trailingCommand: String) {
        _isStandbyPausedForCommand.value = true
        _events.tryEmit(WakeWordEvent.Detected(trailingCommand))
    }

    fun emitStatus(message: String) {
        _events.tryEmit(WakeWordEvent.StatusMessage(message))
    }

    fun pauseStandbyForActiveTurn() {
        _isStandbyPausedForCommand.value = true
    }

    fun resumeStandbyAfterTurn() {
        _isStandbyPausedForCommand.value = false
    }
}
