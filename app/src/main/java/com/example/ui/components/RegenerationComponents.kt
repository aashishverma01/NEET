package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.UsageTrendPoint
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightElevated
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PrecisionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    elevated: Boolean = false,
    accentGlow: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val edition = LocalEditionTheme.current
    val isImperial = edition.isImperialArmorBackdrop
    val isDefaultDarkCard =
        containerColor == MaterialTheme.colorScheme.surfaceContainer ||
            containerColor == MaterialTheme.colorScheme.surfaceContainerHigh ||
            containerColor == MidnightCard ||
            containerColor == MidnightElevated

    val isElevated = elevated ||
        containerColor == MaterialTheme.colorScheme.surfaceContainerHigh ||
        containerColor == MidnightElevated

    val bgBrush = if (isDefaultDarkCard) {
        if (isElevated) {
            Brush.verticalGradient(
                listOf(
                    edition.cardElevatedTop.copy(alpha = if (isImperial) 0.94f else 0.84f),
                    edition.cardElevatedBottom.copy(alpha = if (isImperial) 0.96f else 0.88f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    edition.cardTop.copy(alpha = if (isImperial) 0.92f else 0.82f),
                    edition.cardBottom.copy(alpha = if (isImperial) 0.95f else 0.86f)
                )
            )
        }
    } else null

    val effectiveBorderColor = if (isImperial && borderColor == MaterialTheme.colorScheme.outlineVariant) {
        edition.gunmetalBorder
    } else {
        borderColor
    }

    Surface(
        modifier = modifier,
        color = if (bgBrush != null) Color.Transparent else containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, effectiveBorderColor.copy(alpha = if (isImperial) 0.88f else 0.80f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (bgBrush != null) Modifier.background(bgBrush) else Modifier)
        ) {
            if (accentGlow != null || edition.bevelHighlightColor != null || isImperial) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    if (accentGlow != null) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentGlow.copy(alpha = if (isImperial) 0.09f else 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.15f, 0f),
                                radius = size.width.coerceAtLeast(240f) * 0.72f
                            )
                        )
                    }
                    edition.bevelHighlightColor?.let { bevel ->
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    bevel.copy(alpha = if (isImperial) 0.36f else 0.28f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(0f, 1.dp.toPx()),
                            end = Offset(size.width, 1.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    if (isImperial && (isElevated || accentGlow != null)) {
                        drawImperialCornerBrackets(
                            color = (edition.bevelHighlightColor ?: edition.tertiaryAccent).copy(alpha = 0.50f),
                            lengthPx = 10.dp.toPx(),
                            strokeWidthPx = 1.dp.toPx(),
                            insetPx = 2.dp.toPx()
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(16.dp),
                content = content
            )
        }
    }
}

@Composable
fun DataProvenanceBadge(
    label: String,
    accentColor: Color,
    pulseLive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    val livePulse = if (pulseLive && motion.shouldRunAmbientLoops) {
        val transition = rememberInfiniteTransition(label = "live_badge_pulse")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1700, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_dot_alpha"
        )
        v
    } else 0f

    val edition = LocalEditionTheme.current
    Surface(
        modifier = modifier,
        color = accentColor.copy(alpha = if (edition.isImperialArmorBackdrop) 0.11f else 0.13f),
        shape = RoundedCornerShape(if (edition.isImperialArmorBackdrop) 5.dp else 7.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.36f + 0.16f * livePulse))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (pulseLive && motion.shouldRunAmbientLoops) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = accentColor.copy(alpha = 0.35f * (1f - livePulse * 0.5f)),
                            radius = size.minDimension * (0.34f + 0.16f * livePulse)
                        )
                    }
                }
                Surface(
                    modifier = Modifier.size(6.dp),
                    shape = CircleShape,
                    color = accentColor
                ) {}
            }
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun MetricTile(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    PrecisionCard(
        modifier = modifier,
        borderColor = MaterialTheme.colorScheme.outlineVariant,
        accentGlow = accentColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = accentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(5.dp)
                        .size(15.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Smooth, organic lub-dub cardiac heartbeat envelope (0f..1f).
 * Automatically pauses when app is backgrounded or Reduce Motion is enabled.
 */
@Composable
fun rememberHeartbeatPulse(
    cycleMillis: Int = 1650
): Float {
    val motion = LocalMotionSettings.current
    if (!motion.shouldRunAmbientLoops) return 0f

    val transition = rememberInfiniteTransition(label = "heartbeat_transition")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = cycleMillis
                0f at 0
                1.0f at (cycleMillis * 0.10f).toInt() using FastOutSlowInEasing
                0.22f at (cycleMillis * 0.20f).toInt()
                0.76f at (cycleMillis * 0.30f).toInt() using FastOutSlowInEasing
                0f at (cycleMillis * 0.50f).toInt() using FastOutSlowInEasing
                0f at cycleMillis
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "heartbeat_lub_dub"
    )
    return pulse
}

/**
 * Anatomical human heart app emblem with a subtle glowing lub-dub heartbeat pulse.
 */
@Composable
fun PulsingHeartAppIcon(
    size: Dp = 40.dp,
    cornerRadius: Dp = 12.dp,
    glowColor: Color = LocalEditionTheme.current.dangerAccent,
    modifier: Modifier = Modifier
) {
    val edition = LocalEditionTheme.current
    if (edition.isImperialArmorBackdrop) {
        Box(
            modifier = modifier.size(size + 8.dp),
            contentAlignment = Alignment.Center
        ) {
            ImperialEmblem(
                size = size + 4.dp,
                primaryAccent = edition.primaryAccent,
                luminousAccent = edition.secondaryAccent,
                goldAccent = edition.tertiaryAccent,
                gunmetal = edition.gunmetalBorder,
                surfaceColor = edition.metallicSurface,
                obsidianCore = edition.backgroundVoid,
                enableBreathing = true
            )
        }
        return
    }

    val pulse = rememberHeartbeatPulse(cycleMillis = 1650)
    val scale = 1f + 0.045f * pulse
    val glowContainerSize = size + 12.dp

    Box(
        modifier = modifier.size(glowContainerSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = this.size.minDimension * (0.46f + 0.12f * pulse)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = 0.14f + 0.30f * pulse),
                        edition.secondaryAccent.copy(alpha = 0.06f + 0.10f * pulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR
                ),
                radius = maxR,
                center = center
            )
        }
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = edition.cardBottom,
            border = BorderStroke(
                width = 1.1.dp,
                color = glowColor.copy(alpha = 0.38f + 0.40f * pulse)
            ),
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            Image(
                painter = painterResource(id = R.drawable.regeneration_human_heart_1796808865390),
                contentDescription = "Regeneration Anatomical Heart Icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(cornerRadius))
            )
        }
    }
}

