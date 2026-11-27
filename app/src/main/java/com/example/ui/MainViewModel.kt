package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.log.EventLogger
import com.example.model.AppSettings
import com.example.model.FolderStatus
import com.example.model.LogEvent
import com.example.model.PendingFileInfo
import com.example.model.QueuedVideoItem
import com.example.model.WhatsAppMode
import com.example.permissions.PermissionHelper
import com.example.service.PlayerService
import com.example.watcher.FolderWatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Pantallas de navegación dentro de MainActivity.
 */
enum class AppScreen {
    WHATSAPP_SELECTOR,
    DASHBOARD,
    SETTINGS,
    PERMISSIONS
}

/**
 * Estado consolidado de los 4 permisos críticos de la aplicación.
 */
data class PermissionSnapshot(
    val hasStorage: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val hasNotifications: Boolean = true,
    val ignoringBatteryOptimizations: Boolean = false
) {
    val grantedCount: Int
        get() = listOf(
            hasStorage,
            canDrawOverlays,
            hasNotifications,
            ignoringBatteryOptimizations
        ).count { it }

    val allGranted: Boolean
        get() = grantedCount == 4
}

/**
 * ViewModel principal que coordina el estado de PlayerService, DataStore, permisos y diagnóstico.
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppSettings()
    )

    val events: StateFlow<List<LogEvent>> = EventLogger.events

    // Si el servicio ya está vigilando al abrir desde el ícono, saltamos directo al panel principal
    private val _currentScreen = MutableStateFlow(
        if (PlayerService.isWatchingState.value) AppScreen.DASHBOARD else AppScreen.WHATSAPP_SELECTOR
    )
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private var userManuallyChangingMode = false

    private val _permissions = MutableStateFlow(readPermissions())
    val permissions: StateFlow<PermissionSnapshot> = _permissions.asStateFlow()

    private val _isWatching = MutableStateFlow(PlayerService.isWatchingState.value)
    val isWatching: StateFlow<Boolean> = _isWatching.asStateFlow()

    private val _currentItem = MutableStateFlow<QueuedVideoItem?>(null)
    val currentItem: StateFlow<QueuedVideoItem?> = _currentItem.asStateFlow()

    private val _queuedItems = MutableStateFlow<List<QueuedVideoItem>>(emptyList())
    val queuedItems: StateFlow<List<QueuedVideoItem>> = _queuedItems.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _pendingFiles = MutableStateFlow<List<PendingFileInfo>>(emptyList())
    val pendingFiles: StateFlow<List<PendingFileInfo>> = _pendingFiles.asStateFlow()

    private val _liveFolderStatus = MutableStateFlow<FolderStatus>(FolderStatus.Idle)
    private val _idleFolderStatus = MutableStateFlow<FolderStatus>(FolderStatus.Idle)

    val folderStatus: StateFlow<FolderStatus> = combine(
        _isWatching,
        _liveFolderStatus,
        _idleFolderStatus
    ) { watching, live, idle ->
        if (watching && live !is FolderStatus.Idle) live else idle
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FolderStatus.Idle
    )

    private var serviceCollectorsJob: Job? = null

    init {
        viewModelScope.launch {
            combine(settings, _permissions) { currentSettings, perm ->
                currentSettings to perm.hasStorage
            }.collect { (currentSettings, hasStorage) ->
                if (hasStorage) {
                    _idleFolderStatus.value = FolderWatcher.diagnoseSettingsFolder(currentSettings)
                } else {
                    _idleFolderStatus.value = FolderStatus.Idle
                }
            }
        }
    }

    fun refreshPermissions() {
        _permissions.value = readPermissions()
    }

    fun navigateTo(screen: AppScreen) {
        if (screen == AppScreen.WHATSAPP_SELECTOR) {
            userManuallyChangingMode = true
        }
        _currentScreen.value = screen
    }

    fun openWhatsAppSelectorFromDashboard() {
        userManuallyChangingMode = true
        _currentScreen.value = AppScreen.WHATSAPP_SELECTOR
    }

    fun selectWhatsAppModeAndProceed(mode: WhatsAppMode) {
        userManuallyChangingMode = false
        viewModelScope.launch {
            settingsRepository.updateWhatsAppMode(mode)
            // Al elegir una opción de WhatsApp limpiamos la ruta personalizada si se quiere usar la opción estándar,
            // salvo que el usuario la configure explícitamente en Ajustes.
            settingsRepository.updateCustomFolderPath("")
            _currentScreen.value = AppScreen.DASHBOARD
        }
    }

    fun continueWithCurrentMode() {
        userManuallyChangingMode = false
        _currentScreen.value = AppScreen.DASHBOARD
    }

    fun attachService(service: PlayerService?) {
        serviceCollectorsJob?.cancel()

        if (service == null) {
            _isWatching.value = PlayerService.isWatchingState.value
            _isPlaying.value = false
            _currentItem.value = null
            _queuedItems.value = emptyList()
            _pendingFiles.value = emptyList()
            _liveFolderStatus.value = FolderStatus.Idle
            return
        }

        serviceCollectorsJob = viewModelScope.launch {
            launch {
                service.isWatching.collect { watching ->
                    _isWatching.value = watching
                    if (watching &&
                        _currentScreen.value == AppScreen.WHATSAPP_SELECTOR &&
                        !userManuallyChangingMode
                    ) {
                        _currentScreen.value = AppScreen.DASHBOARD
                    }
                }
            }
            launch { service.currentItem.collect { _currentItem.value = it } }
            launch { service.queuedItems.collect { _queuedItems.value = it } }
            launch { service.isPlaying.collect { _isPlaying.value = it } }
            launch { service.folderStatus.collect { _liveFolderStatus.value = it } }
            launch { service.pendingFiles.collect { _pendingFiles.value = it } }
        }
    }

    fun toggleWatching() {
        if (_isWatching.value) {
            PlayerService.stop(appContext)
        } else {
            PlayerService.start(appContext)
        }
    }

    fun selectCustomFolderPath(path: String) {
        viewModelScope.launch {
            settingsRepository.updateCustomFolderPath(path)
            if (_permissions.value.hasStorage) {
                _idleFolderStatus.value = FolderWatcher.diagnoseSettingsFolder(
                    settings.value.copy(customFolderPath = path.trim().trimEnd('/'))
                )
            }
        }
    }

    fun updateAllowedExtensions(rawInput: String) {
        viewModelScope.launch {
            settingsRepository.updateAllowedExtensions(rawInput)
        }
    }

    fun updatePollIntervalMs(intervalMs: Long) {
        viewModelScope.launch {
            settingsRepository.updatePollIntervalMs(intervalMs)
        }
    }

    fun updatePlayerRetrySeconds(seconds: Int) {
        viewModelScope.launch {
            settingsRepository.updatePlayerRetrySeconds(seconds)
        }
    }

    fun updatePlayExistingOnStart(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePlayExistingOnStart(enabled)
        }
    }

    fun updateDeleteExistingOnStart(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateDeleteExistingOnStart(enabled)
        }
    }

    fun updateDeleteAfterPlayback(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateDeleteAfterPlayback(enabled)
        }
    }

    fun updateAutoStartOnBoot(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateAutoStartOnBoot(enabled)
        }
    }

    fun clearLogs() {
        EventLogger.clear()
    }

    fun refreshFolderDiagnosis() {
        viewModelScope.launch {
            if (_permissions.value.hasStorage) {
                _idleFolderStatus.value = FolderWatcher.diagnoseSettingsFolder(settings.value)
            }
        }
    }

    suspend fun listSubdirectories(path: String): List<File> = withContext(Dispatchers.IO) {
        val dir = File(path)
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return@withContext emptyList()
        dir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
    }

    suspend fun findWhatsAppFolders(): List<String> = withContext(Dispatchers.IO) {
        FolderWatcher.findWhatsAppLikeFolders()
    }

    private fun readPermissions(): PermissionSnapshot {
        return PermissionSnapshot(
            hasStorage = PermissionHelper.hasStoragePermission(appContext),
            canDrawOverlays = PermissionHelper.canDrawOverlays(appContext),
            hasNotifications = PermissionHelper.hasNotificationPermission(appContext),
            ignoringBatteryOptimizations = PermissionHelper.isIgnoringBatteryOptimizations(appContext)
        )
    }
}
