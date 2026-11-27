package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.FolderStatus
import com.example.model.LogEvent
import com.example.model.LogLevel
import com.example.model.PendingFileInfo
import com.example.model.QueuedVideoItem
import com.example.ui.PermissionSnapshot
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.TextMuted

/**
 * Panel principal de Vigilante:
 * - Muestra la opción actual de WhatsApp y el botón "Cambiar".
 * - Muestra estado en vivo, carpeta resuelta, cola, clip en reproducción y log con hora HH:mm:ss.
 * - Muestra resumen de los 4 permisos con acceso directo a PermissionsScreen.
 */
@Composable
fun DashboardScreen(
    isWatching: Boolean,
    isPlaying: Boolean,
    settings: AppSettings,
    permissions: PermissionSnapshot,
    folderStatus: FolderStatus,
    currentItem: QueuedVideoItem?,
    queuedItems: List<QueuedVideoItem>,
    pendingFiles: List<PendingFileInfo>,
    events: List<LogEvent>,
    onToggleWatching: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit,
    onChangeWhatsAppMode: () -> Unit,
    onSelectSuggestedFolder: (String) -> Unit,
    onRefreshDiagnosis: () -> Unit,
    onClearLogs: () -> Unit
) {
    val activeFolderPath = when (folderStatus) {
        is FolderStatus.Ready -> folderStatus.path
        is FolderStatus.Error -> folderStatus.path
        FolderStatus.Idle -> settings.resolveWatchFolderPath()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        SlateSurface
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Encabezado con acceso a Permisos y Ajustes
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Vigilante",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Extensiones: ${settings.extensionsDisplayString()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onOpenPermissions,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(
                                    if (permissions.allGranted) SlateSurfaceVariant else AmberContainer
                                )
                                .testTag("open_permissions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = "Estado de permisos",
                                tint = if (permissions.allGranted) EmeraldSecondary else AmberTertiary
                            )
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(SlateSurfaceVariant)
                                .testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Abrir ajustes",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Tarjeta con la opción actual de WhatsApp y botón "Cambiar"
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Modo actual",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (settings.customFolderPath.isNotBlank()) {
                                    "${settings.whatsappMode.displayName} (ruta personalizada)"
                                } else {
                                    settings.whatsappMode.displayName
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanPrimary
                            )
                        }

                        OutlinedButton(
                            onClick = onChangeWhatsAppMode,
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("change_whatsapp_mode_button"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cambiar")
                        }
                    }
                }
            }

            // Tarjeta principal de estado, cola y controles
            item {
                StatusControlCard(
                    isWatching = isWatching,
                    isPlaying = isPlaying,
                    pollIntervalMs = settings.pollIntervalMs,
                    currentItem = currentItem,
                    queueCount = queuedItems.size,
                    pendingCount = pendingFiles.size,
                    onToggleWatching = onToggleWatching,
                    onOpenPlayer = onOpenPlayer
                )
            }

            // Banner si falta alguno de los 4 permisos (en especial Mostrar sobre otras apps / batería / notificaciones)
            if (!permissions.allGranted) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = AmberContainer.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.dp, AmberTertiary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = AmberTertiary
                                )
                                Text(
                                    text = "Permisos activos: ${permissions.grantedCount}/4",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = buildMissingPermissionsSummary(permissions),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenPermissions,
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("banner_permissions_button"),
                                border = BorderStroke(1.dp, AmberTertiary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Revisar y conceder permisos", color = AmberTertiary)
                            }
                        }
                    }
                }
            }

            // Tarjeta de carpeta vigilada y diagnóstico
            item {
                FolderStatusCard(
                    watchFolderPath = activeFolderPath,
                    folderStatus = folderStatus,
                    onSelectSuggestedFolder = onSelectSuggestedFolder,
                    onRefreshDiagnosis = onRefreshDiagnosis,
                    onOpenSettings = onOpenSettings
                )
            }

            // Vista previa de cola y pendientes
            if (queuedItems.isNotEmpty() || pendingFiles.isNotEmpty()) {
                item {
                    QueuePreviewCard(
                        queuedItems = queuedItems,
                        pendingFiles = pendingFiles
                    )
                }
            }

            // Encabezado del registro de eventos
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Registro de eventos (${events.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (events.isNotEmpty()) {
                        TextButton(
                            onClick = onClearLogs,
                            modifier = Modifier.testTag("clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Limpiar")
                        }
                    }
                }
            }

            if (events.isEmpty()) {
                item {
                    Surface(
                        color = SlateSurfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Sin eventos aún. Pulsa \"Iniciar\" para vigilar la carpeta en segundo plano.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(items = events, key = { it.id }) { event ->
                    LogEventRow(event = event)
                }
            }
        }
    }
}

private fun buildMissingPermissionsSummary(permissions: PermissionSnapshot): String {
    val missing = buildList {
        if (!permissions.hasStorage) add("Acceso a todos los archivos")
        if (!permissions.canDrawOverlays) add("Mostrar sobre otras apps")
        if (!permissions.hasNotifications) add("Notificaciones")
        if (!permissions.ignoringBatteryOptimizations) add("Ignorar optimización de batería")
    }
    return "Pendientes: ${missing.joinToString(", ")}."
}

