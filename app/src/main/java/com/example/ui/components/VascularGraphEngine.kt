package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates a fresh random seed once per application launch so every session has a
 * unique microscopic organic nerve network topology.
 */
fun generateLivingNetworkSeed(): Long = System.nanoTime() xor Random.nextLong()

/**
 * Automatic Android device capability tier for minimal CPU/GPU background rendering.
 */
internal enum class BackgroundQualityTier {
    HIGH,
    MID,
    LOW
}

/**
 * Adaptive performance budget targeting ultra-low resource usage (8–12 FPS throttled updates
 * and automatic static mode on low-RAM / power-save devices).
 */
@Immutable
internal data class BackgroundPerformanceProfile(
    val tier: BackgroundQualityTier,
    val maxBranches: Int,
    val maxPulsePathways: Int,
    val targetFrameIntervalMs: Long,
    val offscreenBitmapScale: Float,
    val preferStaticMode: Boolean
)

/**
 * Pure deterministic capability classifier (unit-testable across all device classes).
 */
internal fun resolveBackgroundPerformanceProfile(
    isLowRamDevice: Boolean,
    memoryClassMb: Int,
    cpuCores: Int,
    smallestWidthDp: Int,
    isPowerSaveMode: Boolean
): BackgroundPerformanceProfile {
    return when {
        isLowRamDevice || isPowerSaveMode || memoryClassMb <= 128 || cpuCores <= 4 -> {
            BackgroundPerformanceProfile(
                tier = BackgroundQualityTier.LOW,
                maxBranches = 86,
                maxPulsePathways = 3,
                targetFrameIntervalMs = 125L, // 8 FPS cap
                offscreenBitmapScale = 0.68f,
                preferStaticMode = isLowRamDevice || isPowerSaveMode
            )
        }
        memoryClassMb <= 256 || cpuCores <= 6 || smallestWidthDp < 375 -> {
            BackgroundPerformanceProfile(
                tier = BackgroundQualityTier.MID,
                maxBranches = 118,
                maxPulsePathways = 4,
                targetFrameIntervalMs = 105L, // ~9.5 FPS cap
                offscreenBitmapScale = 0.80f,
                preferStaticMode = false
            )
        }
        else -> {
            BackgroundPerformanceProfile(
                tier = BackgroundQualityTier.HIGH,
                maxBranches = 152,
                maxPulsePathways = 5,
                targetFrameIntervalMs = 90L, // ~11 FPS cap (within 8–12 FPS target)
                offscreenBitmapScale = 0.90f,
                preferStaticMode = false
            )
        }
    }
}

/**
 * Automatically detects the Android device's performance profile safely.
 */
internal fun detectDevicePerformanceProfile(
    context: Context,
    smallestWidthDp: Int
): BackgroundPerformanceProfile {
    val am = runCatching { context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }.getOrNull()
    val pm = runCatching { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }.getOrNull()

    val isLowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
    val memoryClass = runCatching { am?.memoryClass ?: 256 }.getOrDefault(256)
    val cpuCores = runCatching { Runtime.getRuntime().availableProcessors() }.getOrDefault(6)
    val powerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)

    return resolveBackgroundPerformanceProfile(
        isLowRamDevice = isLowRam,
        memoryClassMb = memoryClass,
        cpuCores = cpuCores,
        smallestWidthDp = smallestWidthDp,
        isPowerSaveMode = powerSave
    )
}

/**
 * A single delicate curved biological nerve branch inside the interconnected neural network.
 */
@Immutable
internal data class NeuralBranch(
    val id: Int,
    val parentId: Int,           // -1 for primary inter-ganglion tracts / soma origins
    val depth: Int,              // 0 = primary axon, 1 = secondary, 2 = tertiary, 3 = fine terminal filament
    val startWidthPx: Float,
    val endWidthPx: Float,
    val points: List<Offset>,
    val lengthPx: Float
)

/**
 * A continuous multi-branch curved pathway along which a rare, very slow light pulse drifts.
 */
@Immutable
internal data class NeuralPulsePathway(
    val points: List<Offset>,
    val cumulativeLengths: FloatArray,
    val totalLengthPx: Float,
    val cycleDurationSec: Float,     // Very slow (14s..23s)
    val activeDutyFraction: Float,   // Rare (0.28..0.38 active, rest dark)
    val phaseOffset: Float,          // Staggered across 0..1
    val brightnessFactor: Float,     // Natural subtle luminance variation
    val strokeWidthPx: Float
)

