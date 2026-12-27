package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.analytics.AnalyticsDateRange
import com.example.analytics.AnalyticsHubTab
import com.example.data.AppBlockRule
import com.example.data.UiState
import com.example.device.UsageStatsEngine
import com.example.ui.RegenerationViewModel
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.DeviceConnectionDashboardCard
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.MidnightBackdrop
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.LocalEditionTheme

@Composable
fun AnalyticsScreen(
    viewModel: RegenerationViewModel,
    selectedTab: AnalyticsHubTab = AnalyticsHubTab.SCREEN_TIME,
    onSelectTab: (AnalyticsHubTab) -> Unit = {}
) {
    val context = LocalContext.current
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    val analytics by viewModel.advancedAnalytics.collectAsStateWithLifecycle()
    val dateRange by viewModel.analyticsDateRange.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.deviceConnectionStatus.collectAsStateWithLifecycle()
    val telemetryOverview by viewModel.deviceTelemetryOverview.collectAsStateWithLifecycle()
    val syncBusy by viewModel.telemetrySyncBusy.collectAsStateWithLifecycle()
    val notifAccessEnabled by viewModel.notificationAccessEnabled.collectAsStateWithLifecycle()
    val manualState by viewModel.manualUsageState.collectAsStateWithLifecycle()
    val rules by viewModel.effectiveAppRules.collectAsStateWithLifecycle()
    val blockingAnalytics by viewModel.blockingAnalytics.collectAsStateWithLifecycle()
    val globalStrictMode by viewModel.globalStrictMode.collectAsStateWithLifecycle()

    val manualLogs = (manualState as? UiState.Success)?.data.orEmpty()
    val rulesByPkg = remember(rules) { rules.associateBy { it.packageName } }

    var activeTab by rememberSaveable { mutableStateOf(selectedTab) }
    androidx.compose.runtime.LaunchedEffect(selectedTab) {
        activeTab = selectedTab
    }
    var devicePanelExpanded by rememberSaveable { mutableStateOf(!connectionStatus.hasUsageAccess) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showA11yDisclosure by remember { mutableStateOf(false) }

    val edition = LocalEditionTheme.current
    val cautionAccent = edition.bevelHighlightColor ?: edition.tertiaryAccent

    MidnightBackdrop(glowColor = edition.primaryAccent) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed Executive Top Hub Controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PERFORMANCE ANALYTICS",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Strictly real device telemetry & logged study records",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            triggerMilestoneHaptic(haptic, motion, strong = false)
                            viewModel.refreshDeviceTelemetry(context)
                        },
                        modifier = Modifier.testTag("analytics_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh analytics", tint = edition.secondaryAccent)
                    }
                }

                // Compact Device Connection Drawer Toggle
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { devicePanelExpanded = !devicePanelExpanded }
                        .testTag("analytics_device_status_toggle"),
                    color = edition.cardTop.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        (if (connectionStatus.hasUsageAccess) edition.primaryAccent else cautionAccent).copy(alpha = 0.45f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DataProvenanceBadge(
                                label = if (connectionStatus.isFullTracking) "TRACKING FULL"
                                else if (connectionStatus.hasUsageAccess) "PARTIAL SYNC"
                                else "SETUP NEEDED",
                                accentColor = if (connectionStatus.hasUsageAccess) edition.primaryAccent else cautionAccent,
                                pulseLive = connectionStatus.isFullTracking
                            )
                            Text(
                                text = connectionStatus.trackingStatusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = if (devicePanelExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle device connection panel",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Full-width 4-Option Date Range Filter: Today | 7D | 30D | All
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AnalyticsDateRange.entries.forEachIndexed { idx, tf ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = AnalyticsDateRange.entries.size),
                            onClick = {
                                if (dateRange != tf) {
                                    triggerMilestoneHaptic(haptic, motion, strong = false)
                                }
                                viewModel.setAnalyticsDateRange(tf)
                            },
                            selected = dateRange == tf,
                            icon = {},
                            modifier = Modifier.testTag("analytics_range_${tf.name}")
                        ) {
                            Text(tf.shortLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = devicePanelExpanded,
                    enter = if (motion.reduceMotion) fadeIn(tween(0)) else fadeIn(tween(220)) + expandVertically(tween(220)),
                    exit = if (motion.reduceMotion) fadeOut(tween(0)) else fadeOut(tween(160)) + shrinkVertically(tween(160))
                ) {
                    DeviceConnectionDashboardCard(
                        status = connectionStatus,
                        syncBusy = syncBusy,
                        onOpenUsageAccess = { UsageStatsEngine.openUsageAccessSettings(context) },
                        onOpenNotificationAccess = { UsageStatsEngine.openNotificationListenerSettings(context) },
                        onOpenAccessibilityAccess = { showA11yDisclosure = true },
                        onSyncNow = { viewModel.syncDeviceTelemetryNow(context) },
                        tagPrefix = "analytics"
                    )
                }

                // 5-Domain Sub-Tabbed Navigation Pills
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(AnalyticsHubTab.entries) { tab ->
                        val selected = activeTab == tab
                        Surface(
                            modifier = Modifier
                                .clickable {
                                    if (activeTab != tab) {
                                        triggerMilestoneHaptic(haptic, motion, strong = false)
                                    }
                                    activeTab = tab
                                    onSelectTab(tab)
                                }
                                .testTag("analytics_subtab_${tab.name}"),
                            color = if (selected) edition.metallicSurface else edition.cardTop,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selected) edition.secondaryAccent else edition.gunmetalBorder
                            )
                        ) {
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) edition.secondaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Smooth Animated Transition Across Tabs & Date Ranges
            AnimatedContent(
                targetState = activeTab to dateRange,
                transitionSpec = {
                    if (motion.reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                    }
                },
                label = "analytics_hub_transition"
            ) { (tab, range) ->
                when (tab) {
                    AnalyticsHubTab.SCREEN_TIME -> ScreenTimeAnalyticsTab(
                        data = analytics.screenTime,
                        telemetryOverview = telemetryOverview,
                        notifAccessEnabled = notifAccessEnabled,
                        manualLogs = manualLogs,
                        onGrantUsageAccess = { UsageStatsEngine.openUsageAccessSettings(context) },
                        onGrantNotificationAccess = { UsageStatsEngine.openNotificationListenerSettings(context) },
                        onRetrySync = { viewModel.refreshDeviceTelemetry(context) },
                        onOpenManualDialog = { showManualDialog = true }
                    )
                    AnalyticsHubTab.FOCUS -> FocusAnalyticsTab(
                        data = analytics.focus,
                        subjectStudy = analytics.subjectStudy,
                        range = range
                    )
                    AnalyticsHubTab.APPS -> AppUsageAnalyticsTab(
                        data = analytics.apps,
                        range = range,
                        onCycleCategory = { pkg, current -> viewModel.cycleAppUsageCategory(pkg, current) },
                        onToggleBlock = { item ->
                            val existing = rulesByPkg[item.packageName]
                            val next = (existing ?: AppBlockRule(
                                packageName = item.packageName,
                                appLabel = item.appLabel
                            )).copy(appLabel = item.appLabel, blocked = !item.isBlocked)
                            viewModel.saveAppRule(next)
                        },
                        onGrantUsageAccess = { UsageStatsEngine.openUsageAccessSettings(context) }
                    )
                    AnalyticsHubTab.NEET -> NeetAnalyticsTab(
                        data = analytics.neet,
                        subjectStudy = analytics.subjectStudy,
                        range = range
                    )
                    AnalyticsHubTab.DISCIPLINE -> DisciplineAnalyticsTab(
                        data = analytics.discipline,
                        blockingAnalytics = blockingAnalytics,
                        globalStrictMode = globalStrictMode,
                        onGrantUsageAccess = { UsageStatsEngine.openUsageAccessSettings(context) }
                    )
                }
            }
        }
    }

    if (showManualDialog) {
        var appName by remember { mutableStateOf("") }
        var minutesText by remember { mutableStateOf("30") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text("Log Manual Usage Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Stored separately as manual data so it never mixes with UsageStatsManager telemetry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = appName,
                        onValueChange = { appName = it },
                        label = { Text("App or Platform (e.g. YouTube Web)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Minutes Spent") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val mins = minutesText.toLongOrNull()?.coerceIn(1L, 1440L) ?: 15L
                        showManualDialog = false
                        viewModel.addManualUsageEntry(appName.ifBlank { "Manual Entry" }, mins, note)
                    }
                ) { Text("Save Manual Entry") }
            },
            dismissButton = { TextButton(onClick = { showManualDialog = false }) { Text("Cancel") } }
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
