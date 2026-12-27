package com.example.blocker

import com.example.data.AppBlockRule
import com.example.data.BlockEventLog
import com.example.data.DeepLockLocalState
import com.example.data.FocusSession
import com.example.device.UsageStatsEngine
import com.example.device.local.LocalBlockAuditEntity
import com.example.device.local.LocalBlockingSessionEntity
import java.util.Calendar

data class RestrictedAppStat(
    val packageName: String,
    val appLabel: String,
    val blockCount: Int,
    val overrideCount: Int
)

data class ActiveBlockingSessionInfo(
    val id: String,
    val kind: String, // DEEP_LOCK, STUDY_SHIELD, TEMP_BLOCK, SCHEDULE
    val title: String,
    val detail: String,
    val remainingMillis: Long = 0L,
    val strictMode: Boolean = false
)

data class BlockingAnalyticsSummary(
    val totalBlockingMinutes: Long = 0L,
    val todayBlockingMinutes: Long = 0L,
    val activeBlockedAppsCount: Int = 0,
    val totalBlockInterceptions: Int = 0,
    val todayBlockInterceptions: Int = 0,
    val overrideAttemptsCount: Int = 0,
    val overridesCompletedCount: Int = 0,
    val successfulFocusSessionsCount: Int = 0,
    val mostRestrictedApps: List<RestrictedAppStat> = emptyList(),
    val activeSessions: List<ActiveBlockingSessionInfo> = emptyList()
)

object BlockerPolicyEvaluator {

    const val STRICT_MIN_COOLDOWN_SECONDS = 45

