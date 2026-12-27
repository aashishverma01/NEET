package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.analytics.ChartPoint
import com.example.analytics.DonutSlice
import com.example.analytics.DualSeriesPoint
import com.example.analytics.HeatmapDayCell
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MidnightBorder
import com.example.ui.theme.MidnightElevated
import com.example.ui.theme.MidnightHighest
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProductivityGreen
import com.example.ui.theme.SubjectBotanyEmerald
import com.example.ui.theme.SubjectChemistryAmber
import com.example.ui.theme.SubjectPhysicsBlue
import com.example.ui.theme.SubjectZoologyPurple
import com.example.ui.theme.TurquoiseAccent
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

fun resolveAnalyticsColor(colorKey: String): Color = when (colorKey.uppercase()) {
    "SUBJECT_PHYSICS", "PHYSICS" -> SubjectPhysicsBlue
    "SUBJECT_CHEMISTRY", "CHEMISTRY" -> SubjectChemistryAmber
    "SUBJECT_BOTANY", "BOTANY" -> SubjectBotanyEmerald
    "SUBJECT_ZOOLOGY", "ZOOLOGY" -> SubjectZoologyPurple
    "GREEN" -> ProductivityGreen
    "CYAN" -> CyanAccent
    "TURQUOISE" -> TurquoiseAccent
    "AMBER" -> WarningAmber
    "RED" -> DangerRed
    else -> CyanAccent
}

