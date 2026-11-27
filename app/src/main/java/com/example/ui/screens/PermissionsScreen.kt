package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.permissions.PermissionHelper
import com.example.ui.PermissionSnapshot
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceVariant

/**
 * Pantalla unificada de permisos que muestra el estado en tiempo real de:
 * 1. Acceso a todos los archivos (MANAGE_EXTERNAL_STORAGE / almacenamiento en Android <11)
 * 2. Mostrar sobre otras apps (SYSTEM_ALERT_WINDOW)
 * 3. Notificaciones (POST_NOTIFICATIONS)
 * 4. Ignorar optimización de batería (REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
 */
@Composable
fun PermissionsScreen(
    permissions: PermissionSnapshot,
    canNavigateBack: Boolean,
    onPermissionRefresh: () -> Unit,
    onContinue: () -> Unit
) {
    if (canNavigateBack) {
        BackHandler(onBack = onContinue)
    }

    val context = LocalContext.current
    val isAndroid11Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    val legacyStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onPermissionRefresh()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                context.startActivity(PermissionHelper.createNotificationSettingsIntent(context))
            }
        }
        onPermissionRefresh()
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canNavigateBack) {
                    IconButton(
                        onClick = onContinue,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("permissions_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
                Column {
                    Text(
                        text = "Permisos de Vigilante",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Estado de los 4 permisos necesarios para operar en segundo plano",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Acceso a todos los archivos
            PermissionStatusCard(
                icon = Icons.Rounded.FolderOpen,
                title = "Acceso a todos los archivos",
                granted = permissions.hasStorage,
                explanation = if (isAndroid11Plus) {
                    "Permite vigilar las carpetas de WhatsApp (incluido Android/media) y limpiar automáticamente los videos ya reproducidos."
                } else {
                    "Permite leer y limpiar los videos reproducidos en el almacenamiento del dispositivo."
                },
                actionLabel = if (isAndroid11Plus) "Abrir ajustes de archivos" else "Conceder almacenamiento",
                testTag = "grant_storage_permission_button",
                onAction = {
                    if (isAndroid11Plus) {
                        val intent = PermissionHelper.createAllFilesAccessIntent(context)
                        runCatching { context.startActivity(intent) }.onFailure {
                            context.startActivity(PermissionHelper.createAllFilesFallbackIntent())
                        }
                    } else {
                        legacyStorageLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_EXTERNAL_STORAGE,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            )
                        )
                    }
                }
            )

            // 2. Mostrar sobre otras apps (SYSTEM_ALERT_WINDOW)
            PermissionStatusCard(
                icon = Icons.Rounded.Layers,
                title = "Mostrar sobre otras apps",
                granted = permissions.canDrawOverlays,
                explanation = "Imprescindible para abrir automáticamente el reproductor al frente desde el servicio en segundo plano cuando llegue un video nuevo.",
                actionLabel = "Conceder permiso de superposición",
                testTag = "grant_overlay_permission_button",
                onAction = {
                    val intent = PermissionHelper.createOverlayPermissionIntent(context)
                    runCatching { context.startActivity(intent) }.onFailure {
                        context.startActivity(PermissionHelper.createOverlayFallbackIntent())
                    }
                }
            )

            // 3. Notificaciones
            PermissionStatusCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "Notificaciones",
                granted = permissions.hasNotifications,
                explanation = "Mantiene visible la notificación persistente del servicio en primer plano en Android 13 o superior.",
                actionLabel = "Permitir notificaciones",
                testTag = "grant_notifications_permission_button",
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )

            // 4. Ignorar optimización de batería
            PermissionStatusCard(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Ignorar optimización de batería",
                granted = permissions.ignoringBatteryOptimizations,
                explanation = "Evita que Android cierre o congele el servicio de vigilancia mientras la pantalla está apagada o bloqueada.",
                actionLabel = "Desactivar optimización",
                testTag = "grant_battery_permission_button",
                onAction = {
                    val intent = PermissionHelper.createBatteryOptimizationIntent(context)
                    runCatching { context.startActivity(intent) }.onFailure {
                        context.startActivity(
                            PermissionHelper.createBatteryOptimizationFallbackIntent()
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedButton(
                onClick = onPermissionRefresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("recheck_permissions_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Comprobar estados de nuevo")
            }

            if (permissions.hasStorage) {
                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("continue_after_permissions_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanPrimary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = if (canNavigateBack) "Volver" else "Continuar",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Text(
                    text = "Concede primero \"Acceso a todos los archivos\" para continuar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberTertiary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PermissionStatusCard(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    explanation: String,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
        border = BorderStroke(
            1.dp,
            if (granted) EmeraldSecondary.copy(alpha = 0.45f) else AmberTertiary.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (granted) EmeraldSecondary else AmberTertiary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    color = if (granted) EmeraldContainer else AmberContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (granted) EmeraldSecondary else AmberTertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (granted) "Concedido" else "Pendiente",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (granted) EmeraldSecondary else AmberTertiary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!granted) {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag(testTag),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CyanPrimary)
                ) {
                    Text(text = actionLabel, color = CyanPrimary)
                }
            }
        }
    }
}
