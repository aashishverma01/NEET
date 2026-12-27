package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalEditionTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Original abstract geometric metallic emblem for REGENERATION — Doom Imperial Edition.
 * Built strictly with pure geometric armor plating, antique-gold cardinal engravings,
 * and a faceted emerald core crystal. Contains zero copyrighted motifs or franchise marks.
 */
@Composable
fun ImperialEmblem(
    size: Dp = 40.dp,
    primaryAccent: Color = LocalEditionTheme.current.primaryAccent,
    luminousAccent: Color = LocalEditionTheme.current.secondaryAccent,
    goldAccent: Color = LocalEditionTheme.current.tertiaryAccent,
    gunmetal: Color = LocalEditionTheme.current.gunmetalBorder,
    surfaceColor: Color = LocalEditionTheme.current.metallicSurface,
    obsidianCore: Color = LocalEditionTheme.current.backgroundVoid,
    enableBreathing: Boolean = true,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    val breathe = if (enableBreathing && motion.shouldRunAmbientLoops) {
        val transition = rememberInfiniteTransition(label = "imperial_emblem_breathe")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "imperial_emblem_alpha"
        )
        value
    } else 0.35f

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = (minOf(w, h) / 2f) * 0.94f

        // Extremely restrained radial ambient emerald halo (never neon)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryAccent.copy(alpha = 0.14f + 0.10f * breathe),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = r * 1.08f
            ),
            radius = r * 1.08f,
            center = Offset(cx, cy)
        )

        // Outer armored chamfered octagon
        val outerOct = octagonPath(cx, cy, r * 0.96f)
        drawPath(
            path = outerOct,
            brush = Brush.linearGradient(
                colors = listOf(surfaceColor, obsidianCore, surfaceColor),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r)
            )
        )
        drawPath(
            path = outerOct,
            color = gunmetal,
            style = Stroke(width = (r * 0.065f).coerceAtLeast(1.2f), join = StrokeJoin.Miter)
        )

        // Inner recessed obsidian bezel
        val innerOct = octagonPath(cx, cy, r * 0.78f)
        drawPath(
            path = innerOct,
            color = obsidianCore
        )
        drawPath(
            path = innerOct,
            color = goldAccent.copy(alpha = 0.62f),
            style = Stroke(width = (r * 0.032f).coerceAtLeast(0.8f), join = StrokeJoin.Miter)
        )

        // Twin symmetrical chevron armor plates (original geometric silhouette)
        val leftPlate = Path().apply {
            moveTo(cx - r * 0.56f, cy - r * 0.24f)
            lineTo(cx - r * 0.18f, cy - r * 0.42f)
            lineTo(cx - r * 0.26f, cy + r * 0.18f)
            lineTo(cx - r * 0.52f, cy + r * 0.34f)
            close()
        }
        val rightPlate = Path().apply {
            moveTo(cx + r * 0.56f, cy - r * 0.24f)
            lineTo(cx + r * 0.18f, cy - r * 0.42f)
            lineTo(cx + r * 0.26f, cy + r * 0.18f)
            lineTo(cx + r * 0.52f, cy + r * 0.34f)
            close()
        }
        drawPath(leftPlate, color = surfaceColor)
        drawPath(rightPlate, color = surfaceColor)
        drawPath(leftPlate, color = gunmetal, style = Stroke(width = (r * 0.035f).coerceAtLeast(0.75f)))
        drawPath(rightPlate, color = gunmetal, style = Stroke(width = (r * 0.035f).coerceAtLeast(0.75f)))

        // Faceted central emerald power diamond
        val crystalTop = Offset(cx, cy - r * 0.54f)
        val crystalRight = Offset(cx + r * 0.26f, cy)
        val crystalBottom = Offset(cx, cy + r * 0.56f)
        val crystalLeft = Offset(cx - r * 0.26f, cy)

        val crystalPath = Path().apply {
            moveTo(crystalTop.x, crystalTop.y)
            lineTo(crystalRight.x, crystalRight.y)
            lineTo(crystalBottom.x, crystalBottom.y)
            lineTo(crystalLeft.x, crystalLeft.y)
            close()
        }
        drawPath(
            path = crystalPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    luminousAccent.copy(alpha = 0.85f + 0.15f * breathe),
                    primaryAccent,
                    Color(0xFF005940)
                ),
                startY = crystalTop.y,
                endY = crystalBottom.y
            )
        )
        // Left bright facet highlight for forged metallic depth
        val leftFacet = Path().apply {
            moveTo(crystalTop.x, crystalTop.y)
            lineTo(cx, cy)
            lineTo(crystalBottom.x, crystalBottom.y)
            lineTo(crystalLeft.x, crystalLeft.y)
            close()
        }
        drawPath(leftFacet, color = luminousAccent.copy(alpha = 0.24f + 0.10f * breathe))
        drawPath(
            path = crystalPath,
            color = goldAccent.copy(alpha = 0.8f),
            style = Stroke(width = (r * 0.03f).coerceAtLeast(0.7f))
        )

        // Central spine hairline engraving
        drawLine(
            color = obsidianCore.copy(alpha = 0.45f),
            start = crystalTop,
            end = crystalBottom,
            strokeWidth = (r * 0.025f).coerceAtLeast(0.6f)
        )

        // Antique gold cardinal engraving ticks on outer armor bezel
        val tickLen = r * 0.11f
        val tickStroke = (r * 0.042f).coerceAtLeast(0.9f)
        val tickColor = goldAccent.copy(alpha = 0.85f)
        drawLine(tickColor, Offset(cx, cy - r * 0.92f), Offset(cx, cy - r * 0.92f + tickLen), tickStroke, StrokeCap.Square)
        drawLine(tickColor, Offset(cx, cy + r * 0.92f), Offset(cx, cy + r * 0.92f - tickLen), tickStroke, StrokeCap.Square)
        drawLine(tickColor, Offset(cx - r * 0.92f, cy), Offset(cx - r * 0.92f + tickLen, cy), tickStroke, StrokeCap.Square)
        drawLine(tickColor, Offset(cx + r * 0.92f, cy), Offset(cx + r * 0.92f - tickLen, cy), tickStroke, StrokeCap.Square)
    }
}

