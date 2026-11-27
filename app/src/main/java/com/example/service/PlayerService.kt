package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaSession
import com.example.MainActivity
import com.example.R
import com.example.data.SettingsRepository
import com.example.log.EventLogger
import com.example.model.AppSettings
import com.example.model.FolderStatus
import com.example.model.LogLevel
import com.example.model.PendingFileInfo
import com.example.model.QueuedVideoItem
import com.example.permissions.PermissionHelper
import com.example.player.PlaybackQueue
import com.example.player.PlayerActivityTracker
import com.example.ui.PlayerActivity
import com.example.watcher.FolderWatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Servicio en primer plano (tipo mediaPlayback) que mantiene la vigilancia continua,
 * la cola de ExoPlayer y el lanzamiento automático de PlayerActivity cuando llega un video.
 */
class PlayerService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): PlayerService = this@PlayerService
    }

    private val binder = LocalBinder()
    private val serviceJob = SupervisorJob()
    private val mainScope = CoroutineScope(serviceJob + Dispatchers.Main.immediate)
    private val ioScope = CoroutineScope(serviceJob + Dispatchers.IO)

    private lateinit var settingsRepository: SettingsRepository
    private lateinit var exoPlayer: ExoPlayer
    private var mediaSession: MediaSession? = null
    private lateinit var playbackQueue: PlaybackQueue
    private lateinit var folderWatcher: FolderWatcher

    @Volatile
    private var currentSettings: AppSettings = AppSettings()

    private val _isWatching = MutableStateFlow(false)
    val isWatching: StateFlow<Boolean> = _isWatching.asStateFlow()

    private var awaitingPlayerLaunch = false
    private var retryLaunchJob: Job? = null
    private var notificationObserverJob: Job? = null
    private var settingsObserverJob: Job? = null
    private var foregroundTrackerJob: Job? = null

    val currentItem: StateFlow<QueuedVideoItem?>
        get() = playbackQueue.currentItem

    val queuedItems: StateFlow<List<QueuedVideoItem>>
        get() = playbackQueue.queuedItems

    val isPlaying: StateFlow<Boolean>
        get() = playbackQueue.isPlaying

    val folderStatus: StateFlow<FolderStatus>
        get() = folderWatcher.folderStatus

    val pendingFiles: StateFlow<List<PendingFileInfo>>
        get() = folderWatcher.pendingFiles

    fun getPlayer(): ExoPlayer = exoPlayer

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(applicationContext)
        createNotificationChannel()

        // DefaultExtractorsFactory y DefaultLoadControl optimizan transiciones continuas entre segmentos .ts
        val extractorsFactory = DefaultExtractorsFactory()
        val mediaSourceFactory = DefaultMediaSourceFactory(this, extractorsFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 1_500,
                /* maxBufferMs = */ 15_000,
                /* bufferForPlaybackMs = */ 250,
                /* bufferForPlaybackAfterRebufferMs = */ 500
            )
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

        exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build().apply {
                pauseAtEndOfMediaItems = false
                repeatMode = Player.REPEAT_MODE_OFF
            }

        mediaSession = MediaSession.Builder(this, exoPlayer).build()

        playbackQueue = PlaybackQueue(
            player = exoPlayer,
            mainScope = mainScope,
            ioScope = ioScope,
            eventLogger = EventLogger,
            shouldDeleteAfterPlayback = { currentSettings.deleteAfterPlayback }
        )

        folderWatcher = FolderWatcher(
            eventLogger = EventLogger,
            onFilesReady = { readyFiles ->
                handleReadyFilesFromWatcher(readyFiles)
            }
        )

        observeSettingsChanges()
        observeNotificationUpdates()
        observePlayerForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopWatchingAndSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(
            title = getString(R.string.app_name),
            content = "Iniciando vigilancia…"
        )
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            initialNotification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
        )

        if (!PermissionHelper.hasStoragePermission(this)) {
            EventLogger.log(
                LogLevel.ERROR,
                "Permiso de almacenamiento no concedido. No se puede vigilar la carpeta."
            )
            stopWatchingAndSelf()
            return START_NOT_STICKY
        }

        if (!_isWatching.value) {
            setWatchingState(true)
            mainScope.launch {
                val loaded = settingsRepository.settingsFlow.first()
                currentSettings = loaded
                folderWatcher.start(mainScope, loaded)
                updateNotificationNow()
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        setWatchingState(false)
        awaitingPlayerLaunch = false
        retryLaunchJob?.cancel()
        foregroundTrackerJob?.cancel()
        notificationObserverJob?.cancel()
        settingsObserverJob?.cancel()
        folderWatcher.stop()
        playbackQueue.stopAndClear()
        playbackQueue.release()
        mediaSession?.release()
        mediaSession = null
        exoPlayer.release()
        serviceJob.cancel()
        super.onDestroy()
    }

    private fun handleReadyFilesFromWatcher(readyFiles: List<File>) {
        mainScope.launch {
            val wasQueueEmpty = !playbackQueue.hasQueuedOrActiveMedia()
            val playerAlreadyFront = PlayerActivityTracker.isForeground.value

            playbackQueue.enqueueFiles(readyFiles)

            // Solo lanzamos PlayerActivity si la cola estaba vacía y la Activity no está ya al frente
            if (wasQueueEmpty && !playerAlreadyFront) {
                awaitingPlayerLaunch = true
                launchPlayerActivity(isRetry = false)
                startRetryLoopIfNeeded()
            }
        }
    }

    private fun startRetryLoopIfNeeded() {
        if (retryLaunchJob?.isActive == true) return

        retryLaunchJob = mainScope.launch {
            while (isActive &&
                _isWatching.value &&
                awaitingPlayerLaunch &&
                !PlayerActivityTracker.isForeground.value
            ) {
                val retrySeconds = currentSettings.playerLaunchRetrySeconds
                    .coerceAtLeast(AppSettings.MIN_PLAYER_RETRY_SECONDS)
                delay(retrySeconds * 1_000L)

                if (!isActive || !_isWatching.value || !awaitingPlayerLaunch) break
                if (PlayerActivityTracker.isForeground.value) break

                if (playbackQueue.hasQueuedOrActiveMedia()) {
                    EventLogger.log(
                        LogLevel.WARNING,
                        "El reproductor no apareció al frente tras ${retrySeconds}s; reintentando…"
                    )
                    launchPlayerActivity(isRetry = true)
                } else {
                    awaitingPlayerLaunch = false
                    break
                }
            }
        }
    }

    private fun launchPlayerActivity(isRetry: Boolean) {
        if (PlayerActivityTracker.isForeground.value) return

        if (!PermissionHelper.canDrawOverlays(this)) {
            EventLogger.log(
                LogLevel.WARNING,
                "Falta permiso \"Mostrar sobre otras apps\" (SYSTEM_ALERT_WINDOW); intentando abrir reproductor."
            )
        }

        val intent = Intent(this, PlayerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(PlayerActivity.EXTRA_AUTO_LAUNCHED, true)
        }

        runCatching {
            startActivity(intent)
            if (!isRetry) {
                EventLogger.log(LogLevel.INFO, "Trayendo reproductor al frente por video nuevo.")
            }
        }.onFailure { error ->
            EventLogger.log(
                LogLevel.ERROR,
                "No se pudo abrir PlayerActivity desde segundo plano: ${error.localizedMessage}"
            )
        }
    }

    private fun observePlayerForeground() {
        foregroundTrackerJob = mainScope.launch {
            PlayerActivityTracker.isForeground.collect { inForeground ->
                playbackQueue.setPlayerForeground(inForeground)
                if (inForeground) {
                    awaitingPlayerLaunch = false
                    retryLaunchJob?.cancel()
                    retryLaunchJob = null
                }
            }
        }
    }

    private fun stopWatchingAndSelf() {
        EventLogger.log(LogLevel.INFO, "Vigilancia detenida por el usuario.")
        setWatchingState(false)
        awaitingPlayerLaunch = false
        retryLaunchJob?.cancel()
        folderWatcher.stop()
        playbackQueue.stopAndClear()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun observeSettingsChanges() {
        settingsObserverJob = mainScope.launch {
            settingsRepository.settingsFlow.collect { newSettings ->
                val previous = currentSettings
                currentSettings = newSettings

                val folderConfigChanged = previous.whatsappMode != newSettings.whatsappMode ||
                    previous.customFolderPath != newSettings.customFolderPath ||
                    previous.allowedExtensions != newSettings.allowedExtensions ||
                    previous.pollIntervalMs != newSettings.pollIntervalMs

                if (_isWatching.value && folderConfigChanged) {
                    EventLogger.log(
                        LogLevel.INFO,
                        "Ajustes actualizados. Reiniciando vigilancia…"
                    )
                    folderWatcher.start(mainScope, newSettings)
                }
            }
        }
    }

    private fun observeNotificationUpdates() {
        notificationObserverJob = mainScope.launch {
            combine(
                _isWatching,
                playbackQueue.currentItem,
                playbackQueue.queuedItems,
                folderWatcher.folderStatus
            ) { watching, current, queue, folder ->
                QuadState(watching, current, queue.size, folder)
            }.collect { state ->
                if (state.watching) {
                    updateNotification(state)
                }
            }
        }
    }

    private fun updateNotificationNow() {
        updateNotification(
            QuadState(
                watching = _isWatching.value,
                current = playbackQueue.currentItem.value,
                queueSize = playbackQueue.queuedItems.value.size,
                folder = folderWatcher.folderStatus.value
            )
        )
    }

    private fun updateNotification(state: QuadState) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val activeFolderName = currentSettings.resolveWatchFolderPath().substringAfterLast('/')
        val title = when {
            state.current != null -> "Reproduciendo: ${state.current.name}"
            state.folder is FolderStatus.Error -> "Carpeta no accesible"
            else -> "Vigilando (${currentSettings.whatsappMode.displayName})"
        }
        val content = when {
            state.current != null -> {
                val pendingNext = (state.queueSize - 1).coerceAtLeast(0)
                if (pendingNext > 0) "En cola: $pendingNext clip(s) más" else "Último clip en reproducción"
            }
            state.folder is FolderStatus.Error -> "Revisa la ruta configurada en la app"
            else -> "Esperando .ts en $activeFolderName"
        }
        manager.notify(NOTIFICATION_ID, buildNotification(title, content))
    }

    private fun buildNotification(title: String, content: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, PlayerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_stop_watching),
                stopPendingIntent
            )
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun setWatchingState(watching: Boolean) {
        _isWatching.value = watching
        _globalIsWatching.value = watching
    }

    private data class QuadState(
        val watching: Boolean,
        val current: QueuedVideoItem?,
        val queueSize: Int,
        val folder: FolderStatus
    )

    companion object {
        const val CHANNEL_ID = "vigilante_playback_channel"
        const val NOTIFICATION_ID = 4001
        const val ACTION_START = "com.example.action.START_WATCHING"
        const val ACTION_STOP = "com.example.action.STOP_WATCHING"

        private val _globalIsWatching = MutableStateFlow(false)
        val isWatchingState: StateFlow<Boolean> = _globalIsWatching.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, PlayerService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PlayerService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
