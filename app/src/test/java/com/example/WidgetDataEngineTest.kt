package com.example

import com.example.analytics.LeaderboardLeague
import com.example.analytics.StudentArchetypeTier
import com.example.analytics.StudyDayClock
import com.example.data.FocusSession
import com.example.widget.StudyGoalGlowState
import com.example.widget.WidgetDataEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class WidgetDataEngineTest {

    private fun utcTimeAt(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Pair<Long, TimeZone> {
        val tz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(tz).apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis to tz
    }

    @Test
    fun goalOutlineGlowEvaluatesRedYellowGreenThresholdsAccurately() {
        assertEquals(
            StudyGoalGlowState.NOT_STUDIED_RED,
            WidgetDataEngine.evaluateGoalGlowState(todayFocusMinutes = 0L, dailyTargetMinutes = 240L)
        )
        assertEquals(
            StudyGoalGlowState.MID_PROGRESS_YELLOW,
            WidgetDataEngine.evaluateGoalGlowState(todayFocusMinutes = 1L, dailyTargetMinutes = 240L)
        )
        assertEquals(
            StudyGoalGlowState.MID_PROGRESS_YELLOW,
            WidgetDataEngine.evaluateGoalGlowState(todayFocusMinutes = 239L, dailyTargetMinutes = 240L)
        )
        assertEquals(
            StudyGoalGlowState.GOAL_MET_GREEN,
            WidgetDataEngine.evaluateGoalGlowState(todayFocusMinutes = 240L, dailyTargetMinutes = 240L)
        )
        assertEquals(
            StudyGoalGlowState.GOAL_MET_GREEN,
            WidgetDataEngine.evaluateGoalGlowState(todayFocusMinutes = 310L, dailyTargetMinutes = 240L)
        )
    }

    @Test
    fun studyDayClockRollsOverAutomaticallyAtThreeAm() {
        val (beforeResetMs, tz) = utcTimeAt(2026, Calendar.MAY, 15, hour = 2, minute = 45)
        val (atResetMs, _) = utcTimeAt(2026, Calendar.MAY, 15, hour = 3, minute = 0)

        assertEquals("2026-05-14", StudyDayClock.todayStudyIso(beforeResetMs, tz))
        assertEquals("2026-05-15", StudyDayClock.todayStudyIso(atResetMs, tz))
        assertEquals(atResetMs, StudyDayClock.nextResetMillis(beforeResetMs, tz))

        // Session logged before 03:00 AM resets to 0m on the new study day starting at 03:00 AM
        val lateNightSession = FocusSession(
            id = "late_s1",
            subjectTag = "PHYSICS",
            activeDurationSeconds = 5400L,
            status = FocusSession.STATUS_COMPLETED,
            dateIso = StudyDayClock.todayStudyIso(beforeResetMs, tz)
        )
        val beforeResetFocusWidget = WidgetDataEngine.buildFocusTimeWidgetData(
            sessions = listOf(lateNightSession),
            dailyTargetMinutes = 180L,
            nowMillis = beforeResetMs,
            timeZone = tz
        )
        val afterResetFocusWidget = WidgetDataEngine.buildFocusTimeWidgetData(
            sessions = listOf(lateNightSession),
            dailyTargetMinutes = 180L,
            nowMillis = atResetMs,
            timeZone = tz
        )

        assertEquals(90L, beforeResetFocusWidget.todayFocusMinutes)
        assertEquals(StudyGoalGlowState.MID_PROGRESS_YELLOW, beforeResetFocusWidget.goalState)
        assertEquals(0L, afterResetFocusWidget.todayFocusMinutes)
        assertEquals(StudyGoalGlowState.NOT_STUDIED_RED, afterResetFocusWidget.goalState)
        assertEquals(1, afterResetFocusWidget.streakDays) // Yesterday's session keeps streak intact
    }

    @Test
    fun studyGraphWidgetComputes7DayBarsStreakAndGlowState() {
        val (nowMs, tz) = utcTimeAt(2026, Calendar.MAY, 15, 14)
        val todayIso = StudyDayClock.studyDateIsoOffset(0, nowMs, tz)
        val yestIso = StudyDayClock.studyDateIsoOffset(-1, nowMs, tz)
        val twoDaysAgoIso = StudyDayClock.studyDateIsoOffset(-2, nowMs, tz)

        val sessions = listOf(
            FocusSession(
                id = "s1",
                subjectTag = "PHYSICS",
                activeDurationSeconds = 3600L,
                status = FocusSession.STATUS_COMPLETED,
                dateIso = twoDaysAgoIso
            ),
            FocusSession(
                id = "s2",
                subjectTag = "CHEMISTRY",
                activeDurationSeconds = 5400L,
                status = FocusSession.STATUS_COMPLETED,
                dateIso = yestIso
            ),
            FocusSession(
                id = "s3",
                subjectTag = "BOTANY",
                activeDurationSeconds = 7200L,
                status = FocusSession.STATUS_COMPLETED,
                dateIso = todayIso
            )
        )

        val midData = WidgetDataEngine.buildStudyGraphWidgetData(
            sessions = sessions,
            dailyTargetMinutes = 240L,
            profileStreakFloor = 0,
            nowMillis = nowMs,
            timeZone = tz
        )

        assertEquals(StudyGoalGlowState.MID_PROGRESS_YELLOW, midData.goalState)
        assertEquals(3, midData.streakDays)
        assertEquals(120L, midData.todayFocusMinutes)
        assertEquals(7, midData.bars7Days.size)
        assertEquals(7200L, midData.bars7Days.last().botanySeconds)

        val emptyTodayData = WidgetDataEngine.buildStudyGraphWidgetData(
            sessions = sessions.filter { it.dateIso != todayIso },
            dailyTargetMinutes = 240L,
            profileStreakFloor = 0,
            nowMillis = nowMs,
            timeZone = tz
        )
        assertEquals(StudyGoalGlowState.NOT_STUDIED_RED, emptyTodayData.goalState)
        assertEquals(2, emptyTodayData.streakDays)
    }

    @Test
    fun focusTimeWidgetReflectsLiveRunningAndPausedTimerStates() {
        val (nowMs, tz) = utcTimeAt(2026, Calendar.MAY, 15, 11)
        val todayIso = StudyDayClock.todayStudyIso(nowMs, tz)
        val sessions = listOf(
            FocusSession(
                id = "f1",
                subjectTag = "CHEMISTRY",
                activeDurationSeconds = 3600L,
                status = FocusSession.STATUS_COMPLETED,
                dateIso = todayIso
            )
        )

        val liveRunning = WidgetDataEngine.buildFocusTimeWidgetData(
            sessions = sessions,
            dailyTargetMinutes = 240L,
            profileStreakFloor = 5,
            isTimerRunning = true,
            isTimerPaused = false,
            activeSubjectLabel = "Physics",
            activeRemainingSeconds = 1245,
            nowMillis = nowMs,
            timeZone = tz
        )
        assertTrue(liveRunning.isTimerRunning)
        assertFalse(liveRunning.isTimerPaused)
        assertEquals("Physics", liveRunning.activeSubjectLabel)
        assertEquals(1245, liveRunning.activeRemainingSeconds)
        assertEquals(60L, liveRunning.todayFocusMinutes)
        assertEquals(5, liveRunning.streakDays)
        assertEquals(StudyGoalGlowState.MID_PROGRESS_YELLOW, liveRunning.goalState)
    }

    @Test
    fun leaderboardWidgetBuildsIdealAndMixedCohortAndEscalatesWithoutRanks() {
        val (nowMs, tz) = utcTimeAt(2026, Calendar.MAY, 15, 16)
        val todayIso = StudyDayClock.todayStudyIso(nowMs, tz)

        val coreSessions = listOf(
            FocusSession(
                id = "s_today",
                subjectTag = "ZOOLOGY",
                activeDurationSeconds = 10800L, // 180m
                status = FocusSession.STATUS_COMPLETED,
                dateIso = todayIso
            )
        )

        val coreLb = WidgetDataEngine.buildLeaderboardWidgetData(
            userDisplayName = "Aashish",
            sessions = coreSessions,
            dailyTargetMinutes = 180L,
            profileStreakFloor = 4,
            disciplineScore = 85,
            nowMillis = nowMs,
            timeZone = tz
        )

        assertEquals(StudyGoalGlowState.GOAL_MET_GREEN, coreLb.goalState)
        assertEquals(LeaderboardLeague.CORE, coreLb.snapshot.league)
        assertEquals("1H FEED • 16:00", coreLb.feedBadgeText)
        assertEquals(5, coreLb.displayRows.size)
        assertTrue(coreLb.displayRows.any { it.isUser })
        assertTrue(coreLb.displayRows.any { it.tier == StudentArchetypeTier.IDEAL })
        assertTrue(coreLb.displayRows.any { it.tier == StudentArchetypeTier.MIXED })
        assertFalse(coreLb.paceHeadline.contains("rank", ignoreCase = true))
        assertFalse(coreLb.paceHeadline.contains("#"))

        // High focus escalates into Elite cohort
        val eliteSessions = listOf(
            FocusSession(
                id = "s_elite",
                subjectTag = "PHYSICS",
                activeDurationSeconds = 42000L, // 700m
                status = FocusSession.STATUS_COMPLETED,
                dateIso = todayIso
            )
        )
        val eliteLb = WidgetDataEngine.buildLeaderboardWidgetData(
            userDisplayName = "Aashish",
            sessions = eliteSessions,
            dailyTargetMinutes = 240L,
            profileStreakFloor = 12,
            disciplineScore = 97,
            nowMillis = nowMs,
            timeZone = tz
        )
        assertEquals(LeaderboardLeague.ELITE, eliteLb.snapshot.league)
        assertTrue(eliteLb.snapshot.coreBoardConquered)
        assertEquals("ELITE • 16:00", eliteLb.feedBadgeText)
        assertFalse(eliteLb.paceHeadline.contains("rank", ignoreCase = true))
        assertFalse(eliteLb.gapSubtitle.contains("rank", ignoreCase = true))
        assertFalse(eliteLb.gapSubtitle.contains("air", ignoreCase = true))
    }
}
