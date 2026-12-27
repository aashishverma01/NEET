package com.example

import com.example.analytics.LeaderboardLeague
import com.example.analytics.LeaderboardPeerFilter
import com.example.analytics.LeaderboardPeriod
import com.example.analytics.StudentArchetypeTier
import com.example.analytics.StudyLeaderboardEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyLeaderboardEngineTest {

    @Test
    fun userClimbsBoardAsTodayFocusIncreasesAndEscalatesToEliteLeague() {
        // 02:00 AM is the 23rd elapsed hour after 03:00 AM reset -> peers are at 100% of daily target.
        val lowFocus = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Ayaan",
            todayFocusMinutes = 40L,
            weeklyFocusMinutes = 400L,
            currentStreakDays = 3,
            disciplineScore = 62,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            hourOfDay = 2,
            minuteOfHour = 0
        )
        assertEquals(LeaderboardLeague.CORE, lowFocus.league)
        assertFalse(lowFocus.coreBoardConquered)
        assertEquals(40, lowFocus.userEntry.focusMinutes)
        assertEquals(3, lowFocus.userEntry.streakDays)
        assertEquals(62, lowFocus.userEntry.disciplineScore)
        assertEquals(11, lowFocus.totalCompetitors) // 10 Core peers + User
        assertEquals(11, lowFocus.userEntry.position)
        assertEquals(0, lowFocus.beatenCount)
        assertEquals(20, lowFocus.minutesToOvertakeNext) // Arjun P. is 60m

        val midFocus = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Ayaan",
            todayFocusMinutes = 400L,
            weeklyFocusMinutes = 2500L,
            currentStreakDays = 10,
            disciplineScore = 84,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            hourOfDay = 2,
            minuteOfHour = 0
        )
        assertEquals(LeaderboardLeague.CORE, midFocus.league)
        assertTrue(midFocus.userEntry.position < lowFocus.userEntry.position)
        assertEquals(5, midFocus.userEntry.position) // Behind top 4 Ideal peers (630, 570, 510, 450)
        assertEquals(6, midFocus.beatenCount)
        assertEquals(50, midFocus.minutesToOvertakeNext) // 450 - 400

        // Beat Core leader (Aarav S. 630m) -> automatically escalates into Apex Dedicated Cohort
        val escalated = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Ayaan",
            todayFocusMinutes = 650L,
            weeklyFocusMinutes = 4500L,
            currentStreakDays = 30,
            disciplineScore = 95,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            hourOfDay = 2,
            minuteOfHour = 0
        )
        assertEquals(LeaderboardLeague.ELITE, escalated.league)
        assertTrue(escalated.coreBoardConquered)
        assertEquals(11, escalated.totalCompetitors) // 10 Elite peers + User
        assertEquals("ELITE CONTENDER", escalated.paceBandLabel)
        assertTrue(escalated.entries.any { it.id == "elite_ishaan" && it.focusMinutes == 870 })

        // Beat even top Elite aspirant (870m) -> APEX LEADER
        val apexFocus = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Ayaan",
            todayFocusMinutes = 900L,
            weeklyFocusMinutes = 6100L,
            currentStreakDays = 60,
            disciplineScore = 99,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            hourOfDay = 2,
            minuteOfHour = 0
        )
        assertEquals(LeaderboardLeague.ELITE, apexFocus.league)
        assertEquals(1, apexFocus.userEntry.position)
        assertEquals("APEX LEADER", apexFocus.paceBandLabel)
        assertEquals(10, apexFocus.beatenCount)
        assertNull(apexFocus.nextRival)
        assertNull(apexFocus.minutesToOvertakeNext)
    }

    @Test
    fun peerFiltersIsolateIdealAndMixedCompetitorsAccurately() {
        val idealOnly = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Scholar",
            todayFocusMinutes = 180L,
            weeklyFocusMinutes = 1200L,
            currentStreakDays = 5,
            disciplineScore = 74,
            period = LeaderboardPeriod.WEEKLY,
            filter = LeaderboardPeerFilter.IDEAL
        )
        assertEquals(6, idealOnly.totalCompetitors) // 5 Core Ideal + User
        assertEquals(5, idealOnly.idealCount)
        assertEquals(0, idealOnly.mixedCount)
        assertTrue(idealOnly.entries.all { it.isUser || it.tier == StudentArchetypeTier.IDEAL })

        val mixedOnly = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Scholar",
            todayFocusMinutes = 180L,
            weeklyFocusMinutes = 1800L,
            currentStreakDays = 5,
            disciplineScore = 74,
            period = LeaderboardPeriod.WEEKLY,
            filter = LeaderboardPeerFilter.MIXED
        )
        assertEquals(6, mixedOnly.totalCompetitors) // 5 Core Mixed + User
        assertEquals(0, mixedOnly.idealCount)
        assertEquals(5, mixedOnly.mixedCount)
        assertEquals(2, mixedOnly.userEntry.position) // Behind Rohan V. (2210m), ahead of Ananya (1720m)
        assertTrue(mixedOnly.entries.all { it.isUser || it.tier == StudentArchetypeTier.MIXED })
    }

    @Test
    fun threeAmResetZerosDailyProgressAndScalesThroughTwoAm() {
        val atResetThreeAm = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Scholar",
            todayFocusMinutes = 0L,
            weeklyFocusMinutes = 0L,
            currentStreakDays = 1,
            disciplineScore = 50,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            hourOfDay = 3,
            minuteOfHour = 15,
            studyDayNumber = 120
        )
        assertEquals(0f, StudyLeaderboardEngine.computeDayProgressFraction(3, 0), 0.0001f)
        assertTrue(atResetThreeAm.entries.all { it.focusMinutes == 0 })

        val morning = StudyLeaderboardEngine.computeDayProgressFraction(hourOfDay = 7, minuteOfHour = 0)
        val afternoon = StudyLeaderboardEngine.computeDayProgressFraction(hourOfDay = 14, minuteOfHour = 30)
        val lateNight = StudyLeaderboardEngine.computeDayProgressFraction(hourOfDay = 2, minuteOfHour = 0)

        assertTrue(morning in 0.1f..0.25f)
        assertTrue(afternoon > morning)
        assertEquals(1f, lateNight, 0.0001f)
    }

    @Test
    fun compactWindowAlwaysContainsLeaderAndUserAndAdjacentRivals() {
        val snapshot = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Scholar",
            todayFocusMinutes = 200L,
            weeklyFocusMinutes = 1400L,
            currentStreakDays = 7,
            disciplineScore = 75,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            hourOfDay = 2,
            minuteOfHour = 0
        )
        val compactIds = snapshot.compactEntries.map { it.id }.toSet()
        assertTrue(snapshot.entries.first().id in compactIds)
        assertTrue(snapshot.userEntry.id in compactIds)
        snapshot.nextRival?.let { assertTrue(it.id in compactIds) }
        assertTrue(snapshot.compactEntries.size <= 5)
    }

    @Test
    fun hourlyFeedingAdvancesIdealAndMixedPeersAcrossHours() {
        val morning = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Scholar",
            todayFocusMinutes = 100L,
            weeklyFocusMinutes = 700L,
            currentStreakDays = 4,
            disciplineScore = 70,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            hourOfDay = 8,
            minuteOfHour = 15,
            studyDayNumber = 120
        )
        val evening = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Scholar",
            todayFocusMinutes = 100L,
            weeklyFocusMinutes = 700L,
            currentStreakDays = 4,
            disciplineScore = 70,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            hourOfDay = 19,
            minuteOfHour = 15,
            studyDayNumber = 120
        )

        val aaravMorning = morning.entries.first { it.id == "ideal_aarav" }
        val aaravEvening = evening.entries.first { it.id == "ideal_aarav" }
        val rohanMorning = morning.entries.first { it.id == "mixed_rohan" }
        val rohanEvening = evening.entries.first { it.id == "mixed_rohan" }

        assertTrue(aaravEvening.focusMinutes > aaravMorning.focusMinutes)
        assertTrue(rohanEvening.focusMinutes > rohanMorning.focusMinutes)
        assertTrue(aaravEvening.lastHourDeltaMinutes > 0)
        assertEquals("19:00", evening.feedHourLabel)
        assertEquals(45, evening.nextFeedInMinutes)
    }

    @Test
    fun zeroRankTerminologyOrAirRankMentionsAppearAnywhereInBoard() {
        val cohorts = listOf(
            StudyLeaderboardEngine.buildSnapshot(
                userDisplayName = "Aashish",
                todayFocusMinutes = 150L,
                weeklyFocusMinutes = 1000L,
                currentStreakDays = 5,
                disciplineScore = 72,
                hourOfDay = 21,
                minuteOfHour = 0
            ),
            StudyLeaderboardEngine.buildSnapshot(
                userDisplayName = "Aashish",
                todayFocusMinutes = 700L,
                weeklyFocusMinutes = 5000L,
                currentStreakDays = 40,
                disciplineScore = 96,
                hourOfDay = 2,
                minuteOfHour = 0
            )
        )
        val forbidden = listOf("rank", "#", "air")
        for (snapshot in cohorts) {
            val texts = buildList {
                add(snapshot.league.title)
                add(snapshot.league.badgeLabel)
                add(snapshot.paceBandLabel)
                snapshot.entries.forEach {
                    add(it.displayName)
                    add(it.initials)
                    add(it.archetypeTag)
                    add(it.tier.badgeLabel)
                }
            }
            for (t in texts) {
                val lower = t.lowercase()
                forbidden.forEach { word ->
                    assertFalse("Unexpected '$word' in '$t'", lower.contains(word))
                }
            }
        }
    }

    @Test
    fun userLastHourFocusComputesRealOverlapAndPopulatesUserEntry() {
        val tz = java.util.TimeZone.getTimeZone("UTC")
        val nowMs = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 27, 15, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val oneMin = 60_000L
        val todayIso = com.example.analytics.StudyDayClock.todayStudyIso(nowMs, tz)

        val sessions = listOf(
            // Fully inside trailing 60m window (14:50 -> 15:10 = 20m active)
            com.example.data.FocusSession(
                id = "full_in_window",
                startedAtMillis = nowMs - 40 * oneMin,
                endedAtMillis = nowMs - 20 * oneMin,
                activeDurationSeconds = 20 * 60L,
                status = com.example.data.FocusSession.STATUS_COMPLETED,
                dateIso = todayIso
            ),
            // Partially overlaps window (14:00 -> 15:00 = 60m span, 30m inside 14:30..15:30)
            com.example.data.FocusSession(
                id = "partial_overlap",
                startedAtMillis = nowMs - 90 * oneMin,
                endedAtMillis = nowMs - 30 * oneMin,
                activeDurationSeconds = 60 * 60L,
                status = com.example.data.FocusSession.STATUS_COMPLETED_EARLY,
                dateIso = todayIso
            ),
            // Abandoned session inside window must be ignored
            com.example.data.FocusSession(
                id = "abandoned_ignored",
                startedAtMillis = nowMs - 15 * oneMin,
                endedAtMillis = nowMs - 5 * oneMin,
                activeDurationSeconds = 10 * 60L,
                status = com.example.data.FocusSession.STATUS_ABANDONED,
                dateIso = todayIso
            ),
            // Older session outside window (12:00 -> 12:45) must be ignored
            com.example.data.FocusSession(
                id = "older_outside",
                startedAtMillis = nowMs - 210 * oneMin,
                endedAtMillis = nowMs - 165 * oneMin,
                activeDurationSeconds = 45 * 60L,
                status = com.example.data.FocusSession.STATUS_COMPLETED,
                dateIso = todayIso
            )
        )

        val userHourly = StudyLeaderboardEngine.computeUserLastHourFocusMinutes(sessions, nowMs, tz)
        assertEquals(50, userHourly)

        // Check 03:00 AM reset clips trailing hour so pre-reset work does not bleed in
        val justAfterResetMs = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 27, 3, 20, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val preResetSession = listOf(
            com.example.data.FocusSession(
                id = "pre_reset",
                startedAtMillis = justAfterResetMs - 50 * oneMin, // 02:30 AM
                endedAtMillis = justAfterResetMs - 25 * oneMin,   // 02:55 AM (before 03:00 AM)
                activeDurationSeconds = 25 * 60L,
                status = com.example.data.FocusSession.STATUS_COMPLETED
            )
        )
        assertEquals(0, StudyLeaderboardEngine.computeUserLastHourFocusMinutes(preResetSession, justAfterResetMs, tz))

        // Verify user entry receives lastHourDeltaMinutes in snapshot
        val snapshot = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = "Aashish",
            todayFocusMinutes = 180L,
            weeklyFocusMinutes = 900L,
            currentStreakDays = 7,
            disciplineScore = 82,
            userLastHourFocusMinutes = userHourly,
            hourOfDay = 15,
            minuteOfHour = 30
        )
        assertEquals(50, snapshot.userEntry.lastHourDeltaMinutes)
    }
}