@Composable
fun CircularProgressRing(
    progress: Float,
    ringColor: Color,
    secondaryRingColor: Color = LocalEditionTheme.current.secondaryAccent,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    strokeWidth: Dp = 10.dp,
    size: Dp = 180.dp,
    enableGlow: Boolean = true,
    enableHeartbeatPulse: Boolean = false,
    heartbeatActive: Boolean = false,
    centerContent: @Composable () -> Unit
) {
    val edition = LocalEditionTheme.current
    val isImperial = edition.isImperialArmorBackdrop
    val motion = LocalMotionSettings.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (motion.reduceMotion) tween(0) else tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "circular_ring_progress"
    )
    val heartbeatPulse = if (enableHeartbeatPulse && motion.shouldRunAmbientLoops) {
        rememberHeartbeatPulse(cycleMillis = if (heartbeatActive) 1500 else 2100)
    } else 0f

    val ringScale = if (enableHeartbeatPulse && motion.shouldRunAmbientLoops) {
        1f + (if (heartbeatActive) 0.016f else 0.008f) * heartbeatPulse
    } else 1f

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = ringScale
                    scaleY = ringScale
                }
        ) {
            val strokePx = strokeWidth.toPx()
            val extraInset = when {
                enableHeartbeatPulse -> 10.dp.toPx()
                enableGlow -> 4.dp.toPx()
                else -> 0f
            }
            val inset = strokePx / 2f + extraInset
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)

            if (enableHeartbeatPulse) {
                val baseHaloAlpha = if (heartbeatActive) 0.08f else 0.04f
                val pulseHaloAlpha = if (heartbeatActive) 0.22f else 0.11f
                val haloRadius = (this.size.minDimension / 2f) * (0.86f + 0.14f * heartbeatPulse)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ringColor.copy(alpha = baseHaloAlpha + pulseHaloAlpha * heartbeatPulse),
                            secondaryRingColor.copy(alpha = (baseHaloAlpha + pulseHaloAlpha * heartbeatPulse) * 0.42f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = center
                )

                // Soft outer pulse ring breathing along the rim
                val rimPulseAlpha = (if (heartbeatActive) 0.26f else 0.14f) * heartbeatPulse
                if (rimPulseAlpha > 0.01f) {
                    val pulseExpand = (4.dp.toPx() + 5.dp.toPx() * heartbeatPulse)
                    val outerRadius = (arcSize.minDimension / 2f) + strokePx * 0.5f + pulseExpand * 0.45f
                    drawCircle(
                        color = ringColor.copy(alpha = rimPulseAlpha),
                        radius = outerRadius.coerceAtMost(this.size.minDimension / 2f - 1f),
                        center = center,
                        style = Stroke(width = 2.dp.toPx() + 2.dp.toPx() * heartbeatPulse)
                    )
                }
            }

            if (enableGlow && animatedProgress > 0.01f) {
                val glowAlpha = 0.18f + if (enableHeartbeatPulse) {
                    (if (heartbeatActive) 0.22f else 0.10f) * heartbeatPulse
                } else 0f
                val glowStroke = strokePx * (1.75f + if (enableHeartbeatPulse) 0.35f * heartbeatPulse else 0f)
                drawArc(
                    color = ringColor.copy(alpha = glowAlpha),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = glowStroke, cap = StrokeCap.Round)
                )
            }

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val sweepBrush = Brush.sweepGradient(
                0f to ringColor,
                0.55f to secondaryRingColor,
                1f to ringColor
            )
            if (isImperial) {
                val bezelRadius = (arcSize.minDimension / 2f) + strokePx * 0.5f + 3.dp.toPx()
                if (bezelRadius < this.size.minDimension / 2f) {
                    val tickCount = 24
                    val goldTickColor = (edition.bevelHighlightColor ?: edition.tertiaryAccent).copy(alpha = 0.65f)
                    val gunmetalTickColor = edition.gunmetalBorder.copy(alpha = 0.65f)
                    for (i in 0 until tickCount) {
                        val isCardinal = i % 6 == 0
                        val angleRad = (i * (360.0 / tickCount) - 90.0) * PI / 180.0
                        val outerR = bezelRadius + if (isCardinal) 3.dp.toPx() else 1.5.dp.toPx()
                        val innerR = bezelRadius - if (isCardinal) 1.5.dp.toPx() else 0f
                        val start = Offset(
                            center.x + (cos(angleRad) * innerR).toFloat(),
                            center.y + (sin(angleRad) * innerR).toFloat()
                        )
                        val end = Offset(
                            center.x + (cos(angleRad) * outerR).toFloat(),
                            center.y + (sin(angleRad) * outerR).toFloat()
                        )
                        drawLine(
                            color = if (isCardinal) goldTickColor else gunmetalTickColor,
                            start = start,
                            end = end,
                            strokeWidth = if (isCardinal) 1.5.dp.toPx() else 0.8.dp.toPx(),
                            cap = StrokeCap.Square
                        )
                    }
                }
            }

            drawArc(
                brush = sweepBrush,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        centerContent()
    }
}