@Composable
private fun StatusControlCard(
    isWatching: Boolean,
    isPlaying: Boolean,
    pollIntervalMs: Long,
    currentItem: QueuedVideoItem?,
    queueCount: Int,
    pendingCount: Int,
    onToggleWatching: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val statusColor = if (isWatching) EmeraldSecondary else TextMuted
    val statusText = if (isWatching) "Vigilando" else "Detenido"

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
        border = BorderStroke(
            width = 1.dp,
            color = if (isWatching) EmeraldSecondary.copy(alpha = 0.45f) else SlateBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .alpha(if (isWatching) pulseAlpha else 1f)
                            .background(statusColor)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isWatching) EmeraldSecondary else MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    color = SlateSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Text(
                        text = "Cada ${pollIntervalMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "En cola",
                    value = queueCount.toString(),
                    accent = CyanPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Pendientes",
                    value = pendingCount.toString(),
                    accent = AmberTertiary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Reproductor",
                    value = if (isPlaying) "Activo" else "Espera",
                    accent = if (isPlaying) EmeraldSecondary else TextMuted,
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                color = SlateSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = if (currentItem != null) CyanPrimary else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clip en reproducción",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = currentItem?.name ?: "Ninguno (esperando clips…)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (currentItem != null) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                TextMuted
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleWatching,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("toggle_watching_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isWatching) RoseError else CyanPrimary,
                        contentColor = if (isWatching) Color.White else Color(0xFF001F26)
                    )
                ) {
                    Icon(
                        imageVector = if (isWatching) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isWatching) "Detener" else "Iniciar",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                FilledTonalButton(
                    onClick = onOpenPlayer,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("open_player_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = CyanContainer,
                        contentColor = CyanPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Reproductor",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FolderStatusCard(
    watchFolderPath: String,
    folderStatus: FolderStatus,
    onSelectSuggestedFolder: (String) -> Unit,
    onRefreshDiagnosis: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val isError = folderStatus is FolderStatus.Error

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) RoseContainer.copy(alpha = 0.35f) else SlateSurfaceVariant
        ),
        border = BorderStroke(
            1.dp,
            if (isError) RoseError.copy(alpha = 0.6f) else SlateBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Rounded.WarningAmber else Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = if (isError) RoseError else CyanPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isError) "Carpeta inaccesible" else "Carpeta vigilada",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onRefreshDiagnosis,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("refresh_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Comprobar carpeta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("change_folder_button")
                    ) {
                        Text("Ajustes")
                    }
                }
            }

            Text(
                text = watchFolderPath,
                style = MaterialTheme.typography.labelMedium,
                color = if (isError) RoseError else MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = folderStatus is FolderStatus.Error) {
                val errorState = folderStatus as? FolderStatus.Error
                if (errorState != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = errorState.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoseError
                        )

                        if (errorState.whatsappSuggestions.isNotEmpty()) {
                            Text(
                                text = "Carpetas encontradas en /storage/emulated/0 con \"whats\" (toca una para usarla como ruta personalizada):",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                errorState.whatsappSuggestions.forEach { suggestedPath ->
                                    Surface(
                                        color = SlateSurface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CyanPrimary.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectSuggestedFolder(suggestedPath) }
                                    ) {
                                        Text(
                                            text = suggestedPath,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CyanPrimary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueuePreviewCard(
    queuedItems: List<QueuedVideoItem>,
    pendingFiles: List<PendingFileInfo>
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.QueueMusic,
                    contentDescription = null,
                    tint = CyanPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Cola y descargas en curso",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            queuedItems.take(5).forEachIndexed { index, item ->
                Text(
                    text = if (index == 0) "▶ ${item.name}" else "${index + 1}. ${item.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (index == 0) EmeraldSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (queuedItems.size > 5) {
                Text(
                    text = "+ ${queuedItems.size - 5} clip(s) adicionales en cola",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            pendingFiles.forEach { pending ->
                Text(
                    text = "⏳ Pendiente (${pending.unchangedChecks}/2): ${pending.name} (${pending.sizeBytes} B)",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LogEventRow(event: LogEvent) {
    val badgeColor = when (event.level) {
        LogLevel.INFO -> CyanPrimary
        LogLevel.QUEUED -> CyanPrimary
        LogLevel.PLAYING -> EmeraldSecondary
        LogLevel.DELETED -> AmberTertiary
        LogLevel.WARNING -> AmberTertiary
        LogLevel.ERROR -> RoseError
    }
    val badgeBg = when (event.level) {
        LogLevel.INFO -> CyanContainer
        LogLevel.QUEUED -> CyanContainer
        LogLevel.PLAYING -> EmeraldContainer
        LogLevel.DELETED -> AmberContainer
        LogLevel.WARNING -> AmberContainer
        LogLevel.ERROR -> RoseContainer
    }

    Surface(
        color = SlateSurfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = event.timestamp,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.padding(top = 2.dp)
            )
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = event.level.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Text(
                text = event.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
