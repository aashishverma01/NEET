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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.analytics.AnalyticsDateRange
import com.example.analytics.AppUsageAnalyticsData
import com.example.analytics.ChartPoint
import com.example.analytics.DisciplineAnalyticsData
import com.example.analytics.DonutSlice
import com.example.analytics.NeetAnalyticsData
import com.example.analytics.RankedAppUsageItem
import com.example.analytics.SubjectStudyAnalyticsData
import com.example.blocker.BlockingAnalyticsSummary
import com.example.data.AppUsageCategory
import com.example.device.formatDurationShort
import com.example.device.formatMinutesShort
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.AnimatedLinearProgressBar
import com.example.ui.components.BlockingAnalyticsCard
import com.example.ui.components.ConsistencyHeatmapGrid
import com.example.ui.components.DailyDisciplineScoreCard
import com.example.ui.components.DailySubjectSummaryCard
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.EmptyAnalyticsStateCard
import com.example.ui.components.HorizontalRankingChart
import com.example.ui.components.InstalledAppIcon
import com.example.ui.components.InteractiveDonutChart
import com.example.ui.components.InteractiveDualBarChart
import com.example.ui.components.InteractiveSmoothLineChart
import com.example.ui.components.MetricTile
import com.example.ui.components.PrecisionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SubjectStackedBarChartCard
import com.example.ui.components.resolveAnalyticsColor
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MidnightElevated
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.TurquoiseAccent
import com.example.ui.theme.WarningAmber

