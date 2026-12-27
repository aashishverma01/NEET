package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NeetSyllabusProgress
import com.example.data.UiState
import com.example.data.syllabus.ChemistryBranch
import com.example.data.syllabus.NeetOfficialSyllabus
import com.example.data.syllabus.OfficialSyllabusChapter
import com.example.data.syllabus.SyllabusStatus
import com.example.data.syllabus.SyllabusSubject
import com.example.ui.RegenerationViewModel
import com.example.ui.components.AnimatedIntCounter
import com.example.ui.components.AnimatedLinearProgressBar
import com.example.ui.components.CelebrationParticleBurst
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DataProvenanceBadge
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.MidnightShimmerCard
import com.example.ui.components.PrecisionCard
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.SubjectBotanyEmerald
import com.example.ui.theme.SubjectChemistryAmber
import com.example.ui.theme.SubjectPhysicsBlue
import com.example.ui.theme.SubjectZoologyPurple
import com.example.ui.theme.TurquoiseAccent
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay

data class ChapterProgressSummary(
    val totalChapters: Int,
    val masteredCount: Int,
    val exposedCount: Int,
    val unexposedCount: Int,
    val weightedProgress: Float
)

internal fun computeChapterProgress(
    chapters: List<OfficialSyllabusChapter>,
    progressById: Map<String, NeetSyllabusProgress>
): ChapterProgressSummary {
    if (chapters.isEmpty()) return ChapterProgressSummary(0, 0, 0, 0, 0f)
    var mastered = 0
    var exposed = 0
    var weightedSum = 0f
    chapters.forEach { chap ->
        val record = progressById[chap.chapterId]
        val status = SyllabusStatus.fromKey(record?.status ?: SyllabusStatus.UNEXPOSED.key)
        val topicRatio = if (chap.totalTopicCount > 0) {
            (record?.completedTopicIds?.size ?: 0).toFloat() / chap.totalTopicCount.toFloat()
        } else 0f
        when (status) {
            SyllabusStatus.MASTERED -> {
                mastered++
                weightedSum += 1f
            }
            SyllabusStatus.EXPOSED -> {
                exposed++
                weightedSum += topicRatio.coerceIn(0.35f, 0.9f)
            }
            SyllabusStatus.UNEXPOSED -> {
                weightedSum += topicRatio.coerceIn(0f, 0.25f)
            }
        }
    }
    val total = chapters.size
    return ChapterProgressSummary(
        totalChapters = total,
        masteredCount = mastered,
        exposedCount = exposed,
        unexposedCount = (total - mastered - exposed).coerceAtLeast(0),
        weightedProgress = (weightedSum / total.toFloat()).coerceIn(0f, 1f)
    )
}

internal fun chapterProgressFraction(
    chapter: OfficialSyllabusChapter,
    progress: NeetSyllabusProgress?
): Float {
    val status = SyllabusStatus.fromKey(progress?.status ?: SyllabusStatus.UNEXPOSED.key)
    val completedTopics = progress?.completedTopicIds?.size ?: 0
    val topicFraction = if (chapter.totalTopicCount > 0) {
        completedTopics.toFloat() / chapter.totalTopicCount.toFloat()
    } else 0f
    return when (status) {
        SyllabusStatus.MASTERED -> 1f
        SyllabusStatus.UNEXPOSED -> topicFraction.coerceIn(0f, 0.2f)
        SyllabusStatus.EXPOSED -> if (completedTopics > 0) topicFraction.coerceIn(0.15f, 0.95f) else 0.5f
    }
}

@Composable
internal fun statusColorFor(status: SyllabusStatus): Color = when (status) {
    SyllabusStatus.UNEXPOSED -> DangerRed
    SyllabusStatus.EXPOSED -> WarningAmber
    SyllabusStatus.MASTERED -> ProductivityGreen
}

@Composable
internal fun subjectColorFor(subject: SyllabusSubject): Color = when (subject) {
    SyllabusSubject.PHYSICS -> SubjectPhysicsBlue
    SyllabusSubject.CHEMISTRY -> SubjectChemistryAmber
    SyllabusSubject.BOTANY -> SubjectBotanyEmerald
    SyllabusSubject.ZOOLOGY -> SubjectZoologyPurple
}

