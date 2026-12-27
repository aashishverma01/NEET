package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppEditionTheme
import com.example.ui.theme.EditionThemeSpec
import com.example.ui.theme.LocalEditionTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ImperialCircuitTrace(
    val points: List<Offset>,
    val cycleDurationSec: Float,
    val phaseOffset: Float,
    val activeDutyFraction: Float,
    val strokeWidthPx: Float
)

private data class CachedNeuralBackground(
    val seed: Long,
    val edition: AppEditionTheme,
    val viewportSize: IntSize,
    val topology: NeuralNetworkTopology,
    val imperialTraces: List<ImperialCircuitTrace>,
    val staticBitmap: ImageBitmap
)

/**
 * Rasterizes the pure obsidian / metallic armor & fine engraving backdrop for Doom Imperial Edition
 * ONCE onto an offscreen RGB_565 bitmap. Zero real-time 3D, zero blur filters, minimal memory.
 */
private fun renderImperialArmorBitmap(
    width: Float,
    height: Float,
    scale: Float,
    densityScale: Float,
    editionSpec: EditionThemeSpec
): Pair<ImageBitmap, List<ImperialCircuitTrace>> {
    val bmpW = (width * scale).roundToInt().coerceIn(64, 1500)
    val bmpH = (height * scale).roundToInt().coerceIn(64, 3000)
    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.RGB_565)
    val canvas = AndroidCanvas(bitmap)

    // 1. Absolute obsidian black (#030405) base with restrained metallic vertical gradient
    val bgPaint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, bmpW.toFloat(), bmpH.toFloat(),
            intArrayOf(
                editionSpec.backgroundVoid.toArgb(),
                AndroidColor.rgb(8, 12, 10),
                editionSpec.backgroundVoid.toArgb()
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, bmpW.toFloat(), bmpH.toFloat(), bgPaint)

    // 2. Subtle overhead ambient gunmetal/emerald architectural sheen (very restrained)
    val sheenPaint = Paint().apply {
        shader = RadialGradient(
            bmpW * 0.5f, bmpH * 0.14f, bmpW * 0.92f,
            intArrayOf(
                AndroidColor.argb(38, 0, 168, 120),
                AndroidColor.argb(18, 25, 32, 29),
                AndroidColor.TRANSPARENT
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, bmpW.toFloat(), bmpH.toFloat(), sheenPaint)

    val sx = bmpW.toFloat() / width.coerceAtLeast(1f)
    val sy = bmpH.toFloat() / height.coerceAtLeast(1f)
    canvas.save()
    canvas.scale(sx, sy)

    // 3. Extremely subtle brushed metallic diagonal micro-striations
    val brushPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.8f * densityScale
        color = AndroidColor.argb(12, 130, 148, 140)
    }
    val stepDiag = (26f * densityScale).coerceAtLeast(18f)
    var xStart = -height
    while (xStart < width + height) {
        canvas.drawLine(xStart, 0f, xStart + height * 0.42f, height, brushPaint)
        xStart += stepDiag
    }

    // 4. Abstract armor-inspired chamfered hexagonal/octagonal structural seams
    val armorSeamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.15f * densityScale
        color = AndroidColor.argb(46, 66, 75, 72) // #424B48 gunmetal
    }
    val armorHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.7f * densityScale
        color = AndroidColor.argb(24, 184, 154, 88) // subtle antique gold edge engraving
    }

    val colStep = (width * 0.36f).coerceIn(130f, 340f)
    val rowStep = colStep * 0.78f
    val chamfer = colStep * 0.14f
    val rows = (height / rowStep).toInt() + 2
    val cols = (width / colStep).toInt() + 2

    val platePath = AndroidPath()
    for (r in -1..rows) {
        val offsetX = if (r % 2 == 0) 0f else colStep * 0.5f
        for (c in -1..cols) {
            val left = c * colStep + offsetX
            val top = r * rowStep
            val right = left + colStep - 8f * densityScale
            val bottom = top + rowStep - 8f * densityScale
            platePath.reset()
            platePath.moveTo(left + chamfer, top)
            platePath.lineTo(right - chamfer, top)
            platePath.lineTo(right, top + chamfer)
            platePath.lineTo(right, bottom - chamfer)
            platePath.lineTo(right - chamfer, bottom)
            platePath.lineTo(left + chamfer, bottom)
            platePath.lineTo(left, bottom - chamfer)
            platePath.lineTo(left, top + chamfer)
            platePath.close()
            canvas.drawPath(platePath, armorSeamPaint)
        }
    }

    // 5. Fine technical engraving crosshairs & subtle corner calibration marks in antique gold
    val goldNodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.85f * densityScale
        color = AndroidColor.argb(54, 184, 154, 88) // #B89A58
    }
    val goldDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.argb(72, 184, 154, 88)
    }
    val margin = 22f * densityScale
    val mark = 10f * densityScale
    // Subtle corner engraving ticks
    canvas.drawLine(margin, margin, margin + mark, margin, goldNodePaint)
    canvas.drawLine(margin, margin, margin, margin + mark, goldNodePaint)
    canvas.drawLine(width - margin, margin, width - margin - mark, margin, goldNodePaint)
    canvas.drawLine(width - margin, margin, width - margin, margin + mark, goldNodePaint)

    // Delicate symmetrical architectural centerline spine (very faint)
    val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.75f * densityScale
        color = AndroidColor.argb(26, 0, 168, 120)
    }
    canvas.drawLine(width * 0.5f, 0f, width * 0.5f, height, spinePaint)

    // 6. Delicate geometric circuit traces along perimeter armor lines
    val tracePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.0f * densityScale
        strokeCap = Paint.Cap.SQUARE
        strokeJoin = Paint.Join.MITER
        color = AndroidColor.argb(56, 0, 168, 120) // deep imperial emerald trace
    }

    val traceSpecs = listOf(
        listOf(
            Offset(width * 0.08f, 0f),
            Offset(width * 0.08f, height * 0.22f),
            Offset(width * 0.20f, height * 0.30f),
            Offset(width * 0.20f, height * 0.62f),
            Offset(width * 0.10f, height * 0.70f),
            Offset(width * 0.10f, height)
        ),
        listOf(
            Offset(width * 0.92f, 0f),
            Offset(width * 0.92f, height * 0.20f),
            Offset(width * 0.80f, height * 0.28f),
            Offset(width * 0.80f, height * 0.58f),
            Offset(width * 0.90f, height * 0.66f),
            Offset(width * 0.90f, height)
        ),
        listOf(
            Offset(0f, height * 0.16f),
            Offset(width * 0.28f, height * 0.16f),
            Offset(width * 0.38f, height * 0.23f),
            Offset(width * 0.62f, height * 0.23f),
            Offset(width * 0.72f, height * 0.16f),
            Offset(width, height * 0.16f)
        ),
        listOf(
            Offset(0f, height * 0.82f),
            Offset(width * 0.24f, height * 0.82f),
            Offset(width * 0.36f, height * 0.74f),
            Offset(width * 0.64f, height * 0.74f),
            Offset(width * 0.76f, height * 0.82f),
            Offset(width, height * 0.82f)
        )
    )

    val tracePath = AndroidPath()
    traceSpecs.forEach { pts ->
        tracePath.reset()
        tracePath.moveTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
            tracePath.lineTo(pts[i].x, pts[i].y)
            if (i in 1 until pts.lastIndex) {
                canvas.drawCircle(pts[i].x, pts[i].y, 1.8f * densityScale, goldDotPaint)
            }
        }
        canvas.drawPath(tracePath, tracePaint)
        canvas.drawPath(tracePath, armorHighlightPaint)
    }

    canvas.restore()

    val animatedTraces = listOf(
        ImperialCircuitTrace(traceSpecs[0], cycleDurationSec = 9.5f, phaseOffset = 0.08f, activeDutyFraction = 0.34f, strokeWidthPx = 1.6f * densityScale),
        ImperialCircuitTrace(traceSpecs[1], cycleDurationSec = 11.0f, phaseOffset = 0.52f, activeDutyFraction = 0.30f, strokeWidthPx = 1.6f * densityScale),
        ImperialCircuitTrace(traceSpecs[2], cycleDurationSec = 12.5f, phaseOffset = 0.25f, activeDutyFraction = 0.28f, strokeWidthPx = 1.5f * densityScale),
        ImperialCircuitTrace(traceSpecs[3], cycleDurationSec = 14.0f, phaseOffset = 0.74f, activeDutyFraction = 0.26f, strokeWidthPx = 1.5f * densityScale)
    )

    return bitmap.asImageBitmap() to animatedTraces
}

