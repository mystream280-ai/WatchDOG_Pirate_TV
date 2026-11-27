package com.example.model

import java.io.File
import java.math.BigInteger
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * Variante de WhatsApp seleccionada por el usuario para vigilar documentos recibidos.
 */
enum class WhatsAppMode(
    val displayName: String,
    val candidatePaths: List<String>
) {
    BUSINESS(
        displayName = "WhatsApp Business",
        candidatePaths = listOf(
            "/storage/emulated/0/WhatsApp Business/Media/WhatsApp Business Documents",
            "/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Documents"
        )
    ),
    NORMAL(
        displayName = "WhatsApp normal",
        candidatePaths = listOf(
            "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents",
            "/storage/emulated/0/WhatsApp/Media/WhatsApp Documents"
        )
    );

    companion object {
        fun fromStorageKey(value: String?): WhatsAppMode {
            return entries.firstOrNull { it.name == value } ?: BUSINESS
        }
    }
}

/**
 * Verifica si el elemento en disco es un archivo regular (no subcarpeta ni enlace simbólico),
 * no es oculto (no empieza con ".") y su extensión está en la lista permitida.
 */
fun isSupportedVideoFile(file: File, allowedExtensions: Set<String>): Boolean {
    val name = file.name
    if (name.startsWith(".")) return false
    val isRegular = try {
        Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)
    } catch (_: Exception) {
        false
    }
    if (!isRegular) return false
    val ext = file.extension.lowercase()
    return ext.isNotEmpty() && ext in allowedExtensions
}

/**
 * Regla fija e inmutable de borrado: la app SOLO puede borrar archivos regulares con extensión .ts.
 * Nunca depende de la lista editable de extensiones ni toca .m3u, documentos, imágenes o subcarpetas.
 */
fun isDeletableTsFile(file: File): Boolean {
    val name = file.name
    if (name.startsWith(".")) return false
    val isRegular = try {
        Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)
    } catch (_: Exception) {
        false
    }
    if (!isRegular) return false
    return file.extension.equals("ts", ignoreCase = true)
}

/**
 * Compara nombres de archivo en orden numérico natural (ej. seg_2 antes que seg_10),
 * usando la fecha de modificación como desempate/respaldo.
 */
val naturalVideoFileComparator: Comparator<File> = Comparator { a, b ->
    val nameCompare = compareNaturalStrings(a.name, b.name)
    if (nameCompare != 0) {
        nameCompare
    } else {
        a.lastModified().compareTo(b.lastModified())
    }
}

fun compareNaturalStrings(a: String, b: String): Int {
    val chunksA = splitNaturalChunks(a)
    val chunksB = splitNaturalChunks(b)
    val limit = minOf(chunksA.size, chunksB.size)

    for (i in 0 until limit) {
        val partA = chunksA[i]
        val partB = chunksB[i]

        val isNumA = partA[0].isDigit()
        val isNumB = partB[0].isDigit()

        val diff = if (isNumA && isNumB) {
            val numCmp = BigInteger(partA).compareTo(BigInteger(partB))
            if (numCmp != 0) numCmp else partA.length.compareTo(partB.length)
        } else {
            val ignoreCase = partA.compareTo(partB, ignoreCase = true)
            if (ignoreCase != 0) ignoreCase else partA.compareTo(partB)
        }

        if (diff != 0) return diff
    }

    return chunksA.size.compareTo(chunksB.size)
}

private fun splitNaturalChunks(input: String): List<String> {
    if (input.isEmpty()) return emptyList()
    val chunks = ArrayList<String>()
    var start = 0
    var currentIsDigit = input[0].isDigit()

    for (i in 1 until input.length) {
        val isDigit = input[i].isDigit()
        if (isDigit != currentIsDigit) {
            chunks.add(input.substring(start, i))
            start = i
            currentIsDigit = isDigit
        }
    }
    chunks.add(input.substring(start))
    return chunks
}

fun parseExtensionsInput(raw: String): Set<String> {
    return raw.split(',', ';', ' ')
        .map { it.trim().trimStart('.').lowercase() }
        .filter { it.isNotEmpty() }
        .toSet()
        .ifEmpty { AppSettings.DEFAULT_ALLOWED_EXTENSIONS }
}

/**
 * Configuración persistente de Vigilante almacenada en DataStore.
 */
data class AppSettings(
    val whatsappMode: WhatsAppMode = WhatsAppMode.BUSINESS,
    val customFolderPath: String = "",
    val allowedExtensions: Set<String> = DEFAULT_ALLOWED_EXTENSIONS,
    val pollIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS,
    val playerLaunchRetrySeconds: Int = DEFAULT_PLAYER_RETRY_SECONDS,
    val playExistingOnStart: Boolean = false,
    val deleteExistingOnStart: Boolean = true,
    val deleteAfterPlayback: Boolean = true,
    val autoStartOnBoot: Boolean = false
) {
    /**
     * Devuelve la lista ordenada de rutas candidatas según haya ruta personalizada o modo WhatsApp.
     */
    fun candidateFolders(): List<String> {
        return if (customFolderPath.isNotBlank()) {
            listOf(customFolderPath.trim().trimEnd('/'))
        } else {
            whatsappMode.candidatePaths
        }
    }

    /**
     * Resuelve la primera ruta existente y legible para vigilar; si ninguna lo es,
     * devuelve la primera candidata para mostrar el diagnóstico exacto.
     */
    fun resolveWatchFolderPath(): String {
        val candidates = candidateFolders()
        for (path in candidates) {
            val dir = File(path)
            val readable = try {
                dir.exists() && dir.isDirectory && dir.canRead() && dir.listFiles() != null
            } catch (_: SecurityException) {
                false
            }
            if (readable) return dir.absolutePath
        }
        return candidates.first()
    }

    fun extensionsDisplayString(): String = allowedExtensions.sorted().joinToString(", ")

    companion object {
        val DEFAULT_ALLOWED_EXTENSIONS: Set<String> = setOf("ts")
        const val DEFAULT_POLL_INTERVAL_MS = 500L
        const val MIN_POLL_INTERVAL_MS = 100L
        const val DEFAULT_PLAYER_RETRY_SECONDS = 8
        const val MIN_PLAYER_RETRY_SECONDS = 2

        val SUGGESTED_PRESETS = listOf(
            "/storage/emulated/0/WhatsApp Business/Media/WhatsApp Business Documents",
            "/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Documents",
            "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents",
            "/storage/emulated/0/WhatsApp/Media/WhatsApp Documents",
            "/storage/emulated/0/Movies",
            "/storage/emulated/0/Download"
        )
    }
}
