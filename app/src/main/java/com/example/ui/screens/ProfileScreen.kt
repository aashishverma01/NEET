package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.UiState
import com.example.device.UsageStatsEngine
import com.example.ui.RegenerationViewModel
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.DeviceConnectionDashboardCard
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.MidnightBackdrop
import com.example.ui.components.PrecisionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.AppEditionTheme
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.editionSpecFor

@Composable
fun ProfileScreen(
    viewModel: RegenerationViewModel,
    darkModeEnabled: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    reduceMotionEnabled: Boolean = false,
    onToggleReduceMotion: (Boolean) -> Unit = {},
    selectedEdition: AppEditionTheme = AppEditionTheme.REGENERATION_CORE,
    onSelectEdition: (AppEditionTheme) -> Unit = {},
    onRegenerateLivingNetwork: () -> Unit = {},
    onSignOutClicked: () -> Unit
) {
    val context = LocalContext.current
    val motion = LocalMotionSettings.current
    val edition = LocalEditionTheme.current
    val haptic = LocalHapticFeedback.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.deviceConnectionStatus.collectAsStateWithLifecycle()
    val syncBusy by viewModel.telemetrySyncBusy.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: viewModel.userDisplayName) }
    var screenLimit by remember(profile?.dailyScreenLimitMinutes) {
        mutableFloatStateOf((profile?.dailyScreenLimitMinutes ?: 120L).toFloat())
    }
    var focusTarget by remember(profile?.dailyFocusTargetMinutes) {
        mutableFloatStateOf((profile?.dailyFocusTargetMinutes ?: 240L).toFloat())
    }
    var neetTarget by remember(profile?.neetTargetScore) {
        mutableFloatStateOf((profile?.neetTargetScore ?: 680L).toFloat())
    }
    var neetDate by remember(profile?.neetExamDateIso) {
        mutableStateOf(profile?.neetExamDateIso ?: "2027-05-03")
    }
    var defaultCooldown by remember(profile?.defaultCooldownSeconds) {
        mutableFloatStateOf((profile?.defaultCooldownSeconds ?: 30L).toFloat())
    }

    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }
    var showA11yDisclosure by remember { mutableStateOf(false) }

    MidnightBackdrop(glowColor = edition.secondaryAccent) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "PROFILE & SYSTEM",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Account Card
            item {
                PrecisionCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = edition.secondaryAccent.copy(alpha = 0.42f),
                    accentGlow = edition.secondaryAccent
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Filled.AccountCircle,
                                contentDescription = "Account",
                                tint = edition.secondaryAccent,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = profile?.displayName ?: viewModel.userDisplayName.ifBlank { "Scholar" },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = viewModel.userEmail.ifBlank { "Google Account Connected" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        DataProvenanceBadge(label = "SYNCED", accentColor = edition.primaryAccent)
                    }
                }
            }

        // Device Connection Dashboard & System Permissions
        item {
            SectionHeader(
                title = "Device Connection & System",
                subtitle = "Native Android telemetry permissions, offline Room cache & 30m cloud sync"
            )
            Spacer(Modifier.height(10.dp))
            DeviceConnectionDashboardCard(
                status = connectionStatus,
                syncBusy = syncBusy,
                onOpenUsageAccess = { UsageStatsEngine.openUsageAccessSettings(context) },
                onOpenNotificationAccess = { UsageStatsEngine.openNotificationListenerSettings(context) },
                onOpenAccessibilityAccess = { showA11yDisclosure = true },
                onSyncNow = { viewModel.syncDeviceTelemetryNow(context) },
                tagPrefix = "profile"
            )
            Spacer(Modifier.height(10.dp))
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                PermissionRow(
                    icon = Icons.Filled.Notifications,
                    title = "Session Countdown Alerts",
                    subtitle = if (notificationsGranted) "Focus & Deep Lock alerts enabled" else "Optional countdown alerts",
                    granted = notificationsGranted,
                    actionLabel = if (notificationsGranted) "Enabled" else "Allow",
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsGranted) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    testTag = "profile_notifications_button"
                )
            }
        }

        // Personal Discipline & NEET Goals
        item {
            SectionHeader(
                title = "Discipline & NEET Targets",
                subtitle = "Persisted to your private Firestore profile"
            )
            Spacer(Modifier.height(10.dp))
            PrecisionCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = edition.secondaryAccent.copy(alpha = 0.36f),
                accentGlow = edition.secondaryAccent
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Daily Screen-Time Limit: ${screenLimit.toInt()} min",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(value = screenLimit, onValueChange = { screenLimit = it }, valueRange = 30f..480f, steps = 29)

                Text(
                    "Daily Focus Target: ${focusTarget.toInt()} min",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(value = focusTarget, onValueChange = { focusTarget = it }, valueRange = 30f..600f, steps = 37)

                Text(
                    "NEET Target Score: ${neetTarget.toInt()} / 720",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(value = neetTarget, onValueChange = { neetTarget = it }, valueRange = 450f..720f, steps = 26)

                OutlinedTextField(
                    value = neetDate,
                    onValueChange = { neetDate = it },
                    label = { Text("Target NEET Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                Text(
                    "Default Override Cooldown: ${defaultCooldown.toInt()} seconds",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.bodySmall
                )
                Slider(value = defaultCooldown, onValueChange = { defaultCooldown = it }, valueRange = 10f..180f, steps = 16)

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.saveProfileTargets(
                            displayName = displayName,
                            dailyScreenLimitMinutes = screenLimit.toLong(),
                            dailyFocusTargetMinutes = focusTarget.toLong(),
                            neetTargetScore = neetTarget.toLong(),
                            neetExamDateIso = neetDate,
                            defaultCooldownSeconds = defaultCooldown.toLong()
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_save_targets_button")
                ) {
                    Text("Save Discipline Targets")
                }
            }
        }

        // Edition Themes (Premium Vault)
        item {
            SectionHeader(
                title = stringResource(R.string.edition_themes_title),
                subtitle = stringResource(R.string.edition_themes_subtitle),
                trailing = {
                    DataProvenanceBadge(
                        label = selectedEdition.badgeLabel,
                        accentColor = edition.tertiaryAccent
                    )
                }
            )
            Spacer(Modifier.height(10.dp))
            PrecisionCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = edition.primaryAccent.copy(alpha = 0.42f),
                accentGlow = edition.primaryAccent
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppEditionTheme.entries.forEach { option ->
                        val spec = editionSpecFor(option)
                        val isSelected = option == selectedEdition
                        Surface(
                            onClick = {
                                if (!isSelected) {
                                    triggerMilestoneHaptic(haptic, motion, strong = true)
                                    onSelectEdition(option)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .testTag("profile_edition_${option.id}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                spec.primaryAccent.copy(alpha = 0.14f)
                            } else {
                                spec.cardElevatedTop.copy(alpha = 0.72f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.4.dp else 1.dp,
                                color = if (isSelected) spec.primaryAccent else spec.cardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    // Armored Edition Color Swatch Emblem
                                    Surface(
                                        modifier = Modifier.size(40.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        color = spec.cardBottom,
                                        border = BorderStroke(
                                            width = 1.2.dp,
                                            color = spec.tertiaryAccent.copy(alpha = 0.85f)
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(spec.primaryAccent)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(spec.secondaryAccent)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = option.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (isSelected) spec.primaryAccent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (option.isPremium) {
                                                Surface(
                                                    color = spec.tertiaryAccent.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(5.dp),
                                                    border = BorderStroke(1.dp, spec.tertiaryAccent.copy(alpha = 0.45f))
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.AutoAwesome,
                                                            contentDescription = stringResource(R.string.edition_premium_badge),
                                                            tint = spec.tertiaryAccent,
                                                            modifier = Modifier.size(10.dp)
                                                        )
                                                        Text(
                                                            text = stringResource(R.string.edition_premium_badge),
                                                            fontFamily = MonoFontFamily,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = spec.tertiaryAccent
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = option.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                if (isSelected) {
                                    Surface(
                                        color = spec.primaryAccent.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, spec.primaryAccent.copy(alpha = 0.55f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = stringResource(R.string.edition_active_badge),
                                                tint = spec.primaryAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.edition_active_badge),
                                                fontFamily = MonoFontFamily,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = spec.primaryAccent
                                            )
                                        }
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Palette,
                                        contentDescription = option.displayName,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Theme & Motion Preferences
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.DarkMode, contentDescription = "Dark Mode", tint = edition.secondaryAccent)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Dark Mode (Recommended)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Pitch-black interface with translucent cards built for late-night study",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = darkModeEnabled,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("profile_dark_mode_switch")
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Animation, contentDescription = "Reduce Motion", tint = edition.primaryAccent)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Reduce Motion", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Switch animations and heartbeat pulse to static visuals (also honors Android system setting)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = reduceMotionEnabled,
                        onCheckedChange = onToggleReduceMotion,
                        modifier = Modifier.testTag("profile_reduce_motion_switch")
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Filled.Favorite,
                            contentDescription = stringResource(R.string.regenerate_living_network_title),
                            tint = DangerRed
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                stringResource(R.string.regenerate_living_network_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                stringResource(R.string.regenerate_living_network_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            triggerMilestoneHaptic(haptic, motion, strong = false)
                            onRegenerateLivingNetwork()
                        },
                        modifier = Modifier.testTag("profile_regenerate_network_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.regenerate_living_network_action),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.regenerate_living_network_action))
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOutClicked,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
            Spacer(Modifier.height(16.dp))
        }
        }
    }

    if (showA11yDisclosure) {
        AccessibilityDisclosureDialog(
            onDismiss = { showA11yDisclosure = false },
            onContinueToSettings = {
                showA11yDisclosure = false
                UsageStatsEngine.openAccessibilitySettings(context)
            }
        )
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = onAction,
            modifier = Modifier.testTag(testTag)
        ) {
            Text(actionLabel)
        }
    }
}