@Composable
fun ChartLegendRow(
    items: List<Pair<String, Color>>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(8.dp),
                    shape = CircleShape,
                    color = color
                ) {}
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun InteractiveTooltipPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    Surface(
        modifier = modifier,
        color = MidnightElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        if (motion.reduceMotion) {
            Text(
                text = text,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        } else {
            AnimatedContent(
                targetState = text,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
                label = "tooltip_text_morph"
            ) { current ->
                Text(
                    text = current,
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * Interactive smooth cubic Bezier line chart with progressive left-to-right path draw,
 * vertical gradient fill, optional dashed target line, and tap-to-inspect vertical cursor + tooltip.
 */
@Composable
fun InteractiveSmoothLineChart(
    points: List<ChartPoint>,
    lineColor: Color = CyanAccent,
    seriesLabel: String = "Recorded",
    unitSuffix: String = "m",
    thresholdValue: Float? = null,
    thresholdLabel: String = "Target",
    thresholdColor: Color = WarningAmber,
    maxScaleOverride: Float? = null,
    emptyMessage: String = "No data recorded in this period.",
    chartHeight: Dp = 152.dp,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty() || points.all { it.value <= 0f }) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    var animStarted by remember(points) { mutableStateOf(motion.reduceMotion) }
    LaunchedEffect(points, motion.reduceMotion) { animStarted = true }
    val animProgress by animateFloatAsState(
        targetValue = if (animStarted || motion.reduceMotion) 1f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(durationMillis = 640, easing = FastOutSlowInEasing),
        label = "smooth_line_draw_anim"
    )

    val maxVal = maxScaleOverride ?: maxOf(
        points.maxOfOrNull { it.value } ?: 10f,
        thresholdValue ?: 0f,
        10f
    )
    val gridColor = MidnightBorder.copy(alpha = 0.45f)

    Column(modifier = modifier.fillMaxWidth()) {
        val legendItems = buildList {
            add(seriesLabel to lineColor)
            if (thresholdValue != null && thresholdValue > 0f) {
                add("$thresholdLabel (${thresholdValue.roundToInt()}$unitSuffix)" to thresholdColor)
            }
        }
        ChartLegendRow(items = legendItems)
        Spacer(Modifier.height(6.dp))
        val selected = points.getOrNull(selectedIdx)
        if (selected != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InteractiveTooltipPill(
                    text = selected.detail.ifBlank { "${selected.label}: ${selected.value.roundToInt()}$unitSuffix" },
                    accent = lineColor
                )
                Text(
                    text = "Tap point",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val nextIdx = if (points.size == 1) {
                            0
                        } else {
                            val padPx = 12.dp.toPx()
                            val usableW = (size.width - padPx * 2f).coerceAtLeast(1f)
                            val fraction = ((offset.x - padPx) / usableW).coerceIn(0f, 1f)
                            (fraction * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                        }
                        if (nextIdx != selectedIdx) {
                            selectedIdx = nextIdx
                            triggerMilestoneHaptic(haptic, motion, strong = false)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val padX = 12.dp.toPx()
            val padY = 12.dp.toPx()
            val chartW = (w - padX * 2f).coerceAtLeast(1f)
            val chartH = (h - padY * 2f).coerceAtLeast(1f)

            for (i in 0..2) {
                val y = padY + chartH * (i / 2f)
                drawLine(gridColor, Offset(padX, y), Offset(w - padX, y), 1.dp.toPx())
            }

            if (thresholdValue != null && thresholdValue > 0f) {
                val ratio = (thresholdValue / maxVal).coerceIn(0f, 1f)
                val limitY = padY + chartH * (1f - ratio)
                drawLine(
                    color = thresholdColor.copy(alpha = 0.72f),
                    start = Offset(padX, limitY),
                    end = Offset(w - padX, limitY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            val stepX = if (points.size > 1) chartW / (points.size - 1) else 0f
            val coords = points.mapIndexed { idx, pt ->
                val x = if (points.size == 1) w / 2f else padX + idx * stepX
                val ratio = (pt.value / maxVal).coerceIn(0f, 1f)
                val y = padY + chartH * (1f - ratio)
                Offset(x, y)
            }

            if (coords.size > 1) {
                val fullLinePath = Path()
                val fillPath = Path()
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) {
                        fullLinePath.moveTo(pt.x, pt.y)
                        fillPath.moveTo(pt.x, padY + chartH)
                        fillPath.lineTo(pt.x, pt.y)
                    } else {
                        val prev = coords[idx - 1]
                        val cx = (prev.x + pt.x) / 2f
                        fullLinePath.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                        fillPath.cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                    }
                }
                fillPath.lineTo(coords.last().x, padY + chartH)
                fillPath.close()

                // Reveal gradient area fill smoothly from left to right with the curve
                val revealRight = padX + chartW * animProgress
                clipRect(left = 0f, top = 0f, right = revealRight.coerceAtLeast(padX), bottom = h) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.25f * animProgress), Color.Transparent),
                            startY = padY,
                            endY = padY + chartH
                        )
                    )
                }

                // True progressive PathMeasure line drawing
                if (animProgress >= 0.999f) {
                    drawPath(
                        path = fullLinePath,
                        color = lineColor,
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                } else if (animProgress > 0.01f) {
                    val measure = PathMeasure()
                    measure.setPath(fullLinePath, false)
                    val partial = Path()
                    measure.getSegment(0f, measure.length * animProgress, partial, true)
                    drawPath(
                        path = partial,
                        color = lineColor,
                        style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            if (animProgress > 0.65f) {
                coords.getOrNull(selectedIdx)?.let { sel ->
                    drawLine(
                        color = lineColor.copy(alpha = 0.45f * ((animProgress - 0.65f) / 0.35f).coerceIn(0f, 1f)),
                        start = Offset(sel.x, padY),
                        end = Offset(sel.x, padY + chartH),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                }
            }

            coords.forEachIndexed { idx, pt ->
                val thresholdProgress = if (coords.size > 1) idx.toFloat() / (coords.size - 1).toFloat() else 0f
                val dotAlpha = ((animProgress - thresholdProgress * 0.85f) / 0.15f).coerceIn(0f, 1f)
                if (dotAlpha > 0.02f) {
                    val isSel = idx == selectedIdx
                    drawCircle(
                        color = lineColor.copy(alpha = (if (isSel) 0.32f else 0.18f) * dotAlpha),
                        radius = (if (isSel) 9.dp.toPx() else 5.5.dp.toPx()) * (0.6f + 0.4f * dotAlpha),
                        center = pt
                    )
                    drawCircle(
                        color = (if (isSel) Color.White else lineColor).copy(alpha = dotAlpha),
                        radius = (if (isSel) 4.5.dp.toPx() else 3.2.dp.toPx()) * (0.6f + 0.4f * dotAlpha),
                        center = pt
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                val isSel = idx == selectedIdx
                Text(
                    text = pt.label,
                    fontFamily = if (isSel) MonoFontFamily else null,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSel) lineColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Interactive dual-series bar chart supporting both side-by-side grouped comparison
 * (e.g., Focus Time vs Screen Time) and stacked bars (e.g., Clean vs Interrupted Focus).
 */
@Composable
fun InteractiveDualBarChart(
    points: List<DualSeriesPoint>,
    primaryLabel: String,
    secondaryLabel: String,
    primaryColor: Color = ProductivityGreen,
    secondaryColor: Color = CyanAccent,
    stacked: Boolean = false,
    unitSuffix: String = "m",
    emptyMessage: String = "No data available for this comparison yet.",
    chartHeight: Dp = 156.dp,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty() || points.all { it.primaryValue <= 0f && it.secondaryValue <= 0f }) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    var animStarted by remember(points) { mutableStateOf(motion.reduceMotion) }
    LaunchedEffect(points, motion.reduceMotion) { animStarted = true }
    val animProgress by animateFloatAsState(
        targetValue = if (animStarted || motion.reduceMotion) 1f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "dual_bar_anim"
    )

    val maxVal = if (stacked) {
        points.maxOfOrNull { it.primaryValue + it.secondaryValue }?.coerceAtLeast(10f) ?: 10f
    } else {
        points.maxOfOrNull { maxOf(it.primaryValue, it.secondaryValue) }?.coerceAtLeast(10f) ?: 10f
    }
    val gridColor = MidnightBorder.copy(alpha = 0.45f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendRow(
                items = listOf(primaryLabel to primaryColor, secondaryLabel to secondaryColor),
                modifier = Modifier.weight(1f)
            )
        }
        val selected = points.getOrNull(selectedIdx)
        if (selected != null) {
            Spacer(Modifier.height(6.dp))
            InteractiveTooltipPill(
                text = selected.detail.ifBlank {
                    "${selected.label}: $primaryLabel ${selected.primaryValue.roundToInt()}$unitSuffix • $secondaryLabel ${selected.secondaryValue.roundToInt()}$unitSuffix"
                },
                accent = primaryColor
            )
        }
        Spacer(Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val slotW = (size.width.toFloat() / points.size.coerceAtLeast(1).toFloat()).coerceAtLeast(1f)
                        val nextIdx = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                        if (nextIdx != selectedIdx) {
                            selectedIdx = nextIdx
                            triggerMilestoneHaptic(haptic, motion, strong = false)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val padTop = 8.dp.toPx()
            val padBottom = 6.dp.toPx()
            val chartH = (h - padTop - padBottom).coerceAtLeast(1f)

            for (i in 0..2) {
                val y = padTop + chartH * (i / 2f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), 1.dp.toPx())
            }

            val slotW = w / points.size
            points.forEachIndexed { idx, pt ->
                val isSel = idx == selectedIdx
                if (isSel) {
                    drawRoundRect(
                        color = MidnightElevated.copy(alpha = 0.7f),
                        topLeft = Offset(idx * slotW + 2.dp.toPx(), padTop),
                        size = Size((slotW - 4.dp.toPx()).coerceAtLeast(4f), chartH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }

                if (stacked) {
                    val barW = (slotW * 0.48f).coerceAtMost(26.dp.toPx())
                    val left = idx * slotW + (slotW - barW) / 2f
                    val pH = ((pt.primaryValue / maxVal) * chartH * animProgress).coerceAtLeast(0f)
                    val sH = ((pt.secondaryValue / maxVal) * chartH * animProgress).coerceAtLeast(0f)
                    val baseY = padTop + chartH
                    if (pH > 0f) {
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(left, baseY - pH),
                            size = Size(barW, pH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    if (sH > 0f) {
                        drawRoundRect(
                            color = secondaryColor,
                            topLeft = Offset(left, baseY - pH - sH),
                            size = Size(barW, sH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                } else {
                    val gap = 3.dp.toPx()
                    val singleW = ((slotW * 0.34f)).coerceAtMost(15.dp.toPx())
                    val groupW = singleW * 2f + gap
                    val groupLeft = idx * slotW + (slotW - groupW) / 2f
                    val pH = ((pt.primaryValue / maxVal) * chartH * animProgress)
                        .coerceAtLeast(if (pt.primaryValue > 0f && animProgress > 0.05f) 3.dp.toPx() else 0f)
                    val sH = ((pt.secondaryValue / maxVal) * chartH * animProgress)
                        .coerceAtLeast(if (pt.secondaryValue > 0f && animProgress > 0.05f) 3.dp.toPx() else 0f)
                    val baseY = padTop + chartH

                    if (pH > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(primaryColor, primaryColor.copy(alpha = 0.6f)),
                                startY = baseY - pH,
                                endY = baseY
                            ),
                            topLeft = Offset(groupLeft, baseY - pH),
                            size = Size(singleW, pH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    if (sH > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(secondaryColor, secondaryColor.copy(alpha = 0.6f)),
                                startY = baseY - sH,
                                endY = baseY
                            ),
                            topLeft = Offset(groupLeft + singleW + gap, baseY - sH),
                            size = Size(singleW, sH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEachIndexed { idx, pt ->
                val isSel = idx == selectedIdx
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = pt.label,
                        fontFamily = if (isSel) MonoFontFamily else null,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSel) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Interactive Donut Chart with animated arc sweep, smooth center KPI morph,
 * and tap-to-inspect slice highlighting + interactive legend.
 */
@Composable
fun InteractiveDonutChart(
    slices: List<DonutSlice>,
    centerValue: String,
    centerLabel: String,
    unitSuffix: String = "m",
    emptyMessage: String = "No breakdown data available yet.",
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat()
    if (slices.isEmpty() || total <= 0f) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }

    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    var selectedIdx by remember(slices) { mutableIntStateOf(-1) }
    var animStarted by remember(slices) { mutableStateOf(motion.reduceMotion) }
    LaunchedEffect(slices, motion.reduceMotion) { animStarted = true }
    val animProgress by animateFloatAsState(
        targetValue = if (animStarted || motion.reduceMotion) 1f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "donut_anim"
    )
    val selectedStrokeBoost by animateFloatAsState(
        targetValue = if (selectedIdx >= 0) 4f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(220, easing = FastOutSlowInEasing),
        label = "donut_sel_boost"
    )

    val activeSlice = slices.getOrNull(selectedIdx)
    val displayValue = if (activeSlice != null) {
        "${((activeSlice.value / total) * 100f).roundToInt()}%"
    } else centerValue
    val displayLabel = activeSlice?.label ?: centerLabel

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier.size(144.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(slices) {
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dist = hypot(offset.x - cx, offset.y - cy)
                            if (dist < size.width * 0.22f) {
                                selectedIdx = -1
                                return@detectTapGestures
                            }
                            var angle = Math.toDegrees(atan2((offset.y - cy).toDouble(), (offset.x - cx).toDouble())).toFloat() + 90f
                            if (angle < 0f) angle += 360f
                            var acc = 0f
                            slices.forEachIndexed { idx, s ->
                                val sweep = (s.value / total) * 360f
                                if (angle >= acc && angle <= acc + sweep) {
                                    selectedIdx = if (selectedIdx == idx) -1 else idx
                                    triggerMilestoneHaptic(haptic, motion, strong = false)
                                    return@detectTapGestures
                                }
                                acc += sweep
                            }
                        }
                    }
            ) {
                val baseStroke = 15.dp.toPx()
                val inset = baseStroke
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)

                drawArc(
                    color = MidnightHighest,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = baseStroke)
                )

                var startAngle = -90f
                slices.forEachIndexed { idx, slice ->
                    val sweep = (slice.value / total) * 360f * animProgress
                    val color = resolveAnalyticsColor(slice.colorKey)
                    val isSel = idx == selectedIdx
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = (sweep - 2.5f).coerceAtLeast(if (animProgress > 0.02f) 1f else 0f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(
                            width = if (isSel) baseStroke + selectedStrokeBoost.dp.toPx() else baseStroke,
                            cap = StrokeCap.Butt
                        )
                    )
                    startAngle += sweep
                }
            }

            if (motion.reduceMotion) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = displayValue,
                        fontFamily = MonoFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = displayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            } else {
                AnimatedContent(
                    targetState = displayValue to displayLabel,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "donut_center_morph"
                ) { (valText, lblText) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = valText,
                            fontFamily = MonoFontFamily,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = lblText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            slices.forEachIndexed { idx, slice ->
                val color = resolveAnalyticsColor(slice.colorKey)
                val pct = ((slice.value / total) * 100f).roundToInt()
                val isSel = idx == selectedIdx
                val rowBg by animateColorAsState(
                    targetValue = if (isSel) MidnightElevated else Color.Transparent,
                    animationSpec = if (motion.reduceMotion) tween(0) else tween(200),
                    label = "donut_legend_bg_$idx"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedIdx = if (isSel) -1 else idx
                            triggerMilestoneHaptic(haptic, motion, strong = false)
                        },
                    color = rowBg,
                    shape = RoundedCornerShape(8.dp),
                    border = if (isSel) BorderStroke(1.dp, color.copy(alpha = 0.5f)) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(modifier = Modifier.size(9.dp), shape = CircleShape, color = color) {}
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${slice.value.roundToInt()}$unitSuffix ($pct%)",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = color
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive Horizontal Ranking Bar Chart with smooth bar growth from zero
 * (used for top apps & subject-wise study comparisons).
 */
@Composable
fun HorizontalRankingChart(
    points: List<ChartPoint>,
    barColor: Color = CyanAccent,
    seriesLabel: String = "Usage share",
    unitSuffix: String = "m",
    emptyMessage: String = "No data recorded yet.",
    modifier: Modifier = Modifier
) {
    if (points.isEmpty() || points.all { it.value <= 0f }) {
        Text(
            text = emptyMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 8.dp)
        )
        return
    }
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    var selectedIdx by remember(points) { mutableIntStateOf(-1) }
    var animStarted by remember(points) { mutableStateOf(motion.reduceMotion) }
    LaunchedEffect(points, motion.reduceMotion) { animStarted = true }
    val maxVal = points.maxOfOrNull { it.value }?.coerceAtLeast(1f) ?: 1f

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        ChartLegendRow(items = listOf(seriesLabel to barColor))
        points.forEachIndexed { idx, pt ->
            val targetRatio = (pt.value / maxVal).coerceIn(0.03f, 1f)
            val animatedRatio by animateFloatAsState(
                targetValue = if (animStarted || motion.reduceMotion) targetRatio else 0f,
                animationSpec = if (motion.reduceMotion) tween(0) else tween(
                    durationMillis = 520,
                    delayMillis = (idx.coerceAtMost(6) * 45),
                    easing = FastOutSlowInEasing
                ),
                label = "ranking_bar_$idx"
            )
            val isSel = idx == selectedIdx
            val rowBg by animateColorAsState(
                targetValue = if (isSel) MidnightElevated else Color.Transparent,
                animationSpec = if (motion.reduceMotion) tween(0) else tween(180),
                label = "ranking_row_bg_$idx"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(rowBg)
                    .clickable {
                        selectedIdx = if (isSel) -1 else idx
                        triggerMilestoneHaptic(haptic, motion, strong = false)
                    }
                    .padding(vertical = 4.dp, horizontal = if (isSel) 6.dp else 0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isSel && pt.detail.isNotBlank()) pt.detail else "${pt.value.roundToInt()}$unitSuffix",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor
                    )
                }
                Spacer(Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MidnightHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedRatio.coerceIn(0f, 1f))
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(barColor.copy(alpha = 0.72f), barColor)
                                )
                            )
                    )
                }
            }
        }
    }
}

/**
 * Interactive 35-day (5 weeks x 7 days) consistency heatmap with animated intensity reveal
 * and tap-to-inspect date details.
 */
@Composable
fun ConsistencyHeatmapGrid(
    cells: List<HeatmapDayCell>,
    accentColor: Color = ProductivityGreen,
    unitLabel: String = "min",
    modifier: Modifier = Modifier
) {
    if (cells.isEmpty()) return
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current
    var selectedCell by remember(cells) { mutableStateOf(cells.lastOrNull()) }
    var revealed by remember(cells) { mutableStateOf(motion.reduceMotion) }
    LaunchedEffect(cells, motion.reduceMotion) {
        if (!motion.reduceMotion) {
            delay(40L)
        }
        revealed = true
    }

    val intensityAnim by animateFloatAsState(
        targetValue = if (revealed || motion.reduceMotion) 1f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(540, easing = FastOutSlowInEasing),
        label = "heatmap_intensity_reveal"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            selectedCell?.let { cell ->
                InteractiveTooltipPill(
                    text = "${cell.dateIso} • ${cell.value} $unitLabel",
                    accent = accentColor
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(0.08f, 0.28f, 0.52f, 0.76f, 1f).forEach { alpha ->
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (alpha < 0.1f) MidnightHighest else accentColor.copy(alpha = alpha))
                    )
                }
                Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))

        val rows = cells.chunked(7)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            rows.forEachIndexed { rowIdx, week ->
                val rowScale = if (motion.reduceMotion) 1f else {
                    val rowT = ((intensityAnim * 1.3f) - rowIdx * 0.08f).coerceIn(0f, 1f)
                    0.85f + 0.15f * rowT
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    week.forEach { cell ->
                        val isSel = selectedCell?.dateIso == cell.dateIso
                        val targetBg = when (cell.intensityLevel) {
                            0 -> MidnightHighest.copy(alpha = 0.7f)
                            1 -> accentColor.copy(alpha = 0.25f * intensityAnim)
                            2 -> accentColor.copy(alpha = 0.48f * intensityAnim)
                            3 -> accentColor.copy(alpha = 0.74f * intensityAnim)
                            else -> accentColor.copy(alpha = intensityAnim.coerceAtLeast(0.1f))
                        }
                        val borderColor by animateColorAsState(
                            targetValue = if (isSel) Color.White else MidnightBorder.copy(alpha = 0.55f),
                            animationSpec = if (motion.reduceMotion) tween(0) else tween(180),
                            label = "heatmap_border_${cell.dateIso}"
                        )
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.45f)
                                .graphicsLayer {
                                    scaleX = rowScale
                                    scaleY = rowScale
                                }
                                .clickable {
                                    selectedCell = cell
                                    triggerMilestoneHaptic(haptic, motion, strong = false)
                                },
                            color = targetBg,
                            shape = RoundedCornerShape(5.dp),
                            border = BorderStroke(
                                width = if (isSel) 1.5.dp else 0.6.dp,
                                color = borderColor
                            )
                        ) {}
                    }
                    repeat((7 - week.size).coerceAtLeast(0)) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyAnalyticsStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    accentColor: Color = CyanAccent,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    PrecisionCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = accentColor.copy(alpha = 0.35f),
        accentGlow = accentColor
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = accentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.height(48.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
