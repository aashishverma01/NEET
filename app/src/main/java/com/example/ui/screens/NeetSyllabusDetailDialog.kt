package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NeetSyllabusProgress
import com.example.data.syllabus.ChemistryBranch
import com.example.data.syllabus.OfficialSyllabusChapter
import com.example.data.syllabus.SyllabusStatus
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.AnimatedLinearProgressBar
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen

@Composable
fun OfficialChapterDetailDialog(
    chapter: OfficialSyllabusChapter,
    progress: NeetSyllabusProgress?,
    onDismiss: () -> Unit,
    onSelectStatus: (SyllabusStatus) -> Unit,
    onToggleTopic: (String) -> Unit,
    onSaveMeta: (SyllabusStatus, Long, String) -> Unit,
    onPracticeWithAi: () -> Unit,
    onStartProtectedStudy: (Int) -> Unit = {}
) {
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    val currentStatus = SyllabusStatus.fromKey(progress?.status ?: SyllabusStatus.UNEXPOSED.key)
    val completedTopicIds = progress?.completedTopicIds.orEmpty().toSet()
    val progressPct = (chapterProgressFraction(chapter, progress) * 100).toInt()
    val animatedCurrentColor by animateColorAsState(
        targetValue = statusColorFor(currentStatus),
        animationSpec = if (motion.reduceMotion) tween(0) else tween(300),
        label = "detail_status_color"
    )

    var revisions by remember(progress?.revisionCount) {
        mutableIntStateOf((progress?.revisionCount ?: 0L).toInt())
    }
    var notes by remember(progress?.notes) {
        mutableStateOf(progress?.notes.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DataProvenanceBadge(
                        label = "CLASS ${chapter.classLevel}",
                        accentColor = MaterialTheme.colorScheme.secondary
                    )
                    DataProvenanceBadge(
                        label = if (chapter.chemistryBranch != ChemistryBranch.NONE) {
                            "${chapter.chemistryBranch.displayName.uppercase()} CHEMISTRY"
                        } else {
                            chapter.subject.displayName.uppercase()
                        },
                        accentColor = subjectColorFor(chapter.subject)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = chapter.chapterName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = chapter.officialUnit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Chapter Status Selector (UNEXPOSED / EXPOSED / MASTERED)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("CHAPTER STATUS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(
                            text = "${completedTopicIds.size}/${chapter.totalTopicCount} topics • $progressPct%",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColorFor(currentStatus)
                        )
                    }
                    AnimatedLinearProgressBar(
                        progress = chapterProgressFraction(chapter, progress),
                        color = animatedCurrentColor,
                        height = 6.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SyllabusStatus.entries.forEach { st ->
                            val selected = currentStatus == st
                            val color = statusColorFor(st)
                            val pillBg by animateColorAsState(
                                targetValue = if (selected) color.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                animationSpec = if (motion.reduceMotion) tween(0) else tween(220),
                                label = "detail_pill_bg_${st.key}"
                            )
                            val pillBorder by animateColorAsState(
                                targetValue = if (selected) color else MaterialTheme.colorScheme.outlineVariant,
                                animationSpec = if (motion.reduceMotion) tween(0) else tween(220),
                                label = "detail_pill_border_${st.key}"
                            )
                            Surface(
                                color = pillBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, pillBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clickable {
                                        triggerMilestoneHaptic(
                                            haptic = haptic,
                                            settings = motion,
                                            strong = st == SyllabusStatus.MASTERED
                                        )
                                        onSelectStatus(st)
                                    }
                                    .testTag("detail_status_${st.key.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = "${st.indicator} ${st.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) color else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = currentStatus == SyllabusStatus.MASTERED,
                        enter = if (motion.reduceMotion) fadeIn(tween(0)) else fadeIn(tween(240)) + expandVertically(tween(240)),
                        exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
                    ) {
                        Surface(
                            color = ProductivityGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ProductivityGreen.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Mastered confirmation",
                                    tint = ProductivityGreen,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Chapter manually confirmed as MASTERED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ProductivityGreen
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Individual Topics & Subtopics Checklist
                Text(
                    text = "OFFICIAL TOPICS & SUBTOPICS (${chapter.totalTopicCount} Topics, ${chapter.totalSubtopicCount} Subtopics)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                chapter.topics.forEach { topic ->
                    val topicDone = topic.topicId in completedTopicIds
                    Surface(
                        color = if (topicDone) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (topicDone) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleTopic(topic.topicId) }
                            .testTag("detail_topic_${topic.topicId}")
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = topicDone,
                                    onCheckedChange = { onToggleTopic(topic.topicId) }
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = topic.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Column(
                                modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                topic.subtopics.forEach { sub ->
                                    Text(
                                        text = "• $sub",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Revisions & NCERT Notes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedIntCounter(
                        targetValue = revisions,
                        formatter = { "Revisions Logged: $it" },
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (revisions > 0) {
                                    revisions--
                                    triggerMilestoneHaptic(haptic, motion, strong = false)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("-") }
                        OutlinedButton(
                            onClick = {
                                revisions++
                                triggerMilestoneHaptic(haptic, motion, strong = false)
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text("+") }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Personal NCERT & Formula Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                // Direct NEET Study Blocking launcher for this chapter
                Button(
                    onClick = { onStartProtectedStudy(50) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("detail_start_protected_study_button")
                ) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = "Start protected study session with app blocker",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Study 50m with App Blocker Active")
                }

                // Preserve Question-Practice Functionality via AI Coach (No PYQ module)
                FilledTonalButton(
                    onClick = onPracticeWithAi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("detail_practice_ai_button")
                ) {
                    Icon(
                        Icons.Filled.AutoAwesome,
                        contentDescription = "Practice NCERT MCQs with AI Coach",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Practice Concept MCQs with AI Coach")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveMeta(currentStatus, revisions.toLong(), notes)
                    onDismiss()
                },
                modifier = Modifier.testTag("detail_save_chapter_button")
            ) {
                Text("Save Notes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