/**
 * Complete procedural microscopic organic nerve network generated once per launch.
 */
@Immutable
internal data class NeuralNetworkTopology(
    val seed: Long,
    val width: Float,
    val height: Float,
    val gangliaNodes: List<Offset>,
    val branches: List<NeuralBranch>,
    val pulsePathways: List<NeuralPulsePathway>
)

private data class NerveGrowthTask(
    val parentId: Int,
    val startPos: Offset,
    val heading: Float,
    val targetLengthPx: Float,
    val startWidthPx: Float,
    val depth: Int,
    val ancestorTrail: List<Offset>
)

/**
 * Lightweight 2D occupancy grid that prevents overcrowding and preserves generous pitch-black
 * negative space between microscopic nerve filaments.
 */
private class NeuralSpatialGrid(
    private val width: Float,
    private val height: Float,
    private val cellSize: Float
) {
    private val cols = max(1, floor(width / cellSize).toInt() + 2)
    private val rows = max(1, floor(height / cellSize).toInt() + 2)
    private val counts = IntArray(cols * rows)

    private fun indexOf(x: Float, y: Float): Int {
        val c = floor(x / cellSize).toInt().coerceIn(0, cols - 1)
        val r = floor(y / cellSize).toInt().coerceIn(0, rows - 1)
        return r * cols + c
    }

    fun mark(x: Float, y: Float, weight: Int = 1) {
        if (x < -cellSize || x > width + cellSize || y < -cellSize || y > height + cellSize) return
        counts[indexOf(x, y)] += weight
    }

    fun densityNear(x: Float, y: Float): Float {
        if (x < 0f || x > width || y < 0f || y > height) return 0.5f
        val c = floor(x / cellSize).toInt().coerceIn(0, cols - 1)
        val r = floor(y / cellSize).toInt().coerceIn(0, rows - 1)
        var sum = 0
        for (dr in -1..1) {
            val rr = r + dr
            if (rr !in 0 until rows) continue
            for (dc in -1..1) {
                val cc = c + dc
                if (cc !in 0 until cols) continue
                val w = if (dr == 0 && dc == 0) 2 else 1
                sum += counts[rr * cols + cc] * w
            }
        }
        return sum.toFloat()
    }
}

/**
 * Procedurally synthesizes an organic, intricate, microscopic biological nerve network across
 * the entire pitch-black viewport (including corners) while preserving generous dark space.
 * No heart, no central radial burst, no geometric repetition.
 */
