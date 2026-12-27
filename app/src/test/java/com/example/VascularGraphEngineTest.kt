package com.example

import com.example.ui.components.BackgroundQualityTier
import com.example.ui.components.generateOrganicNeuralNetwork
import com.example.ui.components.resolveBackgroundPerformanceProfile
import com.example.ui.components.sampleNeuralPathwayPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VascularGraphEngineTest {

    @Test
    fun organicNeuralNetwork_generatesMultiLevelCurvedBranchesAcrossEntireViewport() {
        val topology = generateOrganicNeuralNetwork(
            seed = 424242L,
            width = 1080f,
            height = 2400f,
            densityScale = 1.0f
        )

        assertTrue("Network should have controlled intricate branch count", topology.branches.size in 70..160)
        assertTrue("Network should anchor across multiple ganglia", topology.gangliaNodes.size >= 5)

        var maxDepth = 0
        topology.branches.forEach { branch ->
            assertTrue("Branch must have positive length", branch.lengthPx > 0f)
            assertTrue("Branch must taper or stay uniform", branch.endWidthPx <= branch.startWidthPx + 0.001f)
            assertTrue("Branch must have smooth multi-point curve", branch.points.size >= 2)
            if (branch.depth > maxDepth) maxDepth = branch.depth
        }
        assertTrue("Network must produce fine secondary and tertiary branching", maxDepth >= 2)

        val allPts = topology.branches.flatMap { it.points }
        val horizontalCoverage = (allPts.maxOf { it.x } - allPts.minOf { it.x }) / 1080f
        val verticalCoverage = (allPts.maxOf { it.y } - allPts.minOf { it.y }) / 2400f
        assertTrue("Nerves should reach across width (was $horizontalCoverage)", horizontalCoverage >= 0.85f)
        assertTrue("Nerves should reach across height (was $verticalCoverage)", verticalCoverage >= 0.85f)
    }

    @Test
    fun pulsePathways_areRareUltraSlowAndBounded() {
        val high = resolveBackgroundPerformanceProfile(false, 512, 8, 411, false)
        val topology = generateOrganicNeuralNetwork(
            seed = 90210L,
            width = 1080f,
            height = 2400f,
            densityScale = 1f,
            profile = high
        )

        assertTrue("Pulse pathway count must stay tiny and bounded", topology.pulsePathways.size in 2..high.maxPulsePathways)
        topology.pulsePathways.forEach { path ->
            assertTrue("Cycle must be very slow (>=14s)", path.cycleDurationSec >= 14f)
            assertTrue("Pulses must be rare (active <=40% of cycle)", path.activeDutyFraction <= 0.40f)
            val start = sampleNeuralPathwayPoint(path, 0f)
            val end = sampleNeuralPathwayPoint(path, 1f)
            assertEquals(path.points.first(), start)
            assertEquals(path.points.last(), end)
        }
    }

    @Test
    fun performanceProfile_enforces8to12FpsAndAutoStaticOnLowRamOrPowerSave() {
        val high = resolveBackgroundPerformanceProfile(false, 512, 8, 411, false)
        val mid = resolveBackgroundPerformanceProfile(false, 256, 6, 390, false)
        val lowRam = resolveBackgroundPerformanceProfile(true, 128, 4, 360, false)
        val powerSave = resolveBackgroundPerformanceProfile(false, 512, 8, 411, true)

        assertEquals(BackgroundQualityTier.HIGH, high.tier)
        assertEquals(BackgroundQualityTier.MID, mid.tier)
        assertEquals(BackgroundQualityTier.LOW, lowRam.tier)
        assertEquals(BackgroundQualityTier.LOW, powerSave.tier)

        // All tiers strictly capped within ~8–12 FPS (83ms..130ms interval)
        listOf(high, mid, lowRam).forEach { profile ->
            assertTrue(
                "Frame interval must stay within 8–12 FPS target (${profile.targetFrameIntervalMs}ms)",
                profile.targetFrameIntervalMs in 83L..130L
            )
        }
        assertTrue("Low-RAM devices automatically prefer static cached mode", lowRam.preferStaticMode)
        assertTrue("Power-save devices automatically prefer static cached mode", powerSave.preferStaticMode)
        assertTrue(lowRam.maxBranches < mid.maxBranches && mid.maxBranches < high.maxBranches)
    }

    @Test
    fun uniqueSeeds_generateDistinctOrganicNeuralTopologiesAcrossScreenSizes() {
        val screens = listOf(720f to 1560f, 1080f to 2400f, 1600f to 2560f)
        screens.forEach { (w, h) ->
            val netA = generateOrganicNeuralNetwork(seed = 1111L, width = w, height = h, densityScale = 1f)
            val netB = generateOrganicNeuralNetwork(seed = 8888L, width = w, height = h, densityScale = 1f)
            assertNotEquals(
                "Different launch seeds must generate distinct nerve layouts on ${w}x${h}",
                netA.branches.map { it.points.last() },
                netB.branches.map { it.points.last() }
            )
        }
    }
}
