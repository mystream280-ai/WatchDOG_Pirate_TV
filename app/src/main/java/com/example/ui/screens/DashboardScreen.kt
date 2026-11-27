package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.ui.components.PinUnlockDialog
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
 * - Oculta por defecto la ruta de la carpeta vigilada y el registro de eventos (log).
 * - Solo al ingresar el NIP 3623 se muestran la ruta exacta y el log técnico.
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
    onRefreshDiagnosis: () -> Unit,
    onClearLogs: () -> Unit
) {
    var detailsUnlocked by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }

    val resolvedFolderPath = when (folderStatus) {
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
                            text = "Monitor y reproductor continuo",
                            style = MaterialTheme.typography.bodyMedium,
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
                                text = settings.whatsappMode.displayName,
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

            // Aviso simple si la fuente seleccionada aún no existe (sin exponer rutas)
            if (folderStatus is FolderStatus.Error && !detailsUnlocked) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = RoseContainer.copy(alpha = 0.35f)
                        ),
                        border = BorderStroke(1.dp, RoseError.copy(alpha = 0.6f)),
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
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = RoseError,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Carpeta de ${settings.whatsappMode.displayName} no disponible",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = onRefreshDiagnosis,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("refresh_folder_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Comprobar estado",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Cambia entre WhatsApp y WhatsApp Business o recibe un archivo para inicializar la carpeta.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RoseError
                            )
                            OutlinedButton(
                                onClick = onChangeWhatsAppMode,
                                border = BorderStroke(1.dp, CyanPrimary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Cambiar versión de WhatsApp", color = CyanPrimary)
                            }
                        }
                    }
                }
            }

            if (queuedItems.isNotEmpty() || pendingFiles.isNotEmpty()) {
                item {
                    QueuePreviewCard(
                        queuedItems = queuedItems,
                        pendingFiles = pendingFiles
                    )
                }
            }

            // Sección protegida con NIP: detalles de ruta vigilada y registro de eventos (log)
            if (!detailsUnlocked) {
                item {
                    OutlinedButton(
                        onClick = { showPinDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("unlock_dashboard_details_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ver detalles y registro (NIP)",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Tarjeta con ruta vigilada visible solo tras validar el NIP
                item {
                    ProtectedFolderDetailsCard(
                        resolvedFolderPath = resolvedFolderPath,
                        folderStatus = folderStatus,
                        onRefreshDiagnosis = onRefreshDiagnosis,
                        onLockDetails = { detailsUnlocked = false }
                    )
                }

                // Registro de eventos protegido con NIP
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
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Limpiar")
                                }
                            }
                            TextButton(
                                onClick = { detailsUnlocked = false },
                                modifier = Modifier.testTag("lock_dashboard_details_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ocultar")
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
                                text = "Sin eventos aún.",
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

    if (showPinDialog) {
        PinUnlockDialog(
            description = "Introduce el NIP de 4 dígitos para ver la ruta vigilada y el registro de eventos.",
            onDismiss = { showPinDialog = false },
            onUnlocked = {
                detailsUnlocked = true
                showPinDialog = false
            }
        )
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
private fun ProtectedFolderDetailsCard(
    resolvedFolderPath: String,
    folderStatus: FolderStatus,
    onRefreshDiagnosis: () -> Unit,
    onLockDetails: () -> Unit
) {
    val isError = folderStatus is FolderStatus.Error

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) RoseContainer.copy(alpha = 0.35f) else SlateSurfaceVariant
        ),
        border = BorderStroke(
            1.dp,
            if (isError) RoseError.copy(alpha = 0.6f) else CyanPrimary.copy(alpha = 0.45f)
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
                        text = "Carpeta vigilada",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshDiagnosis,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Comprobar ruta",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onLockDetails,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = "Bloquear detalles",
                            tint = CyanPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = resolvedFolderPath,
                style = MaterialTheme.typography.labelMedium,
                color = if (isError) RoseError else MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (folderStatus is FolderStatus.Error) {
                Text(
                    text = folderStatus.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RoseError
                )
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
