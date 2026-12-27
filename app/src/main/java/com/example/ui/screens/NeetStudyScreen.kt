package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.example.analytics.ChartPoint
import com.example.data.StudySubject
import com.example.data.UiState
import com.example.ui.RegenerationViewModel
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.InteractiveSmoothLineChart
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.MidnightBackdrop
import com.example.ui.components.PrecisionCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.subjectColor
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.WarningAmber

@Composable
fun NeetStudyScreen(
    viewModel: RegenerationViewModel,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    onOpenFocusTimer: () -> Unit = {},
    onOpenAppBlocker: () -> Unit = {}
) {
    val tabs = listOf("Syllabus", "Mock Tests", "AI Coach")
    val focusTimer by viewModel.focusTimer.collectAsStateWithLifecycle()
    val rules by viewModel.effectiveAppRules.collectAsStateWithLifecycle()
    val studyBlockedCount = remember(rules) { rules.count { it.studySessionBlock } }
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    var showQuickSubjectDialog by remember { mutableStateOf(false) }

    val edition = LocalEditionTheme.current
    MidnightBackdrop(glowColor = edition.primaryAccent) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "NEET STUDY SYSTEM",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, title ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                            onClick = {
                                if (selectedSubTab != idx) {
                                    triggerMilestoneHaptic(haptic, motion, strong = false)
                                }
                                onSelectSubTab(idx)
                            },
                            selected = selectedSubTab == idx,
                            modifier = Modifier.testTag("neet_subtab_$idx")
                        ) {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                // Study-Time App Blocking Banner directly integrated into NEET Study
                AnimatedContent(
                    targetState = focusTimer.running,
                    transitionSpec = {
                        if (motion.reduceMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                    },
                    label = "neet_study_shield_banner"
                ) { isRunning ->
                if (isRunning) {
                    val mins = focusTimer.remainingSeconds / 60
                    val secs = focusTimer.remainingSeconds % 60
                    Surface(
                        color = edition.primaryAccent.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, edition.primaryAccent.copy(alpha = 0.55f)),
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
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = "Study blocker active",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                DataProvenanceBadge(
                                    label = if (focusTimer.onBreak) "BREAK • ACCESS RESTORED" else "STUDY SHIELD ACTIVE",
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    pulseLive = !focusTimer.onBreak
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = focusTimer.taskTitle,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${String.format(java.util.Locale.US, "%02d:%02d", mins, secs)} left • ${focusTimer.interruptions} blocked • $studyBlockedCount apps restricted",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = onOpenFocusTimer,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("neet_study_open_timer")
                            ) {
                                Text("Timer", style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(
                                onClick = { viewModel.stopFocusSession(markCompletedEarly = true) },
                                modifier = Modifier.testTag("neet_study_end_session")
                            ) {
                                Icon(
                                    Icons.Filled.Stop,
                                    contentDescription = "Finish study session and restore app access",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    color = edition.metallicSurface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, edition.gunmetalBorder),
                    modifier = Modifier.fillMaxWidth()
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
                            Icon(
                                Icons.Filled.Security,
                                contentDescription = "Study blocking ready",
                                tint = edition.secondaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Study-Time App Blocker", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = if (studyBlockedCount > 0) "$studyBlockedCount apps auto-block on study start"
                                    else "Auto-arms distracting apps on start",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = onOpenAppBlocker,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier.testTag("neet_open_blocker_rules")
                            ) {
                                Text("Rules")
                            }
                            Button(
                                onClick = { showQuickSubjectDialog = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("neet_quick_study_shield_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Start protected study", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("50m Study", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
                }
            }

            AnimatedContent(
                targetState = selectedSubTab,
                transitionSpec = {
                    if (motion.reduceMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                },
                label = "neet_subtab_transition",
                modifier = Modifier.weight(1f)
            ) { tab ->
                when (tab) {
                    0 -> NeetSyllabusDashboard(
                        viewModel = viewModel,
                        onOpenAiCoach = { onSelectSubTab(2) }
                    )
                    1 -> NeetMockTestsTab(viewModel)
                    else -> NeetAiCoachTab(viewModel)
                }
            }
        }
    }

    if (showQuickSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showQuickSubjectDialog = false },
            title = { Text("Select Subject for 50m Study") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose a subject so your focus time is recorded accurately in subject-wise analytics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StudySubject.entries.forEach { subj ->
                        val accent = subjectColor(subj)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showQuickSubjectDialog = false
                                    viewModel.startProtectedNeetStudySession(
                                        chapterTitle = "${subj.displayName} Focused Study Block",
                                        subjectTag = subj.key,
                                        durationMinutes = 50
                                    )
                                    onOpenFocusTimer()
                                },
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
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
                                        .background(accent)
                                )
                                Text(
                                    text = "${subj.displayName} (50m Protected)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showQuickSubjectDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NeetMockTestsTab(viewModel: RegenerationViewModel) {
    val testsState by viewModel.neetTestsState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()

    val tests = (testsState as? UiState.Success)?.data.orEmpty()
    val targetScore = (profileState as? UiState.Success)?.data?.neetTargetScore ?: 680L

    var showAddTest by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "720-Mark Score Progression",
                subtitle = if (tests.isEmpty()) "Log your first NEET mock test" else "Latest: ${tests.first().totalScore}/720",
                trailing = {
                    Button(
                        onClick = { showAddTest = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("neet_log_mock_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Log mock test", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log Test")
                    }
                }
            )
        }

        if (tests.isNotEmpty()) {
            item {
                val chartPoints = remember(tests) {
                    tests.take(10).reversed().map { t ->
                        ChartPoint(
                            label = t.testName.take(8).ifBlank { t.dateIso.takeLast(5) },
                            value = t.totalScore.toFloat(),
                            detail = "${t.testName.ifBlank { t.dateIso }}: ${t.totalScore}/720 • Acc ${t.accuracyPercent}%"
                        )
                    }
                }
                val edition = LocalEditionTheme.current
                val goldAccent = edition.bevelHighlightColor ?: edition.tertiaryAccent
                PrecisionCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = edition.primaryAccent.copy(alpha = 0.45f),
                    accentGlow = edition.primaryAccent
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("SCORE PROGRESSION (OUT OF 720)", style = MaterialTheme.typography.labelSmall, color = edition.secondaryAccent)
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnimatedIntCounter(
                                    targetValue = tests.first().totalScore.toInt(),
                                    formatter = { "$it/720" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tests.first().totalScore >= targetScore) edition.secondaryAccent else edition.primaryAccent
                                )
                                AnimatedIntCounter(
                                    targetValue = tests.first().accuracyPercent.toInt(),
                                    formatter = { "Acc $it%" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = goldAccent
                                )
                            }
                        }
                        Text(
                            "Target $targetScore",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = goldAccent
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    InteractiveSmoothLineChart(
                        points = chartPoints,
                        lineColor = edition.secondaryAccent,
                        thresholdValue = targetScore.toFloat(),
                        thresholdColor = goldAccent,
                        maxScaleOverride = 720f,
                        unitSuffix = "/720",
                        seriesLabel = "Mock Score",
                        thresholdLabel = "Target"
                    )
                }
            }

            items(tests, key = { it.id.ifBlank { "${it.testName}_${it.createdAt}" } }) { test ->
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(test.testName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${test.dateIso} • Accuracy ${test.accuracyPercent}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${test.totalScore}/720",
                                fontFamily = MonoFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (test.totalScore >= targetScore) ProductivityGreen else CyanAccent
                            )
                            IconButton(onClick = { viewModel.deleteNeetMockTest(test.id) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete mock test",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("PHY ${test.physicsScore}/180", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = CyanAccent)
                        Text("CHEM ${test.chemistryScore}/180", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                        Text("BIO ${test.biologyScore}/360", fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelSmall, color = ProductivityGreen)
                    }
                    if (test.reflection.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = test.reflection,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No NEET mock tests logged yet. Record Physics (/180), Chemistry (/180), and Biology (/360) scores to track accuracy and pinpoint weak subjects.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showAddTest) {
        AddMockTestDialog(
            onDismiss = { showAddTest = false },
            onSave = { name, p, c, b, acc, ref ->
                showAddTest = false
                viewModel.addNeetMockTest(name, p, c, b, acc, ref)
            }
        )
    }
}

@Composable
private fun NeetAiCoachTab(viewModel: RegenerationViewModel) {
    val messages by viewModel.coachMessages.collectAsStateWithLifecycle()
    val errorMsg by viewModel.coachError.collectAsStateWithLifecycle()
    val isBusy by viewModel.coachBusy.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = listOf(
        "5 high-yield NCERT Biology NEET MCQs with answers",
        "Analyze my weak NEET chapters & plan today",
        "Key Electrostatics formulas for NEET Physics",
        "How do I stop compulsive scrolling during study breaks?"
    )

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(quickPrompts) { prompt ->
                FilterChip(
                    selected = false,
                    enabled = !isBusy,
                    onClick = { viewModel.sendCoachMessage(prompt) },
                    label = { Text(prompt, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (!errorMsg.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 6.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    PrecisionCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = "AI Coach",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Regeneration AI Mentor", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Ask NCERT Physics, Chemistry, or Biology questions, generate NEET practice MCQs, or get behavioral coaching tailored to your live focus & screen-time records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.large,
                            border = BorderStroke(
                                1.dp,
                                if (msg.isUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth(0.9f)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (msg.isUser) "YOU" else "REGENERATION AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                )
                                Spacer(Modifier.height(4.dp))
                                if (msg.isStreaming && msg.text.isBlank()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Thinking...", style = MaterialTheme.typography.bodySmall)
                                    }
                                } else {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask NEET concept or discipline strategy...") },
                maxLines = 3,
                modifier = Modifier
                    .weight(1f)
                    .testTag("neet_coach_input")
            )
            Button(
                onClick = {
                    val toSend = inputText.trim()
                    if (toSend.isNotBlank()) {
                        inputText = ""
                        viewModel.sendCoachMessage(toSend)
                    }
                },
                enabled = !isBusy && inputText.isNotBlank(),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("neet_coach_send_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt")
            }
        }
    }
}

@Composable
private fun AddMockTestDialog(
    onDismiss: () -> Unit,
    onSave: (String, Long, Long, Long, Long, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phy by remember { mutableStateOf("140") }
    var chem by remember { mutableStateOf("150") }
    var bio by remember { mutableStateOf("320") }
    var acc by remember { mutableStateOf("88") }
    var reflection by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log NEET Mock Test (/720)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Test Name (e.g. Full Test #4)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = phy,
                        onValueChange = { phy = it },
                        label = { Text("Phy /180") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = chem,
                        onValueChange = { chem = it },
                        label = { Text("Chem /180") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Bio /360") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = acc,
                        onValueChange = { acc = it },
                        label = { Text("Acc %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = reflection, onValueChange = { reflection = it }, label = { Text("Key Mistakes / Reflection") }, maxLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.ifBlank { "NEET Mock Test" },
                        phy.toLongOrNull() ?: 0L,
                        chem.toLongOrNull() ?: 0L,
                        bio.toLongOrNull() ?: 0L,
                        acc.toLongOrNull() ?: 0L,
                        reflection
                    )
                },
                modifier = Modifier.testTag("neet_save_mock_button")
            ) {
                Text("Save Score")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
