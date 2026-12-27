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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.analytics.NeetAnalyticsData
import com.example.blocker.BlockingAnalyticsSummary
import com.example.data.BlockEventLog
import com.example.data.DailyHabit
import com.example.data.FocusSession
import com.example.data.NeetMockTest
import com.example.data.NextScheduledSessionInfo
import com.example.data.ScheduledStudySession
import com.example.device.formatMinutesShort
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.ui.AiBriefState
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.AnimatedLinearProgressBar
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.PrecisionCard
import com.example.ui.components.tactileClickable
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MidnightElevated
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.TurquoiseAccent
import com.example.ui.theme.WarningAmber

@Composable
internal fun ImmediateExecutionCard(
    aiBriefState: AiBriefState,
    onGenerateBrief: () -> Unit,
    onQuickStartFocus: () -> Unit,
    onOpenDeepLock: () -> Unit,
    onOpenAiCoach: () -> Unit
) {
    PrecisionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_immediate_execution_card"),
        borderColor = CyanAccent.copy(alpha = 0.42f),
        accentGlow = CyanAccent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Immediate Execution",
                    tint = CyanAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "IMMEDIATE EXECUTION",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanAccent
                    )
                    Text(
                        text = "AI Discipline Brief & Quick Launch",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            FilledTonalButton(
                onClick = onGenerateBrief,
                enabled = aiBriefState !is AiBriefState.Loading && aiBriefState !is AiBriefState.Streaming,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("home_generate_ai_brief_button")
            ) {
                Text(
                    text = if (aiBriefState is AiBriefState.Idle) "Analyze" else "Refresh",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (aiBriefState) {
            is AiBriefState.Idle -> Text(
                text = "Generate a crisp 3-point strategy brief grounded strictly in your real telemetry, focus blocks, blocker audits, and NEET syllabus gaps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            is AiBriefState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CyanAccent)
                Spacer(Modifier.width(10.dp))
                Text("Synthesizing real discipline & NEET telemetry...", style = MaterialTheme.typography.bodySmall)
            }
            is AiBriefState.Streaming -> Text(aiBriefState.text, style = MaterialTheme.typography.bodyMedium)
            is AiBriefState.Success -> Text(aiBriefState.text, style = MaterialTheme.typography.bodyMedium)
            is AiBriefState.Error -> Text(aiBriefState.message, style = MaterialTheme.typography.bodySmall, color = DangerRed)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onQuickStartFocus,
                modifier = Modifier
                    .weight(1.2f)
                    .height(48.dp)
                    .testTag("home_action_focus"),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = "Start Focus", modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("50m Focus", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenDeepLock,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("home_action_deeplock"),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = "Deep Lock", tint = DangerRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Deep Lock", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenAiCoach,
                modifier = Modifier
                    .weight(0.95f)
                    .height(48.dp)
                    .testTag("home_action_aicoach"),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Coach", tint = CyanAccent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Coach", maxLines = 1)
            }
        }
    }
}