internal fun generateOrganicNeuralNetwork(
    seed: Long,
    width: Float,
    height: Float,
    densityScale: Float = 1f,
    profile: BackgroundPerformanceProfile = resolveBackgroundPerformanceProfile(
        isLowRamDevice = false,
        memoryClassMb = 384,
        cpuCores = 8,
        smallestWidthDp = 411,
        isPowerSaveMode = false
    )
): NeuralNetworkTopology {
    if (width <= 1f || height <= 1f) {
        return NeuralNetworkTopology(
            seed = seed,
            width = width,
            height = height,
            gangliaNodes = emptyList(),
            branches = emptyList(),
            pulsePathways = emptyList()
        )
    }

    val rng = Random(seed)
    val minDim = min(width, height)
    val diag = hypot(width, height)

    // Delicate microscopic nerve widths (thin axons down to fine hairlines)
    val primaryWidthPx = (1.35f * densityScale).coerceIn(1.0f, 2.2f)
    val minFilamentWidthPx = (0.38f * densityScale).coerceIn(0.30f, 0.70f)

    val grid = NeuralSpatialGrid(
        width = width,
        height = height,
        cellSize = (28f * densityScale).coerceAtLeast(22f)
    )

    // 1. Place 6 asymmetric organic ganglion / soma nexus points across stratified screen regions
    //    (guarantees balanced spread toward all 4 corners + center with zero rigid symmetry)
    val regionAnchors = listOf(
        Pair(0.22f to 0.16f, 0.14f), // Upper-left region
        Pair(0.76f to 0.19f, 0.14f), // Upper-right region
        Pair(0.32f to 0.46f, 0.16f), // Mid-left region
        Pair(0.70f to 0.54f, 0.16f), // Mid-right region
        Pair(0.24f to 0.82f, 0.14f), // Lower-left region
        Pair(0.78f to 0.84f, 0.14f)  // Lower-right region
    )

    val ganglia = regionAnchors.map { (base, jitter) ->
        val nx = (base.first + (rng.nextFloat() - 0.5f) * 2f * jitter).coerceIn(0.10f, 0.90f)
        val ny = (base.second + (rng.nextFloat() - 0.5f) * 2f * jitter).coerceIn(0.08f, 0.92f)
        Offset(nx * width, ny * height).also { grid.mark(it.x, it.y, weight = 1) }
    }

    val branches = ArrayList<NeuralBranch>(profile.maxBranches)
    val queue = ArrayDeque<NerveGrowthTask>()
    val candidatePulseTrails = ArrayList<Pair<List<Offset>, Float>>()

    // 2. Connect neighboring ganglia with gracefully curving organic axonal tracts so the entire
    //    microscopic structure forms one continuous living biological web
    val ganglionEdges = listOf(
        0 to 1, 0 to 2, 1 to 3, 2 to 3, 2 to 4, 3 to 5, 4 to 5,
        if (rng.nextBoolean()) 0 to 3 else 1 to 2,
        if (rng.nextBoolean()) 2 to 5 else 3 to 4
    )

    ganglionEdges.forEach { (iA, iB) ->
        if (branches.size >= profile.maxBranches / 3) return@forEach
        val a = ganglia[iA]
        val b = ganglia[iB]
        val curvedPts = buildOrganicBridgeCurve(a, b, rng, sampleSpacingPx = 16f * densityScale)
        if (curvedPts.size < 2) return@forEach

        var len = 0f
        for (i in 1 until curvedPts.size) {
            len += hypot(curvedPts[i].x - curvedPts[i - 1].x, curvedPts[i].y - curvedPts[i - 1].y)
            grid.mark(curvedPts[i].x, curvedPts[i].y, weight = 1)
        }
        val bridgeId = branches.size
        val bridgeWidth = primaryWidthPx * (0.86f + rng.nextFloat() * 0.24f)
        branches.add(
            NeuralBranch(
                id = bridgeId,
                parentId = -1,
                depth = 0,
                startWidthPx = bridgeWidth,
                endWidthPx = bridgeWidth * 0.88f,
                points = curvedPts,
                lengthPx = len
            )
        )
        candidatePulseTrails.add(curvedPts to bridgeWidth)

        // Spawn 1..2 organic dendritic offshoots directly from midpoints of each axonal bridge
        val offshootCount = if (profile.tier == BackgroundQualityTier.LOW) 1 else rng.nextInt(1, 3)
        for (k in 0 until offshootCount) {
            val idx = ((0.28f + rng.nextFloat() * 0.44f) * (curvedPts.size - 1)).toInt()
                .coerceIn(1, curvedPts.lastIndex - 1)
            val origin = curvedPts[idx]
            val prev = curvedPts[idx - 1]
            val next = curvedPts[idx + 1]
            val tangent = atan2(next.y - prev.y, next.x - prev.x)
            val sign = if (k % 2 == 0) 1f else -1f
            val angle = tangent + sign * (0.58f + rng.nextFloat() * 0.56f)
            queue.addLast(
                NerveGrowthTask(
                    parentId = bridgeId,
                    startPos = origin,
                    heading = angle,
                    targetLengthPx = diag * (0.14f + rng.nextFloat() * 0.14f),
                    startWidthPx = bridgeWidth * (0.64f + rng.nextFloat() * 0.14f),
                    depth = 1,
                    ancestorTrail = curvedPts.take(idx + 1)
                )
            )
        }
    }

    // 3. Seed delicate outward-reaching dendrites from each ganglion toward screen edges & corners
    val cornerTargets = listOf(
        Offset(0f, 0f),
        Offset(width, 0f),
        Offset(0f, height * 0.45f),
        Offset(width, height * 0.52f),
        Offset(0f, height),
        Offset(width, height)
    )
    ganglia.forEachIndexed { idx, node ->
        val cornerDir = atan2(cornerTargets[idx].y - node.y, cornerTargets[idx].x - node.x)
        // Corner-reaching organic branch
        queue.addLast(
            NerveGrowthTask(
                parentId = -1,
                startPos = node,
                heading = cornerDir + (rng.nextFloat() - 0.5f) * 0.34f,
                targetLengthPx = diag * (0.18f + rng.nextFloat() * 0.12f),
                startWidthPx = primaryWidthPx * (0.82f + rng.nextFloat() * 0.18f),
                depth = 0,
                ancestorTrail = listOf(node)
            )
        )
        // Secondary organic wanderer into open dark canvas
        val altAngle = cornerDir + (if (rng.nextBoolean()) 1f else -1f) * (0.75f + rng.nextFloat() * 0.65f)
        queue.addLast(
            NerveGrowthTask(
                parentId = -1,
                startPos = node,
                heading = altAngle,
                targetLengthPx = diag * (0.14f + rng.nextFloat() * 0.12f),
                startWidthPx = primaryWidthPx * (0.72f + rng.nextFloat() * 0.16f),
                depth = 1,
                ancestorTrail = listOf(node)
            )
        )
    }

    // 4. Grow multi-level organic secondary, tertiary, and terminal neural filaments
    val edgePad = minDim * 0.015f
    val sampleSpacing = (16f * densityScale).coerceAtLeast(12f)

    while (queue.isNotEmpty() && branches.size < profile.maxBranches) {
        val task = queue.removeFirst()
        val branchId = branches.size

        val steps = when (task.depth) {
            0 -> rng.nextInt(6, 10)
            1 -> rng.nextInt(5, 8)
            2 -> rng.nextInt(4, 7)
            else -> rng.nextInt(3, 5)
        }
        val stepLenBase = task.targetLengthPx / steps.toFloat()
        val endWidthPx = (task.startWidthPx * (0.62f + rng.nextFloat() * 0.16f))
            .coerceIn(min(minFilamentWidthPx, task.startWidthPx), task.startWidthPx)

        val ctrlPts = ArrayList<Offset>(steps + 1)
        ctrlPts.add(task.startPos)

        var curX = task.startPos.x
        var curY = task.startPos.y
        var heading = task.heading
        var angVel = (rng.nextFloat() - 0.5f) * 0.22f
        val lateralSpawns = ArrayList<Triple<Int, Float, Float>>() // (ctrlStep, heading, frac)

        for (step in 1..steps) {
            // Gently steer away from crowded corridors so empty black space stays clean and refined
            val probe = stepLenBase * 1.6f
            val leftD = grid.densityNear(curX + cos(heading - 0.5f) * probe, curY + sin(heading - 0.5f) * probe)
            val rightD = grid.densityNear(curX + cos(heading + 0.5f) * probe, curY + sin(heading + 0.5f) * probe)
            val crowdSteer = ((leftD - rightD) * 0.055f).coerceIn(-0.26f, 0.26f)

            val meander = (rng.nextFloat() - 0.5f) * (0.28f + task.depth * 0.08f)
            angVel = angVel * 0.56f + meander * 0.70f + crowdSteer * 0.52f
            heading += angVel

            val len = stepLenBase * (0.82f + rng.nextFloat() * 0.36f)
            val nx = curX + cos(heading) * len
            val ny = curY + sin(heading) * len

            // Stop fine branches early if running into an already-dense zone (keeps uncluttered negative space)
            if (task.depth >= 2 && step > 1 && grid.densityNear(nx, ny) >= 7f) {
                break
            }

            if (nx < edgePad || nx > width - edgePad || ny < edgePad || ny > height - edgePad) {
                val clamped = Offset(
                    x = nx.coerceIn(edgePad * 0.4f, width - edgePad * 0.4f),
                    y = ny.coerceIn(edgePad * 0.4f, height - edgePad * 0.4f)
                )
                ctrlPts.add(clamped)
                grid.mark(clamped.x, clamped.y, weight = 1)
                break
            }

            curX = nx
            curY = ny
            ctrlPts.add(Offset(curX, curY))
            grid.mark(curX, curY, weight = 1)

            if (task.depth < 2 && step in 2 until steps && rng.nextFloat() < 0.28f) {
                lateralSpawns.add(Triple(step, heading, step.toFloat() / steps.toFloat()))
            }
        }

        if (ctrlPts.size < 2) continue
        val sampled = sampleOrganicNerveCurve(ctrlPts, targetSampleSpacingPx = sampleSpacing)
        if (sampled.size < 2) continue

        var lenPx = 0f
        for (i in 1 until sampled.size) {
            lenPx += hypot(sampled[i].x - sampled[i - 1].x, sampled[i].y - sampled[i - 1].y)
        }
        if (lenPx < 6f) continue

        branches.add(
            NeuralBranch(
                id = branchId,
                parentId = task.parentId,
                depth = task.depth,
                startWidthPx = task.startWidthPx,
                endWidthPx = endWidthPx,
                points = sampled,
                lengthPx = lenPx
            )
        )

        val fullTrail = if (task.ancestorTrail.isNotEmpty()) {
            task.ancestorTrail + sampled.drop(1)
        } else {
            sampled
        }

        // Lateral delicate sub-branches
        lateralSpawns.forEach { (_, pHeading, frac) ->
            if (branches.size + queue.size >= profile.maxBranches) return@forEach
            val idx = (frac * (sampled.size - 1)).toInt().coerceIn(1, sampled.lastIndex - 1)
            val origin = sampled[idx]
            val side = if (rng.nextBoolean()) 1f else -1f
            val childW = (lerp(task.startWidthPx, endWidthPx, frac) * (0.58f + rng.nextFloat() * 0.16f))
                .coerceIn(minFilamentWidthPx, task.startWidthPx)
            queue.addLast(
                NerveGrowthTask(
                    parentId = branchId,
                    startPos = origin,
                    heading = pHeading + side * (0.45f + rng.nextFloat() * 0.55f),
                    targetLengthPx = task.targetLengthPx * (0.46f + rng.nextFloat() * 0.28f),
                    startWidthPx = childW,
                    depth = (task.depth + 1).coerceAtMost(3),
                    ancestorTrail = emptyList()
                )
            )
        }

        // Terminal organic bifurcation into fine secondary/tertiary filaments
        val tip = sampled.last()
        val nearEdge = tip.x <= edgePad * 1.4f || tip.x >= width - edgePad * 1.4f ||
            tip.y <= edgePad * 1.4f || tip.y >= height - edgePad * 1.4f

        if (task.depth < 3 && !nearEdge && branches.size + queue.size < profile.maxBranches) {
            val prev = sampled[sampled.lastIndex - 1]
            val tipDir = atan2(tip.y - prev.y, tip.x - prev.x)
            val nextDepth = (task.depth + 1).coerceAtMost(3)
            val childCount = if (task.depth <= 1) 2 else if (rng.nextFloat() < 0.65f) 2 else 1

            for (c in 0 until childCount) {
                if (branches.size + queue.size >= profile.maxBranches) break
                val sign = if (c == 0) -1f else 1f
                val spread = sign * (0.28f + rng.nextFloat() * 0.44f)
                val childW = (endWidthPx * (if (c == 0) 0.76f else 0.58f))
                    .coerceIn(min(minFilamentWidthPx, endWidthPx), endWidthPx)
                val keepTrail = if (c == 0 && fullTrail.size < 64) fullTrail else emptyList()
                queue.addLast(
                    NerveGrowthTask(
                        parentId = branchId,
                        startPos = tip,
                        heading = tipDir + spread,
                        targetLengthPx = task.targetLengthPx * (0.56f + rng.nextFloat() * 0.26f),
                        startWidthPx = childW,
                        depth = nextDepth,
                        ancestorTrail = keepTrail
                    )
                )
            }
        } else if (fullTrail.size >= 8) {
            candidatePulseTrails.add(fullTrail to task.startWidthPx)
        }
    }

    // 5. Select ONLY 3..5 long, spatially varied neural pathways for rare, very slow light pulses
    val selectedTrails = candidatePulseTrails
        .sortedByDescending { it.first.size }
        .take(max(profile.maxPulsePathways * 3, 10))
        .shuffled(rng)
        .take(profile.maxPulsePathways)

    val pulsePathways = selectedTrails.mapIndexedNotNull { idx, (pts, widthPx) ->
        if (pts.size < 4) return@mapIndexedNotNull null
        val cum = FloatArray(pts.size)
        var acc = 0f
        for (i in 1 until pts.size) {
            acc += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
            cum[i] = acc
        }
        if (acc < minDim * 0.18f) return@mapIndexedNotNull null

        // Stagger phases cleanly so pulses are rare and calm (only 1..2 gently drifting at once)
        val basePhase = idx.toFloat() / profile.maxPulsePathways.coerceAtLeast(1).toFloat()
        val jitteredPhase = (basePhase + rng.nextFloat() * 0.14f) % 1f

        NeuralPulsePathway(
            points = pts,
            cumulativeLengths = cum,
            totalLengthPx = acc,
            cycleDurationSec = 14.5f + rng.nextFloat() * 8.5f, // 14.5s..23s ultra-slow calm cycle
            activeDutyFraction = 0.28f + rng.nextFloat() * 0.10f, // Dark ~65–72% of the time
            phaseOffset = jitteredPhase,
            brightnessFactor = 0.68f + rng.nextFloat() * 0.32f,
            strokeWidthPx = widthPx.coerceIn(minFilamentWidthPx, primaryWidthPx * 1.15f)
        )
    }

    return NeuralNetworkTopology(
        seed = seed,
        width = width,
        height = height,
        gangliaNodes = ganglia,
        branches = branches,
        pulsePathways = pulsePathways
    )
}

