package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.device.DeviceConnectionStatus
import com.example.device.local.SyncStatusCode
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeviceConnectionDashboardCard(
    status: DeviceConnectionStatus,
    syncBusy: Boolean,
    onOpenUsageAccess: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onOpenAccessibilityAccess: () -> Unit,
    onSyncNow: () -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    val allPermissionsGranted = status.isFullTracking
    val borderColor = when {
        !status.hasUsageAccess -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        !allPermissionsGranted -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
    }

    PrecisionCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}_device_connection_dashboard"),
        borderColor = borderColor
    ) {
        // Header: Title + Online/Offline chip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Device Connection Dashboard",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = status.trackingStatusLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        allPermissionsGranted -> MaterialTheme.colorScheme.primary
                        status.hasUsageAccess -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.error
                    }
                )
            }
            Spacer(Modifier.width(8.dp))
            ConnectionStatusChip(
                online = status.isOnline,
                syncStatus = status.lastSyncStatus
            )
        }

        // Honest missing-permission warning banner
        if (!allPermissionsGranted) {
            Spacer(Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "Missing permissions warning",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    val missing = buildList {
                        if (!status.hasUsageAccess) add("Usage Access")
                        if (!status.hasNotificationAccess) add("Notification Access")
                        if (!status.hasAccessibilityAccess) add("Accessibility")
                    }.joinToString(", ")
                    Text(
                        text = "Missing: $missing. REGENERATION never displays simulated device metrics when OS permissions are disabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))

        // Three Native Android Permission Rows
        NativePermissionStatusRow(
            icon = Icons.Filled.Smartphone,
            title = "Usage Access (UsageStatsManager)",
            subtitle = if (status.hasUsageAccess) {
                "Screen time, sessions, launches & unlock history active"
            } else {
                "Required for real daily & weekly screen-time telemetry"
            },
            granted = status.hasUsageAccess,
            onAction = onOpenUsageAccess,
            testTag = "${tagPrefix}_usage_access_btn"
        )

        Spacer(Modifier.height(12.dp))

        NativePermissionStatusRow(
            icon = Icons.Filled.NotificationsActive,
            title = "Notification Access (Counts Only)",
            subtitle = if (status.hasNotificationAccess) {
                "Counting per-app alerts • Zero message content read"
            } else {
                "Counts notifications per app only (never reads message text)"
            },
            granted = status.hasNotificationAccess,
            onAction = onOpenNotificationAccess,
            testTag = "${tagPrefix}_notif_access_btn"
        )

        Spacer(Modifier.height(12.dp))

        NativePermissionStatusRow(
            icon = Icons.Filled.Security,
            title = "Accessibility Service",
            subtitle = if (status.hasAccessibilityAccess) {
                "App blocker, Deep Lock & live screen activity active"
            } else {
                "Required for app restriction & real-time screen events"
            },
            granted = status.hasAccessibilityAccess,
            onAction = onOpenAccessibilityAccess,
            testTag = "${tagPrefix}_accessibility_btn"
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))

        // Sync Metadata & Manual Sync Control
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LAST CLOUD SYNC: ${formatSyncTimestamp(status.lastCloudSyncMs)}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("Local Room: ${formatSyncTimestamp(status.lastLocalCaptureMs)}")
                        if (status.pendingDaysCount > 0) {
                            append(" • ${status.pendingDaysCount}d queued")
                        }
                        append(" • 30m auto-sync")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Timezone: ${status.activeTimeZoneId}",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (status.lastErrorMessage.isNotBlank() && status.lastSyncStatus == SyncStatusCode.ERROR) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = status.lastErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            FilledTonalButton(
                onClick = onSyncNow,
                enabled = !syncBusy,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("${tagPrefix}_sync_now_btn")
            ) {
                if (syncBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Syncing")
                } else {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = "Sync device telemetry now",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Sync Now")
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusChip(
    online: Boolean,
    syncStatus: String
) {
    val label = when {
        !online -> "OFFLINE (ROOM)"
        syncStatus == SyncStatusCode.SYNCED -> "ONLINE • SYNCED"
        syncStatus == SyncStatusCode.PERMISSIONS_REQUIRED -> "ONLINE • NEEDS SETUP"
        syncStatus == SyncStatusCode.ERROR -> "SYNC RETRY"
        else -> "ONLINE"
    }
    val tint = when {
        !online -> MaterialTheme.colorScheme.tertiary
        syncStatus == SyncStatusCode.SYNCED -> MaterialTheme.colorScheme.primary
        syncStatus == SyncStatusCode.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (online) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = tint
            )
        }
    }
}

@Composable
private fun NativePermissionStatusRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else icon,
                contentDescription = title,
                tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = onAction,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag(testTag)
        ) {
            Text(if (granted) "Active" else "Grant")
        }
    }
}

fun formatSyncTimestamp(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Not yet"
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.US)
    return fmt.format(Date(timestampMs))
}
