package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blocker.BlockerDiagnosticSnapshot
import com.example.blocker.BlockerEnforcementStatus
import com.example.blocker.BlockerPolicyEvaluator
import com.example.blocker.BlockingAnalyticsSummary
import com.example.data.AppBlockRule
import com.example.data.AppUsageStat
import com.example.data.DeepLockLocalState
import com.example.data.InstalledAppInfo
import com.example.device.formatDurationShort
import com.example.device.formatMinutesShort
import com.example.ui.components.BlockerStatusHeroCard
import com.example.ui.components.InstalledAppIcon
import com.example.ui.components.formatEnforcementTimestamp
import com.example.ui.theme.BlockerCard
import com.example.ui.theme.BlockerHairlineDivider
import com.example.ui.theme.BlockerOverline
import com.example.ui.theme.BlockerPalette
import com.example.ui.theme.BlockerPrimaryButton
import com.example.ui.theme.BlockerSecondaryButton
import com.example.ui.theme.BlockerSectionHeader
import com.example.ui.theme.BlockerTag
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.blockerStatusTone
import com.example.ui.theme.blockerSwitchColors
import java.util.Locale

enum class BlockMenuSection(val shortLabel: String) {
    OVERVIEW("Overview"),
    APPS("Apps"),
    MODES("Modes"),
    SCHEDULES("Schedules"),
    ACTIVITY("Activity"),
    DIAGNOSTICS("Diagnostics")
}

enum class BlockerAppFilter(val label: String) {
    ALL("All"),
    SELECTED("Blocked"),
    DISTRACTIONS("Distractions"),
    STUDY("Study Shield"),
    RULES("Schedules / Limits")
}

@Composable
fun BlockSectionSwitcherBar(
    selected: BlockMenuSection,
    onSelect: (BlockMenuSection) -> Unit,
    hasPermissionIssue: Boolean,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(BlockMenuSection.entries, key = { it.name }) { section ->
            val isSelected = selected == section
            val showAlertDot = section == BlockMenuSection.DIAGNOSTICS && hasPermissionIssue
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) BlockerPalette.CrimsonSurface else BlockerPalette.SurfaceBase,
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        isSelected -> BlockerPalette.CrimsonAccent.copy(alpha = 0.78f)
                        showAlertDot -> BlockerPalette.StatusCaution.copy(alpha = 0.6f)
                        else -> BlockerPalette.BorderSubtle
                    }
                ),
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clickable { onSelect(section) }
                    .testTag("block_section_${section.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = section.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) BlockerPalette.TextPrimary else BlockerPalette.TextSecondary,
                        maxLines = 1
                    )
                    if (showAlertDot) {
                        BlockerTag(label = "!", accentColor = BlockerPalette.StatusCaution)
                    }
                }
            }
        }
    }
}

/**
 * SECTION A — PROTECTION OVERVIEW
 */
