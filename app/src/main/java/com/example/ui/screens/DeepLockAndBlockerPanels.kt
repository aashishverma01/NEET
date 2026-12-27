package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.blocker.BlockerActivityCategory
import com.example.blocker.BlockerPolicyEvaluator
import com.example.data.AppBlockRule
import com.example.data.UiState
import com.example.device.UsageStatsEngine
import com.example.device.formatDurationShort
import com.example.device.formatMinutesShort
import com.example.ui.RegenerationViewModel
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.InstalledAppIcon
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.BlockerCard
import com.example.ui.theme.BlockerConfirmationDialog
import com.example.ui.theme.BlockerHairlineDivider
import com.example.ui.theme.BlockerOverline
import com.example.ui.theme.BlockerPalette
import com.example.ui.theme.BlockerPrimaryButton
import com.example.ui.theme.BlockerSecondaryButton
import com.example.ui.theme.BlockerSectionHeader
import com.example.ui.theme.BlockerTag
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.blockerSwitchColors
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Distinct, minimal black-and-dark-red Deep Lock interface.
 * Preserves native Android enforcement, honest platform boundaries, deliberate confirmation before activation,
 * read-only locked state while active, and truthful permission/service revocation warnings.
 */
@Composable
fun DeepLockPanel(viewModel: RegenerationViewModel) {
    val context = LocalContext.current
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    val deepLock by viewModel.deepLock.collectAsStateWithLifecycle()
    val remainingSec by viewModel.deepLockRemainingSec.collectAsStateWithLifecycle()
    val deviceUsage by viewModel.deviceUsage.collectAsStateWithLifecycle()
    val blockerDiagnostics by viewModel.blockerDiagnostics.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val globalStrictMode by viewModel.globalStrictMode.collectAsStateWithLifecycle()
    val busyAction by viewModel.blockerActionBusy.collectAsStateWithLifecycle()

    val defaultCooldown = (profileState as? UiState.Success)?.data?.defaultCooldownSeconds?.toInt() ?: 30
    val usageByPkg = remember(deviceUsage.todayAppStats) {
        deviceUsage.todayAppStats.associateBy { it.packageName }
    }
    val installedByPkg = remember(deviceUsage.installedApps) {
        deviceUsage.installedApps.associateBy { it.packageName }
    }

    val durationPresets = remember {
        listOf(30 to "30m", 60 to "1h", 120 to "2h", 240 to "4h", 480 to "8h", -1 to "Custom")
    }
    var selectedPreset by rememberSaveable { mutableIntStateOf(60) }
    var customHoursText by rememberSaveable { mutableStateOf("1") }
    var customMinutesText by rememberSaveable { mutableStateOf("30") }
    var searchQuery by remember { mutableStateOf("") }

    var strictMode by remember(globalStrictMode) { mutableStateOf(true) }
    var cooldownSec by remember(defaultCooldown, strictMode) {
        mutableFloatStateOf(
            BlockerPolicyEvaluator.effectiveCooldown(defaultCooldown, strictMode).toFloat()
        )
    }
    val selectedPackages = remember { mutableStateListOf<String>() }
    var showActivationConfirmDialog by remember { mutableStateOf(false) }
    var showOverrideDialog by remember { mutableStateOf(false) }
    var showA11yDisclosure by remember { mutableStateOf(false) }

    val effectiveDurationMinutes = if (selectedPreset == -1) {
        val h = customHoursText.toIntOrNull()?.coerceIn(0, 24) ?: 0
        val m = customMinutesText.toIntOrNull()?.coerceIn(0, 59) ?: 0
        (h * 60 + m).coerceIn(5, 1440)
    } else {
        selectedPreset
    }
    val effectiveStrict = strictMode || globalStrictMode
    val minCooldown = if (effectiveStrict) 45f else 10f
    val clampedCooldown = cooldownSec.coerceIn(minCooldown, 180f)

    val filteredInstalled = remember(deviceUsage.installedApps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) deviceUsage.installedApps
        else deviceUsage.installedApps.filter {
            it.appLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Truthful Permission / Native Service Alert (never hides revoked permissions)
        if (!blockerDiagnostics.accessibilityPermissionGranted || !blockerDiagnostics.nativeServiceConnected) {
            item(key = "dl_permission_alert") {
                val isPermissionMissing = !blockerDiagnostics.accessibilityPermissionGranted
                val warnTone = if (isPermissionMissing) BlockerPalette.StatusCaution else BlockerPalette.CrimsonAccent
                BlockerCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlighted = !isPermissionMissing,
                    borderColor = warnTone.copy(alpha = 0.65f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isPermissionMissing) Icons.Outlined.WarningAmber else Icons.Outlined.ErrorOutline,
                            contentDescription = "Enforcement warning",
                            tint = warnTone,
                            modifier = Modifier.size(18.dp)
                        )
                        BlockerTag(
                            label = if (isPermissionMissing) "Permission Revoked / Missing" else "Native Service Stopped",
                            accentColor = warnTone
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (deepLock.active) {
                            "Deep Lock is active, but native Android enforcement is currently paused."
                        } else if (isPermissionMissing) {
                            "Android Accessibility permission is required to enforce Deep Lock."
                        } else {
                            "Accessibility permission is ON, but Android disconnected the native service."
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = BlockerPalette.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = blockerDiagnostics.statusExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    BlockerPrimaryButton(
                        text = if (isPermissionMissing) "Enable Accessibility Service" else "Restore Accessibility Service",
                        onClick = { showA11yDisclosure = true },
                        crimson = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deeplock_enable_accessibility_button")
                    )
                }
            }
        }

        if (deepLock.active) {
            // ACTIVE DEEP LOCK EXPERIENCE
            item(key = "dl_active_hero") {
                val hrs = remainingSec / 3600
                val mins = (remainingSec % 3600) / 60
                val secs = remainingSec % 60
                val isStrictActive = deepLock.strictMode || globalStrictMode
                val enforcementLive = blockerDiagnostics.accessibilityPermissionGranted &&
                    blockerDiagnostics.nativeServiceConnected
                val totalSec = (deepLock.totalDurationMinutes.toLong() * 60L).coerceAtLeast(1L)
                val elapsedProgress = (1f - (remainingSec.toFloat() / totalSec.toFloat())).coerceIn(0f, 1f)

                BlockerCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlighted = true,
                    borderColor = BlockerPalette.CrimsonAccent.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BlockerTag(
                            label = when {
                                !blockerDiagnostics.accessibilityPermissionGranted -> "Deep Lock · Permission Missing"
                                !blockerDiagnostics.nativeServiceConnected -> "Deep Lock · Service Stopped"
                                isStrictActive -> "Deep Lock Active · Strict"
                                else -> "Deep Lock Active"
                            },
                            accentColor = if (enforcementLive) BlockerPalette.CrimsonAccent else BlockerPalette.StatusCaution,
                            showDot = enforcementLive
                        )
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Locked",
                            tint = BlockerPalette.CrimsonAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BlockerOverline(
                            text = "Remaining Lock Duration",
                            color = BlockerPalette.TextMuted
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs),
                            fontFamily = MonoFontFamily,
                            fontSize = 42.sp,
                            fontWeight = FontWeight.Bold,
                            color = BlockerPalette.TextPrimary,
                            modifier = Modifier.testTag("deeplock_remaining_countdown")
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { elapsedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                            color = BlockerPalette.CrimsonAccent,
                            trackColor = BlockerPalette.SurfaceTrack,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${deepLock.lockedPackages.size} locked app(s)",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = BlockerPalette.TextSecondary
                            )
                            Text(
                                text = "${deepLock.interruptions} launch attempts blocked",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = BlockerPalette.CrimsonAccent
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    BlockerHairlineDivider()
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "In-app app-list editing and casual cancellation are locked while Deep Lock is active. Enforcement persists across screen-off, app backgrounding, and normal process recreation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )

                    Spacer(Modifier.height(14.dp))

                    // Subtle, non-prominent deliberate override path
                    if (isStrictActive) {
                        TextButton(
                            onClick = {
                                viewModel.recordDeepLockOverrideAttempt()
                                showOverrideDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("deeplock_request_override_button")
                        ) {
                            Text(
                                text = "Emergency Recovery Only (${deepLock.cooldownSeconds}s friction)",
                                style = MaterialTheme.typography.labelMedium,
                                color = BlockerPalette.TextMuted
                            )
                        }
                    } else {
                        BlockerSecondaryButton(
                            text = "Request Friction Override (${deepLock.cooldownSeconds}s)",
                            onClick = {
                                viewModel.recordDeepLockOverrideAttempt()
                                showOverrideDialog = true
                            },
                            destructive = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("deeplock_request_override_button")
                        )
                    }
                }
            }

            // Read-only locked apps list during Deep Lock
            item(key = "dl_locked_apps_header") {
                BlockerSectionHeader(
                    title = "Locked Applications (${deepLock.lockedPackages.size})",
                    subtitle = "Protected read-only until Deep Lock expires"
                )
            }

            items(deepLock.lockedPackages.toList(), key = { "locked_$it" }) { pkg ->
                val info = installedByPkg[pkg]
                val label = info?.appLabel ?: pkg.substringAfterLast('.')
                BlockerCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InstalledAppIcon(packageName = pkg, appLabel = label, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall,
                                color = BlockerPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pkg,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = BlockerPalette.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BlockerTag(label = "Locked", accentColor = BlockerPalette.CrimsonAccent)
                    }
                }
            }
        } else {
            // BEFORE ACTIVATION — CONFIGURATION & BOUNDARY DISCLOSURE
            item(key = "dl_config_card") {
                BlockerCard(modifier = Modifier.fillMaxWidth()) {
                    BlockerOverline(text = "Deep Lock Configuration", color = BlockerPalette.CrimsonAccent)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Lock selected applications for a fixed countdown. Once started, casual in-app cancellation and editing are disabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Lock Duration",
                        style = MaterialTheme.typography.titleSmall,
                        color = BlockerPalette.TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(durationPresets) { (mins, label) ->
                            val chosen = selectedPreset == mins
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (chosen) BlockerPalette.CrimsonDark else BlockerPalette.SurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (chosen) BlockerPalette.CrimsonAccent else BlockerPalette.BorderSubtle
                                ),
                                modifier = Modifier
                                    .heightIn(min = 42.dp)
                                    .clickable { selectedPreset = mins }
                                    .testTag("deeplock_duration_$mins")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (chosen) BlockerPalette.TextPrimary else BlockerPalette.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (selectedPreset == -1) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customHoursText,
                                onValueChange = { customHoursText = it.filter { ch -> ch.isDigit() }.take(2) },
                                label = { Text("Hours (0–24)", color = BlockerPalette.TextSecondary) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = BlockerPalette.SurfaceElevated,
                                    unfocusedContainerColor = BlockerPalette.SurfaceElevated,
                                    focusedBorderColor = BlockerPalette.CrimsonDark,
                                    unfocusedBorderColor = BlockerPalette.BorderSubtle,
                                    focusedTextColor = BlockerPalette.TextPrimary,
                                    unfocusedTextColor = BlockerPalette.TextPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("deeplock_custom_hours")
                            )
                            OutlinedTextField(
                                value = customMinutesText,
                                onValueChange = { customMinutesText = it.filter { ch -> ch.isDigit() }.take(2) },
                                label = { Text("Minutes (0–59)", color = BlockerPalette.TextSecondary) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = BlockerPalette.SurfaceElevated,
                                    unfocusedContainerColor = BlockerPalette.SurfaceElevated,
                                    focusedBorderColor = BlockerPalette.CrimsonDark,
                                    unfocusedBorderColor = BlockerPalette.BorderSubtle,
                                    focusedTextColor = BlockerPalette.TextPrimary,
                                    unfocusedTextColor = BlockerPalette.TextPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("deeplock_custom_minutes")
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    BlockerHairlineDivider()
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Strict Deep Lock",
                                style = MaterialTheme.typography.titleSmall,
                                color = BlockerPalette.TextPrimary
                            )
                            Text(
                                text = "Requires acknowledgement + min 45s wait + commitment phrase for emergency recovery",
                                style = MaterialTheme.typography.bodySmall,
                                color = BlockerPalette.TextSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = effectiveStrict,
                            colors = blockerSwitchColors(),
                            onCheckedChange = {
                                strictMode = it
                                if (it && cooldownSec < 45f) cooldownSec = 45f
                            }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Override Cooldown: ${clampedCooldown.toInt()}s",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = BlockerPalette.TextSecondary
                    )
                    Slider(
                        value = clampedCooldown,
                        onValueChange = { cooldownSec = it },
                        valueRange = minCooldown..180f,
                        steps = if (effectiveStrict) 26 else 33,
                        colors = SliderDefaults.colors(
                            thumbColor = BlockerPalette.CrimsonAccent,
                            activeTrackColor = BlockerPalette.CrimsonDark,
                            inactiveTrackColor = BlockerPalette.SurfaceTrack
                        )
                    )

                    Spacer(Modifier.height(10.dp))

                    // Honest Android enforcement capabilities & boundaries
                    Surface(
                        color = BlockerPalette.SurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BlockerPalette.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = "Android enforcement boundaries",
                                    tint = BlockerPalette.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                BlockerOverline(
                                    text = "Device Enforcement Boundaries",
                                    color = BlockerPalette.TextSecondary
                                )
                            }
                            Text(
                                text = "• Enforced: Blocks selected apps on launch, Recents switch, and screen unlock; persists across screen-off and app backgrounding; locks in-app edits.",
                                style = MaterialTheme.typography.bodySmall,
                                color = BlockerPalette.TextSecondary
                            )
                            Text(
                                text = "• Not blocked on standard Android: Emergency calls, Phone/Settings, force-stop, uninstall, Safe Mode, or system-level Accessibility revocation (requires managed Device Owner privileges).",
                                style = MaterialTheme.typography.bodySmall,
                                color = BlockerPalette.TextMuted
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    BlockerPrimaryButton(
                        text = "Review & Activate Deep Lock (${selectedPackages.size} · ${formatMinutesShort(effectiveDurationMinutes.toLong())})",
                        onClick = { showActivationConfirmDialog = true },
                        enabled = selectedPackages.isNotEmpty() && busyAction != "deep_lock_activate",
                        loading = busyAction == "deep_lock_activate",
                        crimson = true,
                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deeplock_activate_button")
                    )
                }
            }

            // Selected Applications Preview & Picker Header
            item(key = "dl_select_apps_header") {
                BlockerSectionHeader(
                    title = "Select Applications",
                    subtitle = "${selectedPackages.size} selected of ${deviceUsage.installedApps.size} installed apps",
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    val distractors = deviceUsage.installedApps
                                        .filter { it.isCommonDistraction }
                                        .map { it.packageName }
                                    val targets = if (distractors.isNotEmpty()) distractors else deviceUsage.installedApps.take(5).map { it.packageName }
                                    selectedPackages.clear()
                                    selectedPackages.addAll(targets)
                                },
                                modifier = Modifier.testTag("deeplock_select_distractors_button")
                            ) {
                                Text("Distractions", color = BlockerPalette.CrimsonAccent, style = MaterialTheme.typography.labelMedium)
                            }
                            if (selectedPackages.isNotEmpty()) {
                                TextButton(onClick = { selectedPackages.clear() }) {
                                    Text("Clear", color = BlockerPalette.TextSecondary, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                )
            }

            // Search box for Deep Lock app selection
            item(key = "dl_app_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text("Search apps for Deep Lock", color = BlockerPalette.TextMuted, style = MaterialTheme.typography.bodySmall)
                    },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = BlockerPalette.TextSecondary, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = BlockerPalette.TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = BlockerPalette.SurfaceBase,
                        unfocusedContainerColor = BlockerPalette.SurfaceBase,
                        focusedBorderColor = BlockerPalette.CrimsonDark,
                        unfocusedBorderColor = BlockerPalette.BorderSubtle,
                        focusedTextColor = BlockerPalette.TextPrimary,
                        unfocusedTextColor = BlockerPalette.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filteredInstalled, key = { it.packageName }) { app ->
                val checked = app.packageName in selectedPackages
                val usage = usageByPkg[app.packageName]
                BlockerCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            triggerMilestoneHaptic(haptic, motion, strong = false)
                            if (checked) selectedPackages.remove(app.packageName) else selectedPackages.add(app.packageName)
                        },
                    highlighted = checked,
                    contentPadding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                if (it && app.packageName !in selectedPackages) selectedPackages.add(app.packageName)
                                else if (!it) selectedPackages.remove(app.packageName)
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = BlockerPalette.CrimsonDark,
                                checkmarkColor = BlockerPalette.TextPrimary,
                                uncheckedColor = BlockerPalette.TextMuted
                            )
                        )
                        Spacer(Modifier.width(6.dp))
                        InstalledAppIcon(
                            packageName = app.packageName,
                            appLabel = app.appLabel,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.appLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = BlockerPalette.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (usage != null && usage.totalTimeMs > 0L) {
                                    "${formatDurationShort(usage.totalTimeMs)} today"
                                } else {
                                    app.packageName
                                },
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = BlockerPalette.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (app.isCommonDistraction) {
                            Spacer(Modifier.width(6.dp))
                            BlockerTag(label = "Distraction", accentColor = BlockerPalette.StatusCaution)
                        }
                    }
                }
            }
        }
    }

    // Deliberate confirmation dialog BEFORE activating Deep Lock
    if (showActivationConfirmDialog) {
        var acknowledged by remember { mutableStateOf(false) }
        val previewNames = selectedPackages.take(4).map { installedByPkg[it]?.appLabel ?: it.substringAfterLast('.') }
        val moreCount = (selectedPackages.size - previewNames.size).coerceAtLeast(0)
        val previewLine = previewNames.joinToString(", ") + if (moreCount > 0) " +$moreCount more" else ""

        AlertDialog(
            onDismissRequest = { showActivationConfirmDialog = false },
            containerColor = BlockerPalette.SurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            title = {
                Text(
                    text = "Confirm Deep Lock Activation",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = BlockerPalette.TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "You are about to lock ${selectedPackages.size} application(s) for ${formatMinutesShort(effectiveDurationMinutes.toLong())}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextPrimary
                    )
                    Surface(
                        color = BlockerPalette.SurfaceBase,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BlockerPalette.BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Apps: $previewLine", style = MaterialTheme.typography.bodySmall, color = BlockerPalette.TextSecondary)
                            Text(
                                text = "Mode: ${if (effectiveStrict) "Strict Deep Lock" else "Standard Deep Lock"} · ${clampedCooldown.toInt()}s recovery friction",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = BlockerPalette.CrimsonAccent
                            )
                        }
                    }
                    if (!blockerDiagnostics.accessibilityPermissionGranted || !blockerDiagnostics.nativeServiceConnected) {
                        Text(
                            text = "Warning: Accessibility service is currently unavailable. Deep Lock timer will start, but apps will not be intercepted until Accessibility is enabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BlockerPalette.StatusCaution
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { acknowledged = !acknowledged }
                    ) {
                        Checkbox(
                            checked = acknowledged,
                            onCheckedChange = { acknowledged = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = BlockerPalette.CrimsonDark,
                                checkmarkColor = BlockerPalette.TextPrimary,
                                uncheckedColor = BlockerPalette.TextMuted
                            ),
                            modifier = Modifier.testTag("deeplock_confirm_checkbox")
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "I understand selected apps cannot be casually edited or cancelled until the timer ends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BlockerPalette.TextSecondary
                        )
                    }
                }
            },
            confirmButton = {
                BlockerPrimaryButton(
                    text = "Activate Deep Lock",
                    enabled = acknowledged && busyAction != "deep_lock_activate",
                    crimson = true,
                    onClick = {
                        showActivationConfirmDialog = false
                        triggerMilestoneHaptic(haptic, motion, strong = true)
                        viewModel.activateDeepLock(
                            durationMinutes = effectiveDurationMinutes,
                            packages = selectedPackages.toSet(),
                            strictMode = effectiveStrict,
                            cooldownSeconds = clampedCooldown.toInt()
                        )
                    },
                    modifier = Modifier.testTag("deeplock_confirm_activate_button")
                )
            },
            dismissButton = {
                TextButton(onClick = { showActivationConfirmDialog = false }) {
                    Text("Cancel", color = BlockerPalette.TextSecondary)
                }
            }
        )
    }

    if (showOverrideDialog) {
        DeliberateFrictionOverrideDialog(
            cooldownSeconds = BlockerPolicyEvaluator.effectiveCooldown(
                deepLock.cooldownSeconds,
                deepLock.strictMode || globalStrictMode
            ),
            strictMode = deepLock.strictMode || globalStrictMode,
            onDismiss = { showOverrideDialog = false },
            onConfirmOverride = { reason ->
                showOverrideDialog = false
                viewModel.overrideDeepLockWithFriction(reason)
            }
        )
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
internal fun DeliberateFrictionOverrideDialog(
    cooldownSeconds: Int,
    strictMode: Boolean,
    onDismiss: () -> Unit,
    onConfirmOverride: (String) -> Unit
) {
    val phrase = stringResource(R.string.override_phrase)
    var strictConfirmed by remember { mutableStateOf(!strictMode) }
    var remaining by remember { mutableIntStateOf(cooldownSeconds.coerceIn(5, 300)) }
    var typedPhrase by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    LaunchedEffect(strictConfirmed, remaining) {
        if (strictConfirmed && remaining > 0) {
            delay(1000L)
            remaining -= 1
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BlockerPalette.SurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        title = {
            Text(
                text = if (strictMode) "Strict Mode Emergency Recovery" else "Deliberate Friction Override",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = BlockerPalette.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (strictMode && !strictConfirmed) {
                    Text(
                        text = "Strict Mode is active. Emergency calling, dialer, and essential system functions remain accessible without overriding. Confirm below only for a genuine need.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { strictConfirmed = true }
                    ) {
                        Checkbox(
                            checked = strictConfirmed,
                            onCheckedChange = { strictConfirmed = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = BlockerPalette.CrimsonDark,
                                checkmarkColor = BlockerPalette.TextPrimary,
                                uncheckedColor = BlockerPalette.TextMuted
                            ),
                            modifier = Modifier.testTag("deeplock_strict_confirm_checkbox")
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "I acknowledge breaking Strict Mode is permanently logged.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BlockerPalette.TextPrimary
                        )
                    }
                } else {
                    Text(
                        text = if (remaining > 0) {
                            "Cooldown active: wait ${remaining}s before overriding. Every recovery action is logged."
                        } else {
                            "Cooldown complete. Enter the commitment phrase and your reason."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )
                    Text(
                        text = phrase,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelLarge,
                        color = BlockerPalette.CrimsonAccent
                    )
                    OutlinedTextField(
                        value = typedPhrase,
                        onValueChange = { typedPhrase = it },
                        label = { Text("Commitment phrase", color = BlockerPalette.TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BlockerPalette.SurfaceBase,
                            unfocusedContainerColor = BlockerPalette.SurfaceBase,
                            focusedBorderColor = BlockerPalette.CrimsonDark,
                            unfocusedBorderColor = BlockerPalette.BorderSubtle,
                            focusedTextColor = BlockerPalette.TextPrimary,
                            unfocusedTextColor = BlockerPalette.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (logged)", color = BlockerPalette.TextSecondary) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = BlockerPalette.SurfaceBase,
                            unfocusedContainerColor = BlockerPalette.SurfaceBase,
                            focusedBorderColor = BlockerPalette.CrimsonDark,
                            unfocusedBorderColor = BlockerPalette.BorderSubtle,
                            focusedTextColor = BlockerPalette.TextPrimary,
                            unfocusedTextColor = BlockerPalette.TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val minReasonLen = if (strictMode) 5 else 3
            val valid = strictConfirmed &&
                remaining == 0 &&
                typedPhrase.trim().equals(phrase, ignoreCase = true) &&
                reason.trim().length >= minReasonLen
            BlockerPrimaryButton(
                text = when {
                    !strictConfirmed -> "Confirm Above"
                    remaining > 0 -> "Wait ${remaining}s"
                    else -> "Confirm Recovery"
                },
                onClick = { onConfirmOverride(reason.trim()) },
                enabled = valid,
                crimson = true,
                modifier = Modifier.testTag("deeplock_confirm_override_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Stay Protected", color = BlockerPalette.TextSecondary)
            }
        }
    )
}

/**
 * Dedicated Block section housing all 6 structured modules:
 * A. Protection Overview
 * B. Protected Applications
 * C. Protection Modes
 * D. Schedules and Limits
 * E. Activity and History
 * F. Permissions and Diagnostics
 */
@Composable
fun AppBlockerPanel(
    viewModel: RegenerationViewModel,
    onOpenDeepLock: () -> Unit = {}
) {
    val context = LocalContext.current
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    val rules by viewModel.effectiveAppRules.collectAsStateWithLifecycle()
    val deviceUsage by viewModel.deviceUsage.collectAsStateWithLifecycle()
    val blockerDiagnostics by viewModel.blockerDiagnostics.collectAsStateWithLifecycle()
    val blockingAnalytics by viewModel.blockingAnalytics.collectAsStateWithLifecycle()
    val activityHistory by viewModel.blockerActivityHistory.collectAsStateWithLifecycle()
    val globalStrictMode by viewModel.globalStrictMode.collectAsStateWithLifecycle()
    val deepLock by viewModel.deepLock.collectAsStateWithLifecycle()
    val deepLockRemainingSec by viewModel.deepLockRemainingSec.collectAsStateWithLifecycle()
    val focusTimer by viewModel.focusTimer.collectAsStateWithLifecycle()
    val busyAction by viewModel.blockerActionBusy.collectAsStateWithLifecycle()

    val rulesByPkg = remember(rules) { rules.associateBy { it.packageName } }
    val usageByPkg = remember(deviceUsage.todayAppStats) {
        deviceUsage.todayAppStats.associateBy { it.packageName }
    }

    var activeSection by rememberSaveable { mutableStateOf(BlockMenuSection.OVERVIEW) }
    var searchQuery by remember { mutableStateOf("") }
    var activeAppFilter by remember { mutableStateOf(BlockerAppFilter.ALL) }
    var activeHistoryCategory by remember { mutableStateOf(BlockerActivityCategory.ALL) }

    var editingRule by remember { mutableStateOf<AppBlockRule?>(null) }
    var showA11yDisclosure by remember { mutableStateOf(false) }
    var showSelectAllConfirm by remember { mutableStateOf(false) }
    var showClearSelectionConfirm by remember { mutableStateOf(false) }
    var showEnableStrictConfirm by remember { mutableStateOf(false) }
    var showStrictDisableRecoveryDialog by remember { mutableStateOf(false) }
    var pendingProtectedRuleChange by remember { mutableStateOf<AppBlockRule?>(null) }
    var showCreateScheduleDialog by remember { mutableStateOf(false) }
    var showCreateTimedBlockDialog by remember { mutableStateOf(false) }

    val nowMs = System.currentTimeMillis()
    val selectedAppsCount = remember(deviceUsage.installedApps, rulesByPkg, deepLock, blockerDiagnostics) {
        deviceUsage.installedApps.count { app ->
            val r = rulesByPkg[app.packageName]
            r?.blocked == true || (deepLock.active && app.packageName in deepLock.lockedPackages)
        }
    }

    val filteredApps = remember(
        deviceUsage.installedApps,
        searchQuery,
        activeAppFilter,
        rulesByPkg,
        deepLock,
        blockerDiagnostics
    ) {
        val q = searchQuery.trim().lowercase()
        deviceUsage.installedApps.filter { app ->
            val rule = rulesByPkg[app.packageName]
            val isTempBlocked = (rule?.tempBlockUntilMillis ?: 0L) > nowMs
            val inDeepLock = deepLock.active && app.packageName in deepLock.lockedPackages
            val matchesSearch = q.isEmpty() ||
                app.appLabel.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            val matchesFilter = when (activeAppFilter) {
                BlockerAppFilter.ALL -> true
                BlockerAppFilter.SELECTED -> rule?.blocked == true || isTempBlocked || inDeepLock
                BlockerAppFilter.DISTRACTIONS -> app.isCommonDistraction
                BlockerAppFilter.STUDY -> rule?.studySessionBlock == true
                BlockerAppFilter.RULES -> rule?.scheduleEnabled == true || (rule?.dailyLimitMinutes ?: 0L) > 0L
            }
            matchesSearch && matchesFilter
        }
    }

    val hasPermissionIssue = !blockerDiagnostics.accessibilityPermissionGranted ||
        !blockerDiagnostics.nativeServiceConnected

    Column(modifier = Modifier.fillMaxSize()) {
        BlockSectionSwitcherBar(
            selected = activeSection,
            onSelect = { section ->
                if (activeSection != section) {
                    triggerMilestoneHaptic(haptic, motion, strong = false)
                    activeSection = section
                }
            },
            hasPermissionIssue = hasPermissionIssue,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeSection) {
                BlockMenuSection.OVERVIEW -> protectionOverviewItems(
                    diagnostics = blockerDiagnostics,
                    analytics = blockingAnalytics,
                    deepLock = deepLock,
                    deepLockRemainingSec = deepLockRemainingSec,
                    isVerifyingStatus = busyAction == "verify_status",
                    onOpenAccessibilityDisclosure = { showA11yDisclosure = true },
                    onRefreshStatus = { viewModel.refreshBlockerPermissionsNow(context, announceResult = true) },
                    onNavigateSection = { activeSection = it },
                    onOpenDeepLock = onOpenDeepLock
                )

                BlockMenuSection.APPS -> protectedApplicationsItems(
                    filteredApps = filteredApps,
                    totalInstalledCount = deviceUsage.installedApps.size,
                    selectedCount = selectedAppsCount,
                    rulesByPkg = rulesByPkg,
                    usageByPkg = usageByPkg,
                    hasUsagePermission = deviceUsage.hasPermission,
                    deepLock = deepLock,
                    searchQuery = searchQuery,
                    activeFilter = activeAppFilter,
                    busyAction = busyAction,
                    nowMs = nowMs,
                    onSearchChange = { searchQuery = it },
                    onFilterChange = { activeAppFilter = it },
                    onRequestSelectAllVisible = { showSelectAllConfirm = true },
                    onRequestClearVisible = { showClearSelectionConfirm = true },
                    onToggleAppBlock = { app, rule, shouldBlock ->
                        triggerMilestoneHaptic(haptic, motion, strong = shouldBlock)
                        val inDeepLock = deepLock.active && app.packageName in deepLock.lockedPackages
                        val next = (rule ?: AppBlockRule(
                            packageName = app.packageName,
                            appLabel = app.appLabel
                        )).copy(appLabel = app.appLabel, blocked = shouldBlock)
                        if (!shouldBlock && inDeepLock) {
                            viewModel.saveAppRule(next)
                        } else if (!shouldBlock && viewModel.isRuleModificationProtected(app.packageName)) {
                            viewModel.recordDeepLockOverrideAttempt()
                            pendingProtectedRuleChange = next
                        } else {
                            viewModel.saveAppRule(next)
                        }
                    },
                    onOpenRuleEditor = { app, rule ->
                        editingRule = rule ?: AppBlockRule(
                            packageName = app.packageName,
                            appLabel = app.appLabel,
                            studySessionBlock = app.isCommonDistraction
                        )
                    }
                )

                BlockMenuSection.MODES -> protectionModesItems(
                    diagnostics = blockerDiagnostics,
                    globalStrictMode = globalStrictMode,
                    deepLock = deepLock,
                    deepLockRemainingSec = deepLockRemainingSec,
                    busyAction = busyAction,
                    onOpenAppsSection = { activeSection = BlockMenuSection.APPS },
                    onRequestEnableStrictMode = { showEnableStrictConfirm = true },
                    onRequestDisableStrictMode = {
                        if (viewModel.isGlobalStrictDisableProtected()) {
                            viewModel.recordDeepLockOverrideAttempt()
                            showStrictDisableRecoveryDialog = true
                        } else {
                            viewModel.setGlobalStrictMode(false)
                        }
                    },
                    onOpenDeepLock = onOpenDeepLock
                )

                BlockMenuSection.SCHEDULES -> schedulesAndLimitsItems(
                    rules = rules,
                    installedApps = deviceUsage.installedApps,
                    usageByPkg = usageByPkg,
                    focusSessionActive = focusTimer.running && !focusTimer.paused && !focusTimer.onBreak && focusTimer.blockAppsDuringSession,
                    nowMs = nowMs,
                    onOpenScheduleCreator = { showCreateScheduleDialog = true },
                    onOpenTempBlockCreator = { showCreateTimedBlockDialog = true },
                    onEditRule = { editingRule = it },
                    onToggleSchedule = { rule, enabled ->
                        val updated = rule.copy(scheduleEnabled = enabled)
                        if (!enabled && viewModel.isRuleModificationProtected(rule.packageName)) {
                            viewModel.recordDeepLockOverrideAttempt()
                            pendingProtectedRuleChange = updated
                        } else {
                            viewModel.saveAppRule(updated)
                        }
                    },
                    onOpenAppsSection = { activeSection = BlockMenuSection.APPS }
                )

                BlockMenuSection.ACTIVITY -> activityAndHistoryItems(
                    allEntries = activityHistory,
                    selectedCategory = activeHistoryCategory,
                    onSelectCategory = { activeHistoryCategory = it }
                )

                BlockMenuSection.DIAGNOSTICS -> permissionsAndDiagnosticsItems(
                    diagnostics = blockerDiagnostics,
                    isVerifying = busyAction == "verify_status",
                    onOpenAccessibilityDisclosure = { showA11yDisclosure = true },
                    onVerifyNow = { viewModel.refreshBlockerPermissionsNow(context, announceResult = true) }
                )
            }
        }
    }

    // --- Confirmation, Recovery & Rule Editor Dialogs ---

    if (showSelectAllConfirm) {
        val targets = filteredApps.map { it.packageName to it.appLabel }
        BlockerConfirmationDialog(
            title = "Block All Shown Applications?",
            body = "This will enable always-on blocking for ${targets.size} shown application(s). Essential Android system apps and emergency calling remain accessible.",
            confirmLabel = "Block ${targets.size} Apps",
            destructive = true,
            confirmTestTag = "confirm_select_all_ok",
            onDismiss = { showSelectAllConfirm = false },
            onConfirm = {
                showSelectAllConfirm = false
                viewModel.bulkToggleBlock(targets, block = true)
            }
        )
    }

    if (showClearSelectionConfirm) {
        val currentlyBlocked = deviceUsage.installedApps
            .filter { rulesByPkg[it.packageName]?.blocked == true }
            .map { it.packageName to it.appLabel }
        BlockerConfirmationDialog(
            title = "Clear Selected Applications?",
            body = "This will disable always-on blocking on ${currentlyBlocked.size} application(s). Any apps protected by Strict Mode or an active Deep Lock will remain locked.",
            confirmLabel = "Clear Selection",
            destructive = true,
            confirmTestTag = "confirm_clear_selection_ok",
            onDismiss = { showClearSelectionConfirm = false },
            onConfirm = {
                showClearSelectionConfirm = false
                viewModel.bulkToggleBlock(currentlyBlocked, block = false)
            }
        )
    }

    if (showEnableStrictConfirm) {
        BlockerConfirmationDialog(
            title = "Enable Strict Mode?",
            body = "Strict Mode protects all active blocking rules against ordinary single-tap disabling or deletion. Turning Strict Mode off while blocks are active requires a 45-second cooldown, commitment phrase, and logged reason.",
            confirmLabel = "Enable Strict Mode",
            destructive = true,
            confirmTestTag = "confirm_enable_strict_ok",
            onDismiss = { showEnableStrictConfirm = false },
            onConfirm = {
                showEnableStrictConfirm = false
                triggerMilestoneHaptic(haptic, motion, strong = true)
                viewModel.setGlobalStrictMode(true)
            }
        )
    }

    editingRule?.let { currentRule ->
        val isProtected = viewModel.isRuleModificationProtected(currentRule.packageName)
        AppRuleEditorDialog(
            initialRule = currentRule,
            isProtectedByStrictOrDeepLock = isProtected,
            onDismiss = { editingRule = null },
            onSave = { updated ->
                editingRule = null
                val weakening = (currentRule.blocked && !updated.blocked) ||
                    (currentRule.strictMode && !updated.strictMode) ||
                    (currentRule.scheduleEnabled && !updated.scheduleEnabled) ||
                    (currentRule.dailyLimitMinutes > 0L && updated.dailyLimitMinutes == 0L)
                val inDeepLockNow = deepLock.active && currentRule.packageName in deepLock.lockedPackages
                if (weakening && !inDeepLockNow && isProtected) {
                    viewModel.recordDeepLockOverrideAttempt()
                    pendingProtectedRuleChange = updated
                } else {
                    viewModel.saveAppRule(updated)
                }
            },
            onTempBlock = { minutes ->
                editingRule = null
                viewModel.setTemporaryBlock(currentRule.packageName, currentRule.appLabel, minutes)
            }
        )
    }

    if (showStrictDisableRecoveryDialog) {
        DeliberateFrictionOverrideDialog(
            cooldownSeconds = BlockerPolicyEvaluator.STRICT_MIN_COOLDOWN_SECONDS,
            strictMode = true,
            onDismiss = { showStrictDisableRecoveryDialog = false },
            onConfirmOverride = { reason ->
                showStrictDisableRecoveryDialog = false
                viewModel.setGlobalStrictMode(enabled = false, verifiedRecoveryReason = reason)
            }
        )
    }

    pendingProtectedRuleChange?.let { targetRule ->
        val cooldown = BlockerPolicyEvaluator.effectiveCooldown(
            targetRule.cooldownSeconds.toInt(),
            strictMode = true
        )
        DeliberateFrictionOverrideDialog(
            cooldownSeconds = cooldown,
            strictMode = true,
            onDismiss = { pendingProtectedRuleChange = null },
            onConfirmOverride = { reason ->
                val toApply = targetRule
                pendingProtectedRuleChange = null
                viewModel.saveAppRule(toApply, verifiedRecoveryReason = reason)
            }
        )
    }

    if (showCreateScheduleDialog) {
        CreateScheduleDialog(
            installedApps = deviceUsage.installedApps,
            onDismiss = { showCreateScheduleDialog = false },
            onSaveSchedule = { pairs, startMin, endMin, daysCsv ->
                showCreateScheduleDialog = false
                viewModel.bulkApplySchedule(pairs, startMin, endMin, daysCsv)
            }
        )
    }

    if (showCreateTimedBlockDialog) {
        CreateTimedBlockDialog(
            installedApps = deviceUsage.installedApps,
            onDismiss = { showCreateTimedBlockDialog = false },
            onStartTimedBlock = { pairs, mins ->
                showCreateTimedBlockDialog = false
                viewModel.bulkSetTemporaryBlock(pairs, mins)
            }
        )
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
