package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blocker.BlockerDiagnosticSnapshot
import com.example.blocker.BlockerEnforcementStatus
import com.example.device.UsageStatsEngine
import com.example.ui.theme.BlockerCard
import com.example.ui.theme.BlockerHairlineDivider
import com.example.ui.theme.BlockerOverline
import com.example.ui.theme.BlockerPalette
import com.example.ui.theme.BlockerPrimaryButton
import com.example.ui.theme.BlockerSecondaryButton
import com.example.ui.theme.BlockerTag
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.TurquoiseAccent
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.blockerStatusTone
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Preserved accent resolver used by HomeScreen status badge (unrelated module).
 */
@Composable
fun blockerStatusAccentColor(status: BlockerEnforcementStatus): Color = when (status) {
    BlockerEnforcementStatus.ACTIVE -> ProductivityGreen
    BlockerEnforcementStatus.SCHEDULED -> TurquoiseAccent
    BlockerEnforcementStatus.INACTIVE -> CyanAccent
    BlockerEnforcementStatus.PERMISSION_REQUIRED -> WarningAmber
    BlockerEnforcementStatus.SERVICE_UNAVAILABLE -> DangerRed
}

fun formatEnforcementTimestamp(timestampMs: Long, packageName: String, serviceConnected: Boolean): String {
    if (timestampMs > 0L) {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val pkgHint = packageName.substringAfterLast('.').ifBlank { "app" }
        return "${fmt.format(Date(timestampMs))} · $pkgHint"
    }
    return if (serviceConnected) "Connected · awaiting app switch" else "Not available"
}

/**
 * Minimal, truthful native blocker status header card.
 * NEVER shows ACTIVE when Android Accessibility permission is missing or the native service is disconnected.
 */
