package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.ui.PermissionSnapshot
import com.example.ui.components.PinUnlockDialog
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pantalla de ajustes de Vigilante:
 * - Libres (sin NIP): intervalo de revisión (ms), reintento del reproductor (s),
 *   arrancar automáticamente al encender el teléfono y estado de permisos.
 * - Protegidas con NIP 3623: carpeta personalizada, cambio de extensiones y opciones
 *   de borrado/reproducción de archivos existentes o post-reproducción.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    permissions: PermissionSnapshot,
    listSubdirectories: suspend (String) -> List<File>,
    findWhatsAppFolders: suspend () -> List<String>,
    onSaveCustomFolderPath: (String) -> Unit,
    onSaveAllowedExtensions: (String) -> Unit,
    onSavePollIntervalMs: (Long) -> Unit,
    onSavePlayerRetrySeconds: (Int) -> Unit,
    onTogglePlayExisting: (Boolean) -> Unit,
    onToggleDeleteExisting: (Boolean) -> Unit,
    onToggleDeleteAfterPlayback: (Boolean) -> Unit,
    onToggleAutoStartOnBoot: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()

    var customPathInput by remember(settings.customFolderPath) {
        mutableStateOf(settings.customFolderPath)
    }
    var extensionsInput by remember(settings.allowedExtensions) {
        mutableStateOf(settings.extensionsDisplayString())
    }
    var intervalInput by remember(settings.pollIntervalMs) {
        mutableStateOf(settings.pollIntervalMs.toString())
    }
    var retrySecondsInput by remember(settings.playerLaunchRetrySeconds) {
        mutableStateOf(settings.playerLaunchRetrySeconds.toString())
    }

    var advancedConfigUnlocked by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showBrowserDialog by remember { mutableStateOf(false) }
    var detectedWhatsAppFolders by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(advancedConfigUnlocked) {
        if (advancedConfigUnlocked) {
            detectedWhatsAppFolders = findWhatsAppFolders()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver"
                    )
                }
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Opciones libres (sin NIP): revisión de carpeta, reintento reproductor y arranque
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Tiempos de vigilancia y reintento",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = intervalInput,
                                onValueChange = { raw -> intervalInput = raw.filter { it.isDigit() } },
                                label = { Text("Revisión de carpeta (ms)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("poll_interval_input")
                            )

                            Button(
                                onClick = {
                                    val parsed = intervalInput.toLongOrNull()
                                        ?: AppSettings.DEFAULT_POLL_INTERVAL_MS
                                    val safe = parsed.coerceAtLeast(AppSettings.MIN_POLL_INTERVAL_MS)
                                    intervalInput = safe.toString()
                                    onSavePollIntervalMs(safe)
                                },
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("save_interval_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Aplicar")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(250L, 500L, 1000L, 2000L).forEach { presetMs ->
                                FilterChip(
                                    selected = settings.pollIntervalMs == presetMs,
                                    onClick = {
                                        intervalInput = presetMs.toString()
                                        onSavePollIntervalMs(presetMs)
                                    },
                                    label = { Text("${presetMs} ms") }
                                )
                            }
                        }

                        HorizontalDivider(color = SlateBorder)

                        Text(
                            text = "Si hay clips en cola y el reproductor no logra aparecer al frente, reintenta abrirlo cada:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = retrySecondsInput,
                                onValueChange = { raw ->
                                    retrySecondsInput = raw.filter { it.isDigit() }
                                },
                                label = { Text("Reintento reproductor (segundos)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("retry_seconds_input")
                            )

                            Button(
                                onClick = {
                                    val parsed = retrySecondsInput.toIntOrNull()
                                        ?: AppSettings.DEFAULT_PLAYER_RETRY_SECONDS
                                    val safe =
                                        parsed.coerceAtLeast(AppSettings.MIN_PLAYER_RETRY_SECONDS)
                                    retrySecondsInput = safe.toString()
                                    onSavePlayerRetrySeconds(safe)
                                },
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("save_retry_seconds_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Aplicar")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(5, 8, 15, 30).forEach { presetSec ->
                                FilterChip(
                                    selected = settings.playerLaunchRetrySeconds == presetSec,
                                    onClick = {
                                        retrySecondsInput = presetSec.toString()
                                        onSavePlayerRetrySeconds(presetSec)
                                    },
                                    label = { Text("${presetSec} s") }
                                )
                            }
                        }
                    }
                }

                // Arrancar al encender (sin NIP)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SettingSwitchRow(
                        title = "Arrancar automáticamente al encender el teléfono",
                        subtitle = "Usa automáticamente la última opción de WhatsApp guardada tras reiniciar.",
                        checked = settings.autoStartOnBoot,
                        testTag = "switch_auto_start_boot",
                        onCheckedChange = onToggleAutoStartOnBoot
                    )
                }

                // Toda la demás configuración (rutas, extensiones y reglas de borrado/arranque) protegida con NIP 3623
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                    border = BorderStroke(
                        1.dp,
                        if (advancedConfigUnlocked) CyanPrimary.copy(alpha = 0.6f) else SlateBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (advancedConfigUnlocked) {
                                        Icons.Rounded.LockOpen
                                    } else {
                                        Icons.Rounded.Lock
                                    },
                                    contentDescription = null,
                                    tint = if (advancedConfigUnlocked) CyanPrimary else AmberTertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Configuración protegida",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (advancedConfigUnlocked) {
                                TextButton(
                                    onClick = { advancedConfigUnlocked = false },
                                    modifier = Modifier.testTag("lock_file_config_button")
                                ) {
                                    Text("Bloquear")
                                }
                            }
                        }

                        if (!advancedConfigUnlocked) {
                            Text(
                                text = "Carpeta vigilada, extensiones y opciones de manejo de archivos requieren NIP para verse o modificarse.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { showPinDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("unlock_file_config_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, AmberTertiary)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = AmberTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Desbloquear con NIP", color = AmberTertiary)
                            }
                        } else {
                            // Carpeta personalizada (visible y editable solo con NIP)
                            Text(
                                text = "Carpeta personalizada (opcional)",
                                style = MaterialTheme.typography.titleSmall,
                                color = CyanPrimary
                            )
                            Text(
                                text = if (settings.customFolderPath.isBlank()) {
                                    "Usando rutas automáticas de ${settings.whatsappMode.displayName}."
                                } else {
                                    "Ruta personalizada activa (reemplaza las rutas de ${settings.whatsappMode.displayName})."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = customPathInput,
                                onValueChange = { customPathInput = it },
                                label = { Text("Ruta personalizada (vacío = automática)") },
                                placeholder = { Text(settings.whatsappMode.candidatePaths.first()) },
                                textStyle = MaterialTheme.typography.labelMedium,
                                singleLine = false,
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("folder_path_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showBrowserDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("browse_folder_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Explorar")
                                }

                                Button(
                                    onClick = { onSaveCustomFolderPath(customPathInput) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("save_folder_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanPrimary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Guardar")
                                }
                            }

                            if (settings.customFolderPath.isNotBlank() || customPathInput.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        customPathInput = ""
                                        onSaveCustomFolderPath("")
                                    },
                                    modifier = Modifier.testTag("clear_custom_folder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Volver a rutas automáticas de ${settings.whatsappMode.displayName}")
                                }
                            }

                            if (detectedWhatsAppFolders.isNotEmpty()) {
                                Text(
                                    text = "Carpetas detectadas con \"whats\":",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CyanPrimary
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    detectedWhatsAppFolders.forEach { detected ->
                                        Surface(
                                            color = SlateSurface,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, SlateBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    customPathInput = detected
                                                    onSaveCustomFolderPath(detected)
                                                }
                                        ) {
                                            Text(
                                                text = detected,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = SlateBorder)

                            // Cambio de extensiones protegido con NIP
                            Text(
                                text = "Extensiones de video vigiladas",
                                style = MaterialTheme.typography.titleSmall,
                                color = CyanPrimary
                            )
                            Text(
                                text = "Separadas por coma. Los formatos adicionales se reproducirán sin borrarse.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = extensionsInput,
                                    onValueChange = { extensionsInput = it },
                                    label = { Text("Extensiones permitidas") },
                                    textStyle = MaterialTheme.typography.labelMedium,
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("extensions_input")
                                )
                                Button(
                                    onClick = { onSaveAllowedExtensions(extensionsInput) },
                                    modifier = Modifier
                                        .height(52.dp)
                                        .testTag("save_extensions_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Aplicar")
                                }
                            }

                            HorizontalDivider(color = SlateBorder)

                            // Opciones de borrado y manejo de archivos existentes protegidas con NIP
                            Text(
                                text = "Manejo de archivos",
                                style = MaterialTheme.typography.titleSmall,
                                color = CyanPrimary
                            )

                            SettingSwitchRow(
                                title = "Reproducir archivos existentes al arrancar",
                                subtitle = "Si está apagado, los videos previos se ignoran.",
                                checked = settings.playExistingOnStart,
                                testTag = "switch_play_existing",
                                onCheckedChange = onTogglePlayExisting
                            )
                            HorizontalDivider(color = SlateBorder)
                            SettingSwitchRow(
                                title = "Borrar archivos existentes al arrancar",
                                subtitle = "Solo limpia videos previos cuando \"Reproducir existentes\" está apagado.",
                                checked = settings.deleteExistingOnStart,
                                testTag = "switch_delete_existing",
                                onCheckedChange = onToggleDeleteExisting
                            )
                            HorizontalDivider(color = SlateBorder)
                            SettingSwitchRow(
                                title = "Borrar cada archivo después de reproducirlo",
                                subtitle = "El borrado ocurre únicamente al terminar el clip o pasar al siguiente, nunca mientras suena.",
                                checked = settings.deleteAfterPlayback,
                                testTag = "switch_delete_after_playback",
                                onCheckedChange = onToggleDeleteAfterPlayback
                            )
                        }
                    }
                }

                // Acceso directo a pantalla completa de permisos
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (permissions.allGranted) EmeraldSecondary else AmberTertiary
                            )
                            Column {
                                Text(
                                    text = "Permisos del sistema (${permissions.grantedCount}/4)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Archivos, mostrar sobre otras apps, notificaciones y batería.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenPermissions,
                            modifier = Modifier.testTag("settings_open_permissions_button")
                        ) {
                            Text("Ver")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showPinDialog) {
        PinUnlockDialog(
            description = "Introduce el NIP de 4 dígitos para ver y editar la configuración avanzada.",
            onDismiss = { showPinDialog = false },
            onUnlocked = {
                advancedConfigUnlocked = true
                showPinDialog = false
            }
        )
    }

    if (showBrowserDialog) {
        FolderPickerDialog(
            initialPath = customPathInput.ifBlank { settings.resolveWatchFolderPath() },
            listSubdirectories = listSubdirectories,
            onDismiss = { showBrowserDialog = false },
            onFolderSelected = { selected ->
                customPathInput = selected
                onSaveCustomFolderPath(selected)
                showBrowserDialog = false
                scope.launch {
                    detectedWhatsAppFolders = findWhatsAppFolders()
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun FolderPickerDialog(
    initialPath: String,
    listSubdirectories: suspend (String) -> List<File>,
    onDismiss: () -> Unit,
    onFolderSelected: (String) -> Unit
) {
    val storageRoot = "/storage/emulated/0"
    var currentDirPath by remember {
        val candidate = File(initialPath)
        mutableStateOf(
            if (candidate.exists() && candidate.isDirectory) {
                candidate.absolutePath
            } else {
                storageRoot
            }
        )
    }
    var subdirs by remember { mutableStateOf<List<File>>(emptyList()) }

    LaunchedEffect(currentDirPath) {
        subdirs = listSubdirectories(currentDirPath)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = {
            Text(
                text = "Elegir carpeta",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = CyanContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = currentDirPath,
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { currentDirPath = storageRoot }) {
                        Text("Raíz")
                    }
                    OutlinedButton(
                        onClick = {
                            val androidMedia = File("$storageRoot/Android/media")
                            currentDirPath = if (androidMedia.exists()) {
                                androidMedia.absolutePath
                            } else {
                                "$storageRoot/Android"
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Android/media")
                    }
                    val parent = File(currentDirPath).parentFile
                    if (parent != null && currentDirPath != storageRoot && currentDirPath != "/") {
                        OutlinedButton(onClick = { currentDirPath = parent.absolutePath }) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Subir")
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (subdirs.isEmpty()) {
                        item {
                            Text(
                                text = "No hay subcarpetas aquí.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        items(items = subdirs, key = { it.absolutePath }) { folder ->
                            Surface(
                                color = SlateSurfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { currentDirPath = folder.absolutePath }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = CyanPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onFolderSelected(currentDirPath) },
                modifier = Modifier.testTag("confirm_folder_picker_button")
            ) {
                Text("Usar esta carpeta")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
