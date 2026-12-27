package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.analytics.SubjectStudyFormatters
import com.example.data.StudySubject
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Immutable event emitted strictly when a focus timer naturally reaches 00:00
 * AND after the completed session has been persisted to Room/Firestore.
 * Never emitted on pause, cancel, discard, reboot interruption, or early stop.
 */
@Immutable
data class FocusCompletionSigilEvent(
    val sessionId: String,
    val subject: StudySubject,
    val chapterName: String,
    val recordedDurationSeconds: Long,
    val plannedMinutes: Int,
    val completedAtMs: Long
)

/**
 * Original 4-phase geometric technological sigil completion animation (~2.6s total).
 *
 * - Phase 1 (0.00–0.45s): Subtle emerald flash halo around the center seal.
 * - Phase 2 (0.35–1.55s): Progressive formation of an original symmetrical octagonal
 *   seal with metallic emerald lines, antique-gold cardinal inscriptions, and angular runes.
 * - Phase 3 (1.45–2.25s): Controlled emerald energy pulse + expanding wave + 8 micro-sparks.
 * - Phase 4 (1.95s+): Crisp completion card displaying duration, subject, chapter & status
 *   with a Continue button.
 *
 * Lightweight pure 2D Canvas drawing — zero 3D, zero heavy blur, honors Reduce Motion.
 */