/**
 * Samples an exact point along a [NeuralPulsePathway] at normalized progress [fraction] in [0f..1f].
 */
internal fun sampleNeuralPathwayPoint(pathway: NeuralPulsePathway, fraction: Float): Offset {
    val pts = pathway.points
    if (pts.isEmpty()) return Offset.Zero
    if (pts.size == 1 || fraction <= 0f) return pts.first()
    if (fraction >= 1f) return pts.last()

    val targetDist = fraction * pathway.totalLengthPx
    val cum = pathway.cumulativeLengths
    var low = 0
    var high = cum.lastIndex
    while (low < high - 1) {
        val mid = (low + high) ushr 1
        if (cum[mid] <= targetDist) low = mid else high = mid
    }
    val span = (cum[high] - cum[low]).coerceAtLeast(0.001f)
    val localT = ((targetDist - cum[low]) / span).coerceIn(0f, 1f)
    val a = pts[low]
    val b = pts[high]
    return Offset(
        x = a.x + (b.x - a.x) * localT,
        y = a.y + (b.y - a.y) * localT
    )
}

private fun buildOrganicBridgeCurve(
    start: Offset,
    end: Offset,
    rng: Random,
    sampleSpacingPx: Float
): List<Offset> {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = hypot(dx, dy).coerceAtLeast(1f)
    val perpX = -dy / dist
    val perpY = dx / dist

    val bend1 = (rng.nextFloat() - 0.5f) * dist * 0.34f
    val bend2 = (rng.nextFloat() - 0.5f) * dist * 0.34f

    val c1 = Offset(
        x = start.x + dx * 0.33f + perpX * bend1,
        y = start.y + dy * 0.33f + perpY * bend1
    )
    val c2 = Offset(
        x = start.x + dx * 0.67f + perpX * bend2,
        y = start.y + dy * 0.67f + perpY * bend2
    )
    return sampleOrganicNerveCurve(listOf(start, c1, c2, end), sampleSpacingPx)
}

