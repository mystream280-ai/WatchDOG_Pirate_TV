package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.WhatsAppMode
import com.example.model.parseExtensionsInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.vigilanteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vigilante_settings"
)

/**
 * Repositorio de configuración persistente basado en Jetpack DataStore Preferences.
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val WHATSAPP_MODE = stringPreferencesKey("whatsapp_mode")
        val CUSTOM_FOLDER_PATH = stringPreferencesKey("custom_folder_path")
        val ALLOWED_EXTENSIONS = stringPreferencesKey("allowed_extensions")
        val POLL_INTERVAL_MS = longPreferencesKey("poll_interval_ms")
        val PLAYER_RETRY_SECONDS = intPreferencesKey("player_retry_seconds")
        val PLAY_EXISTING_ON_START = booleanPreferencesKey("play_existing_on_start")
        val DELETE_EXISTING_ON_START = booleanPreferencesKey("delete_existing_on_start")
        val DELETE_AFTER_PLAYBACK = booleanPreferencesKey("delete_after_playback")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
    }

    val settingsFlow: Flow<AppSettings> = context.vigilanteDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawExtensions = prefs[Keys.ALLOWED_EXTENSIONS]
            AppSettings(
                whatsappMode = WhatsAppMode.fromStorageKey(prefs[Keys.WHATSAPP_MODE]),
                customFolderPath = prefs[Keys.CUSTOM_FOLDER_PATH]?.trim().orEmpty(),
                allowedExtensions = if (rawExtensions.isNullOrBlank()) {
                    AppSettings.DEFAULT_ALLOWED_EXTENSIONS
                } else {
                    parseExtensionsInput(rawExtensions)
                },
                pollIntervalMs = (prefs[Keys.POLL_INTERVAL_MS]
                    ?: AppSettings.DEFAULT_POLL_INTERVAL_MS)
                    .coerceAtLeast(AppSettings.MIN_POLL_INTERVAL_MS),
                playerLaunchRetrySeconds = (prefs[Keys.PLAYER_RETRY_SECONDS]
                    ?: AppSettings.DEFAULT_PLAYER_RETRY_SECONDS)
                    .coerceAtLeast(AppSettings.MIN_PLAYER_RETRY_SECONDS),
                playExistingOnStart = prefs[Keys.PLAY_EXISTING_ON_START] ?: false,
                deleteExistingOnStart = prefs[Keys.DELETE_EXISTING_ON_START] ?: true,
                deleteAfterPlayback = prefs[Keys.DELETE_AFTER_PLAYBACK] ?: true,
                autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: false
            )
        }

    suspend fun updateWhatsAppMode(mode: WhatsAppMode) {
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.WHATSAPP_MODE] = mode.name
        }
    }

    suspend fun updateCustomFolderPath(path: String) {
        val cleaned = path.trim().trimEnd('/')
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_FOLDER_PATH] = cleaned
        }
    }

    suspend fun updateAllowedExtensions(rawInput: String) {
        val parsed = parseExtensionsInput(rawInput)
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.ALLOWED_EXTENSIONS] = parsed.sorted().joinToString(",")
        }
    }

    suspend fun updatePollIntervalMs(intervalMs: Long) {
        val safeValue = intervalMs.coerceAtLeast(AppSettings.MIN_POLL_INTERVAL_MS)
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.POLL_INTERVAL_MS] = safeValue
        }
    }

    suspend fun updatePlayerRetrySeconds(seconds: Int) {
        val safeValue = seconds.coerceAtLeast(AppSettings.MIN_PLAYER_RETRY_SECONDS)
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.PLAYER_RETRY_SECONDS] = safeValue
        }
    }

    suspend fun updatePlayExistingOnStart(enabled: Boolean) {
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.PLAY_EXISTING_ON_START] = enabled
        }
    }

    suspend fun updateDeleteExistingOnStart(enabled: Boolean) {
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.DELETE_EXISTING_ON_START] = enabled
        }
    }

    suspend fun updateDeleteAfterPlayback(enabled: Boolean) {
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.DELETE_AFTER_PLAYBACK] = enabled
        }
    }

    suspend fun updateAutoStartOnBoot(enabled: Boolean) {
        context.vigilanteDataStore.edit { prefs ->
            prefs[Keys.AUTO_START_ON_BOOT] = enabled
        }
    }
}
