package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.analytics.StudyDayClock
import com.example.analytics.SubjectStudyFormatters
import com.example.data.FocusPreset
import com.example.data.StudySubject
import com.example.data.UiState
import com.example.data.UsageTrendPoint
import com.example.data.syllabus.NeetOfficialSyllabus
import com.example.data.syllabus.OfficialSyllabusChapter
import com.example.device.formatMinutesShort
import com.example.ui.RegenerationViewModel
import com.example.ui.components.AnimatedCountdownText
import com.example.ui.components.AnimatedLinearProgressBar
import com.example.ui.components.CelebrationParticleBurst
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.MidnightBackdrop
import com.example.ui.components.PrecisionBarChart
import com.example.ui.components.PrecisionCard
import com.example.ui.components.RegenerationIcons
import com.example.ui.components.SectionHeader
import com.example.ui.components.subjectColor
import com.example.ui.components.subjectColorOrFallback
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun FocusScreen(
    viewModel: RegenerationViewModel,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit
) {
    val tabs = listOf("Timer", "Deep Lock", "App Blocker")
    val focusTimer by viewModel.focusTimer.collectAsStateWithLifecycle()
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current

    val quietAmbientForFocus = selectedSubTab != 0 || (focusTimer.running && !focusTimer.paused && !focusTimer.onBreak)

    val edition = LocalEditionTheme.current
    val activeSubjectAccent = focusTimer.selectedSubject?.let { subjectColor(it) } ?: edition.secondaryAccent
    val targetGlow by animateColorAsState(
        targetValue = when (selectedSubTab) {
            0 -> if (focusTimer.running && !focusTimer.onBreak) activeSubjectAccent else edition.secondaryAccent
            else -> androidx.compose.ui.graphics.Color.Transparent
        },
        animationSpec = if (motion.reduceMotion) tween(0) else tween(260),
        label = "focus_backdrop_glow"
    )

    MidnightBackdrop(
        glowColor = targetGlow,
        quietMode = quietAmbientForFocus
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = when (selectedSubTab) {
                        1 -> "DEEP LOCK"
                        2 -> "APP BLOCKER"
                        else -> "FOCUS & CONTROL"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (selectedSubTab == 0) MaterialTheme.colorScheme.onBackground else com.example.ui.theme.BlockerPalette.TextPrimary
                )
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { index, title ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            onClick = {
                                if (selectedSubTab != index) {
                                    triggerMilestoneHaptic(haptic, motion, strong = false)
                                }
                                onSelectSubTab(index)
                            },
                            selected = selectedSubTab == index,
                            colors = if (selectedSubTab != 0 && edition.isImperialArmorBackdrop) {
                                SegmentedButtonDefaults.colors(
                                    activeContainerColor = edition.metallicSurface,
                                    activeContentColor = edition.secondaryAccent,
                                    activeBorderColor = edition.primaryAccent,
                                    inactiveContainerColor = edition.cardBottom,
                                    inactiveContentColor = edition.darkColorScheme.onSurfaceVariant,
                                    inactiveBorderColor = edition.gunmetalBorder
                                )
                            } else if (selectedSubTab != 0) {
                                SegmentedButtonDefaults.colors(
                                    activeContainerColor = com.example.ui.theme.BlockerPalette.CrimsonSurface,
                                    activeContentColor = com.example.ui.theme.BlockerPalette.TextPrimary,
                                    activeBorderColor = com.example.ui.theme.BlockerPalette.CrimsonAccent,
                                    inactiveContainerColor = com.example.ui.theme.BlockerPalette.SurfaceBase,
                                    inactiveContentColor = com.example.ui.theme.BlockerPalette.TextSecondary,
                                    inactiveBorderColor = com.example.ui.theme.BlockerPalette.BorderSubtle
                                )
                            } else {
                                SegmentedButtonDefaults.colors()
                            },
                            modifier = Modifier.testTag("focus_subtab_$index")
                        ) {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = selectedSubTab,
                transitionSpec = {
                    if (motion.reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    }
                },
                label = "focus_subtab_transition",
                modifier = Modifier.weight(1f)
            ) { tab ->
                when (tab) {
                    0 -> FocusTimerTab(viewModel)
                    1 -> DeepLockPanel(viewModel)
                    else -> AppBlockerPanel(
                        viewModel = viewModel,
                        onOpenDeepLock = { onSelectSubTab(1) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusTimerTab(viewModel: RegenerationViewModel) {
    val timer by viewModel.focusTimer.collectAsStateWithLifecycle()
    val sessions by viewModel.effectiveFocusSessions.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val appRules by viewModel.effectiveAppRules.collectAsStateWithLifecycle()
    val edition = LocalEditionTheme.current
    val cautionAccent = edition.bevelHighlightColor ?: edition.tertiaryAccent
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Focus foreground service runs reliably whether notification tray visual is granted or muted
    }

    val profile = (profileState as? UiState.Success)?.data
    val dailyTarget = profile?.dailyFocusTargetMinutes ?: 240L
    val todayIso by viewModel.currentStudyDayIso.collectAsStateWithLifecycle()
    val todayMin = remember(sessions, todayIso) {
        sessions
            .filter { it.dateIso == todayIso && it.isCompletedForAnalytics() }
            .sumOf { it.effectiveActiveMinutes() }
    }
    val completedSessionCount = remember(sessions) { sessions.count { it.isCompletedForAnalytics() } }
    val blockedAppsCount = remember(appRules) { appRules.count { it.studySessionBlock || it.blocked } }

    var showChapterPicker by remember { mutableStateOf(false) }
    var showSwitchSubjectDialog by remember { mutableStateOf(false) }

    // Detect natural session completion or transition into recovery break for celebration particle burst
    var celebrationKey by remember { mutableIntStateOf(0) }
    var celebrationMessage by remember { mutableStateOf<String?>(null) }
    var wasRunningFocus by remember { mutableStateOf(false) }
    var prevCompletedCount by remember { mutableIntStateOf(completedSessionCount) }

    LaunchedEffect(timer.running, timer.onBreak, completedSessionCount) {
        val transitionedToBreak = wasRunningFocus && timer.running && timer.onBreak
        val completedNewSession = completedSessionCount > prevCompletedCount && wasRunningFocus

        if (transitionedToBreak) {
            celebrationKey += 1
            celebrationMessage = "Focus complete — transitioning into ${timer.breakMinutes}m recovery break"
            triggerMilestoneHaptic(haptic, motion, strong = true)
        } else if (completedNewSession) {
            celebrationKey += 1
            celebrationMessage = "Focus session completed & logged"
            triggerMilestoneHaptic(haptic, motion, strong = true)
        }

        wasRunningFocus = timer.running && !timer.onBreak
        prevCompletedCount = completedSessionCount
    }

    LaunchedEffect(celebrationKey) {
        if (celebrationKey > 0) {
            delay(3600L)
            celebrationMessage = null
        }
    }

    val totalDurationSec = (if (timer.onBreak) timer.breakMinutes else timer.plannedMinutes).coerceAtLeast(1) * 60
    val progress = if (timer.running) {
        1f - (timer.remainingSeconds.toFloat() / totalDurationSec.toFloat())
    } else 0f

    var customFocusSlider by remember(timer.plannedMinutes) { mutableFloatStateOf(timer.plannedMinutes.toFloat()) }
    var customBreakSlider by remember(timer.breakMinutes) { mutableFloatStateOf(timer.breakMinutes.toFloat()) }

    val selectedSubject = timer.selectedSubject
    val subjectAccent = selectedSubject?.let { subjectColor(it) } ?: edition.secondaryAccent

    // Weekly focus report (last 7 study days resetting at 03:00 AM)
    val weeklyPoints = remember(sessions, todayIso) {
        (-6..0).map { offset ->
            val key = StudyDayClock.studyDateIsoOffset(offset)
            val mins = sessions
                .filter { it.dateIso == key && it.isCompletedForAnalytics() }
                .sumOf { it.effectiveActiveMinutes() }
                .toInt()
            UsageTrendPoint(StudyDayClock.studyDayShortLabel(offset), mins)
        }
    }

    val targetRingColor = when {
        !timer.running -> subjectAccent
        timer.onBreak -> edition.secondaryAccent
        timer.paused -> cautionAccent
        else -> subjectAccent
    }
    val ringPrimary by animateColorAsState(
        targetValue = targetRingColor,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(380),
        label = "focus_ring_primary_color"
    )
    val statusBadgeText = when {
        !timer.running -> if (selectedSubject != null) "${selectedSubject.displayName.uppercase(Locale.US)} READY" else "SELECT SUBJECT"
        timer.onBreak -> "RECOVERY BREAK"
        timer.paused -> "PAUSED"
        else -> "FOCUS • ${selectedSubject?.displayName?.uppercase(Locale.US) ?: "ACTIVE"}"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Preset selector (hidden during active immersive focus)
        if (!timer.running) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FocusPreset.entries) { preset ->
                        FilterChip(
                            selected = timer.preset == preset,
                            onClick = {
                                triggerMilestoneHaptic(haptic, motion, strong = false)
                                viewModel.selectFocusPreset(preset)
                            },
                            enabled = !timer.running,
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("focus_preset_${preset.id}")
                        )
                    }
                }
            }
        }

        if (timer.preset == FocusPreset.CUSTOM && !timer.running) {
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Custom Focus: ${customFocusSlider.toInt()} min • Break: ${customBreakSlider.toInt()} min",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        color = edition.secondaryAccent
                    )
                    Slider(
                        value = customFocusSlider,
                        onValueChange = {
                            customFocusSlider = it
                            viewModel.updateCustomFocusConfig(it.toInt(), customBreakSlider.toInt())
                        },
                        valueRange = 5f..180f,
                        steps = 34
                    )
                    Text(
                        text = "Break Interval (${customBreakSlider.toInt()}m)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = customBreakSlider,
                        onValueChange = {
                            customBreakSlider = it
                            viewModel.updateCustomFocusConfig(customFocusSlider.toInt(), it.toInt())
                        },
                        valueRange = 0f..30f,
                        steps = 29
                    )
                }
            }
        }

        // Immersive Midnight Subject-Wise Focus Cockpit
        item {
            PrecisionCard(
                modifier = Modifier.fillMaxWidth(),
                elevated = timer.running,
                borderColor = ringPrimary.copy(alpha = if (timer.running) 0.62f else 0.34f),
                accentGlow = ringPrimary
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DataProvenanceBadge(
                            label = statusBadgeText,
                            accentColor = ringPrimary,
                            pulseLive = timer.running && !timer.paused
                        )
                        Surface(
                            color = edition.metallicSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, edition.gunmetalBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = RegenerationIcons.BlockShield,
                                    contentDescription = "Blocked apps count",
                                    tint = if (timer.blockAppsDuringSession) edition.secondaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (timer.blockAppsDuringSession) "$blockedAppsCount apps blocked" else "Shield off",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (timer.blockAppsDuringSession) edition.secondaryAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Active Subject & Optional Chapter Banner (always visible throughout session)
                    if (timer.running && selectedSubject != null) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = subjectAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, subjectAccent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("focus_active_subject_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(subjectAccent)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = selectedSubject.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = subjectAccent
                                        )
                                        if (timer.selectedChapterName.isNotBlank()) {
                                            Text(
                                                text = timer.selectedChapterName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (!timer.onBreak) {
                                    TextButton(
                                        onClick = { showSwitchSubjectDialog = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("focus_switch_subject_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SwapHoriz,
                                            contentDescription = "Switch subject",
                                            tint = subjectAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Switch", style = MaterialTheme.typography.labelMedium, color = subjectAccent)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    val mins = timer.remainingSeconds / 60
                    val secs = timer.remainingSeconds % 60
                    Box(
                        modifier = Modifier.size(264.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CelebrationParticleBurst(
                            triggerKey = celebrationKey,
                            primaryColor = subjectAccent,
                            secondaryColor = edition.primaryAccent,
                            modifier = Modifier.fillMaxSize()
                        )
                        CircularProgressRing(
                            progress = if (timer.running) progress else 0.04f,
                            ringColor = ringPrimary,
                            secondaryRingColor = if (timer.onBreak) edition.primaryAccent else edition.secondaryAccent,
                            strokeWidth = 12.dp,
                            size = 244.dp,
                            enableGlow = true,
                            enableHeartbeatPulse = true,
                            heartbeatActive = timer.running && !timer.paused
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                AnimatedCountdownText(
                                    timeText = String.format(Locale.US, "%02d:%02d", mins, secs),
                                    fontSize = 46.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = when {
                                        timer.onBreak -> "Recovery Break"
                                        timer.taskTitle.isNotBlank() -> timer.taskTitle
                                        selectedSubject != null -> "${selectedSubject.displayName} Study"
                                        else -> "Select a Subject"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (timer.onBreak) edition.secondaryAccent else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (selectedSubject != null) {
                                        "${selectedSubject.displayName} • ${timer.plannedMinutes}m / ${timer.breakMinutes}m break"
                                    } else {
                                        "Required before starting • ${timer.plannedMinutes}m"
                                    },
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selectedSubject != null) subjectAccent else cautionAccent
                                )
                                if (timer.running) {
                                    Spacer(Modifier.height(6.dp))
                                    val activeStr = SubjectStudyFormatters.formatDurationPrecise(timer.elapsedFocusSeconds.toLong())
                                    val pausedStr = if (timer.pausedSeconds > 0) {
                                        " • Paused ${SubjectStudyFormatters.formatDuration(timer.pausedSeconds.toLong())}"
                                    } else ""
                                    Text(
                                        text = if (timer.paused) "Paused • Active $activeStr" else "Active $activeStr$pausedStr",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (timer.paused) cautionAccent else edition.primaryAccent
                                    )
                                }
                            }
                        }
                    }

                    // Focus completion celebration / break transition confirmation banner
                    AnimatedVisibility(
                        visible = celebrationMessage != null,
                        enter = if (motion.reduceMotion) fadeIn(tween(0)) else fadeIn(tween(260)) + expandVertically(tween(260)) + scaleIn(tween(260), initialScale = 0.95f),
                        exit = fadeOut(tween(200)) + shrinkVertically(tween(200))
                    ) {
                        Surface(
                            color = edition.primaryAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, edition.primaryAccent.copy(alpha = 0.48f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = "Session completed",
                                    tint = edition.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = celebrationMessage.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = edition.primaryAccent
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    AnimatedContent(
                        targetState = timer.running,
                        transitionSpec = {
                            if (motion.reduceMotion) {
                                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                            } else {
                                fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                            }
                        },
                        label = "focus_controls_transition",
                        modifier = Modifier.fillMaxWidth()
                    ) { isRunning ->
                        if (!isRunning) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Mandatory 4-Subject Selector Grid
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "SELECT SUBJECT (REQUIRED)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selectedSubject == null) cautionAccent else subjectAccent
                                    )
                                    if (selectedSubject != null) {
                                        Text(
                                            text = selectedSubject.displayName,
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = subjectAccent
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StudySubject.entries.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            pair.forEach { subj ->
                                                val isChosen = selectedSubject == subj
                                                val color = subjectColor(subj)
                                                Surface(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(50.dp)
                                                        .clickable {
                                                            triggerMilestoneHaptic(haptic, motion, strong = false)
                                                            viewModel.selectFocusSubject(subj)
                                                        }
                                                        .testTag("focus_subject_${subj.key}"),
                                                    color = if (isChosen) color.copy(alpha = 0.18f) else edition.metallicSurface,
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(
                                                        width = if (isChosen) 1.6.dp else 1.dp,
                                                        color = if (isChosen) color else edition.gunmetalBorder
                                                    )
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(horizontal = 12.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        val subjIcon = when (subj) {
                                                            StudySubject.PHYSICS -> RegenerationIcons.Physics
                                                            StudySubject.CHEMISTRY -> RegenerationIcons.Chemistry
                                                            StudySubject.BOTANY -> RegenerationIcons.Botany
                                                            StudySubject.ZOOLOGY -> RegenerationIcons.Zoology
                                                        }
                                                        Icon(
                                                            imageVector = subjIcon,
                                                            contentDescription = subj.displayName,
                                                            tint = color,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                        Text(
                                                            text = subj.displayName,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isChosen) color else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Optional NEET Chapter Picker (filtered to selected subject)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = selectedSubject != null) { showChapterPicker = true }
                                        .testTag("focus_chapter_picker_button"),
                                    color = edition.metallicSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (timer.selectedChapterName.isNotBlank()) subjectAccent.copy(alpha = 0.45f)
                                        else edition.gunmetalBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Book,
                                                contentDescription = "Optional NEET chapter",
                                                tint = if (selectedSubject != null) subjectAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = if (timer.selectedChapterName.isNotBlank()) timer.selectedChapterName
                                                    else if (selectedSubject != null) "Select ${selectedSubject.displayName} Chapter (Optional)"
                                                    else "Choose a subject to link a NEET chapter",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (timer.selectedChapterName.isNotBlank()) MaterialTheme.colorScheme.onSurface
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (timer.selectedChapterName.isNotBlank()) {
                                                    Text(
                                                        text = "Linked to NEET Chapter Library",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = subjectAccent
                                                    )
                                                }
                                            }
                                        }
                                        if (timer.selectedChapterName.isNotBlank()) {
                                            IconButton(
                                                onClick = { viewModel.selectFocusChapter(null) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Clear selected chapter",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = timer.taskTitle,
                                    onValueChange = { viewModel.updateFocusTaskTitle(it) },
                                    label = { Text("Session Note or Goal (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("focus_task_input")
                                )

                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Study-Session App Blocking",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            "Auto-restrict $blockedAppsCount distracting app(s) while session runs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = timer.blockAppsDuringSession,
                                        onCheckedChange = { viewModel.toggleBlockDuringFocus(it) },
                                        modifier = Modifier.testTag("focus_study_block_switch")
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = {
                                        triggerMilestoneHaptic(haptic, motion, strong = false)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        viewModel.startFocusSession()
                                    },
                                    enabled = selectedSubject != null,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (selectedSubject != null) subjectAccent else edition.metallicSurface,
                                        contentColor = if (selectedSubject != null) androidx.compose.ui.graphics.Color.Black
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("focus_start_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Start focus")
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (selectedSubject != null) {
                                            "Start ${timer.plannedMinutes}m ${selectedSubject.displayName} Focus"
                                        } else {
                                            "Select a Subject to Start"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            triggerMilestoneHaptic(haptic, motion, strong = false)
                                            viewModel.togglePauseFocus()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (timer.paused) edition.primaryAccent else subjectAccent,
                                            contentColor = androidx.compose.ui.graphics.Color.Black
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("focus_pause_resume_button")
                                    ) {
                                        AnimatedContent(
                                            targetState = timer.paused,
                                            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                            label = "pause_resume_label"
                                        ) { paused ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                                    contentDescription = if (paused) "Resume" else "Pause"
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(if (paused) "Resume" else "Pause", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            triggerMilestoneHaptic(haptic, motion, strong = false)
                                            viewModel.recordFocusInterruption()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("focus_log_interruption_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.ReportProblem,
                                            contentDescription = "Log interruption",
                                            tint = cautionAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Interruption (${timer.interruptions})")
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            celebrationKey += 1
                                            celebrationMessage = "${selectedSubject?.displayName ?: "Focus"} session saved"
                                            triggerMilestoneHaptic(haptic, motion, strong = true)
                                            viewModel.stopFocusSession(markCompletedEarly = true)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("focus_complete_early_button")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = "Finish & Save", tint = edition.primaryAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Finish & Save")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            triggerMilestoneHaptic(haptic, motion, strong = false)
                                            viewModel.stopFocusSession(markCompletedEarly = false)
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = edition.dangerAccent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("focus_abandon_button")
                                    ) {
                                        Icon(Icons.Filled.Stop, contentDescription = "Discard", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Discard")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Focus Target + Weekly Report (shown when idle so active session stays serene)
        if (!timer.running) {
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Daily Focus Target",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Streak: ${profile?.currentStreakDays ?: 0}d • Best: ${profile?.bestStreakDays ?: 0}d",
                                style = MaterialTheme.typography.bodySmall,
                                color = cautionAccent
                            )
                        }
                        Text(
                            text = "${formatMinutesShort(todayMin)} / ${formatMinutesShort(dailyTarget)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            color = edition.primaryAccent
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    AnimatedLinearProgressBar(
                        progress = (todayMin.toFloat() / dailyTarget.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                        color = edition.primaryAccent,
                        height = 7.dp
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Weekly Focus Report",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    PrecisionBarChart(
                        points = weeklyPoints,
                        barColor = edition.primaryAccent,
                        thresholdMinutes = dailyTarget.toInt(),
                        thresholdColor = cautionAccent
                    )
                }
            }

            item {
                SectionHeader(title = "Focus History", subtitle = "${sessions.size} logged sessions")
            }

            if (sessions.isEmpty()) {
                item {
                    PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No focus sessions logged yet. Select Physics, Chemistry, Botany, or Zoology above to begin tracking subject-wise study analytics.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(sessions.take(15), key = { it.id.ifBlank { "${it.taskTitle}_${it.startedAtMillis}_${it.createdAt}" } }) { session ->
                    val subjColor = subjectColorOrFallback(session.subjectTag, edition.primaryAccent)
                    val subjLabel = StudySubject.fromKeyOrNull(session.subjectTag)?.displayName ?: session.subjectTag
                    val activeFormatted = SubjectStudyFormatters.formatDurationPrecise(session.effectiveActiveSeconds())
                    val pauseNote = if (session.pauseDurationSeconds > 0L) {
                        " • Paused ${SubjectStudyFormatters.formatDuration(session.pauseDurationSeconds)}"
                    } else ""

                    PrecisionCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = subjColor.copy(alpha = 0.28f)
                    ) {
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
                                    Surface(
                                        color = subjColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(0.8.dp, subjColor.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = subjLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = subjColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = session.taskTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (session.chapterName.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Chapter: ${session.chapterName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${session.dateIso}$pauseNote • ${session.interruptionsCount} int.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = activeFormatted,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = subjColor
                                )
                                Surface(
                                    color = when (session.status) {
                                        "COMPLETED", "COMPLETED_EARLY" -> MaterialTheme.colorScheme.primaryContainer
                                        "ACTIVE", "PAUSED" -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.errorContainer
                                    },
                                    shape = MaterialTheme.shapes.extraSmall,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = when (session.status) {
                                            "COMPLETED_EARLY" -> "COMPLETED EARLY"
                                            else -> session.status
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (session.status) {
                                            "COMPLETED", "COMPLETED_EARLY" -> MaterialTheme.colorScheme.onPrimaryContainer
                                            "ACTIVE", "PAUSED" -> MaterialTheme.colorScheme.onSecondaryContainer
                                            else -> MaterialTheme.colorScheme.onErrorContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Optional NEET Chapter Selector Dialog (filtered to chosen subject)
    if (showChapterPicker && selectedSubject != null) {
        NeetChapterPickerDialog(
            subject = selectedSubject,
            selectedChapterId = timer.selectedChapterId,
            onDismiss = { showChapterPicker = false },
            onSelect = { chapter ->
                showChapterPicker = false
                viewModel.selectFocusChapter(chapter)
            }
        )
    }

    // Mid-Session Switch Subject Dialog
    if (showSwitchSubjectDialog && selectedSubject != null) {
        SwitchFocusSubjectDialog(
            currentSubject = selectedSubject,
            elapsedActiveSeconds = timer.elapsedFocusSeconds,
            onDismiss = { showSwitchSubjectDialog = false },
            onSwitchTo = { nextSubject ->
                showSwitchSubjectDialog = false
                viewModel.switchActiveFocusSubject(nextSubject)
            }
        )
    }
}

@Composable
private fun NeetChapterPickerDialog(
    subject: StudySubject,
    selectedChapterId: String?,
    onDismiss: () -> Unit,
    onSelect: (OfficialSyllabusChapter?) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val accent = subjectColor(subject)
    val chapters = remember(subject, query) {
        val q = query.trim().lowercase(Locale.US)
        NeetOfficialSyllabus.allChapters
            .filter { it.subject.key == subject.key }
            .filter { ch ->
                q.isEmpty() ||
                    ch.chapterName.lowercase(Locale.US).contains(q) ||
                    ch.officialUnit.lowercase(Locale.US).contains(q)
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("${subject.displayName} Chapters (NEET Library)", color = accent)
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search chapter or unit...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search chapters") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(null) },
                            color = if (selectedChapterId == null) accent.copy(alpha = 0.14f) else LocalEditionTheme.current.metallicSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (selectedChapterId == null) accent else LocalEditionTheme.current.gunmetalBorder)
                        ) {
                            Text(
                                text = "General ${subject.displayName} (No specific chapter)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                    items(chapters, key = { it.chapterId }) { ch ->
                        val isSelected = ch.chapterId == selectedChapterId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(ch) },
                            color = if (isSelected) accent.copy(alpha = 0.16f) else LocalEditionTheme.current.metallicSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isSelected) accent else LocalEditionTheme.current.gunmetalBorder)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Text(
                                    text = ch.chapterName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Class ${ch.classLevel} • ${ch.officialUnit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun SwitchFocusSubjectDialog(
    currentSubject: StudySubject,
    elapsedActiveSeconds: Int,
    onDismiss: () -> Unit,
    onSwitchTo: (StudySubject) -> Unit
) {
    val activeLabel = SubjectStudyFormatters.formatDurationPrecise(elapsedActiveSeconds.toLong())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Switch Subject") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Your current ${currentSubject.displayName} session ($activeLabel active) will be saved cleanly, and a fresh session will begin for the new subject.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StudySubject.entries
                    .filter { it != currentSubject }
                    .forEach { target ->
                        val color = subjectColor(target)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSwitchTo(target) }
                                .testTag("switch_to_subject_${target.key}"),
                            color = color.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Text(
                                    text = "Save ${currentSubject.displayName} & Start ${target.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = color
                                )
                            }
                        }
                    }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep ${currentSubject.displayName}") }
        }
    )
}
