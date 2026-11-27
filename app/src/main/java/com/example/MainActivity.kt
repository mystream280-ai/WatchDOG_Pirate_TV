package com.example

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.PlayerService
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.PlayerActivity
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WhatsAppSelectionScreen
import com.example.ui.theme.VigilanteTheme

/**
 * Activity principal de acceso desde el ícono del lanzador.
 * Gestiona la elección de WhatsApp al iniciar (cuando no está vigilando),
 * el panel principal, los ajustes y la pantalla de permisos.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var isServiceBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? PlayerService.LocalBinder
            viewModel.attachService(binder?.getService())
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            viewModel.attachService(null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            VigilanteTheme {
                val lifecycleOwner = LocalLifecycleOwner.current
                val permissions by viewModel.permissions.collectAsStateWithLifecycle()
                val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val isWatching by viewModel.isWatching.collectAsStateWithLifecycle()
                val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
                val currentItem by viewModel.currentItem.collectAsStateWithLifecycle()
                val queuedItems by viewModel.queuedItems.collectAsStateWithLifecycle()
                val pendingFiles by viewModel.pendingFiles.collectAsStateWithLifecycle()
                val folderStatus by viewModel.folderStatus.collectAsStateWithLifecycle()
                val events by viewModel.events.collectAsStateWithLifecycle()

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPermissions()
                            viewModel.refreshFolderDiagnosis()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                // Si falta el permiso obligatorio de almacenamiento, mostramos primero la pantalla de permisos
                if (!permissions.hasStorage || currentScreen == AppScreen.PERMISSIONS) {
                    PermissionsScreen(
                        permissions = permissions,
                        canNavigateBack = permissions.hasStorage && currentScreen == AppScreen.PERMISSIONS,
                        onPermissionRefresh = {
                            viewModel.refreshPermissions()
                        },
                        onContinue = {
                            viewModel.navigateTo(
                                if (isWatching) AppScreen.DASHBOARD else AppScreen.WHATSAPP_SELECTOR
                            )
                        }
                    )
                } else {
                    when (currentScreen) {
                        AppScreen.WHATSAPP_SELECTOR -> {
                            WhatsAppSelectionScreen(
                                selectedMode = settings.whatsappMode,
                                onSelectMode = { mode ->
                                    viewModel.selectWhatsAppModeAndProceed(mode)
                                },
                                onContinueWithCurrent = {
                                    viewModel.continueWithCurrentMode()
                                }
                            )
                        }

                        AppScreen.DASHBOARD -> {
                            DashboardScreen(
                                isWatching = isWatching,
                                isPlaying = isPlaying,
                                settings = settings,
                                permissions = permissions,
                                folderStatus = folderStatus,
                                currentItem = currentItem,
                                queuedItems = queuedItems,
                                pendingFiles = pendingFiles,
                                events = events,
                                onToggleWatching = { viewModel.toggleWatching() },
                                onOpenPlayer = {
                                    PlayerActivity.launch(this@MainActivity, autoLaunched = false)
                                },
                                onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
                                onOpenPermissions = { viewModel.navigateTo(AppScreen.PERMISSIONS) },
                                onChangeWhatsAppMode = {
                                    viewModel.openWhatsAppSelectorFromDashboard()
                                },
                                onSelectSuggestedFolder = { path ->
                                    viewModel.selectCustomFolderPath(path)
                                },
                                onRefreshDiagnosis = { viewModel.refreshFolderDiagnosis() },
                                onClearLogs = { viewModel.clearLogs() }
                            )
                        }

                        AppScreen.SETTINGS -> {
                            SettingsScreen(
                                settings = settings,
                                permissions = permissions,
                                listSubdirectories = { path ->
                                    viewModel.listSubdirectories(path)
                                },
                                findWhatsAppFolders = {
                                    viewModel.findWhatsAppFolders()
                                },
                                onSaveCustomFolderPath = { path ->
                                    viewModel.selectCustomFolderPath(path)
                                },
                                onSaveAllowedExtensions = { raw ->
                                    viewModel.updateAllowedExtensions(raw)
                                },
                                onSavePollIntervalMs = { interval ->
                                    viewModel.updatePollIntervalMs(interval)
                                },
                                onSavePlayerRetrySeconds = { seconds ->
                                    viewModel.updatePlayerRetrySeconds(seconds)
                                },
                                onTogglePlayExisting = { enabled ->
                                    viewModel.updatePlayExistingOnStart(enabled)
                                },
                                onToggleDeleteExisting = { enabled ->
                                    viewModel.updateDeleteExistingOnStart(enabled)
                                },
                                onToggleDeleteAfterPlayback = { enabled ->
                                    viewModel.updateDeleteAfterPlayback(enabled)
                                },
                                onToggleAutoStartOnBoot = { enabled ->
                                    viewModel.updateAutoStartOnBoot(enabled)
                                },
                                onOpenPermissions = { viewModel.navigateTo(AppScreen.PERMISSIONS) },
                                onBack = { viewModel.navigateTo(AppScreen.DASHBOARD) }
                            )
                        }

                        AppScreen.PERMISSIONS -> Unit
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val intent = Intent(this, PlayerService::class.java)
        isServiceBound = bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onStop() {
        super.onStop()
        if (isServiceBound) {
            unbindService(serviceConnection)
            isServiceBound = false
        }
        viewModel.attachService(null)
    }
}