    fun evaluate(
        packageName: String,
        todayUsedMillis: Long,
        nowMillis: Long,
        dayOfWeek: Int,
        minuteOfDay: Int,
        deepLock: DeepLockLocalState,
        rules: List<AppBlockRule>,
        focusSessionActive: Boolean,
        focusTaskTitle: String,
        globalStrictMode: Boolean,
        hasActiveOverride: Boolean,
        secondOfMinute: Int = 0,
        focusRemainingMillis: Long = 0L
    ): BlockDecision {
        // Safety guarantee: emergency calling, dialer, accessibility tools, and essential system apps are NEVER blocked.
        if (packageName.isBlank() || UsageStatsEngine.isEssentialSystemPackage(packageName)) {
            return BlockDecision(shouldBlock = false)
        }
        if (hasActiveOverride) {
            return BlockDecision(shouldBlock = false)
        }

        val matchingRule = rules.firstOrNull { it.packageName == packageName }
        val appLabel = matchingRule?.appLabel?.ifBlank { packageName } ?: packageName

        // 1. Deep Lock highest priority
        if (deepLock.active && deepLock.endsAtMillis > nowMillis && packageName in deepLock.lockedPackages) {
            val isStrict = deepLock.strictMode || globalStrictMode
            val cooldown = effectiveCooldown(deepLock.cooldownSeconds, isStrict)
            return BlockDecision(
                shouldBlock = true,
                sessionName = if (isStrict) "Strict Deep Lock" else "Deep Lock",
                reasonTitle = "DEEP LOCK ACTIVE",
                reasonDetail = if (isStrict) {
                    "Strict Deep Lock is active. Essential & emergency services remain accessible."
                } else {
                    "Protected by Deep Lock countdown. Essential & emergency apps remain accessible."
                },
                strictMode = isStrict,
                cooldownSeconds = cooldown,
                remainingLockMillis = (deepLock.endsAtMillis - nowMillis).coerceAtLeast(0L),
                appLabel = appLabel
            )
        }

        if (matchingRule == null) return BlockDecision(shouldBlock = false)

        val isStrict = matchingRule.strictMode || globalStrictMode
        val cooldown = effectiveCooldown(matchingRule.cooldownSeconds.toInt(), isStrict)

        // 2. Active Study / Focus Session Shield
        if (focusSessionActive && matchingRule.studySessionBlock) {
            val sessionLabel = focusTaskTitle.ifBlank { "Focus Study Session" }
            return BlockDecision(
                shouldBlock = true,
                sessionName = "Focus Shield • $sessionLabel",
                reasonTitle = "FOCUS SESSION SHIELD",
                reasonDetail = "Blocked during \"$sessionLabel\" to protect deep study flow.",
                strictMode = isStrict,
                cooldownSeconds = cooldown,
                remainingLockMillis = focusRemainingMillis.coerceAtLeast(0L),
                appLabel = appLabel
            )
        }

        // 3. Permanent block toggle
        if (matchingRule.blocked) {
            return BlockDecision(
                shouldBlock = true,
                sessionName = if (isStrict) "Strict Block" else "Normal Block",
                reasonTitle = "APPLICATION RESTRICTED",
                reasonDetail = if (isStrict) {
                    "Restricted under Strict Mode in your REGENERATION App Blocker."
                } else {
                    "Restricted in your REGENERATION App Blocker rules."
                },
                strictMode = isStrict,
                cooldownSeconds = cooldown,
                appLabel = appLabel
            )
        }

        // 4. Temporary block window (custom duration)
        if (matchingRule.tempBlockUntilMillis > nowMillis) {
            return BlockDecision(
                shouldBlock = true,
                sessionName = if (isStrict) "Strict Temporary Block" else "Temporary Block",
                reasonTitle = "TEMPORARY BLOCK ACTIVE",
                reasonDetail = "Restricted until your custom temporary block timer expires.",
                strictMode = isStrict,
                cooldownSeconds = cooldown,
                remainingLockMillis = (matchingRule.tempBlockUntilMillis - nowMillis).coerceAtLeast(0L),
                appLabel = appLabel
            )
        }

        // 5. Recurring Schedule Window
        if (matchingRule.scheduleEnabled && isWithinScheduleWindow(matchingRule, dayOfWeek, minuteOfDay)) {
            val windowLabel = formatScheduleWindow(matchingRule)
            val remainingScheduleMs = computeRemainingScheduleMillis(
                rule = matchingRule,
                minuteOfDay = minuteOfDay,
                secondOfMinute = secondOfMinute
            )
            return BlockDecision(
                shouldBlock = true,
                sessionName = "Scheduled Block ($windowLabel)",
                reasonTitle = "SCHEDULED RESTRICTION",
                reasonDetail = "Blocked by your recurring discipline schedule ($windowLabel).",
                strictMode = isStrict,
                cooldownSeconds = cooldown,
                remainingLockMillis = remainingScheduleMs,
                appLabel = appLabel
            )
        }

        // 6. Daily Usage Limit Exceeded
        if (matchingRule.dailyLimitMinutes > 0L) {
            val usedMinutes = todayUsedMillis / 60_000L
            if (usedMinutes >= matchingRule.dailyLimitMinutes) {
                return BlockDecision(
                    shouldBlock = true,
                    sessionName = "Daily Limit (${matchingRule.dailyLimitMinutes}m)",
                    reasonTitle = "DAILY LIMIT REACHED",
                    reasonDetail = "Daily limit of ${matchingRule.dailyLimitMinutes}m reached (${usedMinutes}m used today).",
                    strictMode = isStrict,
                    cooldownSeconds = cooldown,
                    appLabel = appLabel
                )
            }
        }

        return BlockDecision(shouldBlock = false)
    }

    fun isWithinScheduleWindow(
        rule: AppBlockRule,
        dayOfWeek: Int,
        minuteOfDay: Int
    ): Boolean {
        val allowedDays = rule.scheduleDaysCsv
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()

        val start = rule.scheduleStartMinute.toInt().coerceIn(0, 1439)
        val end = rule.scheduleEndMinute.toInt().coerceIn(0, 1439)
        val safeMinute = minuteOfDay.coerceIn(0, 1439)

        return when {
            start == end -> {
                // Full-day window on allowed days
                allowedDays.isEmpty() || dayOfWeek in allowedDays
            }
            start < end -> {
                if (allowedDays.isNotEmpty() && dayOfWeek !in allowedDays) return false
                // Start-inclusive, end-exclusive so a 14:00–15:00 schedule ends right at 15:00
                safeMinute in start until end
            }
            else -> {
                // Overnight recurring window (e.g., 22:00 to 06:00)
                if (safeMinute >= start) {
                    allowedDays.isEmpty() || dayOfWeek in allowedDays
                } else if (safeMinute < end) {
                    val previousDay = if (dayOfWeek == Calendar.SUNDAY) Calendar.SATURDAY else dayOfWeek - 1
                    allowedDays.isEmpty() || previousDay in allowedDays
                } else {
                    false
                }
            }
        }
    }

