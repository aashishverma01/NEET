package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.analytics.SubjectBreakdownSummary
import com.example.analytics.SubjectChartRange
import com.example.analytics.SubjectDailyBar
import com.example.analytics.SubjectHistoryPeriod
import com.example.analytics.SubjectStudyAnalyticsData
import com.example.analytics.SubjectStudyFormatters
import com.example.data.FocusSession
import com.example.data.StudySubject
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.MidnightBorder
import com.example.ui.theme.MidnightElevated
import com.example.ui.theme.MidnightHighest
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SubjectBotanyEmerald
import com.example.ui.theme.SubjectChemistryAmber
import com.example.ui.theme.SubjectPhysicsBlue
import com.example.ui.theme.SubjectZoologyPurple
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

fun subjectColor(subject: StudySubject): Color = when (subject) {
    StudySubject.PHYSICS -> SubjectPhysicsBlue
    StudySubject.CHEMISTRY -> SubjectChemistryAmber
    StudySubject.BOTANY -> SubjectBotanyEmerald
    StudySubject.ZOOLOGY -> SubjectZoologyPurple
}

fun subjectColorOrFallback(raw: String?, fallback: Color = CyanAccent): Color {
    val parsed = StudySubject.fromKeyOrNull(raw)
    return if (parsed != null) subjectColor(parsed) else fallback
}

/**
 * Interactive 4-subject stacked bar chart card.
 * Displays real completed study hours stacked by Physics (#60A5FA), Chemistry (#FBBF24),
 * Botany (#34D399), and Zoology (#C084FC) across Today, Last 7 Days, and Last 30 Days.
 * Supports tapping any bar to inspect exact per-subject durations for that date.
 */