@Composable
fun NeetSyllabusDashboard(
    viewModel: RegenerationViewModel,
    onOpenAiCoach: () -> Unit
) {
    val progressState by viewModel.syllabusProgressState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val syncBusy by viewModel.syllabusSyncBusy.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val progressDocs = (progressState as? UiState.Success)?.data.orEmpty()
    val progressById = remember(progressDocs) {
        progressDocs.associateBy { it.chapterId.ifBlank { it.id } }
    }

    val allChapters = NeetOfficialSyllabus.allChapters
    val stats = remember { NeetOfficialSyllabus.stats() }

    // Filters
    var selectedClass by remember { mutableStateOf<Int?>(null) } // null = All, 11, 12
    var selectedSubject by remember { mutableStateOf<SyllabusSubject?>(null) }
    var selectedChemBranch by remember { mutableStateOf<ChemistryBranch?>(null) }
    var selectedStatus by remember { mutableStateOf<SyllabusStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    // Individual & Bulk Selection
    var bulkMode by remember { mutableStateOf(false) }
    var selectedChapterIds by remember { mutableStateOf(setOf<String>()) }
    var inspectingChapter by remember { mutableStateOf<OfficialSyllabusChapter?>(null) }

    val overallSummary = remember(progressById) { computeChapterProgress(allChapters, progressById) }
    val class11Summary = remember(progressById) {
        computeChapterProgress(allChapters.filter { it.classLevel == 11 }, progressById)
    }
    val class12Summary = remember(progressById) {
        computeChapterProgress(allChapters.filter { it.classLevel == 12 }, progressById)
    }

    val filteredChapters = remember(
        progressById,
        selectedClass,
        selectedSubject,
        selectedChemBranch,
        selectedStatus,
        searchQuery
    ) {
        val q = searchQuery.trim().lowercase()
        allChapters.filter { chap ->
            val rec = progressById[chap.chapterId]
            val st = SyllabusStatus.fromKey(rec?.status ?: SyllabusStatus.UNEXPOSED.key)
            val matchesClass = selectedClass == null || chap.classLevel == selectedClass
            val matchesSubject = selectedSubject == null || chap.subject == selectedSubject
            val matchesChem = selectedChemBranch == null ||
                (chap.subject == SyllabusSubject.CHEMISTRY && chap.chemistryBranch == selectedChemBranch)
            val matchesStatus = selectedStatus == null || st == selectedStatus
            val matchesSearch = q.isEmpty() ||
                chap.chapterName.lowercase().contains(q) ||
                chap.officialUnit.lowercase().contains(q) ||
                chap.topics.any { t ->
                    t.title.lowercase().contains(q) ||
                        t.subtopics.any { sub -> sub.lowercase().contains(q) }
                }
            matchesClass && matchesSubject && matchesChem && matchesStatus && matchesSearch
        }
    }

    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky Bulk Action Bar when bulk selection has active chapters
        AnimatedVisibility(
            visible = bulkMode,
            enter = if (motion.reduceMotion) fadeIn(tween(0)) else fadeIn(tween(200)) + expandVertically(tween(200)),
            exit = if (motion.reduceMotion) fadeOut(tween(0)) else fadeOut(tween(150)) + shrinkVertically(tween(150))
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedChapterIds.size} selected",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    selectedChapterIds = filteredChapters.map { it.chapterId }.toSet()
                                },
                                modifier = Modifier.testTag("syllabus_bulk_select_all")
                            ) {
                                Text("Select Filtered (${filteredChapters.size})")
                            }
                            TextButton(
                                onClick = {
                                    selectedChapterIds = emptySet()
                                    bulkMode = false
                                }
                            ) {
                                Text("Done")
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SyllabusStatus.entries.forEach { targetStatus ->
                            OutlinedButton(
                                onClick = {
                                    viewModel.bulkSetOfficialChapterStatus(selectedChapterIds, targetStatus)
                                    selectedChapterIds = emptySet()
                                },
                                enabled = selectedChapterIds.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, statusColorFor(targetStatus).copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("syllabus_bulk_mark_${targetStatus.key.lowercase()}")
                            ) {
                                Text(
                                    text = "${targetStatus.indicator} ${targetStatus.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Official NEET UG 2026 Overview & Target Card
            item {
                PrecisionCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = TurquoiseAccent.copy(alpha = 0.42f),
                    accentGlow = TurquoiseAccent
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            DataProvenanceBadge(
                                label = "OFFICIAL NEET (UG)-2026 SYLLABUS",
                                accentColor = TurquoiseAccent
                            )
                            Spacer(Modifier.height(6.dp))
                            AnimatedIntCounter(
                                targetValue = (overallSummary.weightedProgress * 100).toInt(),
                                formatter = { "$it% Readiness" },
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${stats.chapterCount} Chapters • ${stats.topicCount} Topics • ${stats.subtopicCount} Subtopics",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            CircularProgressRing(
                                progress = overallSummary.weightedProgress,
                                ringColor = TurquoiseAccent,
                                secondaryRingColor = ProductivityGreen,
                                strokeWidth = 6.dp,
                                size = 56.dp,
                                enableGlow = false
                            ) {
                                AnimatedIntCounter(
                                    targetValue = (overallSummary.weightedProgress * 100).toInt(),
                                    formatter = { "$it%" },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TurquoiseAccent
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "TARGET ${profile?.neetTargetScore ?: 680}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (syncBusy) {
                                    Spacer(Modifier.width(6.dp))
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    IconButton(
                                        onClick = { viewModel.syncMissingOfficialSyllabus() },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("syllabus_sync_db_button")
                                    ) {
                                        Icon(
                                            Icons.Filled.Sync,
                                            contentDescription = "Verify cloud syllabus sync",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    AnimatedLinearProgressBar(
                        progress = overallSummary.weightedProgress,
                        color = MaterialTheme.colorScheme.primary,
                        height = 8.dp
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusCounterPill(
                            label = "🔴 Unexposed",
                            count = overallSummary.unexposedCount,
                            accent = MaterialTheme.colorScheme.error
                        )
                        StatusCounterPill(
                            label = "🟡 Exposed",
                            count = overallSummary.exposedCount,
                            accent = MaterialTheme.colorScheme.tertiary
                        )
                        StatusCounterPill(
                            label = "🟢 Mastered",
                            count = overallSummary.masteredCount,
                            accent = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 2. Class 11 & Class 12 Split Dashboard Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClassProgressTile(
                        title = "CLASS 11",
                        summary = class11Summary,
                        selected = selectedClass == 11,
                        onClick = { selectedClass = if (selectedClass == 11) null else 11 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("syllabus_class11_card")
                    )
                    ClassProgressTile(
                        title = "CLASS 12",
                        summary = class12Summary,
                        selected = selectedClass == 12,
                        onClick = { selectedClass = if (selectedClass == 12) null else 12 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("syllabus_class12_card")
                    )
                }
            }

            // 3. Subject-Wise Dashboards (Physics, Chemistry [Physical/Inorganic/Organic], Botany, Zoology)
            item {
                PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "SUBJECT-WISE DASHBOARD",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(10.dp))

                    SyllabusSubject.entries.forEach { subj ->
                        val subjChapters = allChapters.filter {
                            it.subject == subj && (selectedClass == null || it.classLevel == selectedClass)
                        }
                        val summary = computeChapterProgress(subjChapters, progressById)
                        val accent = subjectColorFor(subj)
                        val isSelected = selectedSubject == subj

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedSubject = if (isSelected) null else subj
                                    if (selectedSubject != SyllabusSubject.CHEMISTRY) {
                                        selectedChemBranch = null
                                    }
                                }
                                .padding(vertical = 4.dp)
                                .testTag("syllabus_subject_dash_${subj.key.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = subj.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "🟢${summary.masteredCount}  🟡${summary.exposedCount}  🔴${summary.unexposedCount}  (${(summary.weightedProgress * 100).toInt()}%)",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            AnimatedLinearProgressBar(
                                progress = summary.weightedProgress,
                                color = accent,
                                height = 6.dp
                            )

                            // Chemistry Branch Breakdown (Physical / Inorganic / Organic)
                            if (subj == SyllabusSubject.CHEMISTRY) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        ChemistryBranch.PHYSICAL,
                                        ChemistryBranch.INORGANIC,
                                        ChemistryBranch.ORGANIC
                                    ).forEach { branch ->
                                        val branchChaps = subjChapters.filter { it.chemistryBranch == branch }
                                        val bSum = computeChapterProgress(branchChaps, progressById)
                                        val activeBranch = selectedChemBranch == branch
                                        Surface(
                                            color = if (activeBranch) MaterialTheme.colorScheme.tertiaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (activeBranch) MaterialTheme.colorScheme.tertiary
                                                else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    selectedSubject = SyllabusSubject.CHEMISTRY
                                                    selectedChemBranch = if (activeBranch) null else branch
                                                }
                                                .testTag("syllabus_chem_branch_${branch.key.lowercase()}")
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                                Text(
                                                    text = branch.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${bSum.masteredCount}/${bSum.totalChapters} • ${(bSum.weightedProgress * 100).toInt()}%",
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // 4. Search, Filters & Bulk Mode Toggle
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search chapter, official unit, topic or subtopic...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search syllabus") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("syllabus_search_input")
                    )

                    // Subject filter chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSubject == null,
                                onClick = {
                                    selectedSubject = null
                                    selectedChemBranch = null
                                },
                                label = { Text("All Subjects") }
                            )
                        }
                        items(SyllabusSubject.entries) { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = {
                                    selectedSubject = if (selectedSubject == subj) null else subj
                                    if (selectedSubject != SyllabusSubject.CHEMISTRY) selectedChemBranch = null
                                },
                                label = { Text(subj.displayName) }
                            )
                        }
                    }

                    // Status filter chips + Bulk Select toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedStatus == null,
                                    onClick = { selectedStatus = null },
                                    label = { Text("All (${filteredChapters.size})") }
                                )
                            }
                            items(SyllabusStatus.entries) { st ->
                                FilterChip(
                                    selected = selectedStatus == st,
                                    onClick = { selectedStatus = if (selectedStatus == st) null else st },
                                    label = { Text("${st.indicator} ${st.label}") }
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        FilledTonalButton(
                            onClick = {
                                bulkMode = !bulkMode
                                if (!bulkMode) selectedChapterIds = emptySet()
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("syllabus_bulk_toggle_button")
                        ) {
                            Icon(
                                if (bulkMode) Icons.Filled.DoneAll else Icons.Filled.CheckBox,
                                contentDescription = "Bulk select chapters",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (bulkMode) "Bulk On" else "Bulk", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (progressState is UiState.Loading) {
                item {
                    MidnightShimmerCard(height = 96.dp)
                }
            }

            // Firestore error state banner (if any)
            if (progressState is UiState.Error) {
                item {
                    PrecisionCard(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        borderColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Cloud sync error: ${(progressState as UiState.Error).message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // 5. Filtered Chapters List
            if (filteredChapters.isEmpty()) {
                item {
                    PrecisionCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No official NEET UG 2026 chapters match the active filters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredChapters, key = { it.chapterId }) { chapter ->
                    val progress = progressById[chapter.chapterId]
                    val status = SyllabusStatus.fromKey(progress?.status ?: SyllabusStatus.UNEXPOSED.key)
                    val isChecked = chapter.chapterId in selectedChapterIds

                    SyllabusChapterCard(
                        chapter = chapter,
                        progress = progress,
                        status = status,
                        bulkMode = bulkMode,
                        selectedForBulk = isChecked,
                        onToggleBulkSelect = {
                            selectedChapterIds = if (isChecked) {
                                selectedChapterIds - chapter.chapterId
                            } else {
                                selectedChapterIds + chapter.chapterId
                            }
                        },
                        onCycleStatus = {
                            val nextStatus = status.next()
                            triggerMilestoneHaptic(
                                haptic = haptic,
                                settings = motion,
                                strong = nextStatus == SyllabusStatus.MASTERED
                            )
                            viewModel.setOfficialChapterStatus(chapter, nextStatus)
                        },
                        onInspect = {
                            if (bulkMode) {
                                selectedChapterIds = if (isChecked) {
                                    selectedChapterIds - chapter.chapterId
                                } else {
                                    selectedChapterIds + chapter.chapterId
                                }
                            } else {
                                inspectingChapter = chapter
                            }
                        }
                    )
                }
            }
        }
    }

    inspectingChapter?.let { activeChapter ->
        val liveProgress = progressById[activeChapter.chapterId]
        OfficialChapterDetailDialog(
            chapter = activeChapter,
            progress = liveProgress,
            onDismiss = { inspectingChapter = null },
            onSelectStatus = { newStatus ->
                viewModel.setOfficialChapterStatus(activeChapter, newStatus)
            },
            onToggleTopic = { topicId ->
                viewModel.toggleOfficialTopicCompleted(activeChapter, topicId)
            },
            onSaveMeta = { status, revisions, notes ->
                viewModel.updateOfficialChapterDetails(activeChapter, status, revisions, notes)
            },
            onPracticeWithAi = {
                inspectingChapter = null
                viewModel.practiceOfficialChapterWithAi(activeChapter)
                onOpenAiCoach()
            },
            onStartProtectedStudy = { durationMin ->
                inspectingChapter = null
                viewModel.startProtectedNeetStudySession(
                    chapterTitle = "Class ${activeChapter.classLevel}: ${activeChapter.chapterName}",
                    subjectTag = activeChapter.subject.key,
                    durationMinutes = durationMin,
                    chapterId = activeChapter.chapterId,
                    chapterName = activeChapter.chapterName
                )
            }
        )
    }
}

@Composable
private fun StatusCounterPill(label: String, count: Int, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedIntCounter(
            targetValue = count,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ClassProgressTile(
    title: String,
    summary: ChapterProgressSummary,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    val animatedBorder by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(220),
        label = "class_tile_border_$title"
    )
    PrecisionCard(
        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceContainer,
        borderColor = animatedBorder,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            AnimatedIntCounter(
                targetValue = (summary.weightedProgress * 100).toInt(),
                formatter = { "$it%" },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(6.dp))
        AnimatedLinearProgressBar(
            progress = summary.weightedProgress,
            color = MaterialTheme.colorScheme.primary,
            height = 5.dp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${summary.masteredCount}/${summary.totalChapters} mastered • ${summary.exposedCount} exposed",
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SyllabusChapterCard(
    chapter: OfficialSyllabusChapter,
    progress: NeetSyllabusProgress?,
    status: SyllabusStatus,
    bulkMode: Boolean,
    selectedForBulk: Boolean,
    onToggleBulkSelect: () -> Unit,
    onCycleStatus: () -> Unit,
    onInspect: () -> Unit
) {
    val motion = LocalMotionSettings.current
    val targetStatusColor = statusColorFor(status)
    val animatedStatusColor by animateColorAsState(
        targetValue = targetStatusColor,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(320),
        label = "chapter_status_color_${chapter.chapterId}"
    )
    val subjectColor = subjectColorFor(chapter.subject)
    val completedTopics = progress?.completedTopicIds?.size ?: 0
    val fraction = chapterProgressFraction(chapter, progress)
    val revisions = progress?.revisionCount ?: 0L

    // Subtle confirmation pulse & particle burst when a chapter transitions manually to MASTERED
    var prevStatus by remember(chapter.chapterId) { mutableStateOf(status) }
    var statusPulse by remember(chapter.chapterId) { mutableStateOf(false) }
    var masteryBurstKey by remember(chapter.chapterId) { mutableIntStateOf(0) }

    LaunchedEffect(status) {
        if (status != prevStatus) {
            if (!motion.reduceMotion) {
                statusPulse = true
                if (status == SyllabusStatus.MASTERED) {
                    masteryBurstKey += 1
                }
                delay(240L)
                statusPulse = false
            }
            prevStatus = status
        }
    }

    val badgeScale by animateFloatAsState(
        targetValue = if (statusPulse) 1.1f else 1f,
        animationSpec = if (motion.reduceMotion) tween(0) else spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chapter_badge_scale_${chapter.chapterId}"
    )

    val cardBorder by animateColorAsState(
        targetValue = when {
            selectedForBulk -> MaterialTheme.colorScheme.primary
            status == SyllabusStatus.MASTERED -> ProductivityGreen.copy(alpha = 0.42f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = if (motion.reduceMotion) tween(0) else tween(300),
        label = "chapter_card_border_${chapter.chapterId}"
    )

    PrecisionCard(
        borderColor = cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect)
            .testTag("syllabus_chapter_card_${chapter.chapterId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            if (bulkMode) {
                Checkbox(
                    checked = selectedForBulk,
                    onCheckedChange = { onToggleBulkSelect() },
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DataProvenanceBadge(
                        label = "CLASS ${chapter.classLevel}",
                        accentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    DataProvenanceBadge(
                        label = if (chapter.chemistryBranch != ChemistryBranch.NONE) {
                            "${chapter.chemistryBranch.displayName.uppercase()} CHEM"
                        } else {
                            chapter.subject.displayName.uppercase()
                        },
                        accentColor = subjectColor
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = chapter.chapterName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = chapter.officialUnit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(contentAlignment = Alignment.Center) {
                CelebrationParticleBurst(
                    triggerKey = masteryBurstKey,
                    primaryColor = ProductivityGreen,
                    secondaryColor = TurquoiseAccent,
                    modifier = Modifier.size(72.dp)
                )
                Surface(
                    color = animatedStatusColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, animatedStatusColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = badgeScale
                            scaleY = badgeScale
                        }
                        .clickable(onClick = onCycleStatus)
                        .testTag("syllabus_status_cycle_${chapter.chapterId}")
                ) {
                    Text(
                        text = "${status.indicator} ${status.label.uppercase()}",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = animatedStatusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        AnimatedLinearProgressBar(
            progress = fraction,
            color = animatedStatusColor,
            height = 5.dp
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$completedTopics/${chapter.totalTopicCount} topics • ${chapter.totalSubtopicCount} subtopics",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${(fraction * 100).toInt()}% • Rev $revisions",
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = animatedStatusColor
            )
        }
    }
}
