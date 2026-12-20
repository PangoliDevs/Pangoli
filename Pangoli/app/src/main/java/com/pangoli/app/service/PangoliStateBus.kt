package com.pangoli.app.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object PangoliStateBus {
    private val _isIslandActive = MutableStateFlow(false)
    val isIslandActive: StateFlow<Boolean> = _isIslandActive

    private val _statusText = MutableStateFlow("Tap Wake Me to start listening")
    val statusText: StateFlow<String> = _statusText

    private val _lastTranscript = MutableStateFlow("")
    val lastTranscript: StateFlow<String> = _lastTranscript

    fun setIslandActive(active: Boolean) {
        _isIslandActive.value = active
        if (!active) {
            _statusText.value = "Tap Wake Me to start listening"
        }
    }

    fun setStatus(text: String) {
        _statusText.value = text
    }

    fun setTranscript(text: String) {
        _lastTranscript.value = text
    }
}
