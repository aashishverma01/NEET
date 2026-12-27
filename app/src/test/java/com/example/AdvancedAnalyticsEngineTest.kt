package com.example

import com.example.analytics.AdvancedAnalyticsEngine
import com.example.analytics.AnalyticsDateRange
import com.example.blocker.BlockingAnalyticsSummary
import com.example.data.AppBlockRule
import com.example.data.AppCategoryClassifier
import com.example.data.AppUsageCategory
import com.example.data.AppUsageStat
import com.example.data.DailyHabit
import com.example.data.DeviceUsageSnapshot
import com.example.data.FocusSession
import com.example.data.NeetMockTest
import com.example.data.NeetSyllabusProgress
import com.example.data.ScheduledStudySession
import com.example.data.StudyScheduleResolver
import com.example.data.UsageTrendPoint
import com.example.data.UserProfile
import com.example.data.syllabus.NeetOfficialSyllabus
import com.example.data.syllabus.SyllabusStatus
import com.example.device.DailyDisciplineScoreCalculator
import com.example.device.DeviceTelemetryOverview
import com.example.device.local.DailyAppUsageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class AdvancedAnalyticsEngineTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val fixedNowMs: Long = Calendar.getInstance(utc).apply {
        set(2026, Calendar.OCTOBER, 15, 14, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun isoOffset(days: Int): String {
        val c = Calendar.getInstance(utc).apply {
            timeInMillis = fixedNowMs
            add(Calendar.DAY_OF_YEAR, days)
        }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }.format(c.time)
    }

    @Test
    fun appClassifier_respectsAutoRulesAndManualOverridePrecedence() {
        val (autoDistract, manual1) = AppCategoryClassifier.classify("com.instagram.android", "Instagram")
        assertEquals(AppUsageCategory.DISTRACTING, autoDistract)
        assertFalse(manual1)

        val (autoProd, manual2) = AppCategoryClassifier.classify("com.ichi2.anki", "AnkiDroid")
        assertEquals(AppUsageCategory.PRODUCTIVE, autoProd)
        assertFalse(manual2)

        val (overrideCat, manual3) = AppCategoryClassifier.classify(
            packageName = "com.google.android.youtube",
            appLabel = "YouTube",
            manualOverrides = mapOf("com.google.android.youtube" to AppUsageCategory.PRODUCTIVE)
        )
        assertEquals(AppUsageCategory.PRODUCTIVE, overrideCat)
        assertTrue(manual3)
    }

    @Test
    fun screenTimeAnalytics_neverFabricatesDataWhenUsagePermissionMissing() {
        val score = DailyDisciplineScoreCalculator.calculate(
            hasUsageAccess = false,
            hasNotificationAccess = false,
            todayScreenTimeMs = 0L,
            dailyScreenLimitMinutes = 120L,
            todayFocusMinutes = 0L,
            dailyFocusTargetMinutes = 240L,
            todayUnlockCount = 0,
            todayPickupCount = 0,
            todayNotificationCount = 0,
            todayOverridesCount = 0
        )
        val snap = AdvancedAnalyticsEngine.compute(
            range = AnalyticsDateRange.SEVEN_DAYS,
            profile = UserProfile(dailyScreenLimitMinutes = 120L, dailyFocusTargetMinutes = 240L),
            deviceUsage = DeviceUsageSnapshot(hasPermission = false),
            telemetryOverview = DeviceTelemetryOverview(),
            roomDailyUsageHistory = emptyList(),
            hasNotificationAccess = false,
            focusSessions = emptyList(),
            syllabusProgress = emptyList(),
            mockTests = emptyList(),
            appRules = emptyList(),
            blockEvents = emptyList(),
            blockingAnalytics = BlockingAnalyticsSummary(),
            dailyDisciplineScore = score,
            habits = emptyList(),
            categoryOverrides = emptyMap(),
            nowMillis = fixedNowMs,
            timeZone = utc
        )

        assertFalse(snap.screenTime.hasUsagePermission)
        assertEquals(0L, snap.screenTime.todayTotalMs)
        assertNull(snap.screenTime.yesterdayDeltaPercent)
        assertNull(snap.screenTime.previousWeekDeltaPercent)
        assertNull(snap.discipline.screenTimeControlPct)
        assertEquals(0, snap.neet.mcqsAttempted)
        assertNull(snap.neet.accuracyPercent)
    }

    @Test
    fun screenTimeAndAppUsage_computesRealCategoriesAndWeekOverWeekDelta() {
        val today = isoOffset(0)
        val priorWeekDay = isoOffset(-10)
        val todayApps = listOf(
            AppUsageStat("com.instagram.android", "Instagram", 45 * 60_000L, 12, 3 * 60_000L, fixedNowMs, true),
            AppUsageStat("com.ichi2.anki", "AnkiDroid", 30 * 60_000L, 4, 7 * 60_000L, fixedNowMs, false),
            AppUsageStat("com.example.browser", "Browser", 15 * 60_000L, 3, 5 * 60_000L, fixedNowMs, false)
        )
        val usageSnap = DeviceUsageSnapshot(
            hasPermission = true,
            todayTotalMs = 90 * 60_000L,
            yesterdayTotalMs = 60 * 60_000L,
            weeklyTotalMs = 300 * 60_000L,
            todayUnlockCount = 24,
            todayPickupEstimateCount = 19,
            todayAppStats = todayApps,
            weeklyAppStats = todayApps,
            weeklyDailyTrend = List(7) { UsageTrendPoint("D$it", 40) }
        )
        val roomHistory = listOf(
            DailyAppUsageEntity(
                id = "${today}_com.instagram.android",
                dateIso = today,
                packageName = "com.instagram.android",
                appLabel = "Instagram",
                totalTimeMs = 90 * 60_000L,
                launchCount = 12,
                avgSessionMs = 5 * 60_000L,
                maxSessionMs = 15 * 60_000L,
                lastUsedMs = fixedNowMs,
                distracting = true,
                timeZoneId = "UTC",
                syncDirty = false
            ),
            DailyAppUsageEntity(
                id = "${priorWeekDay}_com.instagram.android",
                dateIso = priorWeekDay,
                packageName = "com.instagram.android",
                appLabel = "Instagram",
                totalTimeMs = 200 * 60_000L,
                launchCount = 20,
                avgSessionMs = 10 * 60_000L,
                maxSessionMs = 25 * 60_000L,
                lastUsedMs = fixedNowMs - 10 * 86_400_000L,
                distracting = true,
                timeZoneId = "UTC",
                syncDirty = false
            )
        )

        val rules = listOf(
            AppBlockRule(packageName = "com.instagram.android", appLabel = "Instagram", dailyLimitMinutes = 30L, blocked = true)
        )

        val score = DailyDisciplineScoreCalculator.calculate(
            hasUsageAccess = true,
            hasNotificationAccess = true,
            todayScreenTimeMs = 90 * 60_000L,
            dailyScreenLimitMinutes = 120L,
            todayFocusMinutes = 120L,
            dailyFocusTargetMinutes = 240L,
            todayUnlockCount = 24,
            todayPickupCount = 19,
            todayNotificationCount = 12,
            todayOverridesCount = 0
        )

        val snap = AdvancedAnalyticsEngine.compute(
            range = AnalyticsDateRange.SEVEN_DAYS,
            profile = UserProfile(dailyScreenLimitMinutes = 120L, dailyFocusTargetMinutes = 240L),
            deviceUsage = usageSnap,
            telemetryOverview = DeviceTelemetryOverview(dateIso = today),
            roomDailyUsageHistory = roomHistory,
            hasNotificationAccess = true,
            focusSessions = emptyList(),
            syllabusProgress = emptyList(),
            mockTests = emptyList(),
            appRules = rules,
            blockEvents = emptyList(),
            blockingAnalytics = BlockingAnalyticsSummary(activeBlockedAppsCount = 1, successfulFocusSessionsCount = 2),
            dailyDisciplineScore = score,
            habits = listOf(DailyHabit("h1", "NCERT Revision", "NEET", setOf(today))),
            categoryOverrides = emptyMap(),
            nowMillis = fixedNowMs,
            timeZone = utc
        )

        assertEquals(30 * 60_000L, snap.screenTime.productiveMs)
        assertEquals(45 * 60_000L, snap.screenTime.distractingMs)
        assertEquals(15 * 60_000L, snap.screenTime.neutralMs)
        assertEquals(50, snap.screenTime.yesterdayDeltaPercent) // 90 vs 60 = +50%
        assertEquals(50, snap.screenTime.previousWeekDeltaPercent) // 300 vs 200 = +50%
        assertEquals(150, snap.apps.rankedApps.first { it.packageName == "com.instagram.android" }.limitConsumptionPercent)
        assertEquals(100, snap.discipline.habitCompletionPct)
        assertTrue(snap.discipline.factors.isNotEmpty())
    }

    @Test
    fun focusAndNeetAnalytics_separateStudyHoursFromOfficialMasteryAndMapBotanyZoology() {
        val today = isoOffset(0)
        val yesterday = isoOffset(-1)
        val sessions = listOf(
            FocusSession(id = "s1", taskTitle = "Photosynthesis in Higher Plants", subjectTag = "BIOLOGY", plannedMinutes = 50, actualMinutes = 50, interruptionsCount = 0, status = "COMPLETED", dateIso = today),
            FocusSession(id = "s2", taskTitle = "Human Neural Control", subjectTag = "BIOLOGY", plannedMinutes = 60, actualMinutes = 60, interruptionsCount = 0, status = "COMPLETED", dateIso = today),
            FocusSession(id = "s3", taskTitle = "Electrostatics", subjectTag = "PHYSICS", plannedMinutes = 90, actualMinutes = 90, interruptionsCount = 1, status = "COMPLETED", dateIso = yesterday),
            FocusSession(id = "s4", taskTitle = "Organic Chemistry", subjectTag = "CHEMISTRY", plannedMinutes = 50, actualMinutes = 20, interruptionsCount = 2, status = "ABANDONED", dateIso = today)
        )
        val firstChapter = NeetOfficialSyllabus.allChapters.first()
        val secondChapter = NeetOfficialSyllabus.allChapters[1]
        val syllabusProgress = listOf(
            NeetSyllabusProgress(chapterId = firstChapter.chapterId, status = SyllabusStatus.MASTERED.key, revisionCount = 3),
            NeetSyllabusProgress(chapterId = secondChapter.chapterId, status = SyllabusStatus.EXPOSED.key, revisionCount = 1)
        )
        val tests = listOf(
            NeetMockTest(id = "t1", testName = "Mock 1", physicsScore = 150, chemistryScore = 160, biologyScore = 330, totalScore = 640, accuracyPercent = 90, dateIso = today)
        )

        val score = DailyDisciplineScoreCalculator.calculate(
            hasUsageAccess = false, hasNotificationAccess = false, todayScreenTimeMs = 0L,
            dailyScreenLimitMinutes = 120L, todayFocusMinutes = 110L, dailyFocusTargetMinutes = 240L,
            todayUnlockCount = 0, todayPickupCount = 0, todayNotificationCount = 0, todayOverridesCount = 0
        )

        val snap = AdvancedAnalyticsEngine.compute(
            range = AnalyticsDateRange.SEVEN_DAYS,
            profile = UserProfile(dailyFocusTargetMinutes = 240L),
            deviceUsage = DeviceUsageSnapshot(hasPermission = false),
            telemetryOverview = DeviceTelemetryOverview(),
            roomDailyUsageHistory = emptyList(),
            hasNotificationAccess = false,
            focusSessions = sessions,
            syllabusProgress = syllabusProgress,
            mockTests = tests,
            appRules = emptyList(),
            blockEvents = emptyList(),
            blockingAnalytics = BlockingAnalyticsSummary(),
            dailyDisciplineScore = score,
            habits = emptyList(),
            categoryOverrides = emptyMap(),
            nowMillis = fixedNowMs,
            timeZone = utc
        )

        // Focus metrics
        assertEquals(200L, snap.focus.totalFocusMinutes)
        assertEquals(110L, snap.focus.todayFocusMinutes)
        assertEquals(3, snap.focus.completedSessions)
        assertEquals(2, snap.focus.interruptedSessions) // s3 had 1 interruption + s4 abandoned
        assertEquals(90, snap.focus.longestSessionMinutes)
        assertEquals(75, snap.focus.completionPercent)
        assertEquals(35, snap.focus.consistencyHeatmap35d.size)

        // NEET study hours vs Mastery (mastery stays strictly at 1 mastered, 1 exposed despite 200m of study!)
        assertEquals(90L, snap.neet.physicsMinutes)
        assertEquals(50L, snap.neet.botanyMinutes)
        assertEquals(60L, snap.neet.zoologyMinutes)
        assertEquals(1, snap.neet.masteredChapters)
        assertEquals(1, snap.neet.exposedChapters)
        assertEquals(NeetOfficialSyllabus.allChapters.size - 2, snap.neet.unexposedChapters)
        assertEquals(180, snap.neet.mcqsAttempted)
        assertEquals(90, snap.neet.accuracyPercent)
        assertEquals(162, snap.neet.correctAnswers)
        assertEquals(18, snap.neet.incorrectAnswers)
        assertEquals(4, snap.neet.totalRevisionsLogged)
    }

    @Test
    fun studyScheduleResolver_picksEarliestUpcomingBlock() {
        val sessions = listOf(
            ScheduledStudySession("a", "Evening Physics", "PHYSICS", startMinuteOfDay = 18 * 60, durationMinutes = 50),
            ScheduledStudySession("b", "Afternoon Biology", "BIOLOGY", startMinuteOfDay = 15 * 60, durationMinutes = 50)
        )
        val next = StudyScheduleResolver.findNextUpcoming(sessions, nowMillis = fixedNowMs)
        assertNotNull(next)
        assertEquals("b", next?.session?.id)
    }

    @Test
    fun todayRange_filtersAppsAndFocusToTodayOnly() {
        val today = isoOffset(0)
        val yesterday = isoOffset(-1)
        val todayApp = AppUsageStat("com.ichi2.anki", "AnkiDroid", 25 * 60_000L, 2, 12 * 60_000L, fixedNowMs, false)
        val weekOnlyApp = AppUsageStat("com.instagram.android", "Instagram", 95 * 60_000L, 18, 5 * 60_000L, fixedNowMs - 86_400_000L, true)
        val usageSnap = DeviceUsageSnapshot(
            hasPermission = true,
            todayTotalMs = 25 * 60_000L,
            weeklyTotalMs = 120 * 60_000L,
            todayAppStats = listOf(todayApp),
            weeklyAppStats = listOf(todayApp, weekOnlyApp)
        )
        val sessions = listOf(
            FocusSession(id = "s_today", taskTitle = "NCERT Ecology", subjectTag = "BIOLOGY", plannedMinutes = 50, actualMinutes = 50, status = "COMPLETED", dateIso = today),
            FocusSession(id = "s_prev", taskTitle = "Mechanics", subjectTag = "PHYSICS", plannedMinutes = 90, actualMinutes = 90, status = "COMPLETED", dateIso = yesterday)
        )
        val score = DailyDisciplineScoreCalculator.calculate(
            hasUsageAccess = true, hasNotificationAccess = false, todayScreenTimeMs = 25 * 60_000L,
            dailyScreenLimitMinutes = 120L, todayFocusMinutes = 50L, dailyFocusTargetMinutes = 240L,
            todayUnlockCount = 5, todayPickupCount = 5, todayNotificationCount = 0, todayOverridesCount = 0
        )

        val snap = AdvancedAnalyticsEngine.compute(
            range = AnalyticsDateRange.TODAY,
            profile = UserProfile(dailyScreenLimitMinutes = 120L, dailyFocusTargetMinutes = 240L),
            deviceUsage = usageSnap,
            telemetryOverview = DeviceTelemetryOverview(dateIso = today),
            roomDailyUsageHistory = emptyList(),
            hasNotificationAccess = false,
            focusSessions = sessions,
            syllabusProgress = emptyList(),
            mockTests = emptyList(),
            appRules = emptyList(),
            blockEvents = emptyList(),
            blockingAnalytics = BlockingAnalyticsSummary(),
            dailyDisciplineScore = score,
            habits = emptyList(),
            categoryOverrides = emptyMap(),
            nowMillis = fixedNowMs,
            timeZone = utc
        )

        assertEquals(AnalyticsDateRange.TODAY, snap.range)
        assertEquals(1, snap.apps.rankedApps.size)
        assertEquals("com.ichi2.anki", snap.apps.rankedApps.first().packageName)
        assertEquals(25 * 60_000L, snap.screenTime.dailyAverageMs)
        assertEquals(1, snap.focus.durationTrendPoints.size)
        assertEquals(50f, snap.focus.durationTrendPoints.first().value, 0.01f)
    }
}