/**
 * Draws crisp, restrained antique-gold L-bracket armor corner engravings on DrawScope.
 */
fun DrawScope.drawImperialCornerBrackets(
    color: Color,
    lengthPx: Float,
    strokeWidthPx: Float,
    insetPx: Float = 0f
) {
    val l = lengthPx
    val x0 = insetPx
    val y0 = insetPx
    val x1 = size.width - insetPx
    val y1 = size.height - insetPx

    // Top-left
    drawLine(color, Offset(x0, y0), Offset(x0 + l, y0), strokeWidthPx, StrokeCap.Square)
    drawLine(color, Offset(x0, y0), Offset(x0, y0 + l), strokeWidthPx, StrokeCap.Square)
    // Top-right
    drawLine(color, Offset(x1, y0), Offset(x1 - l, y0), strokeWidthPx, StrokeCap.Square)
    drawLine(color, Offset(x1, y0), Offset(x1, y0 + l), strokeWidthPx, StrokeCap.Square)
    // Bottom-left
    drawLine(color, Offset(x0, y1), Offset(x0 + l, y1), strokeWidthPx, StrokeCap.Square)
    drawLine(color, Offset(x0, y1), Offset(x0, y1 - l), strokeWidthPx, StrokeCap.Square)
    // Bottom-right
    drawLine(color, Offset(x1, y1), Offset(x1 - l, y1), strokeWidthPx, StrokeCap.Square)
    drawLine(color, Offset(x1, y1), Offset(x1, y1 - l), strokeWidthPx, StrokeCap.Square)
}

/**
 * Original rotating octagonal metallic reticle loader for auth/loading states.
 */
@Composable
fun ImperialReticleLoader(
    size: Dp = 44.dp,
    accentColor: Color = LocalEditionTheme.current.secondaryAccent,
    goldColor: Color = LocalEditionTheme.current.tertiaryAccent,
    gunmetal: Color = LocalEditionTheme.current.gunmetalBorder,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionSettings.current
    val angle = if (motion.shouldRunAmbientLoops) {
        val transition = rememberInfiniteTransition(label = "imperial_reticle")
        val v by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "imperial_reticle_angle"
        )
        v
    } else 45f

    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = minOf(cx, cy) * 0.88f

        rotate(degrees = angle, pivot = Offset(cx, cy)) {
            drawPath(
                path = octagonPath(cx, cy, r),
                color = gunmetal,
                style = Stroke(width = 1.6.dp.toPx())
            )
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.72f, cy - r * 0.72f),
                size = androidx.compose.ui.geometry.Size(r * 1.44f, r * 1.44f),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Butt)
            )
        }
        rotate(degrees = -angle * 0.6f, pivot = Offset(cx, cy)) {
            drawPath(
                path = octagonPath(cx, cy, r * 0.44f),
                color = goldColor.copy(alpha = 0.8f),
                style = Stroke(width = 1.1.dp.toPx())
            )
        }
    }
}

/**
 * Metallic obsidian & emerald action button honoring active edition tokens.
 */
@Composable
fun ImperialMetallicButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    accentColor: Color = LocalEditionTheme.current.primaryAccent,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val edition = LocalEditionTheme.current
    val shape = RoundedCornerShape(if (edition.isImperialArmorBackdrop) 10.dp else 14.dp)

    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = shape,
        color = Color.Transparent,
        contentColor = contentColor,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                !enabled -> edition.gunmetalBorder.copy(alpha = 0.45f)
                edition.isImperialArmorBackdrop -> edition.secondaryAccent.copy(alpha = 0.65f)
                else -> accentColor.copy(alpha = 0.70f)
            }
        ),
        modifier = modifier.height(50.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (enabled) {
                        Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.96f),
                                accentColor.copy(alpha = 0.78f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                edition.metallicSurface.copy(alpha = 0.65f),
                                edition.cardBottom.copy(alpha = 0.75f)
                            )
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = contentColor,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                } else if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun octagonPath(cx: Float, cy: Float, radius: Float): Path {
    val path = Path()
    for (i in 0 until 8) {
        val angleRad = (i * 45.0 - 22.5) * PI / 180.0
        val x = cx + (radius * cos(angleRad)).toFloat()
        val y = cy + (radius * sin(angleRad)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
