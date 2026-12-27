package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.analytics.StudyDayClock
import com.example.data.StudyScheduleResolver
import com.example.data.UiState
import com.example.device.UsageStatsEngine
import com.example.device.formatDurationShort
import com.example.device.formatMinutesShort
import com.example.ui.RegenerationViewModel
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DailyDisciplineScoreCard
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.InteractiveDualBarChart
import com.example.ui.components.MidnightBackdrop
import com.example.ui.components.MidnightShimmerCard
import com.example.ui.components.PrecisionCard
import com.example.ui.components.PulsingHeartAppIcon
import com.example.ui.components.RegenerationIcons
import com.example.ui.components.StaggeredReveal
import com.example.ui.components.StudyLeaderboardCard
import com.example.ui.components.SubjectStackedBarChartCard
import com.example.ui.components.subjectColor
import com.example.ui.components.tactileClickable
import com.example.ui.theme.AppEditionTheme
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: RegenerationViewModel,
    onNavigateToFocusTab: (Int) -> Unit,
    onNavigateToNeetTab: (Int) -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToFocusAnalytics: () -> Unit = onNavigateToAnalytics,
    scrollToTopTrigger: Int = 0,
    scrollToHabitsTrigger: Int = 0
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.focusSessionsState.collectAsStateWithLifecycle()
    val effectiveSessions by viewModel.effectiveFocusSessions.collectAsStateWithLifecycle()
    val testsState by viewModel.neetTestsState.collectAsStateWithLifecycle()
    val blockEventsState by viewModel.blockEventsState.collectAsStateWithLifecycle()
    val deviceUsage by viewModel.deviceUsage.collectAsStateWithLifecycle()
    val disciplineScore by viewModel.dailyDisciplineScore.collectAsStateWithLifecycle()
    val a11yEnabled by viewModel.accessibilityEnabled.collectAsStateWithLifecycle()
    val blockerDiagnostics by viewModel.blockerDiagnostics.collectAsStateWithLifecycle()
    val globalStrictMode by viewModel.globalStrictMode.collectAsStateWithLifecycle()
    val blockingAnalytics by viewModel.blockingAnalytics.collectAsStateWithLifecycle()
    val deepLock by viewModel.deepLock.collectAsStateWithLifecycle()
    val deepLockRemSec by viewModel.deepLockRemainingSec.collectAsStateWithLifecycle()
    val focusTimer by viewModel.focusTimer.collectAsStateWithLifecycle()
    val aiBriefState by viewModel.aiBriefState.collectAsStateWithLifecycle()
    val analytics by viewModel.advancedAnalytics.collectAsStateWithLifecycle()
    val habits by viewModel.dailyHabits.collectAsStateWithLifecycle()
    val scheduledSessions by viewModel.scheduledSessions.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val sessions = effectiveSessions
    val mockTests = (testsState as? UiState.Success)?.data.orEmpty()
    val blockEvents = (blockEventsState as? UiState.Success)?.data.orEmpty()

    val todayIso by viewModel.currentStudyDayIso.collectAsStateWithLifecycle()
    val displayDate = remember(todayIso) {
        SimpleDateFormat("EEE, dd MMM", Locale.US)
            .format(Date(StudyDayClock.startOfStudyDayMillis(0)))
            .uppercase(Locale.US)
    }
    val nextScheduled = remember(scheduledSessions) {
        StudyScheduleResolver.findNextUpcoming(scheduledSessions)
    }

    var showAddHabitDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val motion = com.example.ui.components.LocalMotionSettings.current
    val edition = LocalEditionTheme.current

    val habitsItemIndex = 10 +
        (if (profileState is UiState.Loading && sessionsState is UiState.Loading) 1 else 0) +
        (if (deepLock.active) 1 else 0) +
        (if (focusTimer.running) 1 else 0)

    androidx.compose.runtime.LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            if (motion.reduceMotion) listState.scrollToItem(0)
            else listState.animateScrollToItem(0)
        }
    }
    androidx.compose.runtime.LaunchedEffect(scrollToHabitsTrigger) {
        if (scrollToHabitsTrigger > 0) {
            if (motion.reduceMotion) listState.scrollToItem(habitsItemIndex)
            else listState.animateScrollToItem(habitsItemIndex)
        }
    }

    val cautionAccent = edition.bevelHighlightColor ?: edition.tertiaryAccent

    MidnightBackdrop(glowColor = edition.primaryAccent) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Executive Midnight Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PulsingHeartAppIcon(
                            size = 38.dp,
                            cornerRadius = 11.dp,
                            glowColor = if (edition.edition == AppEditionTheme.REGENERATION_CORE) edition.dangerAccent else edition.primaryAccent
                        )
                        Column {
                            Text(
                                text = displayDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = edition.secondaryAccent
                            )
                            Text(
                                text = "REGENERATION",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, edition.tertiaryAccent.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = RegenerationIcons.Streak,
                                    contentDescription = "Focus streak",
                                    tint = edition.tertiaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                AnimatedIntCounter(
                                    targetValue = analytics.focus.currentStreakDays,
                                    formatter = { "${it}d" },
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.refreshDeviceTelemetry(context) },
                            modifier = Modifier.testTag("home_refresh_telemetry_button")
                        ) {
                            Icon(
                                imageVector = RegenerationIcons.Refresh,
                                contentDescription = "Refresh device telemetry",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DataProvenanceBadge(
                        label = if (deviceUsage.hasPermission) "LIVE DEVICE TELEMETRY" else "TELEMETRY SYNC REQUIRED",
                        accentColor = if (deviceUsage.hasPermission) edition.primaryAccent else edition.tertiaryAccent,
                        pulseLive = deviceUsage.hasPermission
                    )
                    DataProvenanceBadge(
                        label = "BLOCKER: ${blockerDiagnostics.status.badgeLabel}",
                        accentColor = com.example.ui.components.blockerStatusAccentColor(blockerDiagnostics.status),
                        pulseLive = blockerDiagnostics.status == com.example.blocker.BlockerEnforcementStatus.ACTIVE,
                        modifier = Modifier.tactileClickable { onNavigateToFocusTab(2) }
                    )
                }
            }

            if (profileState is UiState.Loading && sessionsState is UiState.Loading) {
                item { MidnightShimmerCard(height = 128.dp) }
            }

            // Live Active Deep Lock / Focus Banner (only when active)
            if (deepLock.active) {
                item {
                    val hrs = deepLockRemSec / 3600
                    val mins = (deepLockRemSec % 3600) / 60
                    val secs = deepLockRemSec % 60
                    PrecisionCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                        borderColor = edition.dangerAccent.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToFocusTab(1) }
                            .testTag("home_active_deeplock_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Lock, contentDescription = "Deep Lock active", tint = edition.dangerAccent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("DEEP LOCK ACTIVE", style = MaterialTheme.typography.labelSmall, color = edition.dangerAccent)
                                    Text(
                                        "${deepLock.lockedPackages.size} apps locked • ${deepLock.interruptions} blocked",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                            Text(
                                text = String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs),
                                fontFamily = MonoFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            if (focusTimer.running) {
                item {
                    val m = focusTimer.remainingSeconds / 60
                    val s = focusTimer.remainingSeconds % 60
                    val subjAccent = focusTimer.selectedSubject?.let { subjectColor(it) } ?: edition.primaryAccent
                    val subjLabel = focusTimer.selectedSubject?.displayName?.uppercase(Locale.US) ?: "FOCUS"
                    PrecisionCard(
                        containerColor = subjAccent.copy(alpha = 0.14f),
                        borderColor = subjAccent.copy(alpha = 0.58f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToFocusTab(0) }
                            .testTag("home_active_focus_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        focusTimer.onBreak -> "RECOVERY BREAK"
                                        focusTimer.paused -> "PAUSED • $subjLabel"
                                        else -> "ACTIVE FOCUS • $subjLabel"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subjAccent
                                )
                                Text(
                                    text = focusTimer.selectedChapterName.ifBlank { focusTimer.taskTitle },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", m, s),
                                fontFamily = MonoFontFamily,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = subjAccent
                            )
                        }
                    }
                }
            }

            // 1. DAILY DISCIPLINE SCORE
            item {
                StaggeredReveal(revealKey = "home_card_1", index = 0) {
                    DailyDisciplineScoreCard(
                        result = disciplineScore,
                        onGrantUsageAccess = { UsageStatsEngine.openUsageAccessSettings(context) }
                    )
                }
            }

            // 2. SCREEN-TIME OVERVIEW
            item {
                StaggeredReveal(revealKey = "home_card_2", index = 1) {
                val st = analytics.screenTime
                if (!st.hasUsagePermission) {
                    PrecisionCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_metric_screentime"),
                        borderColor = cautionAccent.copy(alpha = 0.45f),
                        accentGlow = cautionAccent
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = "Usage Access required", tint = cautionAccent, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.device_sync_unavailable_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.device_sync_unavailable_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { UsageStatsEngine.openUsageAccessSettings(context) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("home_grant_usage_access_button")
                            ) { Text("Grant Usage Access") }
                            OutlinedButton(
                                onClick = { viewModel.refreshDeviceTelemetry(context) },
                                modifier = Modifier.height(48.dp)
                            ) { Text("Verify Sync") }
                        }
                    }
                } else {
                    val totalSafe = st.todayTotalMs.coerceAtLeast(1L)
                    val prodWeight = (st.productiveMs.toFloat() / totalSafe).coerceIn(0f, 1f)
                    val neutWeight = (st.neutralMs.toFloat() / totalSafe).coerceIn(0f, 1f)
                    val distWeight = (st.distractingMs.toFloat() / totalSafe).coerceIn(0f, 1f)
                    val overLimit = (st.todayTotalMs / 60_000L) > st.dailyLimitMinutes
                    val deltaStr = st.yesterdayDeltaPercent?.let { d ->
                        val sign = if (d >= 0) "+" else ""
                        "$sign$d% vs yesterday"
                    } ?: "Limit ${formatMinutesShort(st.dailyLimitMinutes)}"

                    PrecisionCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactileClickable(onClick = onNavigateToAnalytics)
                            .testTag("home_metric_screentime"),
                        borderColor = (if (overLimit) edition.dangerAccent else edition.primaryAccent).copy(alpha = 0.45f),
                        accentGlow = if (overLimit) edition.dangerAccent else edition.primaryAccent
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Smartphone, contentDescription = "Screen Time", tint = edition.secondaryAccent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("SCREEN-TIME OVERVIEW", style = MaterialTheme.typography.labelSmall, color = edition.secondaryAccent)
                            }
                            DataProvenanceBadge(label = "REAL TELEMETRY", accentColor = edition.primaryAccent, pulseLive = true)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                AnimatedIntCounter(
                                    targetValue = (st.todayTotalMs / 60_000L).toInt(),
                                    formatter = { mins ->
                                        if (mins == 0 && st.todayTotalMs > 0L) formatDurationShort(st.todayTotalMs)
                                        else formatMinutesShort(mins.toLong())
                                    },
                                    fontFamily = MonoFontFamily,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (overLimit) edition.dangerAccent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$deltaStr • Limit ${formatMinutesShort(st.dailyLimitMinutes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (overLimit) edition.dangerAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${st.todayUnlocks} unlocks • ${st.todayPickups} pickups",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (st.hasNotificationPermission) "${st.todayNotifications} notifications" else "Notif access off",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(edition.metallicSurface)
                        ) {
                            if (prodWeight > 0.01f) {
                                Box(modifier = Modifier.weight(prodWeight).height(7.dp).background(edition.primaryAccent))
                            }
                            if (neutWeight > 0.01f) {
                                Box(modifier = Modifier.weight(neutWeight).height(7.dp).background(cautionAccent))
                            }
                            if (distWeight > 0.01f) {
                                Box(modifier = Modifier.weight(distWeight).height(7.dp).background(edition.dangerAccent))
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Prod ${formatDurationShort(st.productiveMs)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = edition.primaryAccent)
                            Text("Neutral ${formatDurationShort(st.neutralMs)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = cautionAccent)
                            Text("Distract ${formatDurationShort(st.distractingMs)}", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = edition.dangerAccent)
                        }
                    }
                }
                }
            }

            // 3. FOCUS PERFORMANCE
            item {
                StaggeredReveal(revealKey = "home_card_3", index = 2) {
                val f = analytics.focus
                val goalRatio = (f.todayFocusMinutes.toFloat() / f.dailyTargetMinutes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                PrecisionCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactileClickable { onNavigateToFocusTab(0) }
                        .testTag("home_metric_focus"),
                    borderColor = edition.primaryAccent.copy(alpha = 0.45f),
                    accentGlow = edition.primaryAccent
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Timer, contentDescription = "Focus Performance", tint = edition.secondaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("FOCUS PERFORMANCE", style = MaterialTheme.typography.labelSmall, color = edition.secondaryAccent)
                        }
                        Text("Open Timer →", style = MaterialTheme.typography.labelMedium, color = cautionAccent)
                    }
                    Spacer(Modifier.height(9.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressRing(
                            progress = goalRatio,
                            ringColor = edition.primaryAccent,
                            secondaryRingColor = edition.secondaryAccent,
                            strokeWidth = 7.dp,
                            size = 74.dp
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AnimatedIntCounter(
                                    targetValue = (goalRatio * 100).toInt(),
                                    formatter = { "$it%" },
                                    fontFamily = MonoFontFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text("GOAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${formatMinutesShort(f.todayFocusMinutes)} / ${formatMinutesShort(f.dailyTargetMinutes)}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "7-day total: ${formatMinutesShort(f.weeklyFocusMinutes)} • Completion: ${f.completionPercent}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Streak: ${f.currentStreakDays}d (Best ${f.longestStreakDays}d) • Longest: ${f.longestSessionMinutes}m",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = cautionAccent
                            )
                        }
                    }
                }
                }
            }

            // 3B. COMPACT SUBJECT-WISE STUDY GRAPH (Physics, Chemistry, Botany, Zoology)
            item {
                StaggeredReveal(revealKey = "home_card_subject_study", index = 3) {
                    SubjectStackedBarChartCard(
                        data = analytics.subjectStudy,
                        compact = true,
                        onOpenFullAnalytics = onNavigateToFocusAnalytics
                    )
                }
            }

            // 3C. COMPETITIVE STUDY LEADERBOARD (Ideal & Mixed Benchmark Peers)
            item {
                StaggeredReveal(revealKey = "home_card_leaderboard", index = 4) {
                    StudyLeaderboardCard(
                        userDisplayName = profile?.displayName?.ifBlank { null } ?: viewModel.userDisplayName,
                        focusData = analytics.focus,
                        sessions = sessions,
                        disciplineScore = disciplineScore.score ?: 0,
                        onStartFocus = { onNavigateToFocusTab(0) }
                    )
                }
            }

            // 4. 7-DAY FOCUS VS SCREEN TIME GRAPH
            item {
                StaggeredReveal(revealKey = "home_card_4", index = 4) {
                PrecisionCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_focus_vs_screen_chart")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("7-DAY FOCUS VS SCREEN TIME", style = MaterialTheme.typography.labelSmall, color = edition.secondaryAccent)
                            Text(
                                text = "Daily deep work vs actual device usage",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Analytics →",
                            style = MaterialTheme.typography.labelMedium,
                            color = cautionAccent,
                            modifier = Modifier.clickable(onClick = onNavigateToAnalytics)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    InteractiveDualBarChart(
                        points = analytics.screenTime.screenVsFocus7Days,
                        primaryLabel = "Focus",
                        secondaryLabel = "Screen",
                        primaryColor = edition.primaryAccent,
                        secondaryColor = cautionAccent,
                        stacked = false,
                        emptyMessage = "Log a focus session or enable Usage Access to compare your 7-day Focus vs Screen Time."
                    )
                }
                }
            }

            // 5. IMMEDIATE EXECUTION CARD
            item {
                StaggeredReveal(revealKey = "home_card_5", index = 5) {
                ImmediateExecutionCard(
                    aiBriefState = aiBriefState,
                    onGenerateBrief = { viewModel.generateDailyDisciplineBrief() },
                    onQuickStartFocus = {
                        onNavigateToFocusTab(0)
                    },
                    onOpenDeepLock = { onNavigateToFocusTab(1) },
                    onOpenAiCoach = { onNavigateToNeetTab(2) }
                )
                }
            }

            // 6. NEXT SCHEDULED STUDY / FOCUS SESSION
            item {
                StaggeredReveal(revealKey = "home_card_6", index = 5) {
                NextScheduledSessionCard(
                    nextSession = nextScheduled,
                    allScheduledCount = scheduledSessions.size,
                    onLaunchNow = { sess ->
                        viewModel.launchScheduledSession(sess)
                        onNavigateToFocusTab(0)
                    },
                    onDeleteSession = { viewModel.deleteScheduledSession(it) },
                    onOpenScheduleDialog = { showScheduleDialog = true }
                )
                }
            }

            // 7. QUICK-ACCESS APP BLOCKER
            item {
                StaggeredReveal(revealKey = "home_card_7", index = 6) {
                QuickAccessAppBlockerCard(
                    a11yEnabled = a11yEnabled,
                    globalStrictMode = globalStrictMode,
                    blockingAnalytics = blockingAnalytics,
                    onOpenBlocker = { onNavigateToFocusTab(2) },
                    onOpenDeepLock = { onNavigateToFocusTab(1) },
                    onOpenA11ySettings = { UsageStatsEngine.openAccessibilitySettings(context) }
                )
                }
            }

            // 8. TODAY'S HABITS
            item {
                StaggeredReveal(revealKey = "home_card_8", index = 7) {
                TodaysHabitsCard(
                    habits = habits,
                    todayIso = todayIso,
                    onToggleHabit = { viewModel.toggleHabitToday(it) },
                    onDeleteHabit = { viewModel.deleteHabit(it) },
                    onOpenAddHabitDialog = { showAddHabitDialog = true }
                )
                }
            }

            // 9. NEET STUDY PROGRESS
            item {
                StaggeredReveal(revealKey = "home_card_9", index = 8) {
                NeetStudyProgressCard(
                    neet = analytics.neet,
                    onOpenNeetSyllabus = { onNavigateToNeetTab(0) }
                )
                }
            }

            // 10. RECENT ACTIVITY
            item {
                StaggeredReveal(revealKey = "home_card_10", index = 9) {
                RecentActivityCard(
                    sessions = sessions,
                    mockTests = mockTests,
                    blockEvents = blockEvents
                )
                }
            }
        }
    }

    if (showAddHabitDialog) {
        AddHabitDialog(
            onDismiss = { showAddHabitDialog = false },
            onSave = { title, category -> viewModel.addCustomHabit(title, category) }
        )
    }

    if (showScheduleDialog) {
        AddScheduledSessionDialog(
            onDismiss = { showScheduleDialog = false },
            onSave = { title, subject, startMin, durMin ->
                viewModel.addScheduledSession(title, subject, startMin, durMin, autoBlockApps = true)
            }
        )
    }
}