    fun computeRemainingScheduleMillis(
        rule: AppBlockRule,
        minuteOfDay: Int,
        secondOfMinute: Int = 0
    ): Long {
        val start = rule.scheduleStartMinute.toInt().coerceIn(0, 1439)
        val end = rule.scheduleEndMinute.toInt().coerceIn(0, 1439)
        val safeMinute = minuteOfDay.coerceIn(0, 1439)
        val safeSec = secondOfMinute.coerceIn(0, 59)

        val remainingMinutes = when {
            start == end -> 1440 - safeMinute
            start < end -> (end - safeMinute).coerceAtLeast(0)
            else -> {
                if (safeMinute >= start) {
                    (1440 - safeMinute) + end
                } else {
                    (end - safeMinute).coerceAtLeast(0)
                }
            }
        }
        return (remainingMinutes * 60_000L - safeSec * 1_000L).coerceAtLeast(0L)
    }

    fun effectiveCooldown(configuredSeconds: Int, strictMode: Boolean): Int {
        val safe = configuredSeconds.coerceIn(5, 300)
        return if (strictMode) maxOf(safe, STRICT_MIN_COOLDOWN_SECONDS) else safe
    }

    fun formatScheduleWindow(rule: AppBlockRule): String {
        val sh = (rule.scheduleStartMinute / 60L).toInt().coerceIn(0, 23)
        val sm = (rule.scheduleStartMinute % 60L).toInt().coerceIn(0, 59)
        val eh = (rule.scheduleEndMinute / 60L).toInt().coerceIn(0, 23)
        val em = (rule.scheduleEndMinute % 60L).toInt().coerceIn(0, 59)
        return String.format(java.util.Locale.US, "%02d:%02d–%02d:%02d", sh, sm, eh, em)
    }

    /**
     * Evaluates an ordered list of visible application windows (e.g. active window + split-screen/floating
     * sibling windows) and returns the first package that triggers a blocking decision.
     */
    fun evaluateWindowCandidates(
        candidatePackages: List<String>,
        todayUsageMillisByPkg: Map<String, Long>,
        nowMillis: Long,
        dayOfWeek: Int,
        minuteOfDay: Int,
        secondOfMinute: Int,
        deepLock: DeepLockLocalState,
        rules: List<AppBlockRule>,
        focusSessionActive: Boolean,
        focusTaskTitle: String,
        focusRemainingMillis: Long,
        globalStrictMode: Boolean,
        hasActiveOverride: (String) -> Boolean
    ): Pair<String, BlockDecision>? {
        for (pkg in candidatePackages) {
            val decision = evaluate(
                packageName = pkg,
                todayUsedMillis = todayUsageMillisByPkg[pkg] ?: 0L,
                nowMillis = nowMillis,
                dayOfWeek = dayOfWeek,
                minuteOfDay = minuteOfDay,
                secondOfMinute = secondOfMinute,
                deepLock = deepLock,
                rules = rules,
                focusSessionActive = focusSessionActive,
                focusTaskTitle = focusTaskTitle,
                globalStrictMode = globalStrictMode,
                hasActiveOverride = hasActiveOverride(pkg),
                focusRemainingMillis = focusRemainingMillis
            )
            if (decision.shouldBlock) {
                return pkg to decision
            }
        }
        return null
    }

