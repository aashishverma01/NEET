package com.example

import com.example.blocker.BlockerPolicyEvaluator
import com.example.blocker.BlockingAnalyticsCalculator
import com.example.data.AppBlockRule
import com.example.data.DeepLockLocalState
import com.example.data.FocusSession
import com.example.device.local.LocalBlockAuditEntity
import com.example.device.local.LocalBlockingSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AppBlockerEngineTest {

    @Test
    fun emergencyAndAccessibilityAppsAreNeverBlockedEvenUnderStrictDeepLock() {
        val now = 1_700_000_000_000L
        val criticalPackages = listOf(
            "com.google.android.dialer",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.google.android.apps.safetyhub",
            "com.google.android.marvin.talkback",
            "com.android.settings",
            "com.google.android.deskclock",
            "com.google.android.apps.messaging"
        )
        val deepLock = DeepLockLocalState(
            active = true,
            endsAtMillis = now + 3_600_000L,
            totalDurationMinutes = 60,
            strictMode = true,
            cooldownSeconds = 60,
            lockedPackages = criticalPackages.toSet()
        )
        val rules = criticalPackages.map { pkg ->
            AppBlockRule(packageName = pkg, appLabel = pkg, blocked = true, strictMode = true)
        }

        for (pkg in criticalPackages) {
            val decision = BlockerPolicyEvaluator.evaluate(
                packageName = pkg,
                todayUsedMillis = 10_000_000L,
                nowMillis = now,
                dayOfWeek = Calendar.MONDAY,
                minuteOfDay = 600,
                deepLock = deepLock,
                rules = rules,
                focusSessionActive = true,
                focusTaskTitle = "NEET Physics",
                globalStrictMode = true,
                hasActiveOverride = false
            )
            assertFalse("Safety-critical package $pkg must NEVER be blocked", decision.shouldBlock)
        }
    }

    @Test
    fun deepLockTakesPriorityAndEnforcesStrictMinimumCooldown() {
        val now = 1_700_000_000_000L
        val pkg = "com.instagram.android"
        val deepLock = DeepLockLocalState(
            active = true,
            endsAtMillis = now + 120 * 60_000L,
            totalDurationMinutes = 120,
            strictMode = true,
            cooldownSeconds = 20, // Below strict minimum 45s
            lockedPackages = setOf(pkg)
        )
        val rule = AppBlockRule(
            packageName = pkg,
            appLabel = "Instagram",
            blocked = true,
            studySessionBlock = true,
            cooldownSeconds = 15L
        )

        val decision = BlockerPolicyEvaluator.evaluate(
            packageName = pkg,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.TUESDAY,
            minuteOfDay = 720,
            deepLock = deepLock,
            rules = listOf(rule),
            focusSessionActive = true,
            focusTaskTitle = "NEET Organic Chemistry",
            globalStrictMode = false,
            hasActiveOverride = false
        )

        assertTrue(decision.shouldBlock)
        assertEquals("DEEP LOCK ACTIVE", decision.reasonTitle)
        assertTrue(decision.strictMode)
        assertEquals(BlockerPolicyEvaluator.STRICT_MIN_COOLDOWN_SECONDS, decision.cooldownSeconds)
        assertEquals(120 * 60_000L, decision.remainingLockMillis)
    }

    @Test
    fun studySessionShieldBlocksSelectedAppsAndRestoresWhenInactive() {
        val now = 1_700_000_000_000L
        val pkg = "com.google.android.youtube"
        val rule = AppBlockRule(
            packageName = pkg,
            appLabel = "YouTube",
            blocked = false,
            studySessionBlock = true,
            cooldownSeconds = 30L
        )

        val duringStudy = BlockerPolicyEvaluator.evaluate(
            packageName = pkg,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.WEDNESDAY,
            minuteOfDay = 840,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(rule),
            focusSessionActive = true,
            focusTaskTitle = "Class 12: Molecular Basis of Inheritance",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertTrue(duringStudy.shouldBlock)
        assertEquals("FOCUS SESSION SHIELD", duringStudy.reasonTitle)

        val afterStudy = BlockerPolicyEvaluator.evaluate(
            packageName = pkg,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.WEDNESDAY,
            minuteOfDay = 890,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(rule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertFalse("Normal access must restore after study session ends", afterStudy.shouldBlock)
    }

    @Test
    fun recurringOvernightScheduleAndDailyLimitAndCustomTempBlockEvaluateAccurately() {
        val now = 1_700_000_000_000L
        val overnightRule = AppBlockRule(
            packageName = "com.reddit.frontpage",
            appLabel = "Reddit",
            scheduleEnabled = true,
            scheduleStartMinute = 22 * 60L, // 22:00
            scheduleEndMinute = 6 * 60L,    // 06:00
            scheduleDaysCsv = "2,3,4,5,6"   // Mon-Fri
        )

        // Monday 23:15 -> inside overnight schedule
        val lateNight = BlockerPolicyEvaluator.evaluate(
            packageName = overnightRule.packageName,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.MONDAY,
            minuteOfDay = 23 * 60 + 15,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(overnightRule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = true,
            hasActiveOverride = false
        )
        assertTrue(lateNight.shouldBlock)
        assertEquals("SCHEDULED RESTRICTION", lateNight.reasonTitle)
        assertTrue("Global Strict Mode should elevate scheduled rule to strict", lateNight.strictMode)

        // Sunday 23:15 -> excluded day
        val sundayNight = BlockerPolicyEvaluator.evaluate(
            packageName = overnightRule.packageName,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.SUNDAY,
            minuteOfDay = 23 * 60 + 15,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(overnightRule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertFalse(sundayNight.shouldBlock)

        // Daily usage limit check
        val limitedRule = AppBlockRule(
            packageName = "com.snapchat.android",
            appLabel = "Snapchat",
            dailyLimitMinutes = 30L
        )
        val underLimit = BlockerPolicyEvaluator.evaluate(
            packageName = limitedRule.packageName,
            todayUsedMillis = 25 * 60_000L,
            nowMillis = now,
            dayOfWeek = Calendar.THURSDAY,
            minuteOfDay = 600,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(limitedRule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertFalse(underLimit.shouldBlock)

        val overLimit = BlockerPolicyEvaluator.evaluate(
            packageName = limitedRule.packageName,
            todayUsedMillis = 31 * 60_000L,
            nowMillis = now,
            dayOfWeek = Calendar.THURSDAY,
            minuteOfDay = 600,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(limitedRule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertTrue(overLimit.shouldBlock)
        assertEquals("DAILY LIMIT REACHED", overLimit.reasonTitle)
    }

    @Test
    fun blockingAnalyticsAggregatesTotalTimeMostRestrictedAppsAndOverrideAttempts() {
        val now = 1_700_000_000_000L
        val todayIso = "2026-12-09"
        val todayStartMs = now - 3_600_000L

        val rules = listOf(
            AppBlockRule(packageName = "com.instagram.android", appLabel = "Instagram", blocked = true, studySessionBlock = true),
            AppBlockRule(packageName = "com.google.android.youtube", appLabel = "YouTube", tempBlockUntilMillis = now + 1_800_000L, studySessionBlock = true)
        )
        val localSessions = listOf(
            LocalBlockingSessionEntity(
                id = "s1",
                sessionType = "DEEP_LOCK",
                label = "Deep Lock",
                dateIso = todayIso,
                startedAtMs = now - 7_200_000L,
                endedAtMs = now - 3_600_000L,
                durationMinutes = 120L,
                targetAppsCount = 2,
                strictMode = true,
                interruptionsBlocked = 3,
                completedCleanly = true
            ),
            LocalBlockingSessionEntity(
                id = "s2",
                sessionType = "STUDY_BLOCK",
                label = "NEET Physics",
                dateIso = todayIso,
                startedAtMs = now - 3_000_000L,
                endedAtMs = now,
                durationMinutes = 50L,
                targetAppsCount = 2,
                strictMode = false,
                interruptionsBlocked = 1,
                completedCleanly = true
            )
        )
        val localAudit = listOf(
            LocalBlockAuditEntity("a1", "BLOCK_TRIGGERED", "com.instagram.android", "Instagram", "DEEP LOCK", 0L, todayIso, now - 500_000L),
            LocalBlockAuditEntity("a2", "BLOCK_TRIGGERED", "com.instagram.android", "Instagram", "STUDY SHIELD", 0L, todayIso, now - 400_000L),
            LocalBlockAuditEntity("a3", "BLOCK_TRIGGERED", "com.google.android.youtube", "YouTube", "TEMP BLOCK", 0L, todayIso, now - 300_000L),
            LocalBlockAuditEntity("a4", "OVERRIDE_ATTEMPT", "com.instagram.android", "Instagram", "Attempt", 0L, todayIso, now - 200_000L),
            LocalBlockAuditEntity("a5", "OVERRIDE_ATTEMPT", "com.instagram.android", "Instagram", "Attempt 2", 0L, todayIso, now - 100_000L),
            LocalBlockAuditEntity("a6", "OVERRIDE_USED", "com.instagram.android", "Instagram", "Emergency", 5L, todayIso, now - 50_000L)
        )
        val focusSessions = listOf(
            FocusSession(id = "f1", status = "COMPLETED", actualMinutes = 50L, dateIso = todayIso),
            FocusSession(id = "f2", status = "COMPLETED", actualMinutes = 25L, dateIso = "2026-12-08"),
            FocusSession(id = "f3", status = "ABANDONED", actualMinutes = 5L, dateIso = todayIso)
        )

        val summary = BlockingAnalyticsCalculator.calculate(
            rules = rules,
            deepLock = DeepLockLocalState(active = false),
            focusSessionActive = true,
            focusTaskTitle = "NEET Biology Revision",
            focusRemainingSeconds = 1800,
            focusElapsedSeconds = 600, // +10 active mins
            focusBlockAppsEnabled = true,
            globalStrictMode = true,
            localSessions = localSessions,
            localAuditEvents = localAudit,
            cloudEvents = emptyList(),
            focusSessions = focusSessions,
            todayIso = todayIso,
            todayStartMs = todayStartMs,
            nowMillis = now
        )

        assertEquals(180L, summary.totalBlockingMinutes) // 120 + 50 + 10 active
        assertEquals(2, summary.activeBlockedAppsCount)
        assertEquals(3, summary.totalBlockInterceptions)
        assertEquals(2, summary.overrideAttemptsCount)
        assertEquals(1, summary.overridesCompletedCount)
        assertEquals(2, summary.successfulFocusSessionsCount)
        assertEquals("Instagram", summary.mostRestrictedApps.first().appLabel)
        assertEquals(2, summary.mostRestrictedApps.first().blockCount)
        assertEquals(1, summary.mostRestrictedApps.first().overrideCount)
        assertTrue(summary.activeSessions.any { it.kind == "STUDY_SHIELD" })
        assertTrue(summary.activeSessions.any { it.kind == "TEMP_BLOCK" })
    }

    @Test
    fun testA_normalBlockEvaluatesAndReportsActiveOnlyWhenServiceConnected() {
        val now = 1_700_000_000_000L
        val rule = AppBlockRule(
            packageName = "com.instagram.android",
            appLabel = "Instagram",
            blocked = true
        )

        val decision = BlockerPolicyEvaluator.evaluate(
            packageName = rule.packageName,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.MONDAY,
            minuteOfDay = 600,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(rule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertTrue(decision.shouldBlock)
        assertEquals("Normal Block", decision.sessionName)
        assertEquals("APPLICATION RESTRICTED", decision.reasonTitle)

        val diag = com.example.blocker.BlockerStatusEvaluator.evaluate(
            accessibilityPermissionGranted = true,
            nativeServiceConnected = true,
            batteryOptimizationIgnored = true,
            notificationPermissionGranted = true,
            rules = listOf(rule),
            deepLock = DeepLockLocalState(active = false),
            focusSessionActive = false,
            globalStrictMode = false,
            nowMillis = now,
            dayOfWeek = Calendar.MONDAY,
            minuteOfDay = 600,
            lastEnforcementCheckMs = now
        )
        assertEquals(com.example.blocker.BlockerEnforcementStatus.ACTIVE, diag.status)
        assertEquals(com.example.blocker.BlockerModeLabel.NORMAL, diag.currentMode)
        assertEquals(1, diag.activeRulesCount)
        assertEquals(1, diag.selectedAppsCount)
    }

    @Test
    fun testB_strictBlockProtectsActiveRulesAndGlobalStrictSwitchFromOrdinaryDisabling() {
        val now = 1_700_000_000_000L
        val rule = AppBlockRule(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            blocked = true,
            strictMode = true
        )

        assertTrue(
            "Strict rule must be protected from ordinary disabling",
            com.example.blocker.BlockerStatusEvaluator.isRuleProtectedByStrictOrDeepLock(
                packageName = rule.packageName,
                existingRule = rule,
                deepLock = DeepLockLocalState(active = false),
                globalStrictMode = true,
                nowMillis = now
            )
        )
        assertTrue(
            "Disabling Global Strict Mode must be protected while active rules exist",
            com.example.blocker.BlockerStatusEvaluator.isGlobalStrictDisableProtected(
                rules = listOf(rule),
                deepLock = DeepLockLocalState(active = false),
                focusSessionActive = false,
                nowMillis = now
            )
        )

        // When no rules are active and Deep Lock is off, disabling Global Strict Mode is allowed
        assertFalse(
            com.example.blocker.BlockerStatusEvaluator.isGlobalStrictDisableProtected(
                rules = emptyList(),
                deepLock = DeepLockLocalState(active = false),
                focusSessionActive = false,
                nowMillis = now
            )
        )
    }

    @Test
    fun testC_deepLockProtectsAppListAndReportsRemainingDurationAndMode() {
        val now = 1_700_000_000_000L
        val lockedPkg = "com.instagram.android"
        val deepLock = DeepLockLocalState(
            active = true,
            endsAtMillis = now + 90 * 60_000L,
            totalDurationMinutes = 90,
            strictMode = true,
            cooldownSeconds = 60,
            lockedPackages = setOf(lockedPkg)
        )

        assertTrue(
            "Deep Lock must protect selected app list from modification",
            com.example.blocker.BlockerStatusEvaluator.isRuleProtectedByStrictOrDeepLock(
                packageName = lockedPkg,
                existingRule = null,
                deepLock = deepLock,
                globalStrictMode = false,
                nowMillis = now + 30 * 60_000L
            )
        )

        // Simulate 30m elapsed while screen was locked/off -> 60m remaining
        val afterUnlock = BlockerPolicyEvaluator.evaluate(
            packageName = lockedPkg,
            todayUsedMillis = 0L,
            nowMillis = now + 30 * 60_000L,
            dayOfWeek = Calendar.WEDNESDAY,
            minuteOfDay = 720,
            deepLock = deepLock,
            rules = emptyList(),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertTrue(afterUnlock.shouldBlock)
        assertEquals("Strict Deep Lock", afterUnlock.sessionName)
        assertEquals(60 * 60_000L, afterUnlock.remainingLockMillis)

        val diag = com.example.blocker.BlockerStatusEvaluator.evaluate(
            accessibilityPermissionGranted = true,
            nativeServiceConnected = true,
            batteryOptimizationIgnored = true,
            notificationPermissionGranted = true,
            rules = emptyList(),
            deepLock = deepLock,
            focusSessionActive = false,
            globalStrictMode = false,
            nowMillis = now + 30 * 60_000L
        )
        assertEquals(com.example.blocker.BlockerEnforcementStatus.ACTIVE, diag.status)
        assertEquals(com.example.blocker.BlockerModeLabel.DEEP_LOCK, diag.currentMode)
    }

    @Test
    fun testE_missingPermissionOrDisconnectedServiceNeverReportsActive() {
        val now = 1_700_000_000_000L
        val rule = AppBlockRule(packageName = "com.instagram.android", appLabel = "Instagram", blocked = true)
        val deepLock = DeepLockLocalState(
            active = true,
            endsAtMillis = now + 3_600_000L,
            totalDurationMinutes = 60,
            lockedPackages = setOf("com.instagram.android")
        )

        // Case 1: Accessibility permission disabled manually -> MUST report PERMISSION_REQUIRED
        val noPerm = com.example.blocker.BlockerStatusEvaluator.evaluate(
            accessibilityPermissionGranted = false,
            nativeServiceConnected = false,
            batteryOptimizationIgnored = true,
            notificationPermissionGranted = true,
            rules = listOf(rule),
            deepLock = deepLock,
            focusSessionActive = false,
            globalStrictMode = true,
            nowMillis = now
        )
        assertEquals(com.example.blocker.BlockerEnforcementStatus.PERMISSION_REQUIRED, noPerm.status)

        // Case 2: Permission enabled in Settings, but native service disconnected/killed -> SERVICE_UNAVAILABLE
        val disconnected = com.example.blocker.BlockerStatusEvaluator.evaluate(
            accessibilityPermissionGranted = true,
            nativeServiceConnected = false,
            batteryOptimizationIgnored = false,
            notificationPermissionGranted = true,
            rules = listOf(rule),
            deepLock = deepLock,
            focusSessionActive = false,
            globalStrictMode = true,
            nowMillis = now
        )
        assertEquals(com.example.blocker.BlockerEnforcementStatus.SERVICE_UNAVAILABLE, disconnected.status)

        // Case 3: Service connected, but zero rules -> INACTIVE
        val inactive = com.example.blocker.BlockerStatusEvaluator.evaluate(
            accessibilityPermissionGranted = true,
            nativeServiceConnected = true,
            batteryOptimizationIgnored = true,
            notificationPermissionGranted = true,
            rules = emptyList(),
            deepLock = DeepLockLocalState(active = false),
            focusSessionActive = false,
            globalStrictMode = false,
            nowMillis = now
        )
        assertEquals(com.example.blocker.BlockerEnforcementStatus.INACTIVE, inactive.status)
    }

    @Test
    fun testF_scheduledBlockStartsAndEndsAtConfiguredMinutesAndReportsScheduledOutsideWindow() {
        val now = 1_700_000_000_000L
        val schedRule = AppBlockRule(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            scheduleEnabled = true,
            scheduleStartMinute = 14 * 60L + 5L, // 14:05
            scheduleEndMinute = 14 * 60L + 35L,  // 14:35
            scheduleDaysCsv = "2,3,4,5,6"        // Mon-Fri
        )

        // 14:04 -> before start: not blocked, status = SCHEDULED
        val beforeStart = BlockerPolicyEvaluator.evaluate(
            packageName = schedRule.packageName,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.TUESDAY,
            minuteOfDay = 14 * 60 + 4,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(schedRule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertFalse(beforeStart.shouldBlock)
        val diagBefore = com.example.blocker.BlockerStatusEvaluator.evaluate(
            accessibilityPermissionGranted = true,
            nativeServiceConnected = true,
            batteryOptimizationIgnored = true,
            notificationPermissionGranted = true,
            rules = listOf(schedRule),
            deepLock = DeepLockLocalState(active = false),
            focusSessionActive = false,
            globalStrictMode = false,
            nowMillis = now,
            dayOfWeek = Calendar.TUESDAY,
            minuteOfDay = 14 * 60 + 4
        )
        assertEquals(com.example.blocker.BlockerEnforcementStatus.SCHEDULED, diagBefore.status)

        // 14:05:00 -> exact start minute: blocked with 30m remaining, status = ACTIVE
        val atStart = BlockerPolicyEvaluator.evaluate(
            packageName = schedRule.packageName,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.TUESDAY,
            minuteOfDay = 14 * 60 + 5,
            secondOfMinute = 0,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(schedRule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertTrue(atStart.shouldBlock)
        assertEquals("Scheduled Block (14:05–14:35)", atStart.sessionName)
        assertEquals(30 * 60_000L, atStart.remainingLockMillis)

        val diagDuring = com.example.blocker.BlockerStatusEvaluator.evaluate(
            accessibilityPermissionGranted = true,
            nativeServiceConnected = true,
            batteryOptimizationIgnored = true,
            notificationPermissionGranted = true,
            rules = listOf(schedRule),
            deepLock = DeepLockLocalState(active = false),
            focusSessionActive = false,
            globalStrictMode = false,
            nowMillis = now,
            dayOfWeek = Calendar.TUESDAY,
            minuteOfDay = 14 * 60 + 20
        )
        assertEquals(com.example.blocker.BlockerEnforcementStatus.ACTIVE, diagDuring.status)

        // 14:35 -> exact end minute: block ends cleanly
        val atEnd = BlockerPolicyEvaluator.evaluate(
            packageName = schedRule.packageName,
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.TUESDAY,
            minuteOfDay = 14 * 60 + 35,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(schedRule),
            focusSessionActive = false,
            focusTaskTitle = "",
            globalStrictMode = false,
            hasActiveOverride = false
        )
        assertFalse("Scheduled block must end right at configured end minute", atEnd.shouldBlock)
    }

    @Test
    fun testG_activityMergerDeduplicatesCategorizesAndPreservesAlertsAndInterruptedSessions() {
        val baseTs = 1_700_000_000_000L
        val todayIso = "2026-12-12"

        val localAudit = listOf(
            LocalBlockAuditEntity("l1", "BLOCK_TRIGGERED", "com.instagram.android", "Instagram", "DEEP LOCK ACTIVE", 0L, todayIso, baseTs + 50_000L),
            LocalBlockAuditEntity("l2", "BLOCK_TRIGGERED", "com.google.android.youtube", "YouTube", "SCHEDULED RESTRICTION", 0L, todayIso, baseTs + 40_000L),
            LocalBlockAuditEntity("l3", "RULE_ENABLED", "com.reddit.frontpage", "Reddit", "App protection enabled", 0L, todayIso, baseTs + 30_000L),
            LocalBlockAuditEntity("l4", "SCHEDULE_UPDATED", "com.google.android.youtube", "YouTube", "Schedule 22:00-06:00", 0L, todayIso, baseTs + 20_000L),
            LocalBlockAuditEntity("l5", "PERMISSION_REVOKED", "", "Accessibility Permission", "Disabled in Android Settings", 0L, todayIso, baseTs + 60_000L),
            LocalBlockAuditEntity("l6", "SERVICE_DISCONNECTED", "", "Native Blocker Service", "Service unbound by OS", 0L, todayIso, baseTs + 70_000L)
        )
        // Duplicate of l1 within 15s bucket + a distinct older cloud override
        val cloudEvents = listOf(
            com.example.data.BlockEventLog(
                id = "c1",
                eventType = "BLOCK_TRIGGERED",
                packageName = "com.instagram.android",
                appLabel = "Instagram",
                reason = "DEEP LOCK ACTIVE",
                createdAt = com.google.firebase.Timestamp((baseTs + 51_000L) / 1000L, 0)
            ),
            com.example.data.BlockEventLog(
                id = "c2",
                eventType = "OVERRIDE_USED",
                packageName = "com.instagram.android",
                appLabel = "Instagram",
                reason = "Deep Lock emergency override",
                durationMinutes = 5L,
                createdAt = com.google.firebase.Timestamp((baseTs + 10_000L) / 1000L, 0)
            )
        )
        val localSessions = listOf(
            LocalBlockingSessionEntity(
                id = "s_int",
                sessionType = "DEEP_LOCK",
                label = "Deep Lock (60m)",
                dateIso = todayIso,
                startedAtMs = baseTs - 600_000L,
                endedAtMs = baseTs + 5_000L,
                durationMinutes = 10L,
                targetAppsCount = 3,
                strictMode = true,
                interruptionsBlocked = 2,
                completedCleanly = false
            )
        )

        val merged = com.example.blocker.BlockerActivityMerger.merge(
            localAuditEvents = localAudit,
            localSessions = localSessions,
            cloudEvents = cloudEvents
        )

        // 6 local + 1 distinct cloud (c1 deduplicated against l1) + 1 interrupted session = 8 entries
        assertEquals(8, merged.size)
        // Reverse chronological order: newest is SERVICE_DISCONNECTED at +70s
        assertEquals("SERVICE_DISCONNECTED", merged.first().eventType)
        assertEquals("SESSION_INTERRUPTED", merged.last().eventType)

        val blockedOnly = com.example.blocker.BlockerActivityMerger.filterByCategory(
            merged,
            com.example.blocker.BlockerActivityCategory.BLOCKED
        )
        assertEquals(2, blockedOnly.size)

        val schedulesOnly = com.example.blocker.BlockerActivityMerger.filterByCategory(
            merged,
            com.example.blocker.BlockerActivityCategory.SCHEDULES
        )
        assertEquals(2, schedulesOnly.size) // SCHEDULE_UPDATED + scheduled BLOCK_TRIGGERED

        val sessionsOnly = com.example.blocker.BlockerActivityMerger.filterByCategory(
            merged,
            com.example.blocker.BlockerActivityCategory.SESSIONS
        )
        assertEquals(1, sessionsOnly.size) // RULE_ENABLED

        val alertsOnly = com.example.blocker.BlockerActivityMerger.filterByCategory(
            merged,
            com.example.blocker.BlockerActivityCategory.ALERTS
        )
        assertEquals(4, alertsOnly.size) // SERVICE_DISCONNECTED, PERMISSION_REVOKED, OVERRIDE_USED, SESSION_INTERRUPTED
        assertTrue(alertsOnly.all { it.isWarning })
    }

    @Test
    fun testH_multiWindowEvaluationCatchesBlockedSplitScreenOrFloatingApp() {
        val now = 1_700_000_000_000L
        val rules = listOf(
            AppBlockRule(packageName = "com.instagram.android", appLabel = "Instagram", blocked = true)
        )

        // Calculator is focused window, Instagram is secondary visible split-screen window
        val match = BlockerPolicyEvaluator.evaluateWindowCandidates(
            candidatePackages = listOf("com.google.android.calculator", "com.instagram.android"),
            todayUsageMillisByPkg = emptyMap(),
            nowMillis = now,
            dayOfWeek = Calendar.MONDAY,
            minuteOfDay = 600,
            secondOfMinute = 0,
            deepLock = DeepLockLocalState(active = false),
            rules = rules,
            focusSessionActive = false,
            focusTaskTitle = "",
            focusRemainingMillis = 0L,
            globalStrictMode = false,
            hasActiveOverride = { false }
        )

        assertTrue("Split-screen blocked window must be detected even if another app is focused", match != null)
        assertEquals("com.instagram.android", match?.first)
        assertTrue(match?.second?.shouldBlock == true)
    }

    @Test
    fun testI_boundaryDelayComputesExactOverrideExpiryScheduleStartAndDailyLimit() {
        val now = 1_700_000_000_000L

        // 1. 5-minute override expiry
        val overrideDelay = BlockerPolicyEvaluator.computeNextBoundaryDelayMs(
            packageName = "com.instagram.android",
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.WEDNESDAY,
            minuteOfDay = 600,
            secondOfMinute = 0,
            overrideUntilMillis = now + 45_000L,
            rules = listOf(AppBlockRule(packageName = "com.instagram.android", appLabel = "Instagram", blocked = true))
        )
        assertEquals(45_250L, overrideDelay)

        // 2. Upcoming schedule start (14:03:20 -> 14:05:00 = 100s + 250ms buffer)
        val schedDelay = BlockerPolicyEvaluator.computeNextBoundaryDelayMs(
            packageName = "com.google.android.youtube",
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.THURSDAY,
            minuteOfDay = 14 * 60 + 3,
            secondOfMinute = 20,
            overrideUntilMillis = 0L,
            rules = listOf(
                AppBlockRule(
                    packageName = "com.google.android.youtube",
                    appLabel = "YouTube",
                    scheduleEnabled = true,
                    scheduleStartMinute = 14 * 60L + 5L,
                    scheduleEndMinute = 15 * 60L,
                    scheduleDaysCsv = "1,2,3,4,5,6,7"
                )
            )
        )
        assertEquals(100_250L, schedDelay)

        // 3. Remaining daily limit (29m45s of 30m limit = 15s + 250ms)
        val limitDelay = BlockerPolicyEvaluator.computeNextBoundaryDelayMs(
            packageName = "com.snapchat.android",
            todayUsedMillis = 29 * 60_000L + 45_000L,
            nowMillis = now,
            dayOfWeek = Calendar.FRIDAY,
            minuteOfDay = 700,
            secondOfMinute = 0,
            overrideUntilMillis = 0L,
            rules = listOf(AppBlockRule(packageName = "com.snapchat.android", appLabel = "Snapchat", dailyLimitMinutes = 30L))
        )
        assertEquals(15_250L, limitDelay)
    }

    @Test
    fun testJ_focusShieldIncludesRemainingMillisInBlockDecision() {
        val now = 1_700_000_000_000L
        val decision = BlockerPolicyEvaluator.evaluate(
            packageName = "com.instagram.android",
            todayUsedMillis = 0L,
            nowMillis = now,
            dayOfWeek = Calendar.MONDAY,
            minuteOfDay = 600,
            deepLock = DeepLockLocalState(active = false),
            rules = listOf(AppBlockRule(packageName = "com.instagram.android", appLabel = "Instagram", studySessionBlock = true)),
            focusSessionActive = true,
            focusTaskTitle = "Electrodynamics",
            globalStrictMode = false,
            hasActiveOverride = false,
            focusRemainingMillis = 1_500_000L
        )
        assertTrue(decision.shouldBlock)
        assertEquals("FOCUS SESSION SHIELD", decision.reasonTitle)
        assertEquals(1_500_000L, decision.remainingLockMillis)
    }
}