@Composable
fun SubjectStackedBarChartCard(
    data: SubjectStudyAnalyticsData,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    initialRange: SubjectChartRange = SubjectChartRange.SEVEN_DAYS,
    onOpenFullAnalytics: (() -> Unit)? = null
) {
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    var selectedRange by rememberSaveable { mutableStateOf(initialRange) }
    val bars = remember(data, selectedRange) { data.barsFor(selectedRange) }

    // Default inspection index to the most recent day that has study data, or last bar
    var selectedIdx by remember(selectedRange, bars) {
        val lastNonZero = bars.indexOfLast { it.totalSeconds > 0L }
        mutableIntStateOf(if (lastNonZero >= 0) lastNonZero else (bars.lastIndex).coerceAtLeast(0))
    }

    var revealTarget by remember(selectedRange, bars) { mutableStateOf(motion.reduceMotion) }
    LaunchedEffect(selectedRange, bars) {
        revealTarget = true
    }
    val revealProgress by animateFloatAsState(
        targetValue = if (revealTarget) 1f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(480, easing = FastOutSlowInEasing),
        label = "subject_stacked_reveal"
    )

    val rangeSummary = when (selectedRange) {
        SubjectChartRange.TODAY -> data.todaySummary
        SubjectChartRange.SEVEN_DAYS -> data.weeklySummary
        SubjectChartRange.THIRTY_DAYS -> data.monthlySummary
    }
    val hasAnyData = remember(bars) { bars.any { it.totalSeconds > 0L } }
    val activeBar: SubjectDailyBar? = bars.getOrNull(selectedIdx)

    PrecisionCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (compact) "home_subject_study_chart" else "analytics_subject_study_chart"),
        borderColor = SubjectPhysicsBlue.copy(alpha = 0.38f),
        accentGlow = SubjectPhysicsBlue
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = "Subject-wise study graph",
                    tint = SubjectPhysicsBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = if (compact) "SUBJECT-WISE STUDY HOURS" else "Subject-Wise Study Analytics",
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium,
                        color = if (compact) SubjectPhysicsBlue else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${selectedRange.label}: ${SubjectStudyFormatters.formatDuration(rangeSummary.totalSeconds)} • ${rangeSummary.totalSessions} sessions",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onOpenFullAnalytics != null) {
                Text(
                    text = "Details →",
                    style = MaterialTheme.typography.labelMedium,
                    color = CyanAccent,
                    modifier = Modifier
                        .clickable(onClick = onOpenFullAnalytics)
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("home_subject_analytics_link")
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Range Selector: Today | Last 7 Days | Last 30 Days
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SubjectChartRange.entries.forEachIndexed { idx, range ->
                val shortLabel = when (range) {
                    SubjectChartRange.TODAY -> "Today"
                    SubjectChartRange.SEVEN_DAYS -> "Last 7 Days"
                    SubjectChartRange.THIRTY_DAYS -> "Last 30 Days"
                }
                SegmentedButton(
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = SubjectChartRange.entries.size),
                    selected = selectedRange == range,
                    onClick = {
                        if (selectedRange != range) {
                            triggerMilestoneHaptic(haptic, motion, strong = false)
                            selectedRange = range
                        }
                    },
                    icon = {},
                    modifier = Modifier.testTag("subject_chart_range_${range.name}")
                ) {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 4-Subject Color Legend
        SubjectLegendRow()

        Spacer(Modifier.height(12.dp))

        if (!hasAnyData) {
            Surface(
                color = MidnightElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MidnightBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = if (compact) 16.dp else 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No subject-wise study sessions recorded for ${selectedRange.label.lowercase(Locale.US)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Select Physics, Chemistry, Botany, or Zoology in Focus Mode and finish a session to populate your stacked study graph.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val rawMaxHours = remember(bars) {
                bars.maxOfOrNull { it.totalHours } ?: 0f
            }
            // Nice readable Y-axis ceiling in hours (minimum 1h scale so small sessions still look clear)
            val yMaxHours = remember(rawMaxHours) {
                when {
                    rawMaxHours <= 0.5f -> 0.5f
                    rawMaxHours <= 1f -> 1f
                    rawMaxHours <= 2f -> 2f
                    rawMaxHours <= 4f -> 4f
                    else -> ceil(rawMaxHours.toDouble()).toFloat()
                }
            }
            val yTicks = remember(yMaxHours) {
                listOf(yMaxHours, yMaxHours * 0.5f, 0f)
            }
            val chartHeight = if (compact) 148.dp else 188.dp

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(chartHeight),
                verticalAlignment = Alignment.Bottom
            ) {
                // Y-axis hours labels
                Column(
                    modifier = Modifier
                        .width(34.dp)
                        .height(chartHeight),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    yTicks.forEach { tick ->
                        Text(
                            text = SubjectStudyFormatters.formatHoursAxis(tick),
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                }

                // Stacked Bar Canvas (tappable columns)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(chartHeight)
                        .pointerInput(bars) {
                            detectTapGestures { offset ->
                                if (bars.isNotEmpty() && size.width > 0) {
                                    val idx = ((offset.x / size.width.toFloat()) * bars.size)
                                        .toInt()
                                        .coerceIn(0, bars.lastIndex)
                                    if (selectedIdx != idx) {
                                        selectedIdx = idx
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val topPad = 6.dp.toPx()
                        val bottomPad = 4.dp.toPx()
                        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

                        // Horizontal reference gridlines at 100%, 50%, 0%
                        val gridColor = MidnightBorder.copy(alpha = 0.7f)
                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = topPad + usableH * frac
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        val count = bars.size.coerceAtLeast(1)
                        val slotW = w / count.toFloat()
                        val maxBarW = when (selectedRange) {
                            SubjectChartRange.TODAY -> 56.dp.toPx()
                            SubjectChartRange.SEVEN_DAYS -> 26.dp.toPx()
                            SubjectChartRange.THIRTY_DAYS -> 8.dp.toPx()
                        }
                        val barW = (slotW * if (count > 10) 0.68f else 0.56f).coerceIn(4.dp.toPx(), maxBarW)
                        val cornerR = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                        bars.forEachIndexed { idx, bar ->
                            val centerX = slotW * idx + slotW / 2f
                            val leftX = centerX - barW / 2f
                            val isSelected = idx == selectedIdx

                            if (isSelected) {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.06f),
                                    topLeft = Offset((centerX - (slotW * 0.44f)).coerceAtLeast(0f), topPad),
                                    size = Size((slotW * 0.88f).coerceAtMost(w), usableH),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                            }

                            if (bar.totalSeconds <= 0L) {
                                // Subtle zero baseline tick
                                drawRoundRect(
                                    color = MidnightHighest.copy(alpha = 0.7f),
                                    topLeft = Offset(leftX, topPad + usableH - 2.dp.toPx()),
                                    size = Size(barW, 2.dp.toPx()),
                                    cornerRadius = cornerR
                                )
                            } else {
                                val segments = listOf(
                                    StudySubject.PHYSICS to bar.hoursFor(StudySubject.PHYSICS),
                                    StudySubject.CHEMISTRY to bar.hoursFor(StudySubject.CHEMISTRY),
                                    StudySubject.BOTANY to bar.hoursFor(StudySubject.BOTANY),
                                    StudySubject.ZOOLOGY to bar.hoursFor(StudySubject.ZOOLOGY)
                                ).filter { it.second > 0f }

                                var currentBottomY = topPad + usableH
                                segments.forEachIndexed { segIdx, (subject, hours) ->
                                    val rawSegH = ((hours / yMaxHours) * usableH * revealProgress)
                                        .coerceAtLeast(if (hours > 0f) 3.dp.toPx() else 0f)
                                    val segTopY = (currentBottomY - rawSegH).coerceAtLeast(topPad)
                                    val actualH = (currentBottomY - segTopY).coerceAtLeast(0f)
                                    val baseColor = subjectColor(subject)
                                    val drawColor = if (isSelected) baseColor else baseColor.copy(alpha = 0.86f)

                                    if (actualH > 0.5f) {
                                        if (segIdx == segments.lastIndex) {
                                            drawRoundRect(
                                                color = drawColor,
                                                topLeft = Offset(leftX, segTopY),
                                                size = Size(barW, actualH),
                                                cornerRadius = cornerR
                                            )
                                        } else {
                                            drawRect(
                                                color = drawColor,
                                                topLeft = Offset(leftX, segTopY),
                                                size = Size(barW, actualH)
                                            )
                                        }
                                    }
                                    currentBottomY = segTopY
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // X-axis Labels (Days of week for 7D, Today for Today, spaced date ticks for 30D)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 34.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                when (selectedRange) {
                    SubjectChartRange.TODAY -> {
                        val bar = bars.firstOrNull()
                        Text(
                            text = bar?.let { "Today (${it.dayLabel} ${it.shortDateLabel})" } ?: "Today",
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    SubjectChartRange.SEVEN_DAYS -> {
                        bars.forEachIndexed { idx, bar ->
                            val isSel = idx == selectedIdx
                            Text(
                                text = bar.dayLabel,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSel) CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedIdx = idx }
                            )
                        }
                    }
                    SubjectChartRange.THIRTY_DAYS -> {
                        val labelIndices = listOf(0, 7, 14, 21, bars.lastIndex).distinct().filter { it in bars.indices }
                        labelIndices.forEach { idx ->
                            val bar = bars[idx]
                            Text(
                                text = bar.shortDateLabel,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                color = if (idx == selectedIdx) CyanAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Interactive Bar Inspection Panel (tap any bar to inspect exact per-subject duration)
            if (activeBar != null) {
                Spacer(Modifier.height(10.dp))
                AnimatedContent(
                    targetState = activeBar,
                    transitionSpec = {
                        if (motion.reduceMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "subject_bar_inspector"
                ) { bar ->
                    Surface(
                        color = MidnightElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MidnightBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subject_chart_inspector")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (bar.dateIso == data.todayIso) {
                                        "Today • ${bar.dayLabel}, ${bar.shortDateLabel}"
                                    } else {
                                        "${bar.dayLabel}, ${bar.dateIso}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Total ${SubjectStudyFormatters.formatDuration(bar.totalSeconds)}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanAccent
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StudySubject.entries.forEach { subject ->
                                    val sec = bar.secondsFor(subject)
                                    val color = subjectColor(subject)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = subject.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = color
                                        )
                                        Text(
                                            text = SubjectStudyFormatters.formatDuration(sec),
                                            fontFamily = MonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (sec > 0L) FontWeight.Bold else FontWeight.Normal,
                                            color = if (sec > 0L) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant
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
}

@Composable
fun SubjectLegendRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StudySubject.entries.forEach { subject ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(subjectColor(subject))
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = subject.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Daily Subject Summary card showing:
 * - Total study duration today (exact sum of the 4 subjects)
 * - Physics, Chemistry, Botany, and Zoology durations & percentage contributions
 */
@Composable
fun DailySubjectSummaryCard(
    summary: SubjectBreakdownSummary,
    modifier: Modifier = Modifier,
    title: String = "Daily Subject Summary",
    subtitle: String = "Today's exact study breakdown by subject"
) {
    PrecisionCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_subject_summary_card"),
        borderColor = SubjectBotanyEmerald.copy(alpha = 0.35f),
        accentGlow = SubjectBotanyEmerald
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = SubjectStudyFormatters.formatDuration(summary.totalSeconds),
                    fontFamily = MonoFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${summary.totalSessions} completed",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Proportional 4-subject stacked horizontal bar
        SubjectProportionBar(summary = summary)

        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            summary.items.forEach { item ->
                val color = subjectColor(item.subject)
                val fraction = if (summary.totalSeconds > 0L) {
                    (item.durationSeconds.toFloat() / summary.totalSeconds.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = item.subject.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = SubjectStudyFormatters.formatDuration(item.durationSeconds),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (item.durationSeconds > 0L) color else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                color = color.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(0.8.dp, color.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "${item.sharePercent}%",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = color,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    AnimatedLinearProgressBar(
                        progress = fraction,
                        color = color,
                        height = 5.dp
                    )
                }
            }
        }
    }
}

@Composable
fun SubjectProportionBar(
    summary: SubjectBreakdownSummary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MidnightHighest)
    ) {
        if (summary.totalSeconds > 0L) {
            StudySubject.entries.forEach { subj ->
                val sec = summary.secondsFor(subj)
                if (sec > 0L) {
                    val weight = (sec.toFloat() / summary.totalSeconds.toFloat()).coerceAtLeast(0.01f)
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .height(8.dp)
                            .background(subjectColor(subj))
                    )
                }
            }
        }
    }
}

/**
 * Full Subject-Wise History section inside Analytics:
 * - Daily / Weekly / Monthly subject-wise study records
 * - Date filter for inspecting individual focus sessions on any recorded day
 * - Chapter-wise study duration breakdown where chapter tracking exists
 */
@Composable
fun SubjectStudyHistorySection(
    data: SubjectStudyAnalyticsData,
    modifier: Modifier = Modifier
) {
    var selectedPeriod by rememberSaveable { mutableStateOf(SubjectHistoryPeriod.DAILY) }
    var selectedDateFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    val periodRecords = when (selectedPeriod) {
        SubjectHistoryPeriod.DAILY -> data.dailyHistory
        SubjectHistoryPeriod.WEEKLY -> data.weeklyHistory
        SubjectHistoryPeriod.MONTHLY -> data.monthlyHistory
    }

    val filteredSessions = remember(data.classifiedSessions, selectedDateFilter) {
        val date = selectedDateFilter
        if (date.isNullOrBlank()) data.classifiedSessions
        else data.classifiedSessions.filter { it.dateIso == date }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Daily / Weekly / Monthly Subject-Wise Records
        PrecisionCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subject_history_records_card")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = "Subject history",
                    tint = CyanAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Subject-Wise Study History",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Daily, weekly, and monthly subject totals from completed sessions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SubjectHistoryPeriod.entries.forEachIndexed { idx, period ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = SubjectHistoryPeriod.entries.size),
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        icon = {},
                        modifier = Modifier.testTag("subject_history_period_${period.name}")
                    ) {
                        Text(period.label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            if (periodRecords.isEmpty()) {
                Text(
                    text = "No completed subject sessions recorded yet for ${selectedPeriod.label.lowercase(Locale.US)} history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    periodRecords.take(8).forEach { rec ->
                        Surface(
                            color = MidnightElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MidnightBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rec.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = rec.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = SubjectStudyFormatters.formatDuration(rec.summary.totalSeconds),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanAccent
                                    )
                                }
                                Spacer(Modifier.height(7.dp))
                                SubjectProportionBar(summary = rec.summary)
                                Spacer(Modifier.height(7.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    StudySubject.entries.forEach { subj ->
                                        val sec = rec.summary.secondsFor(subj)
                                        Text(
                                            text = "${subj.shortLabel} ${SubjectStudyFormatters.formatDuration(sec)}",
                                            fontFamily = MonoFontFamily,
                                            fontSize = 10.sp,
                                            color = if (sec > 0L) subjectColor(subj) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Chapter-Wise Study Durations (when chapter tracking exists)
        if (data.chapterDurations.isNotEmpty()) {
            PrecisionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subject_chapter_durations_card"),
                borderColor = SubjectZoologyPurple.copy(alpha = 0.35f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Book,
                        contentDescription = "Chapter-wise durations",
                        tint = SubjectZoologyPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Chapter-Wise Study Durations",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Exact study time logged against NEET chapters",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val maxSec = data.chapterDurations.maxOfOrNull { it.totalSeconds }?.coerceAtLeast(1L) ?: 1L
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    data.chapterDurations.take(10).forEach { chap ->
                        val color = subjectColor(chap.subject)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = chap.chapterName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${chap.subject.displayName} • ${chap.sessionCount} session${if (chap.sessionCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color
                                    )
                                }
                                Text(
                                    text = SubjectStudyFormatters.formatDuration(chap.totalSeconds),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = color
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            AnimatedLinearProgressBar(
                                progress = (chap.totalSeconds.toFloat() / maxSec.toFloat()).coerceIn(0.05f, 1f),
                                color = color,
                                height = 4.dp
                            )
                        }
                    }
                }
            }
        }

        // 3. Individual Focus Sessions with Date Filter
        PrecisionCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("subject_individual_sessions_card")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = "Individual focus sessions",
                    tint = SubjectChemistryAmber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Individual Study Sessions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${filteredSessions.size} verified subject session${if (filteredSessions.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (data.availableDateIsos.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedDateFilter == null,
                            onClick = { selectedDateFilter = null },
                            label = { Text("All Dates") },
                            modifier = Modifier.testTag("session_date_filter_all")
                        )
                    }
                    items(data.availableDateIsos.take(14)) { iso ->
                        FilterChip(
                            selected = selectedDateFilter == iso,
                            onClick = { selectedDateFilter = if (selectedDateFilter == iso) null else iso },
                            label = { Text(if (iso == data.todayIso) "Today" else iso) },
                            modifier = Modifier.testTag("session_date_filter_$iso")
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filteredSessions.isEmpty()) {
                Text(
                    text = "No completed subject-wise focus sessions match this date filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredSessions.take(20).forEachIndexed { idx, session ->
                        val subj = StudySubject.fromKeyOrNull(session.subjectTag)
                        val accent = subj?.let { subjectColor(it) } ?: CyanAccent
                        val activeText = SubjectStudyFormatters.formatDurationPrecise(session.effectiveActiveSeconds())
                        val pauseText = if (session.pauseDurationSeconds > 0L) {
                            " • Paused ${SubjectStudyFormatters.formatDuration(session.pauseDurationSeconds)}"
                        } else ""
                        val timeRange = if (session.startedAtMillis > 0L && session.endedAtMillis > session.startedAtMillis) {
                            "${timeFmt.format(Date(session.startedAtMillis))}–${timeFmt.format(Date(session.endedAtMillis))}"
                        } else session.dateIso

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
                                        color = accent.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = subj?.displayName ?: session.subjectTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = session.taskTitle.ifBlank { "${subj?.displayName ?: "Study"} Session" },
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
                                    text = "${session.dateIso} • $timeRange$pauseText",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = activeText,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                        if (idx < minOf(19, filteredSessions.lastIndex)) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MidnightBorder.copy(alpha = 0.55f),
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