    /**
     * Computes when an currently-allowed foreground app will next hit a blocking boundary
     * (5-minute emergency override expiration, recurring schedule start, or daily usage limit),
     * so enforcement can run cleanly with a single delayed check instead of continuous polling.
     */
    fun computeNextBoundaryDelayMs(
        packageName: String,
        todayUsedMillis: Long,
        nowMillis: Long,
        dayOfWeek: Int,
        minuteOfDay: Int,
        secondOfMinute: Int,
        overrideUntilMillis: Long,
        rules: List<AppBlockRule>
    ): Long? {
        if (packageName.isBlank() || UsageStatsEngine.isEssentialSystemPackage(packageName)) return null
        val candidates = ArrayList<Long>(3)

        if (overrideUntilMillis > nowMillis) {
            candidates += (overrideUntilMillis - nowMillis) + 250L
        }

        val matchingRule = rules.firstOrNull { it.packageName == packageName }
        if (matchingRule != null) {
            if (matchingRule.dailyLimitMinutes > 0L) {
                val limitMs = matchingRule.dailyLimitMinutes * 60_000L
                val remainingLimitMs = (limitMs - todayUsedMillis).coerceAtLeast(1_000L)
                // Cap in-app usage recheck at 30s intervals only while actively inside a limit-tracked app
                candidates += minOf(remainingLimitMs + 250L, 30_000L)
            }
            if (matchingRule.scheduleEnabled &&
                !isWithinScheduleWindow(matchingRule, dayOfWeek, minuteOfDay)
            ) {
                val allowedDays = matchingRule.scheduleDaysCsv
                    .split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .toSet()
                val startMin = matchingRule.scheduleStartMinute.toInt().coerceIn(0, 1439)
                val safeMinute = minuteOfDay.coerceIn(0, 1439)
                val safeSec = secondOfMinute.coerceIn(0, 59)
                if (startMin > safeMinute && (allowedDays.isEmpty() || dayOfWeek in allowedDays)) {
                    val deltaMs = ((startMin - safeMinute) * 60_000L - safeSec * 1_000L).coerceAtLeast(1_000L)
                    candidates += deltaMs + 250L
                }
            }
        }

        return candidates.minOrNull()?.coerceIn(1_000L, 6 * 3_600_000L)
    }
}

object BlockingAnalyticsCalculator {