fun LazyListScope.protectionOverviewItems(
    diagnostics: BlockerDiagnosticSnapshot,
    analytics: BlockingAnalyticsSummary,
    deepLock: DeepLockLocalState,
    deepLockRemainingSec: Long,
    isVerifyingStatus: Boolean,
    onOpenAccessibilityDisclosure: () -> Unit,
    onRefreshStatus: () -> Unit,
    onNavigateSection: (BlockMenuSection) -> Unit,
    onOpenDeepLock: () -> Unit
) {
    item(key = "overview_hero") {
        BlockerStatusHeroCard(
            diagnostics = diagnostics,
            onOpenAccessibilityDisclosure = onOpenAccessibilityDisclosure,
            onRefreshStatus = onRefreshStatus,
            isVerifying = isVerifyingStatus
        )
    }

    // Core 2x2 Technical Metrics Grid
    item(key = "overview_metrics") {
        val activeSessionSummary = when {
            deepLock.active && deepLockRemainingSec > 0L -> {
                val hrs = deepLockRemainingSec / 3600
                val mins = (deepLockRemainingSec % 3600) / 60
                val secs = deepLockRemainingSec % 60
                String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
            }
            analytics.activeSessions.isNotEmpty() -> {
                val first = analytics.activeSessions.first()
                if (first.remainingMillis > 0L) formatDurationShort(first.remainingMillis) else first.title
            }
            diagnostics.scheduledRulesCount > 0 -> "${diagnostics.scheduledRulesCount} armed"
            else -> "None active"
        }
        val activeSessionSub = when {
            deepLock.active -> "Deep Lock remaining"
            analytics.activeSessions.isNotEmpty() -> analytics.activeSessions.first().title
            diagnostics.scheduledRulesCount > 0 -> "Scheduled / limit rules"
            else -> "Configure schedule"
        }
        val lastCheckFormatted = formatEnforcementTimestamp(
            timestampMs = diagnostics.lastEnforcementCheckMs,
            packageName = diagnostics.lastCheckedPackage,
            serviceConnected = diagnostics.nativeServiceConnected
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OverviewMetricCard(
                    overline = "Selected Apps",
                    value = "${diagnostics.selectedAppsCount}",
                    detail = "${diagnostics.activeRulesCount} actively enforcing",
                    accent = if (diagnostics.selectedAppsCount > 0) BlockerPalette.CrimsonAccent else BlockerPalette.TextMuted,
                    onClick = { onNavigateSection(BlockMenuSection.APPS) },
                    modifier = Modifier.weight(1f)
                )
                OverviewMetricCard(
                    overline = "Blocking Mode",
                    value = diagnostics.currentMode.displayName,
                    detail = diagnostics.status.badgeLabel,
                    accent = blockerStatusTone(diagnostics.status),
                    onClick = { onNavigateSection(BlockMenuSection.MODES) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OverviewMetricCard(
                    overline = "Active Schedule / Timer",
                    value = activeSessionSummary,
                    detail = activeSessionSub,
                    accent = if (deepLock.active || analytics.activeSessions.isNotEmpty()) BlockerPalette.CrimsonAccent else BlockerPalette.TextMuted,
                    onClick = {
                        if (deepLock.active) onOpenDeepLock() else onNavigateSection(BlockMenuSection.SCHEDULES)
                    },
                    modifier = Modifier.weight(1f)
                )
                OverviewMetricCard(
                    overline = "Last Check",
                    value = if (diagnostics.lastEnforcementCheckMs > 0L) {
                        lastCheckFormatted.substringBefore(" ·")
                    } else if (diagnostics.nativeServiceConnected) "Ready" else "Offline",
                    detail = if (diagnostics.lastEnforcementCheckMs > 0L) {
                        lastCheckFormatted.substringAfter("· ", "Verified")
                    } else if (diagnostics.nativeServiceConnected) "Awaiting app switch" else "Service stopped",
                    accent = if (diagnostics.nativeServiceConnected) BlockerPalette.StatusVerified else BlockerPalette.CrimsonAccent,
                    onClick = { onNavigateSection(BlockMenuSection.DIAGNOSTICS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    // Active Enforcement Sessions (if any)
    if (analytics.activeSessions.isNotEmpty()) {
        item(key = "overview_active_sessions") {
            BlockerCard(
                modifier = Modifier.fillMaxWidth(),
                highlighted = deepLock.active
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BlockerOverline(
                        text = "Active Enforcement Sessions (${analytics.activeSessions.size})",
                        color = BlockerPalette.CrimsonAccent
                    )
                    if (deepLock.active) {
                        TextButton(
                            onClick = onOpenDeepLock,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Manage Deep Lock", color = BlockerPalette.CrimsonAccent, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    analytics.activeSessions.forEach { sess ->
                        Surface(
                            color = BlockerPalette.SurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, BlockerPalette.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = sess.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = BlockerPalette.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (sess.strictMode) {
                                            BlockerTag(label = "Strict", accentColor = BlockerPalette.CrimsonAccent)
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = sess.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BlockerPalette.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (sess.remainingMillis > 0L) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = formatDurationShort(sess.remainingMillis),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BlockerPalette.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Today's Real Enforcement Telemetry Summary + Quick Navigation
    item(key = "overview_telemetry") {
        BlockerCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BlockerOverline(text = "Enforcement Telemetry", color = BlockerPalette.TextSecondary)
                TextButton(
                    onClick = { onNavigateSection(BlockMenuSection.ACTIVITY) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("View History", style = MaterialTheme.typography.labelMedium, color = BlockerPalette.CrimsonAccent)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompactStatColumn(
                    label = "Blocked Today",
                    value = "${analytics.todayBlockInterceptions}",
                    sub = "${analytics.totalBlockInterceptions} total",
                    modifier = Modifier.weight(1f)
                )
                CompactStatColumn(
                    label = "Protected Time",
                    value = formatMinutesShort(analytics.todayBlockingMinutes),
                    sub = "${formatMinutesShort(analytics.totalBlockingMinutes)} total",
                    modifier = Modifier.weight(1f)
                )
                CompactStatColumn(
                    label = "Overrides",
                    value = "${analytics.overridesCompletedCount}",
                    sub = "${analytics.overrideAttemptsCount} attempts",
                    valueColor = if (analytics.overridesCompletedCount > 0) BlockerPalette.CrimsonAccent else BlockerPalette.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OverviewMetricCard(
    overline: String,
    value: String,
    detail: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BlockerCard(
        modifier = modifier.clickable(onClick = onClick),
        elevated = false,
        contentPadding = 14.dp
    ) {
        BlockerOverline(text = overline, color = BlockerPalette.TextMuted)
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = BlockerPalette.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactStatColumn(
    label: String,
    value: String,
    sub: String,
    valueColor: Color = BlockerPalette.TextPrimary,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BlockerPalette.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = BlockerPalette.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * SECTION B — PROTECTED APPLICATIONS
 */
fun LazyListScope.protectedApplicationsItems(
    filteredApps: List<InstalledAppInfo>,
    totalInstalledCount: Int,
    selectedCount: Int,
    rulesByPkg: Map<String, AppBlockRule>,
    usageByPkg: Map<String, AppUsageStat>,
    hasUsagePermission: Boolean,
    deepLock: DeepLockLocalState,
    searchQuery: String,
    activeFilter: BlockerAppFilter,
    busyAction: String?,
    nowMs: Long,
    onSearchChange: (String) -> Unit,
    onFilterChange: (BlockerAppFilter) -> Unit,
    onRequestSelectAllVisible: () -> Unit,
    onRequestClearVisible: () -> Unit,
    onToggleAppBlock: (InstalledAppInfo, AppBlockRule?, Boolean) -> Unit,
    onOpenRuleEditor: (InstalledAppInfo, AppBlockRule?) -> Unit
) {
    item(key = "apps_header") {
        BlockerSectionHeader(
            title = "Protected Applications",
            subtitle = "$selectedCount selected of $totalInstalledCount installed apps",
            trailing = {
                BlockerTag(
                    label = "$selectedCount Selected",
                    accentColor = if (selectedCount > 0) BlockerPalette.CrimsonAccent else BlockerPalette.TextSecondary
                )
            }
        )
    }

    // Search + Filter + Select All / Clear Selection toolbar
    item(key = "apps_controls") {
        BlockerCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 12.dp
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        "Search installed apps or package",
                        color = BlockerPalette.TextMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search apps",
                        tint = BlockerPalette.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search",
                                tint = BlockerPalette.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = BlockerPalette.SurfaceElevated,
                    unfocusedContainerColor = BlockerPalette.SurfaceElevated,
                    focusedBorderColor = BlockerPalette.CrimsonDark,
                    unfocusedBorderColor = BlockerPalette.BorderSubtle,
                    focusedTextColor = BlockerPalette.TextPrimary,
                    unfocusedTextColor = BlockerPalette.TextPrimary,
                    cursorColor = BlockerPalette.CrimsonAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("blocker_search_input")
            )

            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(BlockerAppFilter.entries, key = { it.name }) { filter ->
                    val chosen = activeFilter == filter
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (chosen) BlockerPalette.CrimsonSurface else BlockerPalette.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (chosen) BlockerPalette.CrimsonAccent.copy(alpha = 0.7f) else BlockerPalette.BorderSubtle
                        ),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clickable { onFilterChange(filter) }
                            .testTag("blocker_filter_${filter.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (chosen) BlockerPalette.TextPrimary else BlockerPalette.TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            val bulkBusy = busyAction == "bulk_toggle"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BlockerSecondaryButton(
                    text = "Select All (${filteredApps.size})",
                    onClick = onRequestSelectAllVisible,
                    enabled = filteredApps.isNotEmpty() && !bulkBusy,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DoneAll,
                            contentDescription = "Select all visible apps",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blocker_select_all_button")
                )
                BlockerSecondaryButton(
                    text = "Clear Selection",
                    onClick = onRequestClearVisible,
                    enabled = selectedCount > 0 && !bulkBusy,
                    destructive = selectedCount > 0,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.RemoveDone,
                            contentDescription = "Clear selected apps",
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blocker_clear_selection_button")
                )
            }
        }
    }

    if (filteredApps.isEmpty()) {
        item(key = "apps_empty") {
            BlockerCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = "No matching apps",
                        tint = BlockerPalette.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) {
                            "No installed applications match \"$searchQuery\"."
                        } else {
                            "No applications in this filter category."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )
                }
            }
        }
    } else {
        items(filteredApps, key = { it.packageName }) { app ->
            val rule = rulesByPkg[app.packageName]
            val usage = usageByPkg[app.packageName]
            val tempRemainingMs = ((rule?.tempBlockUntilMillis ?: 0L) - nowMs).coerceAtLeast(0L)
            val isTempBlocked = tempRemainingMs > 0L
            val inDeepLock = deepLock.active && app.packageName in deepLock.lockedPackages
            val isBlockedSwitchOn = rule?.blocked == true || inDeepLock
            val isRestricted = isBlockedSwitchOn || isTempBlocked
            val isRowBusy = busyAction == "rule_${app.packageName}" || busyAction == "bulk_toggle"

            BlockerCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenRuleEditor(app, rule) },
                highlighted = isRestricted,
                contentPadding = 12.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InstalledAppIcon(
                        packageName = app.packageName,
                        appLabel = app.appLabel,
                        size = 40.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.appLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            color = BlockerPalette.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaLine = when {
                            usage != null && usage.totalTimeMs > 0L ->
                                "${formatDurationShort(usage.totalTimeMs)} today · ${usage.launchCount} opens"
                            hasUsagePermission -> "0m today"
                            else -> app.packageName
                        }
                        Text(
                            text = metaLine,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = BlockerPalette.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onOpenRuleEditor(app, rule) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("blocker_edit_rule_${app.packageName}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = "Configure ${app.appLabel} rules",
                            tint = BlockerPalette.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Switch(
                        checked = isBlockedSwitchOn,
                        enabled = !isRowBusy,
                        colors = blockerSwitchColors(),
                        onCheckedChange = { shouldBlock ->
                            onToggleAppBlock(app, rule, shouldBlock)
                        },
                        modifier = Modifier.testTag("blocker_app_switch_${app.packageName}")
                    )
                }

                val tags = buildList {
                    if (inDeepLock) add("Deep Lock" to BlockerPalette.CrimsonAccent)
                    if (rule?.blocked == true) add("Blocked" to BlockerPalette.CrimsonAccent)
                    if (isTempBlocked) add("Timed ${formatDurationShort(tempRemainingMs)}" to BlockerPalette.StatusCaution)
                    if (rule?.studySessionBlock == true) add("Study Shield" to BlockerPalette.TextSecondary)
                    if (rule?.scheduleEnabled == true) add("Sched ${BlockerPolicyEvaluator.formatScheduleWindow(rule)}" to BlockerPalette.StatusCaution)
                    if ((rule?.dailyLimitMinutes ?: 0L) > 0L) add("Limit ${rule?.dailyLimitMinutes}m" to BlockerPalette.TextSecondary)
                    if (rule?.strictMode == true) add("Strict" to BlockerPalette.CrimsonAccent)
                }
                if (tags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(tags) { (label, tone) ->
                            BlockerTag(label = label, accentColor = tone)
                        }
                    }
                }
            }
        }
    }
}

/**
 * SECTION C — PROTECTION MODES
 */
fun LazyListScope.protectionModesItems(
    diagnostics: BlockerDiagnosticSnapshot,
    globalStrictMode: Boolean,
    deepLock: DeepLockLocalState,
    deepLockRemainingSec: Long,
    busyAction: String?,
    onOpenAppsSection: () -> Unit,
    onRequestEnableStrictMode: () -> Unit,
    onRequestDisableStrictMode: () -> Unit,
    onOpenDeepLock: () -> Unit
) {
    item(key = "modes_header") {
        BlockerSectionHeader(
            title = "Protection Modes",
            subtitle = "Choose the discipline level that matches your study session"
        )
    }

    // 1. Normal Block Mode
    item(key = "mode_normal") {
        val normalActive = diagnostics.status == BlockerEnforcementStatus.ACTIVE &&
            !globalStrictMode && !deepLock.active
        val statusLabel = when {
            !diagnostics.accessibilityPermissionGranted -> "Permission Required"
            !diagnostics.nativeServiceConnected -> "Service Unavailable"
            normalActive -> "Active"
            diagnostics.selectedAppsCount > 0 -> "Configured"
            else -> "Inactive"
        }
        val statusTone = when {
            normalActive -> BlockerPalette.StatusVerified
            !diagnostics.accessibilityPermissionGranted -> BlockerPalette.StatusCaution
            !diagnostics.nativeServiceConnected -> BlockerPalette.CrimsonAccent
            else -> BlockerPalette.TextSecondary
        }

        BlockerCard(
            modifier = Modifier.fillMaxWidth(),
            elevated = normalActive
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
                        contentDescription = "Normal Block",
                        tint = BlockerPalette.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Normal Block",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BlockerPalette.TextPrimary
                    )
                }
                BlockerTag(label = statusLabel, accentColor = statusTone, showDot = normalActive)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Blocks selected applications immediately using your configured rules, schedules, daily limits, or timed blocks. Rules remain freely editable unless Strict Mode or Deep Lock is active.",
                style = MaterialTheme.typography.bodySmall,
                color = BlockerPalette.TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            BlockerSecondaryButton(
                text = if (diagnostics.selectedAppsCount > 0) {
                    "Manage ${diagnostics.selectedAppsCount} Protected App(s)"
                } else {
                    "Select Applications to Block"
                },
                onClick = onOpenAppsSection,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mode_normal_manage_apps_button")
            )
        }
    }

    // 2. Strict Mode
    item(key = "mode_strict") {
        val strictEnforcing = globalStrictMode && diagnostics.status == BlockerEnforcementStatus.ACTIVE
        val strictLabel = when {
            strictEnforcing -> "Enforcing"
            globalStrictMode -> "Armed"
            else -> "Off"
        }
        BlockerCard(
            modifier = Modifier.fillMaxWidth(),
            highlighted = globalStrictMode
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Security,
                            contentDescription = "Strict Mode",
                            tint = if (globalStrictMode) BlockerPalette.CrimsonAccent else BlockerPalette.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Strict Mode",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = BlockerPalette.TextPrimary
                        )
                        BlockerTag(
                            label = strictLabel,
                            accentColor = if (globalStrictMode) BlockerPalette.CrimsonAccent else BlockerPalette.TextMuted,
                            showDot = strictEnforcing
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Protects active blocking rules from single-tap disabling or deletion. Turning off Strict Mode or weakening any active block requires deliberate emergency recovery (45s cooldown + commitment phrase + logged reason).",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = globalStrictMode,
                    enabled = busyAction != "strict_mode",
                    colors = blockerSwitchColors(),
                    onCheckedChange = { enable ->
                        if (enable) onRequestEnableStrictMode() else onRequestDisableStrictMode()
                    },
                    modifier = Modifier.testTag("blocker_global_strict_switch")
                )
            }
        }
    }

    // 3. Deep Lock Mode
    item(key = "mode_deep_lock") {
        val dlActive = deepLock.active && deepLockRemainingSec > 0L
        val dlTimerLabel = if (dlActive) {
            val h = deepLockRemainingSec / 3600
            val m = (deepLockRemainingSec % 3600) / 60
            val s = deepLockRemainingSec % 60
            String.format(Locale.US, "%02d:%02d:%02d remaining", h, m, s)
        } else {
            "Not running"
        }
        BlockerCard(
            modifier = Modifier.fillMaxWidth(),
            highlighted = dlActive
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
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Deep Lock",
                        tint = if (dlActive) BlockerPalette.CrimsonAccent else BlockerPalette.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Deep Lock",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = BlockerPalette.TextPrimary
                    )
                }
                BlockerTag(
                    label = if (dlActive) "Active" else "Standby",
                    accentColor = if (dlActive) BlockerPalette.CrimsonAccent else BlockerPalette.TextMuted,
                    showDot = dlActive
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Locks selected applications for a fixed countdown across screen-off, app backgrounding, and process restarts while preventing ordinary in-app cancellation or list edits.",
                style = MaterialTheme.typography.bodySmall,
                color = BlockerPalette.TextSecondary
            )
            if (dlActive) {
                Spacer(Modifier.height(8.dp))
                BlockerHairlineDivider()
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${deepLock.lockedPackages.size} locked app(s) · ${deepLock.interruptions} blocked",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockerPalette.TextSecondary
                    )
                    Text(
                        text = dlTimerLabel,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = BlockerPalette.CrimsonAccent
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            BlockerPrimaryButton(
                text = if (dlActive) "Inspect Active Deep Lock" else "Configure & Activate Deep Lock",
                onClick = onOpenDeepLock,
                crimson = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mode_open_deeplock_button")
            )
        }
    }
}
