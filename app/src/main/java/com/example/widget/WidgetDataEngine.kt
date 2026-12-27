package com.example.widget

import com.example.analytics.LeaderboardEntry
import com.example.analytics.LeaderboardPeerFilter
import com.example.analytics.LeaderboardPeriod
import com.example.analytics.StudentArchetypeTier
import com.example.analytics.StudyDayClock
import com.example.analytics.StudyLeaderboardEngine
import com.example.analytics.StudyLeaderboardSnapshot
import com.example.analytics.SubjectChartRange
import com.example.analytics.SubjectDailyBar
import com.example.analytics.SubjectStudyAnalyticsEngine
import com.example.data.FocusSession
import java.util.Calendar
import java.util.TimeZone

/**
 * Goal outline glow state for the Z-black widgets:
 * - [NOT_STUDIED_RED]: 0 focus minutes logged today -> Red outline glow
 * - [MID_PROGRESS_YELLOW]: > 0 focus minutes logged today, below daily goal -> Yellow outline glow
 * - [GOAL_MET_GREEN]: today focus minutes >= daily target -> Green outline glow
 */
enum class StudyGoalGlowState {
    NOT_STUDIED_RED,
    MID_PROGRESS_YELLOW,
    GOAL_MET_GREEN
}

data class StudyGraphWidgetData(
    val goalState: StudyGoalGlowState,
    val streakDays: Int,
    val todayFocusMinutes: Long,
    val dailyTargetMinutes: Long,
    val bars7Days: List<SubjectDailyBar>
)

data class FocusTimeWidgetData(
    val goalState: StudyGoalGlowState,
    val todayFocusMinutes: Long,
    val dailyTargetMinutes: Long,
    val streakDays: Int,
    val isTimerRunning: Boolean,
    val isTimerPaused: Boolean,
    val activeSubjectLabel: String = "",
    val activeRemainingSeconds: Int = 0
)

data class LeaderboardWidgetData(
    val snapshot: StudyLeaderboardSnapshot,
    val displayRows: List<LeaderboardEntry>,
    val goalState: StudyGoalGlowState,
    val feedBadgeText: String,
    val paceHeadline: String,
    val gapSubtitle: String
)

/**
 * Pure-JVM computation engine powering all three Regeneration home-screen widgets:
 * 1) Z-black Study Graph + Streak + Goal Glow State
 * 2) Hourly-feeding Ideal + Mixed Leaderboard (rank-free labels & 3:00 AM reset)
 * 3) Compact Small Focus Time Widget
 */
object WidgetDataEngine {

    fun evaluateGoalGlowState(
        todayFocusMinutes: Long,
        dailyTargetMinutes: Long
    ): StudyGoalGlowState {
        val safeToday = todayFocusMinutes.coerceAtLeast(0L)
        val safeTarget = dailyTargetMinutes.coerceAtLeast(15L)
        return when {
            safeToday <= 0L -> StudyGoalGlowState.NOT_STUDIED_RED
            safeToday >= safeTarget -> StudyGoalGlowState.GOAL_MET_GREEN
            else -> StudyGoalGlowState.MID_PROGRESS_YELLOW
        }
    }

    fun computeStudyStreakDays(
        sessions: List<FocusSession>,
        profileStreakFloor: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        fun isoForOffset(offsetDays: Int): String =
            StudyDayClock.studyDateIsoOffset(offsetDays, nowMillis, timeZone)

        val todayIso = isoForOffset(0)
        val yesterdayIso = isoForOffset(-1)
        val completedDates = sessions
            .asSequence()
            .filter { it.isCompletedForAnalytics() && it.effectiveActiveSeconds() > 0L }
            .map { it.dateIso }
            .filter { it.isNotBlank() }
            .toSet()

        var computed = 0
        val startOffset = when {
            todayIso in completedDates -> 0
            yesterdayIso in completedDates -> -1
            else -> 1
        }
        if (startOffset <= 0) {
            var off = startOffset
            while (isoForOffset(off) in completedDates && computed < 365) {
                computed++
                off--
            }
        }
        return maxOf(profileStreakFloor.coerceAtLeast(0), computed)
    }

    fun buildStudyGraphWidgetData(
        sessions: List<FocusSession>,
        dailyTargetMinutes: Long,
        profileStreakFloor: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): StudyGraphWidgetData {
        val subjectData = SubjectStudyAnalyticsEngine.compute(
            sessions = sessions,
            nowMillis = nowMillis,
            timeZone = timeZone
        )
        val bars7 = subjectData.barsFor(SubjectChartRange.SEVEN_DAYS)
        val todayIso = subjectData.todayIso
        val todayMinutes = sessions
            .asSequence()
            .filter { it.isCompletedForAnalytics() && it.dateIso == todayIso }
            .sumOf { it.effectiveActiveMinutes() }
        val streakDays = computeStudyStreakDays(
            sessions = sessions,
            profileStreakFloor = profileStreakFloor,
            nowMillis = nowMillis,
            timeZone = timeZone
        )
        val safeTarget = dailyTargetMinutes.coerceAtLeast(15L)
        return StudyGraphWidgetData(
            goalState = evaluateGoalGlowState(todayMinutes, safeTarget),
            streakDays = streakDays,
            todayFocusMinutes = todayMinutes,
            dailyTargetMinutes = safeTarget,
            bars7Days = bars7
        )
    }