    fun calculate(
        rules: List<AppBlockRule>,
        deepLock: DeepLockLocalState,
        focusSessionActive: Boolean,
        focusTaskTitle: String,
        focusRemainingSeconds: Int,
        focusElapsedSeconds: Int,
        focusBlockAppsEnabled: Boolean,
        globalStrictMode: Boolean,
        localSessions: List<LocalBlockingSessionEntity>,
        localAuditEvents: List<LocalBlockAuditEntity>,
        cloudEvents: List<BlockEventLog>,
        focusSessions: List<FocusSession>,
        todayIso: String,
        todayStartMs: Long,
        nowMillis: Long,
        dayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK),
        minuteOfDay: Int = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) },
        localOverrideAttemptsFloor: Int = 0
    ): BlockingAnalyticsSummary {
        // 1. Active restricted packages set
        val activeRestrictedPkgs = LinkedHashSet<String>()
        if (deepLock.active && deepLock.endsAtMillis > nowMillis) {
            activeRestrictedPkgs.addAll(deepLock.lockedPackages)
        }
        val activeScheduleApps = mutableListOf<AppBlockRule>()
        val activeTempApps = mutableListOf<AppBlockRule>()
        val studyBlockApps = mutableListOf<AppBlockRule>()

        for (r in rules) {
            if (r.blocked) activeRestrictedPkgs.add(r.packageName)
            if (r.tempBlockUntilMillis > nowMillis) {
                activeRestrictedPkgs.add(r.packageName)
                activeTempApps += r
            }
            if (r.scheduleEnabled && BlockerPolicyEvaluator.isWithinScheduleWindow(r, dayOfWeek, minuteOfDay)) {
                activeRestrictedPkgs.add(r.packageName)
                activeScheduleApps += r
            }
            if (r.studySessionBlock) {
                studyBlockApps += r
                if (focusSessionActive && focusBlockAppsEnabled) {
                    activeRestrictedPkgs.add(r.packageName)
                }
            }
            if (r.dailyLimitMinutes > 0L) {
                activeRestrictedPkgs.add(r.packageName)
            }
        }

        // 2. Active blocking sessions list for dashboard
        val activeSessions = mutableListOf<ActiveBlockingSessionInfo>()
        if (deepLock.active && deepLock.endsAtMillis > nowMillis) {
            activeSessions += ActiveBlockingSessionInfo(
                id = "active_deeplock",
                kind = "DEEP_LOCK",
                title = if (deepLock.strictMode || globalStrictMode) "Strict Deep Lock" else "Deep Lock",
                detail = "${deepLock.lockedPackages.size} apps locked • ${deepLock.interruptions} blocked",
                remainingMillis = (deepLock.endsAtMillis - nowMillis).coerceAtLeast(0L),
                strictMode = deepLock.strictMode || globalStrictMode
            )
        }
        if (focusSessionActive && focusBlockAppsEnabled) {
            activeSessions += ActiveBlockingSessionInfo(
                id = "active_study_shield",
                kind = "STUDY_SHIELD",
                title = "NEET Study Shield",
                detail = "${focusTaskTitle.ifBlank { "Focus Session" }} • ${studyBlockApps.size} study-blocked apps",
                remainingMillis = focusRemainingSeconds * 1000L,
                strictMode = globalStrictMode
            )
        }
        if (activeTempApps.isNotEmpty()) {
            val maxRemaining = activeTempApps.maxOf { (it.tempBlockUntilMillis - nowMillis).coerceAtLeast(0L) }
            activeSessions += ActiveBlockingSessionInfo(
                id = "active_temp_blocks",
                kind = "TEMP_BLOCK",
                title = "Temporary Blocks (${activeTempApps.size})",
                detail = activeTempApps.take(3).joinToString { it.appLabel },
                remainingMillis = maxRemaining,
                strictMode = globalStrictMode || activeTempApps.any { it.strictMode }
            )
        }
        if (activeScheduleApps.isNotEmpty()) {
            val maxSchedRem = activeScheduleApps.maxOf {
                BlockerPolicyEvaluator.computeRemainingScheduleMillis(it, minuteOfDay)
            }
            activeSessions += ActiveBlockingSessionInfo(
                id = "active_schedules",
                kind = "SCHEDULE",
                title = "Active Schedules (${activeScheduleApps.size})",
                detail = activeScheduleApps.take(3).joinToString { "${it.appLabel} (${BlockerPolicyEvaluator.formatScheduleWindow(it)})" },
                remainingMillis = maxSchedRem,
                strictMode = globalStrictMode || activeScheduleApps.any { it.strictMode }
            )
        }

        // 3. Total blocking time (merge local recorded sessions + cloud completed Deep Lock / Focus sessions without double-counting)
        val localTotalMin = localSessions.sumOf { it.durationMinutes.coerceAtLeast(0L) }
        val localTodayMin = localSessions.filter { it.dateIso == todayIso }.sumOf { it.durationMinutes.coerceAtLeast(0L) }

        val cloudDeepLockMin = cloudEvents
            .filter { it.eventType == "DEEP_LOCK_COMPLETED" }
            .sumOf { it.durationMinutes.coerceAtLeast(0L) }
        val cloudCompletedFocusMin = focusSessions
            .filter { it.isCompletedForAnalytics() }
            .sumOf { it.effectiveActiveMinutes().coerceAtLeast(0L) }
        val cloudTodayFocusMin = focusSessions
            .filter { it.isCompletedForAnalytics() && it.dateIso == todayIso }
            .sumOf { it.effectiveActiveMinutes().coerceAtLeast(0L) }
        val cloudTodayDeepLockMin = cloudEvents
            .filter { it.eventType == "DEEP_LOCK_COMPLETED" && ((it.createdAt?.seconds ?: 0L) * 1000L) >= todayStartMs }
            .sumOf { it.durationMinutes.coerceAtLeast(0L) }

        val activeDeepLockElapsedMin = if (deepLock.active && deepLock.endsAtMillis > nowMillis) {
            val remainingMin = ((deepLock.endsAtMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
            (deepLock.totalDurationMinutes.toLong() - remainingMin).coerceAtLeast(0L)
        } else 0L
        val activeFocusElapsedMin = if (focusSessionActive && focusBlockAppsEnabled) {
            (focusElapsedSeconds / 60L).coerceAtLeast(0L)
        } else 0L

        val totalBlockingMinutes = maxOf(localTotalMin, cloudDeepLockMin + cloudCompletedFocusMin) +
            activeDeepLockElapsedMin + activeFocusElapsedMin
        val todayBlockingMinutes = maxOf(localTodayMin, cloudTodayFocusMin + cloudTodayDeepLockMin) +
            activeDeepLockElapsedMin + activeFocusElapsedMin

        // 4. Interceptions & Override Attempts (merge local Room audit + Firestore logs cleanly)
        val localBlocks = localAuditEvents.filter { it.eventType == "BLOCK_TRIGGERED" }
        val cloudBlocks = cloudEvents.filter { it.eventType == "BLOCK_TRIGGERED" }
        val totalInterceptions = maxOf(localBlocks.size, cloudBlocks.size)

        val localTodayBlocks = localBlocks.count { it.timestampMs >= todayStartMs || it.dateIso == todayIso }
        val cloudTodayBlocks = cloudBlocks.count { ((it.createdAt?.seconds ?: 0L) * 1000L) >= todayStartMs }
        val todayInterceptions = maxOf(localTodayBlocks, cloudTodayBlocks)

        val localOverridesUsed = localAuditEvents.count { it.eventType == "OVERRIDE_USED" }
        val cloudOverridesUsed = cloudEvents.count { it.eventType == "OVERRIDE_USED" }
        val overridesCompleted = maxOf(localOverridesUsed, cloudOverridesUsed)

        val localOverrideAttempts = localAuditEvents.count { it.eventType == "OVERRIDE_ATTEMPT" }
        val overrideAttempts = maxOf(localOverrideAttempts, localOverrideAttemptsFloor, overridesCompleted)

        val successfulFocusSessions = focusSessions.count { it.isCompletedForAnalytics() }

        // 5. Most frequently restricted applications
        val countsByPkg = LinkedHashMap<String, MutableRestrictedCounter>()
        val sourceBlockEvents = if (localBlocks.size >= cloudBlocks.size) {
            localBlocks.map { Triple(it.packageName, it.appLabel, it.eventType) }
        } else {
            cloudBlocks.map { Triple(it.packageName, it.appLabel, it.eventType) }
        }
        for ((pkg, label, _) in sourceBlockEvents) {
            if (pkg.isBlank() || pkg.contains(",")) continue
            val entry = countsByPkg.getOrPut(pkg) {
                MutableRestrictedCounter(pkg, label.ifBlank { pkg })
            }
            entry.blockCount++
        }
        val sourceOverrideEvents = if (localOverridesUsed >= cloudOverridesUsed) {
            localAuditEvents.filter { it.eventType == "OVERRIDE_USED" }.map { it.packageName to it.appLabel }
        } else {
            cloudEvents.filter { it.eventType == "OVERRIDE_USED" }.map { it.packageName to it.appLabel }
        }
        for ((pkg, label) in sourceOverrideEvents) {
            if (pkg.isBlank() || pkg.contains(",")) continue
            val entry = countsByPkg.getOrPut(pkg) {
                MutableRestrictedCounter(pkg, label.ifBlank { pkg })
            }
            entry.overrideCount++
        }

        val mostRestricted = countsByPkg.values
            .sortedWith(compareByDescending<MutableRestrictedCounter> { it.blockCount }.thenByDescending { it.overrideCount })
            .take(6)
            .map { RestrictedAppStat(it.packageName, it.appLabel, it.blockCount, it.overrideCount) }

        return BlockingAnalyticsSummary(
            totalBlockingMinutes = totalBlockingMinutes,
            todayBlockingMinutes = todayBlockingMinutes,
            activeBlockedAppsCount = activeRestrictedPkgs.size,
            totalBlockInterceptions = totalInterceptions,
            todayBlockInterceptions = todayInterceptions,
            overrideAttemptsCount = overrideAttempts,
            overridesCompletedCount = overridesCompleted,
            successfulFocusSessionsCount = successfulFocusSessions,
            mostRestrictedApps = mostRestricted,
            activeSessions = activeSessions
        )
    }

    private class MutableRestrictedCounter(
        val packageName: String,
        val appLabel: String,
        var blockCount: Int = 0,
        var overrideCount: Int = 0
    )
}