@Composable
internal fun AppUsageAnalyticsTab(
    data: AppUsageAnalyticsData,
    range: AnalyticsDateRange,
    onCycleCategory: (packageName: String, current: AppUsageCategory) -> Unit,
    onToggleBlock: (RankedAppUsageItem) -> Unit,
    onGrantUsageAccess: () -> Unit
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
                    title = "App Usage Telemetry Offline",
                    body = "Grant Android Usage Access to inspect real app durations, launch counts, daily limit consumption, and per-app distraction categories.",
                    accentColor = WarningAmber,
                    actionLabel = "Grant Usage Access",
                    onAction = onGrantUsageAccess
                )
            }
            return@LazyColumn
        }

        // Highlights: Most Distracting & Most Frequently Opened
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val topDist = data.mostDistractingApps.firstOrNull()
                val topOpen = data.mostOpenedApps.firstOrNull()
                MetricTile(
                    title = "Top Distraction",
                    value = topDist?.appLabel?.take(11) ?: "None",
                    subtitle = topDist?.let { formatDurationShort(it.totalTimeMs) } ?: "0 distracting apps",
                    icon = Icons.Filled.Block,
                    accentColor = DangerRed,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "Most Opened",
                    value = topOpen?.appLabel?.take(11) ?: "None",
                    subtitle = topOpen?.let { "${it.launchCount} launches" } ?: "0 opens",
                    icon = Icons.Filled.Smartphone,
                    accentColor = CyanAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Horizontal Usage Distribution Chart
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Top App Usage Distribution (${range.shortLabel})",
                    subtitle = "Tap any bar to inspect duration & share %"
                )
                Spacer(Modifier.height(10.dp))
                HorizontalRankingChart(
                    points = data.topAppDistribution,
                    barColor = CyanAccent,
                    seriesLabel = "Foreground Duration (${range.shortLabel})",
                    unitSuffix = "m",
                    emptyMessage = "No foreground app usage recorded in this window."
                )
            }
        }

        // Weekly App Usage Comparison
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Weekly App Comparison",
                    subtitle = "Top 5 apps — this week vs prior week (Room)"
                )
                Spacer(Modifier.height(10.dp))
                InteractiveDualBarChart(
                    points = data.weeklyComparisonPoints,
                    primaryLabel = "This Week",
                    secondaryLabel = "Prior Week",
                    primaryColor = CyanAccent,
                    secondaryColor = WarningAmber,
                    stacked = false,
                    emptyMessage = "Collecting weekly app history."
                )
            }
        }

        // Ranked Applications List with 1-Tap Category Override
        item {
            SectionHeader(
                title = "Ranked Applications (${data.rankedApps.size})",
                subtitle = "Tap any category chip to switch Productive / Neutral / Distracting"
            )
        }

        if (data.rankedApps.isEmpty()) {
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No foreground app usage detected in this ${range.shortLabel} window yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val maxMs = data.rankedApps.maxOfOrNull { it.totalTimeMs }?.coerceAtLeast(1L) ?: 1L
            items(data.rankedApps.take(20), key = { it.packageName }) { item ->
                val catColor = when (item.category) {
                    AppUsageCategory.PRODUCTIVE -> ProductivityGreen
                    AppUsageCategory.NEUTRAL -> CyanAccent
                    AppUsageCategory.DISTRACTING -> DangerRed
                }
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InstalledAppIcon(
                            packageName = item.packageName,
                            appLabel = item.appLabel,
                            size = 42.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.appLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.launchCount} opens • avg ${formatDurationShort(item.averageSessionMs)}" +
                                    if (item.dailyLimitMinutes > 0L) " • limit ${item.dailyLimitMinutes}m (${item.limitConsumptionPercent ?: 0}%)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatDurationShort(item.totalTimeMs),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${item.sharePercent}%",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    AnimatedLinearProgressBar(
                        progress = (item.totalTimeMs.toFloat() / maxMs.toFloat()).coerceIn(0.03f, 1f),
                        color = catColor,
                        height = 5.dp
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .clickable { onCycleCategory(item.packageName, item.category) }
                                .testTag("app_category_chip_${item.packageName}"),
                            color = catColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, catColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${item.category.label}${if (item.isManualOverride) " • Custom" else " • Auto"} ↻",
                                style = MaterialTheme.typography.labelSmall,
                                color = catColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        IconButton(
                            onClick = { onToggleBlock(item) },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = if (item.isBlocked) "Unblock ${item.appLabel}" else "Block ${item.appLabel}",
                                tint = if (item.isBlocked) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NeetAnalyticsTab(
    data: NeetAnalyticsData,
    subjectStudy: SubjectStudyAnalyticsData,
    range: AnalyticsDateRange
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Prominent 4-Subject Stacked Bar Chart & Daily Subject Breakdown
        item {
            SubjectStackedBarChartCard(data = subjectStudy)
        }
        item {
            DailySubjectSummaryCard(summary = subjectStudy.todaySummary)
        }

        // Top NEET Study & Mock Accuracy KPIs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "NEET Study (${range.shortLabel})",
                        value = formatMinutesShort(data.totalStudyMinutes),
                        subtitle = "P:${formatMinutesShort(data.physicsMinutes)} C:${formatMinutesShort(data.chemistryMinutes)}",
                        icon = Icons.Filled.Timer,
                        accentColor = TurquoiseAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "Syllabus Mastery",
                        value = "${data.masteredChapters}/${data.totalChapters}",
                        subtitle = "🟡 ${data.exposedChapters} Exp • 🔴 ${data.unexposedChapters} Unexp",
                        icon = Icons.Filled.School,
                        accentColor = ProductivityGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        title = "MCQs / Accuracy",
                        value = if (data.accuracyPercent != null) "${data.accuracyPercent}%" else "—",
                        subtitle = if (data.mockTestsCount > 0) {
                            "${data.mcqsAttempted} Qs (${data.correctAnswers}✓ / ${data.incorrectAnswers}✗)"
                        } else {
                            "Log a mock test to track"
                        },
                        icon = Icons.Filled.Quiz,
                        accentColor = CyanAccent,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        title = "Revision Depth",
                        value = "${data.revisionCompletionPercent}%",
                        subtitle = "${data.totalRevisionsLogged} chapter revisions",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Syllabus Mastery Status Donut (Preserving UNEXPOSED / EXPOSED / MASTERED — separate from study hours!)
        item {
            val masterySlices = buildList {
                if (data.masteredChapters > 0) add(DonutSlice("Mastered", data.masteredChapters.toFloat(), "GREEN"))
                if (data.exposedChapters > 0) add(DonutSlice("Exposed", data.exposedChapters.toFloat(), "AMBER"))
                if (data.unexposedChapters > 0) add(DonutSlice("Unexposed", data.unexposedChapters.toFloat(), "RED"))
            }
            PrecisionCard(modifier = Modifier.fillMaxWidth(), accentGlow = TurquoiseAccent) {
                SectionHeader(
                    title = "Official Syllabus Mastery Status",
                    subtitle = "Mastery is tracked independently of study hours (UNEXPOSED / EXPOSED / MASTERED)"
                )
                Spacer(Modifier.height(12.dp))
                InteractiveDonutChart(
                    slices = masterySlices,
                    centerValue = "${data.masteredChapters}/${data.totalChapters}",
                    centerLabel = "MASTERED",
                    unitSuffix = " ch",
                    emptyMessage = "Official NEET UG 2026 syllabus syncing."
                )
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ClassProgressTile("Class 11", data.class11Progress.weightedPercent, "${data.class11Progress.masteredCount}/${data.class11Progress.totalChapters} mastered", CyanAccent, Modifier.weight(1f))
                    ClassProgressTile("Class 12", data.class12Progress.weightedPercent, "${data.class12Progress.masteredCount}/${data.class12Progress.totalChapters} mastered", TurquoiseAccent, Modifier.weight(1f))
                }
            }
        }

        // Subject-Wise Study & Chapter Progress Breakdown (Physics, Chemistry, Botany, Zoology)
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Subject-Wise Comparison",
                    subtitle = "Physics, Chemistry, Botany & Zoology hours + chapter mastery"
                )
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    data.subjectSummaries.forEach { subj ->
                        val color = resolveAnalyticsColor(subj.colorKey)
                        val weighted = if (subj.totalChapters == 0) 0f else {
                            (subj.masteredCount + subj.exposedCount * 0.5f) / subj.totalChapters.toFloat()
                        }
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(subj.subjectName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${formatMinutesShort(subj.studyMinutes)} • 🟢${subj.masteredCount} 🟡${subj.exposedCount} 🔴${subj.unexposedCount}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            AnimatedLinearProgressBar(
                                progress = weighted.coerceIn(0f, 1f),
                                color = color,
                                height = 6.dp
                            )
                        }
                    }
                }
            }
        }

        // Weekly & Monthly Study-Hour Trend
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Weekly NEET Study Trend",
                    subtitle = "Physics, Chemistry & Biology focused study minutes"
                )
                Spacer(Modifier.height(10.dp))
                InteractiveSmoothLineChart(
                    points = data.weeklyStudyTrend,
                    lineColor = TurquoiseAccent,
                    seriesLabel = "NEET Study Minutes",
                    emptyMessage = "Log subject-tagged focus sessions to chart weekly NEET study hours."
                )
            }
        }

        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Monthly Study Volume",
                    subtitle = "4-week NEET preparation momentum"
                )
                Spacer(Modifier.height(10.dp))
                InteractiveSmoothLineChart(
                    points = data.monthlyStudyTrend,
                    lineColor = CyanAccent,
                    seriesLabel = "Weekly Study Volume",
                    emptyMessage = "No monthly NEET study sessions recorded yet."
                )
            }
        }

        // Mock Test Accuracy Trend
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Mock Test Accuracy Trend",
                    subtitle = "Strictly derived from logged NEET mock exams"
                )
                Spacer(Modifier.height(10.dp))
                InteractiveSmoothLineChart(
                    points = data.accuracyTrend,
                    lineColor = ProductivityGreen,
                    seriesLabel = "Mock Accuracy",
                    unitSuffix = "%",
                    thresholdValue = 85f,
                    thresholdLabel = "Target",
                    thresholdColor = CyanAccent,
                    maxScaleOverride = 100f,
                    emptyMessage = "Log mock tests in the NEET Study tab to chart your accuracy trajectory."
                )
            }
        }

        // Revision Consistency Heatmap
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "NEET Revision Consistency Heatmap",
                    subtitle = "Last 35 days of NEET subject study activity"
                )
                Spacer(Modifier.height(10.dp))
                ConsistencyHeatmapGrid(
                    cells = data.revisionHeatmap35d,
                    accentColor = TurquoiseAccent,
                    unitLabel = "min"
                )
            }
        }

        // Priority Weak / Unexposed Chapters
        if (data.weakChapters.isNotEmpty()) {
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth(), borderColor = DangerRed.copy(alpha = 0.35f)) {
                    SectionHeader(
                        title = "Priority Weak & Unexposed Chapters",
                        subtitle = "Chapters needing immediate NCERT coverage or revision"
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        data.weakChapters.forEach { wc ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(wc.chapterName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "Class ${wc.classLevel} ${wc.subjectName} • ${wc.revisionCount} revisions",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DataProvenanceBadge(
                                    label = "${wc.status.indicator} ${wc.status.label}",
                                    accentColor = if (wc.status.key == "UNEXPOSED") DangerRed else WarningAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClassProgressTile(
    title: String,
    pct: Int,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MidnightElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                AnimatedIntCounter(
                    targetValue = pct,
                    formatter = { "$it%" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.height(6.dp))
            AnimatedLinearProgressBar(
                progress = (pct / 100f).coerceIn(0f, 1f),
                color = accent,
                height = 5.dp
            )
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun DisciplineAnalyticsTab(
    data: DisciplineAnalyticsData,
    blockingAnalytics: BlockingAnalyticsSummary,
    globalStrictMode: Boolean,
    onGrantUsageAccess: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Daily Discipline Score Card
        item {
            DailyDisciplineScoreCard(
                result = data.currentScore,
                onGrantUsageAccess = onGrantUsageAccess
            )
        }

        // Weekly Discipline Score Trend
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "7-Day Discipline Score Trend",
                    subtitle = "Computed daily from real screen budget, focus & restraint logs"
                )
                Spacer(Modifier.height(10.dp))
                InteractiveSmoothLineChart(
                    points = data.weeklyScoreTrend,
                    lineColor = ProductivityGreen,
                    seriesLabel = "Discipline Score",
                    unitSuffix = " pts",
                    thresholdValue = 80f,
                    thresholdLabel = "Elite Bar",
                    thresholdColor = CyanAccent,
                    maxScaleOverride = 100f,
                    emptyMessage = "Enable Usage Access and log focus sessions to chart your 7-day discipline score."
                )
            }
        }

        // 5-Pillar Target Completion Breakdown
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Discipline Pillar Breakdown",
                    subtitle = "Real-time completion across all 5 control dimensions"
                )
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DisciplineBarRow("Focus Target Completion", data.focusTargetCompletionPct, ProductivityGreen)
                    DisciplineBarRow("NEET Study Target", data.studyTargetCompletionPct, TurquoiseAccent)
                    DisciplineBarRow("Screen-Time Control", data.screenTimeControlPct ?: 0, CyanAccent, unavailable = data.screenTimeControlPct == null)
                    DisciplineBarRow("Today's Habit Completion", data.habitCompletionPct, WarningAmber)
                    DisciplineBarRow("App-Blocking Consistency", data.appBlockingConsistencyPct, ProductivityGreen)
                }
            }
        }

        // Factor Attribution Explaining Score Drivers
        item {
            PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "What Drove Your Score Today",
                    subtitle = "Transparent causal breakdown — zero guesswork"
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    data.factors.forEach { factor ->
                        val color = when (factor.impact) {
                            "+" -> ProductivityGreen
                            "-" -> DangerRed
                            else -> WarningAmber
                        }
                        Surface(
                            color = MidnightElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = color.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Text(
                                            text = factor.impact,
                                            fontFamily = MonoFontFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = color
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(factor.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(factor.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Existing App Blocker Enforcement & Audit Analytics Card
        item {
            BlockingAnalyticsCard(
                analytics = blockingAnalytics,
                globalStrictMode = globalStrictMode
            )
        }
    }
}

@Composable
private fun DisciplineBarRow(
    label: String,
    percent: Int,
    color: androidx.compose.ui.graphics.Color,
    unavailable: Boolean = false
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            if (unavailable) {
                Text(
                    text = "Grant Usage Access",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = WarningAmber
                )
            } else {
                AnimatedIntCounter(
                    targetValue = percent,
                    formatter = { "$it%" },
                    style = MaterialTheme.typography.labelSmall,
                    color = color
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        AnimatedLinearProgressBar(
            progress = if (unavailable) 0f else (percent / 100f).coerceIn(0f, 1f),
            color = color,
            height = 5.dp
        )
    }
}
