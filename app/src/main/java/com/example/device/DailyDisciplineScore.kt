package com.example.device

import kotlin.math.roundToInt

enum class DisciplineScoreProvenance(val badgeLabel: String) {
    FULL_REAL_TELEMETRY("FULL REAL TELEMETRY"),
    PARTIAL_NO_NOTIFICATION_ACCESS("PARTIAL — NO NOTIF ACCESS"),
    UNAVAILABLE_USAGE_ACCESS("USAGE ACCESS REQUIRED")
}

data class DailyDisciplineScoreResult(
    val score: Int?,
    val isAvailable: Boolean,
    val provenance: DisciplineScoreProvenance,
    val screenTimePoints: Int,
    val screenTimeMax: Int = 35,
    val focusPoints: Int,
    val focusMax: Int = 30,
    val activityPoints: Int,
    val activityMax: Int = 20,
    val overridePoints: Int,
    val overrideMax: Int = 15,
    val gradeLabel: String,
    val summaryNote: String
)

/**
 * Balanced Daily Discipline Score (0–100):
 * - 35% Real Screen Time vs. Daily Screen Limit
 * - 30% Completed Focus Minutes vs. Daily Focus Target
 * - 20% Phone Unlocks/Pickups & Notification Load
 * - 15% Zero Emergency Overrides / Deep Lock Discipline
 *
 * Strictly enforces data honesty: if Android Usage Access is not granted,
 * returns score = null and UNAVAILABLE_USAGE_ACCESS rather than fabricating metrics.
 */
object DailyDisciplineScoreCalculator {

    fun calculate(
        hasUsageAccess: Boolean,
        hasNotificationAccess: Boolean,
        todayScreenTimeMs: Long,
        dailyScreenLimitMinutes: Long,
        todayFocusMinutes: Long,
        dailyFocusTargetMinutes: Long,
        todayUnlockCount: Int,
        todayPickupCount: Int,
        todayNotificationCount: Int,
        todayOverridesCount: Int
    ): DailyDisciplineScoreResult {
        if (!hasUsageAccess) {
            return DailyDisciplineScoreResult(
                score = null,
                isAvailable = false,
                provenance = DisciplineScoreProvenance.UNAVAILABLE_USAGE_ACCESS,
                screenTimePoints = 0,
                focusPoints = 0,
                activityPoints = 0,
                overridePoints = 0,
                gradeLabel = "Sync Needed",
                summaryNote = "Grant Android Usage Access to compute a real Daily Discipline Score. No estimated scores are generated."
            )
        }

        // 1. Screen Time adherence (35 pts)
        val safeLimitMin = dailyScreenLimitMinutes.coerceAtLeast(15L).toDouble()
        val screenMin = (todayScreenTimeMs.coerceAtLeast(0L) / 60_000.0)
        val screenRatio = screenMin / safeLimitMin
        val screenPts = when {
            screenRatio <= 1.0 -> 35
            screenRatio >= 2.0 -> 0
            else -> ((2.0 - screenRatio) * 35.0).roundToInt().coerceIn(0, 35)
        }

        // 2. Focus Goal completion (30 pts)
        val safeFocusTarget = dailyFocusTargetMinutes.coerceAtLeast(15L).toDouble()
        val focusRatio = (todayFocusMinutes.coerceAtLeast(0L) / safeFocusTarget).coerceIn(0.0, 1.0)
        val focusPts = (focusRatio * 30.0).roundToInt().coerceIn(0, 30)

        // 3. Phone Activity & Notification Load (20 pts)
        val effectivePickups = maxOf(todayUnlockCount, todayPickupCount).coerceAtLeast(0)
        val pickupRatioScore = when {
            effectivePickups <= 25 -> 1.0
            effectivePickups >= 100 -> 0.0
            else -> (100.0 - effectivePickups) / 75.0
        }

        val activityPts = if (hasNotificationAccess) {
            val pickupPts = (pickupRatioScore * 12.0).roundToInt().coerceIn(0, 12)
            val safeNotifs = todayNotificationCount.coerceAtLeast(0)
            val notifRatioScore = when {
                safeNotifs <= 40 -> 1.0
                safeNotifs >= 180 -> 0.0
                else -> (180.0 - safeNotifs) / 140.0
            }
            val notifPts = (notifRatioScore * 8.0).roundToInt().coerceIn(0, 8)
            (pickupPts + notifPts).coerceIn(0, 20)
        } else {
            // Evaluate the 20-pt bucket strictly on real unlocks/pickups without fabricating notification counts
            (pickupRatioScore * 20.0).roundToInt().coerceIn(0, 20)
        }

        // 4. Override & Deep Lock Discipline (15 pts)
        val overridePenalty = (todayOverridesCount.coerceAtLeast(0) * 5).coerceAtMost(15)
        val overridePts = (15 - overridePenalty).coerceIn(0, 15)

        val total = (screenPts + focusPts + activityPts + overridePts).coerceIn(0, 100)
        val provenance = if (hasNotificationAccess) {
            DisciplineScoreProvenance.FULL_REAL_TELEMETRY
        } else {
            DisciplineScoreProvenance.PARTIAL_NO_NOTIFICATION_ACCESS
        }

        val grade = when {
            total >= 85 -> "Elite Discipline"
            total >= 70 -> "Strong Control"
            total >= 50 -> "Moderate Drift"
            else -> "High Distraction"
        }

        val note = buildString {
            append("Screen $screenPts/35 • Focus $focusPts/30 • Activity $activityPts/20 • Restraint $overridePts/15")
            if (!hasNotificationAccess) {
                append(" (enable Notification Access for notification load)")
            }
        }

        return DailyDisciplineScoreResult(
            score = total,
            isAvailable = true,
            provenance = provenance,
            screenTimePoints = screenPts,
            focusPoints = focusPts,
            activityPoints = activityPts,
            overridePoints = overridePts,
            gradeLabel = grade,
            summaryNote = note
        )
    }
}