@Composable
fun FocusCompletionSigilOverlay(
    event: FocusCompletionSigilEvent?,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val edition = LocalEditionTheme.current
    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current

    val timeline = remember(event?.sessionId) { Animatable(if (motion.reduceMotion) 1f else 0f) }

    LaunchedEffect(event?.sessionId, motion.reduceMotion) {
        if (event == null) return@LaunchedEffect
        triggerMilestoneHaptic(haptic, motion, strong = true)
        if (motion.reduceMotion) {
            timeline.snapTo(1f)
        } else {
            timeline.snapTo(0f)
            timeline.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2600, easing = LinearEasing)
            )
        }
    }

    AnimatedVisibility(
        visible = event != null,
        enter = fadeIn(tween(if (motion.reduceMotion) 0 else 180)),
        exit = fadeOut(tween(if (motion.reduceMotion) 0 else 160)),
        modifier = modifier.fillMaxSize()
    ) {
        if (event == null) return@AnimatedVisibility
        val t = timeline.value
        val emerald = edition.primaryAccent
        val luminous = edition.secondaryAccent
        val gold = edition.bevelHighlightColor ?: edition.tertiaryAccent
        val gunmetal = edition.gunmetalBorder
        val subjectTone = subjectColor(event.subject)

        // Phase envelopes (normalized across 2.6s total)
        val flashAlpha = when {
            t < 0.08f -> (t / 0.08f)
            t < 0.22f -> 1f - ((t - 0.08f) / 0.14f)
            else -> 0f
        }.coerceIn(0f, 1f)

        val formation = ((t - 0.10f) / 0.48f).coerceIn(0f, 1f)
        val formationEased = FastOutSlowInEasing.transform(formation)

        val pulseT = ((t - 0.54f) / 0.34f).coerceIn(0f, 1f)
        val energyGlow = sin(pulseT * PI).toFloat().coerceIn(0f, 1f)

        val cardReveal = ((t - 0.70f) / 0.26f).coerceIn(0f, 1f)
        val cardRevealEased = FastOutSlowInEasing.transform(cardReveal)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(edition.backgroundVoid.copy(alpha = 0.88f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* Consume taps until Continue is pressed */ }
                )
                .testTag("focus_completion_sigil_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Center geometric sigil formation canvas
                Box(
                    modifier = Modifier.size(236.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val maxR = size.minDimension * 0.46f

                        // Phase 1: Subtle emerald completion flash
                        if (flashAlpha > 0.01f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        luminous.copy(alpha = 0.38f * flashAlpha),
                                        emerald.copy(alpha = 0.16f * flashAlpha),
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy),
                                    radius = maxR * (0.85f + 0.30f * (1f - flashAlpha))
                                ),
                                radius = maxR * 1.15f,
                                center = Offset(cx, cy)
                            )
                        }

                        // Phase 3: Controlled expanding energy wave
                        if (pulseT in 0.01f..0.99f) {
                            val waveR = maxR * (0.34f + 0.72f * FastOutSlowInEasing.transform(pulseT))
                            drawCircle(
                                color = luminous.copy(alpha = 0.48f * (1f - pulseT)),
                                radius = waveR,
                                center = Offset(cx, cy),
                                style = Stroke(width = (2.4.dp.toPx() * (1f - pulseT * 0.65f)).coerceAtLeast(0.8f))
                            )
                        }

                        // Phase 2: Outer inscribed ring with antique-gold calibration ticks
                        val outerSweep = 360f * formationEased
                        if (outerSweep > 1f) {
                            drawArc(
                                color = emerald.copy(alpha = 0.55f + 0.35f * energyGlow),
                                startAngle = -90f,
                                sweepAngle = outerSweep,
                                useCenter = false,
                                topLeft = Offset(cx - maxR, cy - maxR),
                                size = Size(maxR * 2f, maxR * 2f),
                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            val insetR = maxR * 0.90f
                            drawArc(
                                color = gold.copy(alpha = 0.48f + 0.32f * energyGlow),
                                startAngle = 90f,
                                sweepAngle = outerSweep,
                                useCenter = false,
                                topLeft = Offset(cx - insetR, cy - insetR),
                                size = Size(insetR * 2f, insetR * 2f),
                                style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        // Symmetrical inscription rune ticks around outer bezel
                        val tickReveal = ((formationEased - 0.15f) / 0.85f).coerceIn(0f, 1f)
                        if (tickReveal > 0.01f) {
                            val totalTicks = 24
                            val visibleTicks = (totalTicks * tickReveal).toInt()
                            for (i in 0 until visibleTicks) {
                                val major = i % 3 == 0
                                val rad = (i * (360.0 / totalTicks) - 90.0) * PI / 180.0
                                val r0 = maxR * (if (major) 0.82f else 0.86f)
                                val r1 = maxR * (if (major) 0.96f else 0.92f)
                                drawLine(
                                    color = (if (major) gold else gunmetal).copy(alpha = if (major) 0.82f else 0.70f),
                                    start = Offset(cx + (cos(rad) * r0).toFloat(), cy + (sin(rad) * r0).toFloat()),
                                    end = Offset(cx + (cos(rad) * r1).toFloat(), cy + (sin(rad) * r1).toFloat()),
                                    strokeWidth = if (major) 1.6.dp.toPx() else 0.9.dp.toPx(),
                                    cap = StrokeCap.Square
                                )
                            }
                        }

                        // Counter-rotating dual square/diamond seal geometry
                        val rotOuter = (1f - formationEased) * 28f
                        val sealR = maxR * 0.72f
                        val sqAlpha = ((formationEased - 0.10f) / 0.70f).coerceIn(0f, 1f)
                        if (sqAlpha > 0.01f) {
                            rotate(degrees = rotOuter, pivot = Offset(cx, cy)) {
                                drawPolygon(
                                    cx = cx,
                                    cy = cy,
                                    radius = sealR,
                                    sides = 8,
                                    phaseDeg = 22.5,
                                    color = emerald.copy(alpha = (0.76f + 0.24f * energyGlow) * sqAlpha),
                                    strokeWidth = 1.6.dp.toPx()
                                )
                            }
                            rotate(degrees = -rotOuter * 1.15f, pivot = Offset(cx, cy)) {
                                drawPolygon(
                                    cx = cx,
                                    cy = cy,
                                    radius = sealR * 0.84f,
                                    sides = 4,
                                    phaseDeg = 0.0,
                                    color = luminous.copy(alpha = (0.62f + 0.34f * energyGlow) * sqAlpha),
                                    strokeWidth = 1.25.dp.toPx()
                                )
                                drawPolygon(
                                    cx = cx,
                                    cy = cy,
                                    radius = sealR * 0.84f,
                                    sides = 4,
                                    phaseDeg = 45.0,
                                    color = gold.copy(alpha = (0.65f + 0.25f * energyGlow) * sqAlpha),
                                    strokeWidth = 1.1.dp.toPx()
                                )
                            }
                        }

                        // Angular rune-like cardinal chevrons between outer octagon and core
                        val runeAlpha = ((formationEased - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        if (runeAlpha > 0.01f) {
                            val runeR = maxR * 0.56f
                            for (i in 0 until 4) {
                                rotate(degrees = i * 90f, pivot = Offset(cx, cy)) {
                                    val glyph = Path().apply {
                                        moveTo(cx - runeR * 0.14f, cy - runeR * 0.90f)
                                        lineTo(cx, cy - runeR * 1.12f)
                                        lineTo(cx + runeR * 0.14f, cy - runeR * 0.90f)
                                        moveTo(cx, cy - runeR * 0.84f)
                                        lineTo(cx, cy - runeR * 0.62f)
                                    }
                                    drawPath(
                                        path = glyph,
                                        color = gold.copy(alpha = (0.78f + 0.22f * energyGlow) * runeAlpha),
                                        style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Square, join = StrokeJoin.Miter)
                                    )
                                }
                            }
                        }

                        // Central faceted emerald power core emblem
                        val coreAlpha = ((formationEased - 0.30f) / 0.70f).coerceIn(0f, 1f)
                        if (coreAlpha > 0.01f) {
                            val cr = maxR * 0.28f * (0.85f + 0.15f * coreAlpha)
                            val crystal = Path().apply {
                                moveTo(cx, cy - cr * 1.25f)
                                lineTo(cx + cr * 0.72f, cy)
                                lineTo(cx, cy + cr * 1.25f)
                                lineTo(cx - cr * 0.72f, cy)
                                close()
                            }
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        luminous.copy(alpha = (0.20f + 0.32f * energyGlow) * coreAlpha),
                                        Color.Transparent
                                    ),
                                    center = Offset(cx, cy),
                                    radius = cr * 2.1f
                                ),
                                radius = cr * 2.1f,
                                center = Offset(cx, cy)
                            )
                            drawPath(
                                path = crystal,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        luminous.copy(alpha = (0.82f + 0.18f * energyGlow) * coreAlpha),
                                        emerald.copy(alpha = 0.92f * coreAlpha),
                                        Color(0xFF00523B).copy(alpha = coreAlpha)
                                    ),
                                    startY = cy - cr * 1.25f,
                                    endY = cy + cr * 1.25f
                                )
                            )
                            drawPath(
                                path = crystal,
                                color = gold.copy(alpha = 0.88f * coreAlpha),
                                style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Miter)
                            )
                        }

                        // Phase 3: 8 restrained micro-sparks radiating outward
                        if (pulseT in 0.02f..0.96f) {
                            val sparkFade = (1f - pulseT).coerceIn(0f, 1f)
                            for (i in 0 until 8) {
                                val ang = (i * 45.0 + 22.5) * PI / 180.0
                                val dist = maxR * (0.38f + 0.62f * FastOutSlowInEasing.transform(pulseT))
                                val sx = cx + (cos(ang) * dist).toFloat()
                                val sy = cy + (sin(ang) * dist).toFloat()
                                drawCircle(
                                    color = (if (i % 2 == 0) luminous else gold).copy(alpha = 0.78f * sparkFade),
                                    radius = (2.1.dp.toPx() * sparkFade).coerceAtLeast(0.6f),
                                    center = Offset(sx, sy)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Phase 4: Clean readable obsidian completion card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = cardRevealEased
                            translationY = (1f - cardRevealEased) * 20f
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = edition.cardTop.copy(alpha = 0.96f),
                    contentColor = Color(0xFFF2F5F2),
                    border = BorderStroke(1.dp, emerald.copy(alpha = 0.62f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "FOCUS SESSION COMPLETE",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = luminous,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = SubjectStudyFormatters.formatDurationPrecise(event.recordedDurationSeconds),
                            fontFamily = MonoFontFamily,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF2F5F2),
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(thickness = 1.dp, color = gunmetal.copy(alpha = 0.65f))
                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Subject",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF929D96)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(subjectTone)
                                )
                                Text(
                                    text = event.subject.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = subjectTone
                                )
                            }
                        }

                        if (event.chapterName.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Chapter",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF929D96)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = event.chapterName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFF2F5F2),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF929D96)
                            )
                            Text(
                                text = "COMPLETED & SAVED",
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = gold
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = onContinue,
                            enabled = t >= 0.45f || motion.reduceMotion,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = emerald,
                                contentColor = Color(0xFF031711),
                                disabledContainerColor = edition.metallicSurface,
                                disabledContentColor = Color(0xFF7F8B84)
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (t >= 0.45f || motion.reduceMotion) luminous.copy(alpha = 0.72f) else gunmetal
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sigil_continue_button")
                        ) {
                            Text(
                                text = "Continue",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawPolygon(
    cx: Float,
    cy: Float,
    radius: Float,
    sides: Int,
    phaseDeg: Double,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    for (i in 0 until sides) {
        val rad = (i * (360.0 / sides) - 90.0 + phaseDeg) * PI / 180.0
        val x = cx + (cos(rad) * radius).toFloat()
        val y = cy + (sin(rad) * radius).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, join = StrokeJoin.Miter)
    )
}
