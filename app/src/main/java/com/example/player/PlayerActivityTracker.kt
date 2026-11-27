package com.example.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Mantiene el estado en vivo de si PlayerActivity se encuentra actualmente en primer plano.
 * Permite que PlayerService evite relanzar la Activity si ya está visible y reprograme
 * reintentos cuando el reproductor aún no logra aparecer.
 */
object PlayerActivityTracker {

    private val _isForeground = MutableStateFlow(false)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()

    fun setForeground(foreground: Boolean) {
        _isForeground.value = foreground
    }
}