/**
 * Rasterizes the pure #000000 pitch-black canvas and the entire static microscopic organic nerve
 * network ONCE onto a low-memory RGB_565 offscreen Bitmap (for Regeneration Core & other editions).
 */
private fun renderStaticNeuralBitmap(
    topology: NeuralNetworkTopology,
    scale: Float,
    densityScale: Float,
    editionSpec: EditionThemeSpec
): ImageBitmap {
    val bmpW = (topology.width * scale).roundToInt().coerceIn(64, 1500)
    val bmpH = (topology.height * scale).roundToInt().coerceIn(64, 3000)
    val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.RGB_565)
    val canvas = AndroidCanvas(bitmap)

    canvas.drawColor(editionSpec.backgroundVoid.toArgb())

    val sx = bmpW.toFloat() / topology.width.coerceAtLeast(1f)
    val sy = bmpH.toFloat() / topology.height.coerceAtLeast(1f)
    canvas.save()
    canvas.scale(sx, sy)

    val branches = topology.branches
    if (branches.isNotEmpty()) {
        val tierColors = editionSpec.nerveTierColorsArgb
        val tierCount = tierColors.size
        val tierPaths = Array(tierCount) { AndroidPath() }

        val maxW = branches.maxOf { it.startWidthPx }
        val minW = branches.minOf { it.endWidthPx }
        val tierWidths = FloatArray(tierCount) { idx ->
            val t = idx.toFloat() / (tierCount - 1).toFloat()
            val w = maxW * (minW / maxW.coerceAtLeast(0.01f)).pow(t)
            w.coerceAtLeast(0.35f * densityScale)
        }

        fun widthToTier(widthPx: Float): Int {
            val ratio = ((widthPx - minW) / (maxW - minW).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            val inv = 1f - ratio.pow(0.60f)
            return (inv * (tierCount - 1)).toInt().coerceIn(0, tierCount - 1)
        }

        fun appendToPath(path: AndroidPath, pts: List<Offset>, from: Int, to: Int) {
            if (to <= from || from < 0 || to >= pts.size) return
            path.moveTo(pts[from].x, pts[from].y)
            for (i in (from + 1)..to) {
                path.lineTo(pts[i].x, pts[i].y)
            }
        }

        branches.forEach { branch ->
            val pts = branch.points
            if (pts.size < 2) return@forEach
            val mid = (pts.size / 2).coerceIn(1, pts.lastIndex)
            val proxW = branch.startWidthPx + (branch.endWidthPx - branch.startWidthPx) * 0.25f
            val distW = branch.startWidthPx + (branch.endWidthPx - branch.startWidthPx) * 0.75f

            appendToPath(tierPaths[widthToTier(proxW)], pts, 0, mid)
            if (mid < pts.lastIndex) {
                appendToPath(tierPaths[widthToTier(distW)], pts, mid, pts.lastIndex)
            }
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for (tier in (tierCount - 1) downTo 0) {
            strokePaint.color = tierColors[tier]
            strokePaint.strokeWidth = tierWidths[tier]
            canvas.drawPath(tierPaths[tier], strokePaint)
        }

        val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = editionSpec.nerveNodeArgb
        }
        val nodeRadius = (1.6f * densityScale).coerceIn(1.1f, 2.4f)
        topology.gangliaNodes.forEach { node ->
            canvas.drawCircle(node.x, node.y, nodeRadius, nodePaint)
        }
    }

    canvas.restore()
    return bitmap.asImageBitmap()
}