@Composable
fun PrecisionBarChart(
    points: List<UsageTrendPoint>,
    barColor: Color,
    thresholdMinutes: Int? = null,
    thresholdColor: Color = MaterialTheme.colorScheme.error,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    var animStarted by remember(points) { mutableStateOf(motion.reduceMotion) }
    LaunchedEffect(points, motion.reduceMotion) { animStarted = true }
    val barGrowth by animateFloatAsState(
        targetValue = if (animStarted) 1f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(540, easing = FastOutSlowInEasing),
        label = "precision_bar_growth"
    )

    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val maxVal = maxOf(
        points.maxOfOrNull { it.minutes } ?: 0,
        thresholdMinutes ?: 0,
        15
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
        ) {
            val w = size.width
            val h = size.height
            val topPad = 12.dp.toPx()
            val bottomPad = 6.dp.toPx()
            val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

            for (i in 0..2) {
                val y = topPad + chartH * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (thresholdMinutes != null && thresholdMinutes > 0) {
                val limitRatio = (thresholdMinutes.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val limitY = topPad + chartH * (1f - limitRatio)
                drawLine(
                    color = thresholdColor.copy(alpha = 0.7f),
                    start = Offset(0f, limitY),
                    end = Offset(w, limitY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            if (points.isNotEmpty()) {
                val slotW = w / points.size
                val barW = (slotW * 0.48f).coerceAtMost(28.dp.toPx())
                points.forEachIndexed { idx, pt ->
                    val ratio = ((pt.minutes.toFloat() / maxVal.toFloat()) * barGrowth).coerceIn(0f, 1f)
                    val barH = (chartH * ratio).coerceAtLeast(if (pt.minutes > 0) 4.dp.toPx() else 2.dp.toPx())
                    val left = idx * slotW + (slotW - barW) / 2f
                    val top = topPad + (chartH - barH)
                    val color = if (thresholdMinutes != null && pt.minutes > thresholdMinutes) {
                        thresholdColor
                    } else {
                        barColor
                    }
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(color, color.copy(alpha = 0.55f)),
                            startY = top,
                            endY = top + barH
                        ),
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEach { pt ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "${pt.minutes}m",
                        fontFamily = MonoFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ScoreTrendLineChart(
    scores: List<Pair<String, Long>>,
    lineColor: Color,
    targetScore: Long = 680L,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val targetColor = MaterialTheme.colorScheme.tertiary

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val w = size.width
            val h = size.height
            val pad = 14.dp.toPx()
            val chartH = (h - pad * 2).coerceAtLeast(1f)
            val chartW = (w - pad * 2).coerceAtLeast(1f)

            for (i in 0..2) {
                val y = pad + chartH * (i / 2f)
                drawLine(gridColor, Offset(pad, y), Offset(w - pad, y), 1.dp.toPx())
            }

            val targetRatio = (targetScore.toFloat() / 720f).coerceIn(0f, 1f)
            val targetY = pad + chartH * (1f - targetRatio)
            drawLine(
                color = targetColor.copy(alpha = 0.65f),
                start = Offset(pad, targetY),
                end = Offset(w - pad, targetY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            if (scores.isNotEmpty()) {
                val path = Path()
                val fillPath = Path()
                val stepX = if (scores.size > 1) chartW / (scores.size - 1) else 0f
                val coords = scores.mapIndexed { idx, pair ->
                    val x = if (scores.size == 1) w / 2f else pad + idx * stepX
                    val ratio = (pair.second.toFloat() / 720f).coerceIn(0f, 1f)
                    val y = pad + chartH * (1f - ratio)
                    Offset(x, y)
                }
                coords.forEachIndexed { idx, pt ->
                    if (idx == 0) {
                        path.moveTo(pt.x, pt.y)
                        fillPath.moveTo(pt.x, pad + chartH)
                        fillPath.lineTo(pt.x, pt.y)
                    } else {
                        val prev = coords[idx - 1]
                        val ctrlX = (prev.x + pt.x) / 2f
                        path.cubicTo(ctrlX, prev.y, ctrlX, pt.y, pt.x, pt.y)
                        fillPath.cubicTo(ctrlX, prev.y, ctrlX, pt.y, pt.x, pt.y)
                    }
                }
                if (coords.size > 1) {
                    fillPath.lineTo(coords.last().x, pad + chartH)
                    fillPath.close()
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent),
                            startY = pad,
                            endY = pad + chartH
                        )
                    )
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                coords.forEach { pt ->
                    drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 8.dp.toPx(), center = pt)
                    drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = pt)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            scores.forEach { (label, score) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$score",
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = label.take(6),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Transparent pass-through container so the independent pitch-black
 * LivingHeartBackgroundLayer remains continuous and unobstructed across all screens.
 */
@Composable
fun MidnightBackdrop(
    modifier: Modifier = Modifier,
    glowColor: Color = LocalEditionTheme.current.primaryAccent,
    quietMode: Boolean = false,
    content: @Composable () -> Unit
) {
    // Parameters kept for source compatibility with existing screens; background is now
    // rendered exclusively by the root LivingHeartBackgroundLayer on pure #000000.
    @Suppress("UNUSED_EXPRESSION")
    glowColor
    @Suppress("UNUSED_EXPRESSION")
    quietMode
    Box(
        modifier = modifier.fillMaxSize()
    ) {
        content()
    }
}
