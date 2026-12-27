package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.analytics.AnalyticsDateRange
import com.example.analytics.FocusAnalyticsData
import com.example.analytics.ScreenTimeAnalyticsData
import com.example.analytics.SubjectStudyAnalyticsData
import com.example.data.ManualUsageLog
import com.example.device.DeviceTelemetryOverview
import com.example.device.formatDurationShort
import com.example.device.formatMinutesShort
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.AnimatedLinearProgressBar
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.ConsistencyHeatmapGrid
import com.example.ui.components.DailySubjectSummaryCard
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.EmptyAnalyticsStateCard
import com.example.ui.components.InteractiveDonutChart
import com.example.ui.components.InteractiveDualBarChart
import com.example.ui.components.InteractiveSmoothLineChart
import com.example.ui.components.MetricTile
import com.example.ui.components.PrecisionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SubjectStackedBarChartCard
import com.example.ui.components.SubjectStudyHistorySection
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.TurquoiseAccent
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ScreenTimeAnalyticsTab(
    data: ScreenTimeAnalyticsData,
    telemetryOverview: DeviceTelemetryOverview,
    notifAccessEnabled: Boolean,
    manualLogs: List<ManualUsageLog>,
    onGrantUsageAccess: () -> Unit,
    onGrantNotificationAccess: () -> Unit,
    onRetrySync: () -> Unit,
    onOpenManualDialog: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!data.hasUsagePermission) {
            item {
                EmptyAnalyticsStateCard(
                    icon = Icons.Outlined.WarningAmber,
                    title = "Device Usage Access Required",
                    body = stringResource(R.string.device_sync_unavailable_body),
                    accentColor = WarningAmber,
                    actionLabel = "Enable Usage Access",
                    onAction = onGrantUsageAccess,
                    modifier = Modifier.testTag("analytics_grant_usage_button")
                )
            }
        } else {
            // Core KPI Grid
            item {
                val wowText = data.previousWeekDeltaPercent?.let { d ->
                    val sign = if (d >= 0) "+" else ""
                    "$sign$d% vs prior week"
                } ?: "Collecting prior week"
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "Today Total",
                            value = formatDurationShort(data.todayTotalMs),
                            subtitle = "Limit ${formatMinutesShort(data.dailyLimitMinutes)}",
                            icon = Icons.Filled.Smartphone,
                            accentColor = if ((data.todayTotalMs / 60_000L) > data.dailyLimitMinutes) DangerRed else CyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "Daily Average",
                            value = formatDurationShort(data.dailyAverageMs),
                            subtitle = wowText,
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = TurquoiseAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            title = "Pickups / Unlocks",
                            value = "${data.todayPickups} / ${data.todayUnlocks}",
                            subtitle = "Real device wakes",
                            icon = Icons.Filled.PhonelinkLock,
                            accentColor = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            title = "Notifications",
                            value = if (notifAccessEnabled) "${data.todayNotifications}" else "—",
                            subtitle = if (notifAccessEnabled) "${telemetryOverview.todayNotificationCounts.size} apps • counts only" else "Access off",
                            icon = Icons.Filled.NotificationsActive,
                            accentColor = if (notifAccessEnabled) CyanAccent else WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Productive vs Neutral vs Distracting Donut Chart
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth(), accentGlow = CyanAccent) {
                    SectionHeader(
                        title = "Productive vs Distracting Usage",
                        subtitle = "Today's breakdown (customize per-app in App Usage tab)"
                    )
                    Spacer(Modifier.height(12.dp))
                    InteractiveDonutChart(
                        slices = data.categorySlices,
                        centerValue = formatDurationShort(data.todayTotalMs),
                        centerLabel = "TODAY",
                        unitSuffix = "m",
                        emptyMessage = "No categorized foreground app usage recorded yet today."
                    )
                }
            }

            // 7-Day Screen-Time Trend
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(
                        title = "7-Day Screen-Time Trend",
                        subtitle = "Dashed line marks your ${formatMinutesShort(data.dailyLimitMinutes)} daily budget"
                    )
                    Spacer(Modifier.height(10.dp))
                    InteractiveSmoothLineChart(
                        points = data.trend7Days,
                        lineColor = CyanAccent,
                        seriesLabel = "Screen Time",
                        thresholdValue = data.dailyLimitMinutes.toFloat(),
                        thresholdLabel = "Daily Limit",
                        thresholdColor = DangerRed,
                        emptyMessage = "No 7-day screen time recorded yet."
                    )
                }
            }

            // Screen Time vs Focus Time
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(
                        title = "Screen Time vs Focus Time",
                        subtitle = "7-day side-by-side discipline balance"
                    )
                    Spacer(Modifier.height(10.dp))
                    InteractiveDualBarChart(
                        points = data.screenVsFocus7Days,
                        primaryLabel = "Focus",
                        secondaryLabel = "Screen",
                        primaryColor = ProductivityGreen,
                        secondaryColor = CyanAccent,
                        stacked = false,
                        emptyMessage = "Complete a focus session or record screen time to compare."
                    )
                }
            }

            // Daily Usage Distribution (Hourly Blocks)
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(
                        title = "Daily Usage Distribution",
                        subtitle = "4-hour activity windows across today"
                    )
                    Spacer(Modifier.height(10.dp))
                    InteractiveSmoothLineChart(
                        points = data.hourlyDistribution,
                        lineColor = TurquoiseAccent,
                        seriesLabel = "4h Block Usage",
                        emptyMessage = "No hourly foreground usage recorded yet today."
                    )
                }
            }

            // 30-Day Screen-Time Trend
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    SectionHeader(
                        title = "30-Day Screen-Time Trend",
                        subtitle = "5-day rolling buckets from UsageStatsManager & Room"
                    )
                    Spacer(Modifier.height(10.dp))
                    InteractiveSmoothLineChart(
                        points = data.trend30Days,
                        lineColor = WarningAmber,
                        seriesLabel = "5-Day Volume",
                        emptyMessage = "Collecting 30-day usage history on this device."
                    )
                }
            }

            // Recent App Sessions (Room Offline Store)
            if (telemetryOverview.todaySessions.isNotEmpty()) {
                item {
                    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }
                    PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                        SectionHeader(
                            title = "Recent App Sessions",
                            subtitle = "Foreground sessions stored locally in Room",
                            trailing = { DataProvenanceBadge(label = "ROOM", accentColor = CyanAccent) }
                        )
                        Spacer(Modifier.height(10.dp))
                        telemetryOverview.todaySessions.take(6).forEachIndexed { idx, sess ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sess.appLabel, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${timeFmt.format(Date(sess.startTimeMs))} – ${timeFmt.format(Date(sess.endTimeMs))}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatDurationShort(sess.durationMs),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CyanAccent
                                )
                            }
                            if (idx < minOf(5, telemetryOverview.todaySessions.lastIndex)) {
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }

        // Notification Tracking (Counts Only)
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Notifications by Application",
                    subtitle = "Interruption counts only — zero message contents read",
                    trailing = { DataProvenanceBadge(label = "COUNTS ONLY", accentColor = ProductivityGreen) }
                )
                Spacer(Modifier.height(10.dp))
                if (!notifAccessEnabled) {
                    Text(
                        text = stringResource(R.string.notification_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onGrantNotificationAccess,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("analytics_enable_notif_listener_btn")
                    ) { Text("Enable Notification Access") }
                } else if (telemetryOverview.todayNotificationCounts.isEmpty()) {
                    Text(
                        text = "Notification Access is active. No app notifications recorded today yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val maxN = telemetryOverview.todayNotificationCounts.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        telemetryOverview.todayNotificationCounts.take(6).forEach { row ->
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(row.appLabel, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("${row.count} alerts", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                                }
                                Spacer(Modifier.height(3.dp))
                                AnimatedLinearProgressBar(
                                    progress = (row.count.toFloat() / maxN.toFloat()).coerceIn(0.05f, 1f),
                                    color = WarningAmber,
                                    height = 4.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Explicitly Separated Manual Usage Log
        item {
            SectionHeader(
                title = "Manual Screen-Time Log",
                subtitle = "Self-reported entries kept strictly separate from device telemetry",
                trailing = {
                    OutlinedButton(
                        onClick = onOpenManualDialog,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("analytics_add_manual_usage_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Log manual usage", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log Manual")
                    }
                }
            )
        }

        if (manualLogs.isEmpty()) {
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DataProvenanceBadge(label = "MANUAL DATA", accentColor = WarningAmber)
                        Text("No manual entries recorded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(manualLogs.take(6), key = { it.id.ifBlank { "${it.appLabel}_${it.createdAt}" } }) { log ->
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(log.appLabel, style = MaterialTheme.typography.titleSmall)
                                DataProvenanceBadge(label = "MANUAL", accentColor = WarningAmber)
                            }
                            if (log.note.isNotBlank()) {
                                Text(log.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("${log.minutesSpent}m", fontFamily = MonoFontFamily, style = MaterialTheme.typography.titleSmall, color = WarningAmber)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FocusAnalyticsTab(
    data: FocusAnalyticsData,
    subjectStudy: SubjectStudyAnalyticsData,
    range: AnalyticsDateRange
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Prominent 4-Subject Stacked Bar Chart (Physics, Chemistry, Botany, Zoology)
        item {
            SubjectStackedBarChartCard(data = subjectStudy)
        }

        // Daily Subject Summary (Total + Physics/Chemistry/Botany/Zoology + % Share)
        item {
            DailySubjectSummaryCard(summary = subjectStudy.todaySummary)
        }

        // Circular Goal Completion Rings Card
        item {
            val todayPct = ((data.todayFocusMinutes * 100f) / data.dailyTargetMinutes.coerceAtLeast(1L).toFloat()).toInt().coerceIn(0, 100)
            PrecisionCard(modifier = Modifier.fillMaxWidth(), accentGlow = ProductivityGreen) {
                SectionHeader(
                    title = "Focus Execution Rings",
                    subtitle = "Daily target vs session completion quality (${range.shortLabel})"
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressRing(
                            progress = todayPct / 100f,
                            ringColor = ProductivityGreen,
                            secondaryRingColor = CyanAccent,
                            strokeWidth = 9.dp,
                            size = 112.dp
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AnimatedIntCounter(
                                    targetValue = todayPct,
                                    formatter = { "$it%" },
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("TODAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${formatMinutesShort(data.todayFocusMinutes)} / ${formatMinutesShort(data.dailyTargetMinutes)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = ProductivityGreen
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressRing(
                            progress = data.completionPercent / 100f,
                            ringColor = CyanAccent,
                            secondaryRingColor = TurquoiseAccent,
                            strokeWidth = 9.dp,
                            size = 112.dp
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AnimatedIntCounter(
                                    targetValue = data.completionPercent,
                                    formatter = { "$it%" },
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("CLEAN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${data.completedSessions} done • ${data.interruptedSessions} int.",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanAccent
                        )
                    }
                }
            }
        }

        // Core Focus KPIs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "Total Focus (${range.shortLabel})",
                        value = formatMinutesShort(data.totalFocusMinutes),
                        subtitle = "Week ${formatMinutesShort(data.weeklyFocusMinutes)}",
                        icon = Icons.Filled.Timer,
                        accentColor = ProductivityGreen,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "Avg / Longest",
                        value = "${data.avgSessionMinutes}m / ${data.longestSessionMinutes}m",
                        subtitle = "Month ${formatMinutesShort(data.monthlyFocusMinutes)}",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = CyanAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "Planned vs Actual",
                        value = "${formatMinutesShort(data.actualMinutesInRange)}",
                        subtitle = "Planned ${formatMinutesShort(data.plannedMinutesInRange)}",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = TurquoiseAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "Focus Streak",
                        value = "${data.currentStreakDays}d",
                        subtitle = "Longest ${data.longestStreakDays}d",
                        icon = Icons.Filled.LocalFireDepartment,
                        accentColor = WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Interactive Focus Duration Line Chart
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Focus Duration Trend (${range.shortLabel})",
                    subtitle = "Completed focus minutes with daily goal line"
                )
                Spacer(Modifier.height(10.dp))
                InteractiveSmoothLineChart(
                    points = data.durationTrendPoints,
                    lineColor = ProductivityGreen,
                    seriesLabel = "Focus Minutes",
                    thresholdValue = if (range == AnalyticsDateRange.SEVEN_DAYS) data.dailyTargetMinutes.toFloat() else null,
                    thresholdLabel = "Daily Goal",
                    thresholdColor = CyanAccent,
                    emptyMessage = "No completed focus sessions recorded in this range yet."
                )
            }
        }

        // Weekly Focus Stacked Bar Chart
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Weekly Focus Quality (Stacked)",
                    subtitle = "Uninterrupted deep work vs interrupted sessions"
                )
                Spacer(Modifier.height(10.dp))
                InteractiveDualBarChart(
                    points = data.weeklyStackedPoints,
                    primaryLabel = "Clean Focus",
                    secondaryLabel = "Interrupted",
                    primaryColor = ProductivityGreen,
                    secondaryColor = WarningAmber,
                    stacked = true,
                    emptyMessage = "Complete focus blocks to inspect weekly execution quality."
                )
            }
        }

        // Monthly Focus Progress Chart
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Monthly Focus Progress",
                    subtitle = "4-week rolling study volume"
                )
                Spacer(Modifier.height(10.dp))
                InteractiveSmoothLineChart(
                    points = data.monthlyProgressPoints,
                    lineColor = TurquoiseAccent,
                    seriesLabel = "Weekly Focus Volume",
                    emptyMessage = "Log focus sessions across weeks to track monthly momentum."
                )
            }
        }

        // Subject-Wise History: Daily / Weekly / Monthly + Chapter Durations + Date-Filtered Sessions
        item {
            SubjectStudyHistorySection(data = subjectStudy)
        }

        // 35-Day Focus Consistency Heatmap
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Focus Consistency Heatmap",
                    subtitle = "Last 35 days — tap any day to inspect minutes"
                )
                Spacer(Modifier.height(10.dp))
                ConsistencyHeatmapGrid(
                    cells = data.consistencyHeatmap35d,
                    accentColor = ProductivityGreen,
                    unitLabel = "min"
                )
            }
        }
    }
}
