package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SettingsRepository
import com.example.log.EventLogger
import com.example.model.LogLevel
import com.example.permissions.PermissionHelper
import com.example.service.PlayerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Receptor de BOOT_COMPLETED para arrancar automáticamente el servicio de vigilancia
 * cuando el teléfono termina de encender y el almacenamiento externo ya está montado.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(appContext).settingsFlow.first()
                if (!settings.autoStartOnBoot) return@launch

                if (!PermissionHelper.hasStoragePermission(appContext)) {
                    EventLogger.log(
                        LogLevel.WARNING,
                        "Arranque automático omitido: falta permiso de almacenamiento."
                    )
                    return@launch
                }

                EventLogger.log(
                    LogLevel.INFO,
                    "Dispositivo iniciado: arrancando Vigilante automáticamente."
                )
                PlayerService.start(appContext)
            } catch (e: Exception) {
                EventLogger.log(
                    LogLevel.ERROR,
                    "Error al arrancar automáticamente tras el reinicio: ${e.localizedMessage}"
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}
