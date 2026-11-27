package com.example.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.log.EventLogger
import com.example.model.LogLevel
import com.example.model.QueuedVideoItem
import com.example.model.displayClipTitle
import com.example.model.isDeletableTsFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Administra la cola dinámica sobre Media3 ExoPlayer.
 */
class PlaybackQueue(
    private val player: ExoPlayer,
    private val mainScope: CoroutineScope,
    private val ioScope: CoroutineScope,
    private val eventLogger: EventLogger,
    private val shouldDeleteAfterPlayback: () -> Boolean
) {

    private var activeMediaPath: String? = null
    private var isPlayerInForeground: Boolean = PlayerActivityTracker.isForeground.value

    private val _currentItem = MutableStateFlow<QueuedVideoItem?>(null)
    val currentItem: StateFlow<QueuedVideoItem?> = _currentItem.asStateFlow()

    private val _queuedItems = MutableStateFlow<List<QueuedVideoItem>>(emptyList())
    val queuedItems: StateFlow<List<QueuedVideoItem>> = _queuedItems.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val playerListener = object : Player.Listener {

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val previousPath = activeMediaPath
            val newPath = mediaItem?.mediaId

            if (previousPath != null &&
                previousPath != newPath &&
                reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
            ) {
                val currentIdx = player.currentMediaItemIndex
                if (currentIdx > 0) {
                    player.removeMediaItems(0, currentIdx)
                }
                scheduleDeleteIfAllowedAndEnabled(previousPath)
            }

            activeMediaPath = newPath
            syncQueueSnapshot()

            if (newPath != null && newPath != previousPath) {
                eventLogger.log(LogLevel.PLAYING, "Reproduciendo: ${displayClipTitle(File(newPath))}")
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                val finishedPath = activeMediaPath
                activeMediaPath = null

                player.clearMediaItems()
                _currentItem.value = null
                _queuedItems.value = emptyList()
                _isPlaying.value = false

                if (finishedPath != null) {
                    scheduleDeleteIfAllowedAndEnabled(finishedPath)
                }
                eventLogger.log(LogLevel.INFO, "Cola vacía. Esperando nuevos videos…")
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onPlayerError(error: PlaybackException) {
            val failedIndex = player.currentMediaItemIndex
            val failedPath = activeMediaPath ?: player.currentMediaItem?.mediaId
            val failedName = failedPath?.let { displayClipTitle(File(it)) } ?: "clip desconocido"

            eventLogger.log(
                LogLevel.ERROR,
                "Error al reproducir $failedName (${error.errorCodeName}): saltando al siguiente."
            )

            activeMediaPath = null

            if (failedIndex in 0 until player.mediaItemCount) {
                player.removeMediaItem(failedIndex)
            }

            syncQueueSnapshot()

            if (player.mediaItemCount > 0) {
                val nextIndex = failedIndex.coerceAtMost(player.mediaItemCount - 1)
                player.seekTo(nextIndex, C.TIME_UNSET)
                player.prepare()
                if (isPlayerInForeground) {
                    player.playWhenReady = true
                    player.play()
                }
            } else {
                _currentItem.value = null
                _isPlaying.value = false
                eventLogger.log(LogLevel.INFO, "Sin más clips tras el error. Esperando videos…")
            }
        }
    }

    init {
        mainScope.launch {
            player.addListener(playerListener)
        }
    }

    fun hasQueuedOrActiveMedia(): Boolean {
        return _currentItem.value != null || _queuedItems.value.isNotEmpty()
    }

    fun setPlayerForeground(inForeground: Boolean) {
        mainScope.launch {
            isPlayerInForeground = inForeground
            if (inForeground) {
                if (player.mediaItemCount > 0) {
                    if (player.playbackState == Player.STATE_IDLE ||
                        player.playbackState == Player.STATE_ENDED
                    ) {
                        player.prepare()
                    }
                    player.playWhenReady = true
                    player.play()
                }
            } else {
                if (player.isPlaying || player.playWhenReady) {
                    player.playWhenReady = false
                    player.pause()
                }
            }
        }
    }

    fun enqueueFiles(files: List<File>) {
        if (files.isEmpty()) return

        mainScope.launch {
            var addedAny = false
            for (file in files) {
                val valid = withContext(Dispatchers.IO) {
                    file.exists() && file.canRead() && file.length() > 0L
                }
                if (!valid) {
                    eventLogger.log(
                        LogLevel.WARNING,
                        "Clip omitido porque ya no existe o está vacío: ${displayClipTitle(file)}"
                    )
                    continue
                }

                val cleanTitle = displayClipTitle(file)
                val mediaItem = MediaItem.Builder()
                    .setMediaId(file.absolutePath)
                    .setUri(Uri.fromFile(file))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(cleanTitle)
                            .build()
                    )
                    .build()

                player.addMediaItem(mediaItem)
                addedAny = true
                eventLogger.log(LogLevel.QUEUED, "En cola: $cleanTitle")
            }

            if (!addedAny) return@launch

            syncQueueSnapshot()

            if (player.playbackState == Player.STATE_IDLE ||
                player.playbackState == Player.STATE_ENDED
            ) {
                if (player.playbackState == Player.STATE_ENDED && player.mediaItemCount > 0) {
                    player.seekTo(player.mediaItemCount - 1, C.TIME_UNSET)
                }
                player.prepare()
            }

            if (isPlayerInForeground) {
                player.playWhenReady = true
                player.play()
            } else {
                player.playWhenReady = false
            }
        }
    }

    fun stopAndClear() {
        mainScope.launch {
            activeMediaPath = null
            player.stop()
            player.clearMediaItems()
            _currentItem.value = null
            _queuedItems.value = emptyList()
            _isPlaying.value = false
        }
    }

    fun release() {
        mainScope.launch {
            player.removeListener(playerListener)
        }
    }

    private fun syncQueueSnapshot() {
        val total = player.mediaItemCount
        if (total == 0) {
            _currentItem.value = null
            _queuedItems.value = emptyList()
            return
        }

        val currentIdx = player.currentMediaItemIndex.coerceIn(0, total - 1)
        val currentMedia = player.getMediaItemAt(currentIdx)
        val currentPath = currentMedia.mediaId
        val currentFile = File(currentPath)

        _currentItem.value = QueuedVideoItem(
            path = currentPath,
            name = currentMedia.mediaMetadata.title?.toString() ?: displayClipTitle(currentFile),
            sizeBytes = runCatching { currentFile.length() }.getOrDefault(0L)
        )

        val upcoming = mutableListOf<QueuedVideoItem>()
        for (i in currentIdx until total) {
            val item = player.getMediaItemAt(i)
            val path = item.mediaId
            val file = File(path)
            upcoming.add(
                QueuedVideoItem(
                    path = path,
                    name = item.mediaMetadata.title?.toString() ?: displayClipTitle(file),
                    sizeBytes = runCatching { file.length() }.getOrDefault(0L)
                )
            )
        }
        _queuedItems.value = upcoming
    }

    private fun scheduleDeleteIfAllowedAndEnabled(filePath: String) {
        if (!shouldDeleteAfterPlayback()) return

        ioScope.launch {
            val file = File(filePath)
            val cleanTitle = displayClipTitle(file)

            // Restricción fija en código: jamás borrar archivos que no sean elegibles
            if (!isDeletableTsFile(file)) {
                eventLogger.log(
                    LogLevel.INFO,
                    "Conservado tras reproducir: $cleanTitle"
                )
                return@launch
            }

            try {
                if (!file.exists()) {
                    eventLogger.log(
                        LogLevel.WARNING,
                        "El archivo ya no estaba en disco tras reproducirse: $cleanTitle"
                    )
                    return@launch
                }
                if (file.delete()) {
                    eventLogger.log(LogLevel.DELETED, "Borrado tras reproducir: $cleanTitle")
                } else {
                    eventLogger.log(
                        LogLevel.ERROR,
                        "No se pudo borrar tras reproducir: $cleanTitle"
                    )
                }
            } catch (e: SecurityException) {
                eventLogger.log(
                    LogLevel.ERROR,
                    "Error de permisos al borrar $cleanTitle: ${e.localizedMessage}"
                )
            }
        }
    }
}
