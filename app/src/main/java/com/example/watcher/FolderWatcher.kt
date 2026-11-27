package com.example.watcher

import com.example.log.EventLogger
import com.example.model.AppSettings
import com.example.model.FolderStatus
import com.example.model.LogLevel
import com.example.model.PendingFileInfo
import com.example.model.displayClipTitle
import com.example.model.isDeletableTsFile
import com.example.model.isSupportedVideoFile
import com.example.model.naturalVideoFileComparator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Vigila periódicamente la carpeta configurada mediante corrutinas.
 */
class FolderWatcher(
    private val eventLogger: EventLogger,
    private val onFilesReady: (List<File>) -> Unit
) {

    private data class PendingEntry(
        val file: File,
        val lastSize: Long,
        val unchangedChecks: Int
    )

    private var watchJob: Job? = null
    private val seenFileNames = mutableSetOf<String>()
    private val pendingEntries = mutableMapOf<String, PendingEntry>()

    private var lastErrorMessage: String? = null
    private var lastSuggestionScanMs: Long = 0L
    private var cachedSuggestions: List<String> = emptyList()
    private var initialHandledForPath: String? = null

    private val _folderStatus = MutableStateFlow<FolderStatus>(FolderStatus.Idle)
    val folderStatus: StateFlow<FolderStatus> = _folderStatus.asStateFlow()

    private val _pendingFiles = MutableStateFlow<List<PendingFileInfo>>(emptyList())
    val pendingFiles: StateFlow<List<PendingFileInfo>> = _pendingFiles.asStateFlow()

    fun start(
        scope: CoroutineScope,
        settings: AppSettings
    ) {
        stop()

        seenFileNames.clear()
        pendingEntries.clear()
        _pendingFiles.value = emptyList()
        lastErrorMessage = null
        lastSuggestionScanMs = 0L
        cachedSuggestions = emptyList()
        initialHandledForPath = null

        val intervalMs = settings.pollIntervalMs.coerceAtLeast(AppSettings.MIN_POLL_INTERVAL_MS)

        watchJob = scope.launch(Dispatchers.IO) {
            var activePath = settings.resolveWatchFolderPath()
            var dir = File(activePath)

            eventLogger.log(
                LogLevel.INFO,
                "Iniciando vigilancia (${settings.whatsappMode.displayName}) cada ${intervalMs} ms"
            )

            if (isDirectoryReadable(dir)) {
                _folderStatus.value = FolderStatus.Ready(dir.absolutePath)
                initialHandledForPath = dir.absolutePath
                handleInitialFiles(
                    dir = dir,
                    allowedExtensions = settings.allowedExtensions,
                    playExistingOnStart = settings.playExistingOnStart,
                    deleteExistingOnStart = settings.deleteExistingOnStart
                )
            } else {
                updateFolderError(settings)
            }

            while (isActive) {
                delay(intervalMs)
                if (!isActive) break

                val resolvedNow = settings.resolveWatchFolderPath()
                if (resolvedNow != activePath) {
                    activePath = resolvedNow
                    dir = File(activePath)
                }

                if (!isDirectoryReadable(dir)) {
                    updateFolderError(settings)
                    pendingEntries.clear()
                    _pendingFiles.value = emptyList()
                    continue
                }

                if (lastErrorMessage != null) {
                    lastErrorMessage = null
                    eventLogger.log(LogLevel.INFO, "Carpeta accesible nuevamente.")
                }
                _folderStatus.value = FolderStatus.Ready(dir.absolutePath)

                if (initialHandledForPath != dir.absolutePath) {
                    initialHandledForPath = dir.absolutePath
                    handleInitialFiles(
                        dir = dir,
                        allowedExtensions = settings.allowedExtensions,
                        playExistingOnStart = settings.playExistingOnStart,
                        deleteExistingOnStart = settings.deleteExistingOnStart
                    )
                }

                pollDirectoryOnce(dir, settings.allowedExtensions)
            }
        }
    }

    fun stop() {
        watchJob?.cancel()
        watchJob = null
        pendingEntries.clear()
        _pendingFiles.value = emptyList()
        _folderStatus.value = FolderStatus.Idle
        lastErrorMessage = null
        initialHandledForPath = null
    }

    private fun handleInitialFiles(
        dir: File,
        allowedExtensions: Set<String>,
        playExistingOnStart: Boolean,
        deleteExistingOnStart: Boolean
    ) {
        val existingAllowed = safeListAllowedFiles(dir, allowedExtensions)
            .sortedWith(naturalVideoFileComparator)

        if (playExistingOnStart) {
            if (existingAllowed.isNotEmpty()) {
                eventLogger.log(
                    LogLevel.INFO,
                    "Se detectaron ${existingAllowed.size} clip(s) previos; entrarán a cola tras estabilizarse."
                )
            } else {
                eventLogger.log(LogLevel.INFO, "Carpeta sin clips previos. Esperando videos nuevos.")
            }
            return
        }

        for (file in existingAllowed) {
            seenFileNames.add(file.name)
        }

        // Regla fija: solo se borran archivos regulares permitidos para limpieza (.ts)
        if (deleteExistingOnStart) {
            val existingDeletables = safeListDeletableFiles(dir)
            var deletedCount = 0
            for (targetFile in existingDeletables) {
                seenFileNames.add(targetFile.name)
                try {
                    if (isDeletableTsFile(targetFile) && targetFile.delete()) {
                        deletedCount++
                        eventLogger.log(
                            LogLevel.DELETED,
                            "Borrado al arrancar: ${displayClipTitle(targetFile)}"
                        )
                    } else {
                        eventLogger.log(
                            LogLevel.WARNING,
                            "No se pudo borrar al arrancar: ${displayClipTitle(targetFile)}"
                        )
                    }
                } catch (e: SecurityException) {
                    eventLogger.log(
                        LogLevel.ERROR,
                        "Sin permiso para borrar ${displayClipTitle(targetFile)}: ${e.localizedMessage}"
                    )
                }
            }
            if (deletedCount > 0) {
                eventLogger.log(LogLevel.INFO, "Limpieza inicial completada ($deletedCount borrados).")
            } else if (existingAllowed.isNotEmpty()) {
                eventLogger.log(
                    LogLevel.INFO,
                    "Se ignoraron ${existingAllowed.size} clip(s) existente(s) al arrancar."
                )
            } else {
                eventLogger.log(LogLevel.INFO, "Carpeta lista. Esperando videos nuevos.")
            }
        } else if (existingAllowed.isNotEmpty()) {
            eventLogger.log(
                LogLevel.INFO,
                "Se ignoraron ${existingAllowed.size} clip(s) existente(s) al arrancar."
            )
        } else {
            eventLogger.log(LogLevel.INFO, "Carpeta lista. Esperando videos nuevos.")
        }
    }

    private fun pollDirectoryOnce(dir: File, allowedExtensions: Set<String>) {
        val currentVideos = safeListAllowedFiles(dir, allowedExtensions)
        val presentNames = currentVideos.map { it.name }.toSet()

        val disappeared = pendingEntries.keys.filter { it !in presentNames }
        for (name in disappeared) {
            pendingEntries.remove(name)
            eventLogger.log(
                LogLevel.WARNING,
                "Archivo pendiente desapareció antes de completarse: ${displayClipTitle(name)}"
            )
        }

        val readyBatch = mutableListOf<File>()

        for (file in currentVideos) {
            val name = file.name
            if (name in seenFileNames) continue

            val currentSize = try {
                if (file.exists()) file.length() else -1L
            } catch (_: SecurityException) {
                -1L
            }

            if (currentSize < 0L) {
                pendingEntries.remove(name)
                continue
            }

            val previous = pendingEntries[name]
            if (previous == null) {
                pendingEntries[name] = PendingEntry(
                    file = file,
                    lastSize = currentSize,
                    unchangedChecks = 0
                )
                eventLogger.log(
                    LogLevel.INFO,
                    "Nuevo clip detectado (pendiente): ${displayClipTitle(file)}"
                )
            } else if (currentSize > 0L && currentSize == previous.lastSize) {
                val nextUnchanged = previous.unchangedChecks + 1
                if (nextUnchanged >= REQUIRED_UNCHANGED_CHECKS) {
                    pendingEntries.remove(name)
                    seenFileNames.add(name)
                    readyBatch.add(file)
                } else {
                    pendingEntries[name] = previous.copy(
                        file = file,
                        unchangedChecks = nextUnchanged
                    )
                }
            } else {
                pendingEntries[name] = PendingEntry(
                    file = file,
                    lastSize = currentSize,
                    unchangedChecks = 0
                )
            }
        }

        _pendingFiles.value = pendingEntries.values
            .map { PendingFileInfo(displayClipTitle(it.file), it.lastSize, it.unchangedChecks) }
            .sortedBy { it.name }

        if (readyBatch.isNotEmpty()) {
            val ordered = readyBatch.sortedWith(naturalVideoFileComparator)
            onFilesReady(ordered)
        }
    }

    private fun updateFolderError(settings: AppSettings) {
        val candidates = settings.candidateFolders()
        val reason = if (candidates.size > 1) {
            "Ninguna de las rutas de ${settings.whatsappMode.displayName} existe o se puede leer:\n• ${candidates.joinToString("\n• ")}"
        } else {
            buildSingleDirError(File(candidates.first()))
        }

        val now = System.currentTimeMillis()
        if (cachedSuggestions.isEmpty() || now - lastSuggestionScanMs >= 5_000L) {
            cachedSuggestions = findWhatsAppLikeFolders()
            lastSuggestionScanMs = now
        }

        _folderStatus.value = FolderStatus.Error(
            path = candidates.first(),
            reason = reason,
            whatsappSuggestions = cachedSuggestions
        )

        if (reason != lastErrorMessage) {
            lastErrorMessage = reason
            eventLogger.log(LogLevel.ERROR, reason.replace('\n', ' '))
        }
    }

    companion object {
        private const val REQUIRED_UNCHANGED_CHECKS = 2
        private const val STORAGE_ROOT = "/storage/emulated/0"

        fun isDirectoryReadable(dir: File): Boolean {
            return try {
                dir.exists() && dir.isDirectory && dir.canRead() && dir.listFiles() != null
            } catch (_: SecurityException) {
                false
            }
        }

        private fun safeListAllowedFiles(dir: File, allowedExtensions: Set<String>): List<File> {
            return try {
                dir.listFiles()?.filter { isSupportedVideoFile(it, allowedExtensions) } ?: emptyList()
            } catch (_: SecurityException) {
                emptyList()
            }
        }

        private fun safeListDeletableFiles(dir: File): List<File> {
            return try {
                dir.listFiles()?.filter { isDeletableTsFile(it) } ?: emptyList()
            } catch (_: SecurityException) {
                emptyList()
            }
        }

        private fun buildSingleDirError(dir: File): String {
            return when {
                !dir.exists() -> "La carpeta no existe: ${dir.absolutePath}"
                !dir.isDirectory -> "La ruta no es una carpeta: ${dir.absolutePath}"
                !dir.canRead() -> "Sin permiso de lectura en: ${dir.absolutePath}"
                else -> "No se puede listar la carpeta: ${dir.absolutePath}"
            }
        }

        suspend fun diagnoseSettingsFolder(settings: AppSettings): FolderStatus =
            withContext(Dispatchers.IO) {
                val candidates = settings.candidateFolders()
                for (path in candidates) {
                    val dir = File(path)
                    if (isDirectoryReadable(dir)) {
                        return@withContext FolderStatus.Ready(dir.absolutePath)
                    }
                }
                val reason = if (candidates.size > 1) {
                    "Ninguna ruta de ${settings.whatsappMode.displayName} existe o es legible:\n• ${candidates.joinToString("\n• ")}"
                } else {
                    buildSingleDirError(File(candidates.first()))
                }
                FolderStatus.Error(
                    path = candidates.first(),
                    reason = reason,
                    whatsappSuggestions = findWhatsAppLikeFolders()
                )
            }

        fun findWhatsAppLikeFolders(): List<String> {
            val root = File(STORAGE_ROOT)
            if (!root.exists() || !root.canRead()) return emptyList()

            val results = linkedSetOf<String>()
            val queue = ArrayDeque<Pair<File, Int>>()
            queue.add(root to 0)

            while (queue.isNotEmpty() && results.size < 30) {
                val (current, depth) = queue.removeFirst()
                val children = try {
                    current.listFiles()
                } catch (_: SecurityException) {
                    null
                } ?: continue

                for (child in children) {
                    if (!child.isDirectory) continue
                    val name = child.name
                    if (name.startsWith(".")) continue
                    val lower = name.lowercase()
                    val parentLower = current.name.lowercase()
                    if (parentLower == "android" && (lower == "data" || lower == "obb")) continue

                    if ("whats" in lower) {
                        results.add(child.absolutePath)
                    }

                    val maxDepth = if ("whats" in child.absolutePath.lowercase() ||
                        child.absolutePath.contains("/Android/media", ignoreCase = true)
                    ) 5 else 2

                    if (depth < maxDepth) {
                        queue.add(child to depth + 1)
                    }
                }
            }

            return results.sorted()
        }
    }
}