@Composable
fun BlockerStatusHeroCard(
    diagnostics: BlockerDiagnosticSnapshot,
    onOpenAccessibilityDisclosure: () -> Unit,
    onRefreshStatus: () -> Unit,
    isVerifying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val statusTone = blockerStatusTone(diagnostics.status)
    val needsAttention = diagnostics.status == BlockerEnforcementStatus.PERMISSION_REQUIRED ||
        diagnostics.status == BlockerEnforcementStatus.SERVICE_UNAVAILABLE
    val isActive = diagnostics.status == BlockerEnforcementStatus.ACTIVE

    BlockerCard(
        modifier = modifier.fillMaxWidth(),
        highlighted = isActive || diagnostics.status == BlockerEnforcementStatus.SERVICE_UNAVAILABLE,
        elevated = !isActive && !needsAttention,
        borderColor = when (diagnostics.status) {
            BlockerEnforcementStatus.ACTIVE -> BlockerPalette.CrimsonDark.copy(alpha = 0.8f)
            BlockerEnforcementStatus.SERVICE_UNAVAILABLE -> BlockerPalette.CrimsonAccent.copy(alpha = 0.7f)
            BlockerEnforcementStatus.PERMISSION_REQUIRED -> BlockerPalette.StatusCaution.copy(alpha = 0.55f)
            BlockerEnforcementStatus.SCHEDULED -> BlockerPalette.BorderMuted
            BlockerEnforcementStatus.INACTIVE -> BlockerPalette.BorderSubtle
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                BlockerTag(
                    label = diagnostics.status.badgeLabel,
                    accentColor = statusTone,
                    showDot = true
                )
                Text(
                    text = diagnostics.currentMode.displayName,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = BlockerPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRefreshStatus,
                enabled = !isVerifying,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("blocker_refresh_status_button")
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = BlockerPalette.TextSecondary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Verify native blocker status",
                        tint = BlockerPalette.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = diagnostics.status.headline,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = BlockerPalette.TextPrimary
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = diagnostics.statusExplanation,
            style = MaterialTheme.typography.bodySmall,
            color = BlockerPalette.TextSecondary
        )

        if (needsAttention) {
            Spacer(Modifier.height(12.dp))
            BlockerPrimaryButton(
                text = if (diagnostics.status == BlockerEnforcementStatus.PERMISSION_REQUIRED) {
                    "Enable Accessibility Service"
                } else {
                    "Restore Native Service"
                },
                onClick = onOpenAccessibilityDisclosure,
                crimson = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("blocker_open_accessibility_button")
            )
        }
    }
}

/**
 * Technical native enforcement diagnostics readout.
 */
@Composable
fun BlockerDiagnosticsCard(
    diagnostics: BlockerDiagnosticSnapshot,
    modifier: Modifier = Modifier
) {
    val lastCheckText = formatEnforcementTimestamp(
        timestampMs = diagnostics.lastEnforcementCheckMs,
        packageName = diagnostics.lastCheckedPackage,
        serviceConnected = diagnostics.nativeServiceConnected
    )
    val lastBlockText = if (diagnostics.lastBlockedAtMs > 0L) {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val pkgHint = diagnostics.lastBlockedPackage.substringAfterLast('.').ifBlank { "app" }
        "${fmt.format(Date(diagnostics.lastBlockedAtMs))} · $pkgHint"
    } else {
        "None recorded"
    }

    BlockerCard(
        modifier = modifier.fillMaxWidth(),
        elevated = false
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = "Native enforcement diagnostics",
                    tint = BlockerPalette.CrimsonAccent,
                    modifier = Modifier.size(18.dp)
                )
                BlockerOverline(
                    text = "Native Enforcement Diagnostics",
                    color = BlockerPalette.TextSecondary
                )
            }
            BlockerTag(
                label = diagnostics.status.badgeLabel,
                accentColor = blockerStatusTone(diagnostics.status)
            )
        }

        Spacer(Modifier.height(12.dp))

        DiagnosticMetricRow(
            label = "Accessibility Permission",
            value = if (diagnostics.accessibilityPermissionGranted) "Granted" else "Not Granted",
            valueColor = if (diagnostics.accessibilityPermissionGranted) BlockerPalette.StatusVerified else BlockerPalette.CrimsonAccent
        )
        DiagnosticMetricRow(
            label = "Native Service Status",
            value = if (diagnostics.nativeServiceConnected) "Connected & Running" else "Disconnected",
            valueColor = if (diagnostics.nativeServiceConnected) BlockerPalette.StatusVerified else BlockerPalette.CrimsonAccent
        )
        DiagnosticMetricRow(
            label = "Battery Optimisation",
            value = if (diagnostics.batteryOptimizationIgnored) "Unrestricted" else "Optimised (Risk)",
            valueColor = if (diagnostics.batteryOptimizationIgnored) BlockerPalette.StatusVerified else BlockerPalette.StatusCaution
        )
        DiagnosticMetricRow(
            label = "Active Rules",
            value = "${diagnostics.activeRulesCount} active" +
                if (diagnostics.scheduledRulesCount > 0) " · ${diagnostics.scheduledRulesCount} armed" else "",
            valueColor = BlockerPalette.TextPrimary
        )
        DiagnosticMetricRow(
            label = "Selected Applications",
            value = "${diagnostics.selectedAppsCount}",
            valueColor = BlockerPalette.TextPrimary
        )
        DiagnosticMetricRow(
            label = "Blocking Mode",
            value = diagnostics.currentMode.displayName,
            valueColor = BlockerPalette.TextPrimary
        )
        BlockerHairlineDivider(modifier = Modifier.padding(vertical = 8.dp))
        DiagnosticMetricRow(
            label = "Last Enforcement Check",
            value = lastCheckText,
            valueColor = BlockerPalette.TextSecondary
        )
        DiagnosticMetricRow(
            label = "Last Blocked Event",
            value = lastBlockText,
            valueColor = if (diagnostics.lastBlockedAtMs > 0L) BlockerPalette.CrimsonAccent else BlockerPalette.TextMuted
        )
    }
}

@Composable
private fun DiagnosticMetricRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = BlockerPalette.TextSecondary,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Truthful Android permission onboarding and recovery checklist.
 */