@Composable
internal fun NextScheduledSessionCard(
    nextSession: NextScheduledSessionInfo?,
    allScheduledCount: Int,
    onLaunchNow: (ScheduledStudySession) -> Unit,
    onDeleteSession: (String) -> Unit,
    onOpenScheduleDialog: () -> Unit
) {
    PrecisionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_next_session_card"),
        borderColor = TurquoiseAccent.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CalendarToday, contentDescription = "Next session", tint = TurquoiseAccent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("NEXT SCHEDULED SESSION", style = MaterialTheme.typography.labelSmall, color = TurquoiseAccent)
                    Text(
                        text = if (allScheduledCount > 0) "$allScheduledCount planned block(s)" else "Local Study Planner",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(
                onClick = onOpenScheduleDialog,
                modifier = Modifier.testTag("home_add_schedule_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Schedule study session", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Schedule")
            }
        }

        Spacer(Modifier.height(8.dp))

        if (nextSession == null) {
            Text(
                text = "No study blocks scheduled yet. Schedule a NEET chapter or deep focus block with automatic app blocking.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val s = nextSession.session
            Surface(
                color = MidnightElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${s.subjectTag} • ${s.formattedStartTime()} • ${s.durationMinutes}m" +
                                    if (s.autoBlockApps) " • Shield ON" else "",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DataProvenanceBadge(label = nextSession.startsInLabel, accentColor = TurquoiseAccent)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onLaunchNow(s) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_launch_scheduled_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Launch scheduled session", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Launch Protected")
                        }
                        IconButton(onClick = { onDeleteSession(s.id) }) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Remove scheduled session",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickAccessAppBlockerCard(
    a11yEnabled: Boolean,
    globalStrictMode: Boolean,
    blockingAnalytics: BlockingAnalyticsSummary,
    onOpenBlocker: () -> Unit,
    onOpenDeepLock: () -> Unit,
    onOpenA11ySettings: () -> Unit
) {
    val accent = if (a11yEnabled) ProductivityGreen else WarningAmber
    PrecisionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_quick_blocker_card"),
        borderColor = accent.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Shield, contentDescription = "App Blocker", tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("QUICK-ACCESS APP BLOCKER", style = MaterialTheme.typography.labelSmall, color = accent)
                    Text(
                        text = if (a11yEnabled) {
                            "${blockingAnalytics.activeBlockedAppsCount} restricted • ${blockingAnalytics.totalBlockInterceptions} blocked"
                        } else {
                            "Enable Accessibility shield to enforce rules"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (globalStrictMode) {
                DataProvenanceBadge(label = "STRICT", accentColor = DangerRed)
            }
        }
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onOpenBlocker,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("home_action_blocker")
            ) {
                Icon(Icons.Filled.Block, contentDescription = "App Blocker", modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Manage Apps", maxLines = 1)
            }
            OutlinedButton(
                onClick = if (a11yEnabled) onOpenDeepLock else onOpenA11ySettings,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("home_blocker_status_badge")
            ) {
                Icon(
                    if (a11yEnabled) Icons.Filled.Lock else Icons.Filled.Shield,
                    contentDescription = "Lock or Enable Shield",
                    tint = if (a11yEnabled) DangerRed else WarningAmber,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (a11yEnabled) "Deep Lock" else "Enable Shield", maxLines = 1)
            }
        }
    }
}

@Composable
internal fun TodaysHabitsCard(
    habits: List<DailyHabit>,
    todayIso: String,
    onToggleHabit: (String) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onOpenAddHabitDialog: () -> Unit
) {
    val completedCount = habits.count { it.isCompletedOn(todayIso) }
    val pct = if (habits.isEmpty()) 0 else (completedCount * 100 / habits.size)

    PrecisionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_habits_card"),
        borderColor = ProductivityGreen.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("TODAY'S HABITS", style = MaterialTheme.typography.labelSmall, color = ProductivityGreen)
                Text(
                    text = "$completedCount of ${habits.size} completed ($pct%)",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(
                onClick = onOpenAddHabitDialog,
                modifier = Modifier.testTag("home_add_habit_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add habit", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
        Spacer(Modifier.height(6.dp))
        AnimatedLinearProgressBar(
            progress = if (habits.isEmpty()) 0f else (completedCount.toFloat() / habits.size.toFloat()),
            color = ProductivityGreen,
            height = 4.dp
        )
        Spacer(Modifier.height(8.dp))

        if (habits.isEmpty()) {
            Text(
                text = "Add daily discipline habits to track consistency inside your Analytics dashboard.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val motion = LocalMotionSettings.current
            val haptic = LocalHapticFeedback.current
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                habits.forEach { habit ->
                    val done = habit.isCompletedOn(todayIso)
                    val rowBg by animateColorAsState(
                        targetValue = if (done) ProductivityGreen.copy(alpha = 0.11f) else MidnightElevated,
                        animationSpec = if (motion.reduceMotion) tween(0) else tween(240),
                        label = "habit_bg_${habit.id}"
                    )
                    val rowBorder by animateColorAsState(
                        targetValue = if (done) ProductivityGreen.copy(alpha = 0.48f) else MaterialTheme.colorScheme.outlineVariant,
                        animationSpec = if (motion.reduceMotion) tween(0) else tween(240),
                        label = "habit_border_${habit.id}"
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactileClickable {
                                triggerMilestoneHaptic(haptic, motion, strong = false)
                                onToggleHabit(habit.id)
                            }
                            .testTag("home_habit_${habit.id}"),
                        color = rowBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, rowBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = if (done) "Completed" else "Incomplete",
                                tint = if (done) ProductivityGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = habit.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = habit.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (habits.size > 1) {
                                IconButton(
                                    onClick = { onDeleteHabit(habit.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete habit",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NeetStudyProgressCard(
    neet: NeetAnalyticsData,
    onOpenNeetSyllabus: () -> Unit
) {
    val weightedPct = if (neet.totalChapters == 0) 0 else {
        (((neet.masteredChapters + neet.exposedChapters * 0.5f) / neet.totalChapters.toFloat()) * 100f).toInt()
    }
    PrecisionCard(
        modifier = Modifier
            .fillMaxWidth()
            .tactileClickable(onClick = onOpenNeetSyllabus)
            .testTag("home_metric_neet"),
        borderColor = TurquoiseAccent.copy(alpha = 0.4f),
        accentGlow = TurquoiseAccent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.School, contentDescription = "NEET Study Progress", tint = TurquoiseAccent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("NEET STUDY PROGRESS", style = MaterialTheme.typography.labelSmall, color = TurquoiseAccent)
            }
            Text("Syllabus →", style = MaterialTheme.typography.labelMedium, color = CyanAccent)
        }
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressRing(
                progress = weightedPct / 100f,
                ringColor = TurquoiseAccent,
                secondaryRingColor = ProductivityGreen,
                strokeWidth = 7.dp,
                size = 74.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedIntCounter(
                        targetValue = weightedPct,
                        formatter = { "$it%" },
                        fontFamily = MonoFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text("NEET", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "🟢 ${neet.masteredChapters} Mastered • 🟡 ${neet.exposedChapters} Exposed • 🔴 ${neet.unexposedChapters} Unexposed",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ClassBarMini("Class 11", neet.class11Progress.weightedPercent, CyanAccent)
                ClassBarMini("Class 12", neet.class12Progress.weightedPercent, TurquoiseAccent)
            }
        }
    }
}

@Composable
private fun ClassBarMini(label: String, pct: Int, color: androidx.compose.ui.graphics.Color) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AnimatedIntCounter(
                targetValue = pct,
                formatter = { "$it%" },
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
        Spacer(Modifier.height(3.dp))
        AnimatedLinearProgressBar(
            progress = (pct / 100f).coerceIn(0f, 1f),
            color = color,
            height = 4.dp
        )
    }
}

@Composable
internal fun RecentActivityCard(
    sessions: List<FocusSession>,
    mockTests: List<NeetMockTest>,
    blockEvents: List<BlockEventLog>
) {
    data class ActivityEntry(val title: String, val subtitle: String, val badge: String, val badgeColor: androidx.compose.ui.graphics.Color, val sortOrder: Long)

    val items = remember(sessions, mockTests, blockEvents) {
        val list = mutableListOf<ActivityEntry>()
        sessions.take(4).forEach { s ->
            list += ActivityEntry(
                title = s.taskTitle.ifBlank { "Focus Session" },
                subtitle = "${s.subjectTag} • ${s.effectiveActiveMinutes()}/${s.plannedMinutes}m • ${s.dateIso}",
                badge = if (s.status == "COMPLETED_EARLY") "EARLY" else s.status,
                badgeColor = if (s.isCompletedForAnalytics()) ProductivityGreen else WarningAmber,
                sortOrder = (s.createdAt?.seconds ?: 0L)
            )
        }
        mockTests.take(3).forEach { t ->
            list += ActivityEntry(
                title = t.testName.ifBlank { "NEET Mock Test" },
                subtitle = "Score ${t.totalScore}/720 • Accuracy ${t.accuracyPercent}% • ${t.dateIso}",
                badge = "MOCK",
                badgeColor = CyanAccent,
                sortOrder = (t.createdAt?.seconds ?: 0L)
            )
        }
        blockEvents.take(3).forEach { b ->
            list += ActivityEntry(
                title = b.appLabel.ifBlank { b.eventType },
                subtitle = b.reason.ifBlank { b.eventType },
                badge = if (b.eventType.contains("OVERRIDE")) "OVERRIDE" else "SHIELD",
                badgeColor = if (b.eventType.contains("OVERRIDE")) DangerRed else TurquoiseAccent,
                sortOrder = (b.createdAt?.seconds ?: 0L)
            )
        }
        list.sortedByDescending { it.sortOrder }.take(5)
    }

    PrecisionCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_recent_activity_card")
    ) {
        Text("RECENT ACTIVITY", style = MaterialTheme.typography.labelSmall, color = CyanAccent)
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) {
            Text(
                text = "No focus sessions, NEET mock tests, or blocker events recorded yet. Your real activity timeline will appear here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        DataProvenanceBadge(label = entry.badge, accentColor = entry.badgeColor)
                    }
                }
            }
        }
    }
}

@Composable
internal fun AddHabitDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Discipline") }
    val categories = listOf("Discipline", "NEET", "Digital", "Health")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Daily Habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Habit Name") },
                    placeholder = { Text("e.g. Solve 45 Physics MCQs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) onSave(title, category)
                    onDismiss()
                }
            ) { Text("Save Habit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun AddScheduledSessionDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, subject: String, startMinute: Int, durationMin: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("PHYSICS") }
    var hourText by remember { mutableStateOf("18") }
    var minText by remember { mutableStateOf("00") }
    var durationText by remember { mutableStateOf("50") }
    val subjects = listOf("PHYSICS", "CHEMISTRY", "BOTANY", "ZOOLOGY")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Protected Study") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Chapter or Focus Goal") },
                    placeholder = { Text("e.g. Organic Chemistry Mechanisms") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    subjects.forEach { subj ->
                        FilterChip(
                            selected = subject == subj,
                            onClick = { subject = subj },
                            label = { Text(subj.take(4)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Hour (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Min (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Dur (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val h = (hourText.toIntOrNull() ?: 18).coerceIn(0, 23)
                    val m = (minText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    val dur = (durationText.toIntOrNull() ?: 50).coerceIn(15, 180)
                    onSave(title.ifBlank { "NEET Protected Study" }, subject, h * 60 + m, dur)
                    onDismiss()
                }
            ) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