    fun buildFocusTimeWidgetData(
        sessions: List<FocusSession>,
        dailyTargetMinutes: Long,
        profileStreakFloor: Int = 0,
        isTimerRunning: Boolean = false,
        isTimerPaused: Boolean = false,
        activeSubjectLabel: String = "",
        activeRemainingSeconds: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): FocusTimeWidgetData {
        val todayIso = StudyDayClock.todayStudyIso(nowMillis, timeZone)
        val todayMinutes = sessions
            .asSequence()
            .filter { it.isCompletedForAnalytics() && it.dateIso == todayIso }
            .sumOf { it.effectiveActiveMinutes() }
        val safeTarget = dailyTargetMinutes.coerceAtLeast(15L)
        val streakDays = computeStudyStreakDays(
            sessions = sessions,
            profileStreakFloor = profileStreakFloor,
            nowMillis = nowMillis,
            timeZone = timeZone
        )
        return FocusTimeWidgetData(
            goalState = evaluateGoalGlowState(todayMinutes, safeTarget),
            todayFocusMinutes = todayMinutes,
            dailyTargetMinutes = safeTarget,
            streakDays = streakDays,
            isTimerRunning = isTimerRunning,
            isTimerPaused = isTimerPaused,
            activeSubjectLabel = activeSubjectLabel,
            activeRemainingSeconds = activeRemainingSeconds.coerceAtLeast(0)
        )
    }

    /**
     * Selects up to [maxRows] rows for the compact leaderboard widget, guaranteeing:
     * - Top pace-setter (dedicated Ideal peer)
     * - At least one Mixed peer
     * - User row ("YOU") + immediate rival ahead/behind
     */
    fun selectLeaderboardWidgetRows(
        snapshot: StudyLeaderboardSnapshot,
        maxRows: Int = 5
    ): List<LeaderboardEntry> {
        val all = snapshot.entries
        if (all.size <= maxRows) return all

        val selectedIds = linkedSetOf<String>()
        all.firstOrNull()?.let { selectedIds.add(it.id) }
        all.firstOrNull { it.tier == StudentArchetypeTier.MIXED }?.let { selectedIds.add(it.id) }

        val userIdx = (snapshot.userEntry.position - 1).coerceIn(0, all.lastIndex)
        if (userIdx - 1 >= 0) selectedIds.add(all[userIdx - 1].id)
        selectedIds.add(snapshot.userEntry.id)
        if (userIdx + 1 < all.size) selectedIds.add(all[userIdx + 1].id)

        for (entry in all) {
            if (selectedIds.size >= maxRows) break
            selectedIds.add(entry.id)
        }
        return all.filter { it.id in selectedIds }.take(maxRows)
    }

    fun buildLeaderboardWidgetData(
        userDisplayName: String,
        sessions: List<FocusSession>,
        dailyTargetMinutes: Long,
        profileStreakFloor: Int = 0,
        disciplineScore: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): LeaderboardWidgetData {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val studyDayNum = StudyDayClock.studyDayNumber(nowMillis, timeZone)

        val todayIso = StudyDayClock.studyDateIsoOffset(0, nowMillis, timeZone)
        val last7Isos = (-6..0).map { StudyDayClock.studyDateIsoOffset(it, nowMillis, timeZone) }.toSet()
        val completed = sessions.filter { it.isCompletedForAnalytics() }
        val todayMinutes = completed.filter { it.dateIso == todayIso }.sumOf { it.effectiveActiveMinutes() }
        val weeklyMinutes = completed.filter { it.dateIso in last7Isos }.sumOf { it.effectiveActiveMinutes() }
        val streakDays = computeStudyStreakDays(
            sessions = sessions,
            profileStreakFloor = profileStreakFloor,
            nowMillis = nowMillis,
            timeZone = timeZone
        )

        val userLastHourMinutes = StudyLeaderboardEngine.computeUserLastHourFocusMinutes(
            sessions = completed,
            nowMillis = nowMillis,
            timeZone = timeZone
        )

        val snapshot = StudyLeaderboardEngine.buildSnapshot(
            userDisplayName = userDisplayName,
            todayFocusMinutes = todayMinutes,
            weeklyFocusMinutes = weeklyMinutes,
            currentStreakDays = streakDays,
            disciplineScore = disciplineScore,
            period = LeaderboardPeriod.TODAY,
            filter = LeaderboardPeerFilter.ALL,
            userLastHourFocusMinutes = userLastHourMinutes,
            hourOfDay = hour,
            minuteOfHour = minute,
            studyDayNumber = studyDayNum
        )

        val displayRows = selectLeaderboardWidgetRows(snapshot, maxRows = 5)
        val goalState = evaluateGoalGlowState(todayMinutes, dailyTargetMinutes)

        val nextRival = snapshot.nextRival
        val gapMin = snapshot.minutesToOvertakeNext
        val gapSubtitle = when {
            nextRival == null && snapshot.coreBoardConquered ->
                "Apex pace • Ahead of ${snapshot.beatenCount} elite peers"
            nextRival == null ->
                "Setting pace ahead of ${snapshot.beatenCount} peers"
            gapMin != null && gapMin > 0 ->
                "${formatCompactMinutes(gapMin)} behind ${nextRival.displayName}"
            else -> "Matched with ${nextRival.displayName}"
        }

        val feedBadge = if (snapshot.coreBoardConquered) {
            "ELITE • ${snapshot.feedHourLabel}"
        } else {
            "1H FEED • ${snapshot.feedHourLabel}"
        }

        return LeaderboardWidgetData(
            snapshot = snapshot,
            displayRows = displayRows,
            goalState = goalState,
            feedBadgeText = feedBadge,
            paceHeadline = "${snapshot.paceBandLabel} • ${snapshot.beatenCount} ahead",
            gapSubtitle = gapSubtitle
        )
    }

    fun formatCompactMinutes(minutes: Int): String {
        val safe = minutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h <= 0 -> "${m}m"
            m == 0 -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }
}