@Composable
fun BlockerPermissionOnboardingCard(
    diagnostics: BlockerDiagnosticSnapshot,
    onOpenAccessibilityDisclosure: () -> Unit,
    onPermissionsRechecked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onPermissionsRechecked()
    }

    val allCoreReady = diagnostics.accessibilityPermissionGranted &&
        diagnostics.nativeServiceConnected &&
        diagnostics.batteryOptimizationIgnored &&
        diagnostics.notificationPermissionGranted

    BlockerCard(
        modifier = modifier.fillMaxWidth(),
        elevated = false,
        borderColor = if (allCoreReady) BlockerPalette.BorderSubtle else BlockerPalette.StatusCaution.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlockerOverline(
                text = "Permissions & Recovery",
                color = if (allCoreReady) BlockerPalette.TextSecondary else BlockerPalette.StatusCaution
            )
            BlockerTag(
                label = if (allCoreReady) "Verified" else "Action Needed",
                accentColor = if (allCoreReady) BlockerPalette.StatusVerified else BlockerPalette.StatusCaution
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "All permissions are verified directly from Android OS settings. Blocking never reports active unless Accessibility is granted and connected.",
            style = MaterialTheme.typography.bodySmall,
            color = BlockerPalette.TextSecondary
        )
        Spacer(Modifier.height(12.dp))

        // 1. Accessibility Service
        PermissionCheckItem(
            title = "Accessibility Service",
            detail = if (diagnostics.accessibilityPermissionGranted && !diagnostics.nativeServiceConnected) {
                "Permission is ON, but Android stopped the service. Toggle REGENERATION OFF and back ON in Accessibility Settings."
            } else {
                "Detects foreground app launches to display the blocking screen. Never reads text or passwords."
            },
            healthy = diagnostics.accessibilityPermissionGranted && diagnostics.nativeServiceConnected,
            criticalError = diagnostics.accessibilityPermissionGranted && !diagnostics.nativeServiceConnected,
            statusLabel = when {
                diagnostics.accessibilityPermissionGranted && diagnostics.nativeServiceConnected -> "Connected"
                diagnostics.accessibilityPermissionGranted -> "Disconnected"
                else -> "Required"
            },
            actionLabel = when {
                diagnostics.accessibilityPermissionGranted && diagnostics.nativeServiceConnected -> "Manage"
                diagnostics.accessibilityPermissionGranted -> "Re-Toggle"
                else -> "Enable"
            },
            testTag = "onboarding_accessibility_button",
            onAction = onOpenAccessibilityDisclosure
        )

        BlockerHairlineDivider(modifier = Modifier.padding(vertical = 10.dp))

        // 2. Battery Optimization
        PermissionCheckItem(
            title = "Battery Optimisation",
            detail = "Exempting REGENERATION prevents Android and manufacturer power managers from killing the blocker when the screen turns off.",
            healthy = diagnostics.batteryOptimizationIgnored,
            criticalError = false,
            statusLabel = if (diagnostics.batteryOptimizationIgnored) "Unrestricted" else "Optimised",
            actionLabel = if (diagnostics.batteryOptimizationIgnored) "Review" else "Unrestrict",
            testTag = "onboarding_battery_button",
            onAction = { UsageStatsEngine.openBatteryOptimizationSettings(context) }
        )

        BlockerHairlineDivider(modifier = Modifier.padding(vertical = 10.dp))

        // 3. Notifications
        PermissionCheckItem(
            title = "Notifications",
            detail = "Used on Android 13+ for live Focus Shield status and enforcement alerts.",
            healthy = diagnostics.notificationPermissionGranted,
            criticalError = false,
            statusLabel = if (diagnostics.notificationPermissionGranted) "Allowed" else "Off",
            actionLabel = if (diagnostics.notificationPermissionGranted) "Settings" else "Allow",
            testTag = "onboarding_notifications_button",
            onAction = {
                if (!diagnostics.notificationPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    UsageStatsEngine.openAppNotificationSettings(context)
                }
            }
        )

        Spacer(Modifier.height(12.dp))

        // 4. Manufacturer background recovery guidance
        Surface(
            color = BlockerPalette.SurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BlockerPalette.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = if (diagnostics.batteryOptimizationIgnored) {
                        Icons.Outlined.BatteryChargingFull
                    } else {
                        Icons.Outlined.BatteryAlert
                    },
                    contentDescription = "Manufacturer guidance",
                    tint = if (diagnostics.batteryOptimizationIgnored) BlockerPalette.StatusVerified else BlockerPalette.StatusCaution,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    BlockerOverline(
                        text = "Device Recovery Guidance",
                        color = BlockerPalette.TextMuted
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = UsageStatsEngine.oemBatteryRestrictionGuidance(),
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionCheckItem(
    title: String,
    detail: String,
    healthy: Boolean,
    criticalError: Boolean,
    statusLabel: String,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    val iconColor = when {
        healthy -> BlockerPalette.StatusVerified
        criticalError -> BlockerPalette.CrimsonAccent
        else -> BlockerPalette.StatusCaution
    }
    val iconVector = when {
        healthy -> Icons.Outlined.CheckCircle
        criticalError -> Icons.Outlined.ErrorOutline
        else -> Icons.Outlined.WarningAmber
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = statusLabel,
                    tint = iconColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = BlockerPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = statusLabel.uppercase(),
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = iconColor
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = BlockerPalette.TextSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        BlockerSecondaryButton(
            text = actionLabel,
            onClick = onAction,
            destructive = criticalError,
            modifier = Modifier.testTag(testTag)
        )
    }
}