private fun samplePolylinePoint(points: List<Offset>, fraction: Float): Offset {
    if (points.isEmpty()) return Offset.Zero
    if (points.size == 1) return points.first()
    val clamped = fraction.coerceIn(0f, 1f)
    val scaled = clamped * (points.size - 1)
    val idx = scaled.toInt().coerceIn(0, points.lastIndex - 1)
    val localT = scaled - idx
    val a = points[idx]
    val b = points[idx + 1]
    return Offset(a.x + (b.x - a.x) * localT, a.y + (b.y - a.y) * localT)
}

/**
 * Ultra-lightweight, minimum-processing edition-aware background layer.
 *
 * - Doom Imperial Edition: Cached obsidian metallic armor plating, brushed micro-texture,
 *   fine antique-gold technical engravings, geometric circuit traces & rare emerald energy pulses.
 * - Core & Other Editions: Cached organic neural network with rare travelling pulses.
 * - Updates pulses at ~8–11 FPS via coroutine delay (zero 60Hz VSYNC wakeups, auto-pauses in background,
 *   honors Reduce Motion, auto-drops to 100% static under sustained frame pressure).
 */
@Composable
fun LivingHeartBackgroundLayer(
    networkSeed: Long,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val motion = LocalMotionSettings.current
    val editionSpec = LocalEditionTheme.current

    val profile = remember(context, configuration.smallestScreenWidthDp) {
        detectDevicePerformanceProfile(
            context = context,
            smallestWidthDp = configuration.smallestScreenWidthDp
        )
    }

    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var cachedBg by remember { mutableStateOf<CachedNeuralBackground?>(null) }
    var autoStaticFallback by remember { mutableStateOf(false) }

    val shouldAnimatePulses = motion.shouldRunAmbientLoops &&
        !profile.preferStaticMode &&
        !autoStaticFallback

    LaunchedEffect(networkSeed, viewportSize, profile, density.density, editionSpec.edition) {
        if (viewportSize.width <= 1 || viewportSize.height <= 1) return@LaunchedEffect
        val densityScale = (density.density / 2.75f).coerceIn(0.75f, 1.40f)

        val built = withContext(Dispatchers.Default) {
            if (editionSpec.isImperialArmorBackdrop) {
                val (bmp, traces) = renderImperialArmorBitmap(
                    width = viewportSize.width.toFloat(),
                    height = viewportSize.height.toFloat(),
                    scale = profile.offscreenBitmapScale,
                    densityScale = densityScale,
                    editionSpec = editionSpec
                )
                CachedNeuralBackground(
                    seed = networkSeed,
                    edition = editionSpec.edition,
                    viewportSize = viewportSize,
                    topology = NeuralNetworkTopology(
                        seed = networkSeed,
                        width = viewportSize.width.toFloat(),
                        height = viewportSize.height.toFloat(),
                        gangliaNodes = emptyList(),
                        branches = emptyList(),
                        pulsePathways = emptyList()
                    ),
                    imperialTraces = traces,
                    staticBitmap = bmp
                )
            } else {
                val topology = generateOrganicNeuralNetwork(
                    seed = networkSeed,
                    width = viewportSize.width.toFloat(),
                    height = viewportSize.height.toFloat(),
                    densityScale = densityScale,
                    profile = profile
                )
                val bmp = renderStaticNeuralBitmap(
                    topology = topology,
                    scale = profile.offscreenBitmapScale,
                    densityScale = densityScale,
                    editionSpec = editionSpec
                )
                CachedNeuralBackground(
                    seed = networkSeed,
                    edition = editionSpec.edition,
                    viewportSize = viewportSize,
                    topology = topology,
                    imperialTraces = emptyList(),
                    staticBitmap = bmp
                )
            }
        }
        cachedBg = built
    }

    val isReady = cachedBg?.seed == networkSeed && cachedBg?.edition == editionSpec.edition
    val revealAlpha by animateFloatAsState(
        targetValue = if (isReady) 1f else 0f,
        animationSpec = if (motion.reduceMotion) tween(0) else tween(420, easing = FastOutSlowInEasing),
        label = "neural_bg_reveal"
    )

    val elapsedSecState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shouldAnimatePulses, profile.targetFrameIntervalMs, editionSpec.isImperialArmorBackdrop) {
        if (!shouldAnimatePulses) return@LaunchedEffect
        val intervalMs = if (editionSpec.isImperialArmorBackdrop) {
            profile.targetFrameIntervalMs.coerceIn(135L, 165L)
        } else {
            profile.targetFrameIntervalMs.coerceIn(85L, 140L)
        }
        var lastTickMs = SystemClock.uptimeMillis()
        var consecutiveSlowTicks = 0
        var elapsed = elapsedSecState.floatValue

        while (isActive) {
            delay(intervalMs)
            val nowMs = SystemClock.uptimeMillis()
            val actualDeltaMs = (nowMs - lastTickMs).coerceAtLeast(1L)
            lastTickMs = nowMs

            if (actualDeltaMs > intervalMs * 2.8) {
                consecutiveSlowTicks++
                if (consecutiveSlowTicks >= 6) {
                    autoStaticFallback = true
                    break
                }
            } else {
                consecutiveSlowTicks = 0
            }

            val dtSec = (actualDeltaMs / 1000f).coerceIn(0f, 0.25f)
            elapsed += dtSec
            elapsedSecState.floatValue = elapsed
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(editionSpec.backgroundVoid)
            .onSizeChanged { newSize ->
                if (newSize != viewportSize && newSize.width > 0 && newSize.height > 0) {
                    viewportSize = newSize
                }
            }
    ) {
        val bg = cachedBg
        if (bg != null) {
            Image(
                bitmap = bg.staticBitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = revealAlpha }
            )

            if (shouldAnimatePulses) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val masterAlpha = revealAlpha
                    if (masterAlpha <= 0.05f) return@Canvas
                    val elapsedSec = elapsedSecState.floatValue
                    val minStroke = 0.85.dp.toPx()

                    if (bg.imperialTraces.isNotEmpty()) {
                        // Doom Imperial Edition: Restrained emerald pulses gliding along armor circuit seams
                        for (i in 0 until bg.imperialTraces.size) {
                            val trace = bg.imperialTraces[i]
                            val cyclePhase = ((elapsedSec / trace.cycleDurationSec) + trace.phaseOffset) % 1f
                            if (cyclePhase >= trace.activeDutyFraction) continue

                            val travelT = (cyclePhase / trace.activeDutyFraction).coerceIn(0f, 1f)
                            val envelope = sin(travelT * PI).toFloat().coerceIn(0f, 1f)
                            val intensity = envelope * masterAlpha
                            if (intensity <= 0.04f) continue

                            val tailSpan = 0.16f
                            val startF = (travelT - tailSpan).coerceAtLeast(0f)
                            val endF = travelT
                            if (endF - startF <= 0.005f) continue

                            val wPx = trace.strokeWidthPx.coerceAtLeast(minStroke)
                            val segments = 3
                            var prevPt = samplePolylinePoint(trace.points, startF)
                            for (s in 1..segments) {
                                val frac = s.toFloat() / segments.toFloat()
                                val nextPt = samplePolylinePoint(trace.points, startF + (endF - startF) * frac)
                                val color = when (s) {
                                    1 -> editionSpec.pulseTailColor.copy(alpha = 0.24f * intensity)
                                    2 -> editionSpec.pulseBodyColor.copy(alpha = 0.44f * intensity)
                                    else -> editionSpec.pulseTipColor.copy(alpha = 0.68f * intensity)
                                }
                                drawLine(
                                    color = color,
                                    start = prevPt,
                                    end = nextPt,
                                    strokeWidth = wPx * (0.75f + 0.30f * frac),
                                    cap = StrokeCap.Square
                                )
                                prevPt = nextPt
                            }
                            drawCircle(
                                color = editionSpec.pulseTipColor.copy(alpha = 0.62f * intensity),
                                radius = (1.6.dp.toPx()).coerceAtLeast(wPx),
                                center = prevPt
                            )
                        }
                    } else {
                        val pathways = bg.topology.pulsePathways
                        if (pathways.isEmpty()) return@Canvas

                        for (i in 0 until pathways.size) {
                            val path = pathways[i]
                            val cyclePhase = ((elapsedSec / path.cycleDurationSec) + path.phaseOffset) % 1f
                            if (cyclePhase >= path.activeDutyFraction) continue

                            val travelT = (cyclePhase / path.activeDutyFraction).coerceIn(0f, 1f)
                            val envelope = sin(travelT * PI).toFloat().coerceIn(0f, 1f)
                            val intensity = envelope * path.brightnessFactor * masterAlpha
                            if (intensity <= 0.03f) continue

                            val tailSpan = 0.14f
                            val startF = (travelT - tailSpan).coerceAtLeast(0f)
                            val endF = travelT
                            if (endF - startF <= 0.005f) continue

                            val wPx = (path.strokeWidthPx * 1.45f).coerceAtLeast(minStroke)
                            val segments = 3
                            var prevPt = sampleNeuralPathwayPoint(path, startF)
                            for (s in 1..segments) {
                                val frac = s.toFloat() / segments.toFloat()
                                val nextPt = sampleNeuralPathwayPoint(path, startF + (endF - startF) * frac)
                                val color = when (s) {
                                    1 -> editionSpec.pulseTailColor.copy(alpha = (0.24f * intensity).coerceAtMost(0.30f))
                                    2 -> editionSpec.pulseBodyColor.copy(alpha = (0.44f * intensity).coerceAtMost(0.50f))
                                    else -> editionSpec.pulseTipColor.copy(alpha = (0.64f * intensity).coerceAtMost(0.70f))
                                }
                                drawLine(
                                    color = color,
                                    start = prevPt,
                                    end = nextPt,
                                    strokeWidth = wPx * (0.75f + 0.30f * frac),
                                    cap = StrokeCap.Round
                                )
                                prevPt = nextPt
                            }

                            val tipRadius = (wPx * 0.95f).coerceIn(1.1.dp.toPx(), 2.2.dp.toPx())
                            drawCircle(
                                color = editionSpec.pulseBodyColor.copy(alpha = (0.24f * intensity).coerceAtMost(0.30f)),
                                radius = tipRadius * 2.1f,
                                center = prevPt
                            )
                            drawCircle(
                                color = editionSpec.pulseTipColor.copy(alpha = (0.74f * intensity).coerceAtMost(0.78f)),
                                radius = tipRadius,
                                center = prevPt
                            )
                        }
                    }
                }
            }
        }
    }
}
