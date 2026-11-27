package com.example.log

import com.example.model.LogEvent
import com.example.model.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicLong

/**
 * Registro centralizado en memoria (máximo 200 eventos recientes) compartido entre
 * el vigilante, el reproductor, el servicio y la interfaz de usuario.
 */
object EventLogger {

    private const val MAX_EVENTS = 200
    private val idGenerator = AtomicLong(0L)
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    private val _events = MutableStateFlow<List<LogEvent>>(emptyList())
    val events: StateFlow<List<LogEvent>> = _events.asStateFlow()

    fun log(level: LogLevel, message: String) {
        val timestamp = LocalTime.now().format(timeFormatter)
        val entry = LogEvent(
            id = idGenerator.incrementAndGet(),
            timestamp = timestamp,
            level = level,
            message = message
        )
        // Se inserta al inicio para mostrar siempre el evento más reciente arriba
        _events.update { current ->
            val next = ArrayList<LogEvent>(minOf(current.size + 1, MAX_EVENTS))
            next.add(entry)
            val limit = minOf(current.size, MAX_EVENTS - 1)
            for (i in 0 until limit) {
                next.add(current[i])
            }
            next
        }
    }

    fun clear() {
        _events.value = emptyList()
    }
}
