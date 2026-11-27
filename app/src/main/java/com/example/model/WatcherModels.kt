package com.example.model

/**
 * Categorías de eventos mostrados en el registro de actividad de la pantalla principal.
 */
enum class LogLevel(val label: String) {
    INFO("INFO"),
    QUEUED("COLA"),
    PLAYING("REPR"),
    DELETED("BORR"),
    WARNING("AVISO"),
    ERROR("ERROR")
}

/**
 * Evento individual del registro con identificador único para renderizado eficiente en listas.
 */
data class LogEvent(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val message: String
)

/**
 * Representa un archivo de video que aún está estabilizando su tamaño (estado "pendiente").
 */
data class PendingFileInfo(
    val name: String,
    val sizeBytes: Long,
    val unchangedChecks: Int
)

/**
 * Elemento en la cola de reproducción dinámica.
 */
data class QueuedVideoItem(
    val path: String,
    val name: String,
    val sizeBytes: Long
)

/**
 * Diagnóstico de accesibilidad de la carpeta vigilada.
 */
sealed interface FolderStatus {
    data object Idle : FolderStatus
    data class Ready(val path: String) : FolderStatus
    data class Error(
        val path: String,
        val reason: String,
        val whatsappSuggestions: List<String> = emptyList()
    ) : FolderStatus
}