private fun sampleOrganicNerveCurve(
    controlPoints: List<Offset>,
    targetSampleSpacingPx: Float
): List<Offset> {
    if (controlPoints.size <= 2) return controlPoints.toList()

    val result = ArrayList<Offset>(controlPoints.size * 3)
    result.add(controlPoints.first())

    var p0 = controlPoints[0]
    for (i in 1 until controlPoints.size - 1) {
        val ctrl = controlPoints[i]
        val p2 = Offset(
            x = (ctrl.x + controlPoints[i + 1].x) * 0.5f,
            y = (ctrl.y + controlPoints[i + 1].y) * 0.5f
        )
        val approxLen = hypot(ctrl.x - p0.x, ctrl.y - p0.y) + hypot(p2.x - ctrl.x, p2.y - ctrl.y)
        val subSteps = (approxLen / targetSampleSpacingPx).toInt().coerceIn(2, 6)
        for (s in 1..subSteps) {
            val t = s.toFloat() / subSteps.toFloat()
            val inv = 1f - t
            val x = inv * inv * p0.x + 2f * inv * t * ctrl.x + t * t * p2.x
            val y = inv * inv * p0.y + 2f * inv * t * ctrl.y + t * t * p2.y
            result.add(Offset(x, y))
        }
        p0 = p2
    }

    val last = controlPoints.last()
    val tailLen = hypot(last.x - p0.x, last.y - p0.y)
    val tailSteps = (tailLen / targetSampleSpacingPx).toInt().coerceIn(1, 4)
    for (s in 1..tailSteps) {
        val t = s.toFloat() / tailSteps.toFloat()
        result.add(
            Offset(
                x = p0.x + (last.x - p0.x) * t,
                y = p0.y + (last.y - p0.y) * t
            )
        )
    }
    return result
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
