package com.example

import com.example.analytics.ActiveTimerSession
import com.example.analytics.AdvancedAnalyticsEngine
import com.example.analytics.AnalyticsDateRange
import com.example.analytics.FocusTimerEngine
import com.example.analytics.PauseIntervalCodec
import com.example.analytics.SubjectChartRange
import com.example.analytics.SubjectStudyAnalyticsEngine
import com.example.analytics.SubjectStudyFormatters
import com.example.blocker.BlockingAnalyticsSummary
import com.example.data.DeviceUsageSnapshot
import com.example.data.FocusPreset
import com.example.data.FocusSession
import com.example.data.StudySubject
import com.example.device.DailyDisciplineScoreCalculator
import com.example.device.DeviceTelemetryOverview
import com.example.device.local.LocalFocusSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class SubjectFocusTimerAnalyticsTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int = 10, minute: Int = 0): Long {
        return Calendar.getInstance(utc).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    // -------------------------------------------------------------------------
    // TEST A — SCREEN OFF (monotonic elapsedRealtime advances with zero UI ticks)
    // -------------------------------------------------------------------------
    @Test
    fun `TEST A screen off - 25m physics advances exact 10m via monotonic clock without UI ticks`() {
        val startWall = utcMillis(2026, Calendar.DECEMBER, 11, 8, 0)
        val startElapsed = 100_000L
        val bootCount = 7

        val session = FocusTimerEngine.start(
            sessionId = "test_a_physics",
            userId = "u1",
            subject = StudySubject.PHYSICS,
            chapterId = "phy_12_u11",
            chapterName = "Electrostatics",
            taskTitle = "Electrostatics NCERT",
            preset = FocusPreset.POMODORO_25,
            plannedMinutes = 25,
            breakMinutes = 5,
            blockAppsDuringSession = true,
            dateIso = "2026-12-11",
            nowWallMs = startWall,
            nowElapsedMs = startElapsed,
            bootCount = bootCount
        )

        // Screen turned off for 10 minutes; also simulate NTP wall-clock drift of -90s to verify
        // monotonic SystemClock.elapsedRealtime() remains authoritative
        val after10MinElapsed = startElapsed + 10L * 60_000L
        val driftedWall = startWall + 10L * 60_000L - 90_000L

        val snap = FocusTimerEngine.snapshot(
            session = session,
            nowWallMs = driftedWall,
            nowElapsedMs = after10MinElapsed,
            currentBootCount = bootCount
        )
        assertFalse(snap.rebootDetected)
        assertEquals(600, snap.activeElapsedSeconds) // Exact 10m elapsed
        assertEquals(900, snap.remainingSeconds)     // Exact 15m remaining
        assertFalse(snap.targetReached)

        // User studies 10 more minutes (total 20m) and finishes early
        val finishElapsed = after10MinElapsed + 10L * 60_000L
        val finishWall = startWall + 20L * 60_000L
        val finished = FocusTimerEngine.finish(
            session = session,
            completed = true,
            nowWallMs = finishWall,
            nowElapsedMs = finishElapsed,
            capAtPlanned = false,
            currentBootCount = bootCount
        )
        assertEquals(1200L, finished.activeDurationSeconds) // Exact 20m active
        assertEquals(20L, finished.actualMinutes)
        assertEquals(25, finished.plannedMinutes)
        assertEquals(FocusSession.STATUS_COMPLETED_EARLY, finished.status)
        assertTrue(finished.completedEarly)
    }

    // -------------------------------------------------------------------------
    // TEST B — APPLICATION BACKGROUND (switching apps for 5m keeps counting)
    // -------------------------------------------------------------------------
    @Test
    fun `TEST B app background - 25m chemistry switched away for 5m reflects exact 5m elapsed`() {
        val startWall = utcMillis(2026, Calendar.DECEMBER, 11, 9, 0)
        val startElapsed = 500_000L
        val bootCount = 12

        val session = FocusTimerEngine.start(
            sessionId = "test_b_chem",
            userId = "u1",
            subject = StudySubject.CHEMISTRY,
            chapterId = "chem_12_org_u17",
            chapterName = "Organic Compounds Containing Oxygen",
            taskTitle = "Carbonyl Reactions",
            preset = FocusPreset.POMODORO_25,
            plannedMinutes = 25,
            breakMinutes = 5,
            blockAppsDuringSession = false,
            dateIso = "2026-12-11",
            nowWallMs = startWall,
            nowElapsedMs = startElapsed,
            bootCount = bootCount
        )

        val returnElapsed = startElapsed + 5L * 60_000L
        val returnWall = startWall + 5L * 60_000L
        val snap = FocusTimerEngine.snapshot(
            session = session,
            nowWallMs = returnWall,
            nowElapsedMs = returnElapsed,
            currentBootCount = bootCount
        )
        assertEquals(300, snap.activeElapsedSeconds)
        assertEquals(1200, snap.remainingSeconds)
        assertEquals(0, snap.pauseElapsedSeconds)
    }

    // -------------------------------------------------------------------------
    // TEST C — PARTIAL COMPLETION (20m of 25m target + 5m, 10m, 17m, 25m, 50m, custom)
    // -------------------------------------------------------------------------
    @Test
    fun `TEST C partial completion - 20m of 25m botany saves exact 20m COMPLETED_EARLY and updates analytics`() {
        val startWall = utcMillis(2026, Calendar.DECEMBER, 11, 10, 0)
        val startElapsed = 1_000_000L
        val bootCount = 3

        val session = FocusTimerEngine.start(
            sessionId = "test_c_botany",
            userId = "u1",
            subject = StudySubject.BOTANY,
            chapterId = "bot_11_photo",
            chapterName = "Photosynthesis in Higher Plants",
            taskTitle = "Calvin Cycle",
            preset = FocusPreset.POMODORO_25,
            plannedMinutes = 25,
            breakMinutes = 5,
            blockAppsDuringSession = true,
            dateIso = "2026-12-11",
            nowWallMs = startWall,
            nowElapsedMs = startElapsed,
            bootCount = bootCount
        )

        val finishElapsed = startElapsed + 20L * 60_000L
        val finishWall = startWall + 20L * 60_000L
        val result = FocusTimerEngine.finish(
            session = session,
            completed = true,
            nowWallMs = finishWall,
            nowElapsedMs = finishElapsed,
            capAtPlanned = false,
            currentBootCount = bootCount
        )

        assertEquals(FocusSession.STATUS_COMPLETED_EARLY, result.status)
        assertTrue(result.completed)
        assertTrue(result.completedEarly)
        assertEquals(25, result.plannedMinutes)          // Preserves original 25m target separately
        assertEquals(1200L, result.activeDurationSeconds) // Exact 20m saved
        assertEquals(20L, result.actualMinutes)

        val domain = result.toDomainSession()
        assertTrue(domain.isCompletedForAnalytics())
        assertEquals(1200L, domain.effectiveActiveSeconds())
        assertEquals(20L, domain.effectiveActiveMinutes())

        // Verify SubjectStudyAnalyticsEngine credits exact 20m to Botany (NOT 25m)
        val subjAnalytics = SubjectStudyAnalyticsEngine.compute(
            sessions = listOf(domain),
            nowMillis = finishWall + 60_000L,
            timeZone = utc
        )
        assertEquals(1200L, subjAnalytics.todaySummary.botanySeconds)
        assertEquals(1200L, subjAnalytics.todaySummary.totalSeconds)
        assertEquals(1, subjAnalytics.classifiedSessions.size)

        // Verify AdvancedAnalyticsEngine also credits exact 20m (never planned 25m)
        val adv = AdvancedAnalyticsEngine.compute(
            range = AnalyticsDateRange.SEVEN_DAYS,
            profile = null,
            deviceUsage = DeviceUsageSnapshot(),
            telemetryOverview = DeviceTelemetryOverview(),
            roomDailyUsageHistory = emptyList(),
            hasNotificationAccess = false,
            focusSessions = listOf(domain),
            syllabusProgress = emptyList(),
            mockTests = emptyList(),
            appRules = emptyList(),
            blockEvents = emptyList(),
            blockingAnalytics = BlockingAnalyticsSummary(),
            dailyDisciplineScore = DailyDisciplineScoreCalculator.calculate(
                hasUsageAccess = false,
                hasNotificationAccess = false,
                todayScreenTimeMs = 0L,
                dailyScreenLimitMinutes = 120L,
                todayFocusMinutes = 20L,
                dailyFocusTargetMinutes = 240L,
                todayUnlockCount = 0,
                todayPickupCount = 0,
                todayNotificationCount = 0,
                todayOverridesCount = 0
            ),
            habits = emptyList(),
            categoryOverrides = emptyMap(),
            nowMillis = finishWall + 60_000L,
            timeZone = utc
        )
        assertEquals(20L, adv.focus.todayFocusMinutes)
        assertEquals(20L, adv.focus.totalFocusMinutes)
        assertEquals(20L, adv.focus.actualMinutesInRange)
        assertEquals(25L, adv.focus.plannedMinutesInRange)
    }

    @Test
    fun `all custom and partial durations (5m 10m 17m 20m 25m 50m 37m) are recorded accurately`() {
        val durations = listOf(5, 10, 17, 20, 25, 50, 37)
        val baseWall = utcMillis(2026, Calendar.DECEMBER, 11, 6, 0)
        var cursorElapsed = 10_000L

        val saved = durations.mapIndexed { idx, mins ->
            val target = if (mins < 25) 25 else mins
            val s = FocusTimerEngine.start(
                sessionId = "dur_$idx",
                userId = "u1",
                subject = StudySubject.PHYSICS,
                chapterId = "",
                chapterName = "",
                taskTitle = "Block ${mins}m",
                preset = FocusPreset.CUSTOM,
                plannedMinutes = target,
                breakMinutes = 5,
                blockAppsDuringSession = false,
                dateIso = "2026-12-11",
                nowWallMs = baseWall + idx * 3_600_000L,
                nowElapsedMs = cursorElapsed,
                bootCount = 2
            )
            cursorElapsed += mins * 60_000L
            val res = FocusTimerEngine.finish(
                session = s,
                completed = true,
                nowWallMs = baseWall + idx * 3_600_000L + mins * 60_000L,
                nowElapsedMs = cursorElapsed,
                capAtPlanned = false,
                currentBootCount = 2
            )
            assertEquals(mins.toLong() * 60L, res.activeDurationSeconds)
            assertEquals(mins.toLong(), res.actualMinutes)
            assertEquals(mins < target, res.completedEarly)
            res.toDomainSession()
        }

        val analytics = SubjectStudyAnalyticsEngine.compute(
            sessions = saved,
            nowMillis = baseWall + 12 * 3_600_000L,
            timeZone = utc
        )
        assertEquals(durations.sum().toLong() * 60L, analytics.todaySummary.physicsSeconds)
        assertEquals(durations.size, analytics.classifiedSessions.size)
    }

    // -------------------------------------------------------------------------
    // TEST D — PAUSE AND RESUME (10m active -> 5m pause -> 10m active => 20m, NOT 25m)
    // -------------------------------------------------------------------------
    @Test
    fun `TEST D pause and resume - 10m active 5m pause 10m resume records exact 20m not 25m`() {
        val t0Wall = utcMillis(2026, Calendar.DECEMBER, 11, 11, 0)
        val t0El = 200_000L
        val boot = 4

        var s = FocusTimerEngine.start(
            sessionId = "test_d_zoology",
            userId = "u1",
            subject = StudySubject.ZOOLOGY,
            chapterId = "zoo_11_neural",
            chapterName = "Neural Control and Coordination",
            taskTitle = "Action Potential",
            preset = FocusPreset.POMODORO_25,
            plannedMinutes = 25,
            breakMinutes = 5,
            blockAppsDuringSession = true,
            dateIso = "2026-12-11",
            nowWallMs = t0Wall,
            nowElapsedMs = t0El,
            bootCount = boot
        )

        // Run 10m
        val tPauseWall = t0Wall + 10L * 60_000L
        val tPauseEl = t0El + 10L * 60_000L
        s = FocusTimerEngine.pause(s, nowWallMs = tPauseWall, nowElapsedMs = tPauseEl)
        assertTrue(s.paused)
        assertEquals("test_d_zoology", s.sessionId)

        // Pause 5m
        val tResumeWall = tPauseWall + 5L * 60_000L
        val tResumeEl = tPauseEl + 5L * 60_000L
        val pausedSnap = FocusTimerEngine.snapshot(s, nowWallMs = tResumeWall, nowElapsedMs = tResumeEl, currentBootCount = boot)
        assertEquals(600, pausedSnap.activeElapsedSeconds)
        assertEquals(300, pausedSnap.pauseElapsedSeconds)

        s = FocusTimerEngine.resume(s, nowWallMs = tResumeWall, nowElapsedMs = tResumeEl)
        assertFalse(s.paused)
        assertEquals("test_d_zoology", s.sessionId)

        // Resume for another 10m and Finish
        val tFinishWall = tResumeWall + 10L * 60_000L
        val tFinishEl = tResumeEl + 10L * 60_000L
        val finished = FocusTimerEngine.finish(
            session = s,
            completed = true,
            nowWallMs = tFinishWall,
            nowElapsedMs = tFinishEl,
            capAtPlanned = false,
            currentBootCount = boot
        )

        assertEquals("test_d_zoology", finished.sessionId)
        assertEquals(1200L, finished.activeDurationSeconds) // Exact 20m, NOT 25m
        assertEquals(300L, finished.pauseDurationSeconds)   // Exact 5m paused
        assertEquals(20L, finished.actualMinutes)
        assertEquals(25, finished.plannedMinutes)
        assertEquals(FocusSession.STATUS_COMPLETED_EARLY, finished.status)
        assertTrue(finished.completedEarly)

        // Verify pause/resume interval audit trail round-trips cleanly
        val decodedIntervals = PauseIntervalCodec.decode(finished.pauseResumeIntervalsJson)
        assertEquals(1, decodedIntervals.size)
        assertEquals(tPauseWall, decodedIntervals.single().pausedAtWallMs)
        assertEquals(tResumeWall, decodedIntervals.single().resumedAtWallMs)
    }

    // -------------------------------------------------------------------------
    // TEST E — PROCESS RECREATION & DEVICE REBOOT RECOVERY
    // -------------------------------------------------------------------------
    @Test
    fun `TEST E process recreation restores exact monotonic state and elapsed duration`() {
        val t0Wall = utcMillis(2026, Calendar.DECEMBER, 11, 13, 0)
        val t0El = 900_000L
        val boot = 9

        var active = FocusTimerEngine.start(
            sessionId = "test_e_proc_kill",
            userId = "u1",
            subject = StudySubject.PHYSICS,
            chapterId = "phy_11_kinematics",
            chapterName = "Kinematics",
            taskTitle = "Projectile Motion",
            preset = FocusPreset.POMODORO_25,
            plannedMinutes = 25,
            breakMinutes = 5,
            blockAppsDuringSession = true,
            dateIso = "2026-12-11",
            nowWallMs = t0Wall,
            nowElapsedMs = t0El,
            bootCount = boot
        )

        // Pause 2m after 8m, then resume
        active = FocusTimerEngine.pause(active, t0Wall + 8L * 60_000L, t0El + 8L * 60_000L)
        active = FocusTimerEngine.resume(active, t0Wall + 10L * 60_000L, t0El + 10L * 60_000L)

        // Persist to Room entity, then simulate full process termination (drop in-memory object)
        val persisted = active.toEntity(nowWallMs = t0Wall + 10L * 60_000L, nowElapsedMs = t0El + 10L * 60_000L)

        // Process recreates 7 minutes later in same boot
        val restored = ActiveTimerSession.fromEntityOrNull(persisted)
        assertNotNull(restored)
        val reopenElapsed = t0El + 17L * 60_000L
        val reopenWall = t0Wall + 17L * 60_000L
        val snap = FocusTimerEngine.snapshot(restored!!, nowWallMs = reopenWall, nowElapsedMs = reopenElapsed, currentBootCount = boot)

        assertFalse(snap.rebootDetected)
        assertEquals(900, snap.activeElapsedSeconds) // 8m + 7m = 15m exact
        assertEquals(120, snap.pauseElapsedSeconds)  // 2m exact
        assertEquals(600, snap.remainingSeconds)     // 10m remaining
    }

    @Test
    fun `TEST E2 device reboot detected explicitly preserves confirmed time and flags INTERRUPTED without inventing duration`() {
        val t0Wall = utcMillis(2026, Calendar.DECEMBER, 11, 14, 0)
        val t0El = 5_000_000L
        val oldBoot = 14

        var active = FocusTimerEngine.start(
            sessionId = "test_e_reboot",
            userId = "u1",
            subject = StudySubject.CHEMISTRY,
            chapterId = "",
            chapterName = "",
            taskTitle = "Equilibrium",
            preset = FocusPreset.FOCUS_50,
            plannedMinutes = 50,
            breakMinutes = 10,
            blockAppsDuringSession = true,
            dateIso = "2026-12-11",
            nowWallMs = t0Wall,
            nowElapsedMs = t0El,
            bootCount = oldBoot
        )
        // Confirm 12m via pause+resume before reboot happens
        active = FocusTimerEngine.pause(active, t0Wall + 12L * 60_000L, t0El + 12L * 60_000L)
        active = FocusTimerEngine.resume(active, t0Wall + 13L * 60_000L, t0El + 13L * 60_000L)

        val persisted = active.toEntity(nowWallMs = t0Wall + 13L * 60_000L, nowElapsedMs = t0El + 13L * 60_000L)
        val restored = ActiveTimerSession.fromEntityOrNull(persisted)!!

        // Device reboots: elapsedRealtime resets to 45_000ms and bootCount increments to 15; wall clock is +2h
        val afterRebootWall = t0Wall + 2L * 3_600_000L
        val afterRebootEl = 45_000L
        val newBoot = 15

        val snap = FocusTimerEngine.snapshot(restored, nowWallMs = afterRebootWall, nowElapsedMs = afterRebootEl, currentBootCount = newBoot)
        assertTrue(snap.rebootDetected)
        assertFalse(snap.targetReached) // NEVER silently marks completed!

        val recovered = FocusTimerEngine.finish(
            session = restored,
            completed = true,
            nowWallMs = afterRebootWall,
            nowElapsedMs = afterRebootEl,
            capAtPlanned = false,
            currentBootCount = newBoot
        )
        assertEquals(FocusSession.STATUS_INTERRUPTED, recovered.status)
        assertTrue(recovered.needsRecovery)
        assertFalse(recovered.completed)
        assertEquals(720L, recovered.activeDurationSeconds) // Preserves strictly confirmed 12m, NOT invented 2h!

        // Interrupted recovery session must NOT silently inflate completed analytics
        val analytics = SubjectStudyAnalyticsEngine.compute(
            sessions = listOf(recovered.toDomainSession()),
            nowMillis = afterRebootWall + 60_000L,
            timeZone = utc
        )
        assertEquals(0L, analytics.todaySummary.totalSeconds)
    }

    // -------------------------------------------------------------------------
    // TEST F — DUPLICATE PREVENTION & IDEMPOTENCY
    // -------------------------------------------------------------------------
    @Test
    fun `TEST F duplicate prevention - same sessionId in local and cloud is counted strictly once`() {
        val nowWall = utcMillis(2026, Calendar.DECEMBER, 11, 16, 0)
        val localFinished = FocusSession(
            id = "sess_unique_001",
            userId = "u1",
            taskTitle = "Optics Numericals",
            subjectTag = "PHYSICS",
            plannedMinutes = 25,
            actualMinutes = 20,
            activeDurationSeconds = 1200,
            completedEarly = true,
            status = FocusSession.STATUS_COMPLETED_EARLY,
            dateIso = "2026-12-11",
            startedAtMillis = nowWall - 1_200_000L,
            endedAtMillis = nowWall
        )
        // Simulate stale cloud mirror + identical cloud copy with same sessionId
        val staleCloud = localFinished.copy(status = FocusSession.STATUS_ACTIVE, activeDurationSeconds = 0L, actualMinutes = 0L)
        val syncedCloud = localFinished.copy()

        // Round-trip via LocalFocusSessionEntity preserves completedEarly & status
        val entity = LocalFocusSessionEntity.fromDomainSession(localFinished, nowWall)
        val roundTripped = entity.toDomainSession()
        assertEquals(FocusSession.STATUS_COMPLETED_EARLY, roundTripped.status)
        assertTrue(roundTripped.completedEarly)
        assertEquals(1200L, roundTripped.effectiveActiveSeconds())

        // Deduplicate by sessionId (same rule as RegenerationViewModel.mergeFocusSessions)
        val mergedById = LinkedHashMap<String, FocusSession>()
        listOf(roundTripped, staleCloud, syncedCloud).forEach { s ->
            val existing = mergedById[s.id]
            mergedById[s.id] = when {
                existing == null -> s
                existing.isTerminalStatus() && !s.isTerminalStatus() -> existing
                s.isTerminalStatus() && !existing.isTerminalStatus() -> s
                s.effectiveActiveSeconds() > existing.effectiveActiveSeconds() -> s
                else -> existing
            }
        }
        assertEquals(1, mergedById.size)

        val analytics = SubjectStudyAnalyticsEngine.compute(
            sessions = mergedById.values.toList(),
            nowMillis = nowWall + 60_000L,
            timeZone = utc
        )
        assertEquals(1, analytics.classifiedSessions.size)
        assertEquals(1200L, analytics.todaySummary.physicsSeconds)
        assertEquals(1200L, analytics.todaySummary.totalSeconds)
        val todayBar = analytics.barsFor(SubjectChartRange.TODAY).single()
        assertEquals(1200L, todayBar.physicsSeconds)
        assertEquals(1, todayBar.sessionCount)
    }

    @Test
    fun `switching subjects mid-session saves previous as COMPLETED_EARLY and starts distinct new session`() {
        val t0Wall = utcMillis(2026, Calendar.DECEMBER, 11, 17, 0)
        val t0El = 3_000_000L
        val tSwitchWall = t0Wall + 15L * 60_000L
        val tSwitchEl = t0El + 15L * 60_000L
        val tEndWall = tSwitchWall + 25L * 60_000L
        val tEndEl = tSwitchEl + 25L * 60_000L

        val botanyActive = FocusTimerEngine.start(
            sessionId = "sess_botany_1",
            userId = "u1",
            subject = StudySubject.BOTANY,
            chapterId = "bot_11_cell",
            chapterName = "Cell: The Unit of Life",
            taskTitle = "Plant Cell Organelles",
            preset = FocusPreset.FOCUS_50,
            plannedMinutes = 50,
            breakMinutes = 10,
            blockAppsDuringSession = true,
            dateIso = "2026-12-11",
            nowWallMs = t0Wall,
            nowElapsedMs = t0El,
            bootCount = 5
        )

        val (finishedBotany, startedZoology) = FocusTimerEngine.switchSubject(
            currentSession = botanyActive,
            newSessionId = "sess_zoology_2",
            newSubject = StudySubject.ZOOLOGY,
            newChapterId = "zoo_11_neural",
            newChapterName = "Neural Control and Coordination",
            newTaskTitle = "Synapse Transmission",
            newDateIso = "2026-12-11",
            nowWallMs = tSwitchWall,
            nowElapsedMs = tSwitchEl,
            bootCount = 5
        )

        assertEquals(FocusSession.STATUS_COMPLETED_EARLY, finishedBotany.status)
        assertTrue(finishedBotany.completedEarly)
        assertEquals(900L, finishedBotany.activeDurationSeconds)
        assertNotEquals(finishedBotany.sessionId, startedZoology.sessionId)

        val finishedZoology = FocusTimerEngine.finish(
            session = startedZoology,
            completed = true,
            nowWallMs = tEndWall,
            nowElapsedMs = tEndEl,
            capAtPlanned = false,
            currentBootCount = 5
        )
        assertEquals(1500L, finishedZoology.activeDurationSeconds)

        val analytics = SubjectStudyAnalyticsEngine.compute(
            sessions = listOf(finishedBotany.toDomainSession(), finishedZoology.toDomainSession()),
            nowMillis = tEndWall + 60_000L,
            timeZone = utc
        )
        assertEquals(900L, analytics.todaySummary.botanySeconds)
        assertEquals(1500L, analytics.todaySummary.zoologySeconds)
        assertEquals(2400L, analytics.todaySummary.totalSeconds)
        assertEquals("40m", SubjectStudyFormatters.formatDuration(analytics.todaySummary.totalSeconds))
    }
}
