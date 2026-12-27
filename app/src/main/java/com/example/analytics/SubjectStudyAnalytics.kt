package com.example.analytics

import com.example.data.FocusSession
import com.example.data.StudySubject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class SubjectChartRange(val label: String) {
    TODAY("Today"),
    SEVEN_DAYS("Last 7 Days"),
    THIRTY_DAYS("Last 30 Days")
}

enum class SubjectHistoryPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

data class SubjectDailyBar(
    val dateIso: String,
    val dayLabel: String,
    val shortDateLabel: String,
    val physicsSeconds: Long = 0L,
    val chemistrySeconds: Long = 0L,
    val botanySeconds: Long = 0L,
    val zoologySeconds: Long = 0L,
    val sessionCount: Int = 0
) {
    val totalSeconds: Long
        get() = physicsSeconds + chemistrySeconds + botanySeconds + zoologySeconds

    val totalHours: Float
        get() = totalSeconds / 3600f

    fun secondsFor(subject: StudySubject): Long = when (subject) {
        StudySubject.PHYSICS -> physicsSeconds
        StudySubject.CHEMISTRY -> chemistrySeconds
        StudySubject.BOTANY -> botanySeconds
        StudySubject.ZOOLOGY -> zoologySeconds
    }

    fun hoursFor(subject: StudySubject): Float = secondsFor(subject) / 3600f
}

data class SubjectBreakdownItem(
    val subject: StudySubject,
    val durationSeconds: Long,
    val sessionCount: Int,
    val sharePercent: Int
)

data class SubjectBreakdownSummary(
    val totalSeconds: Long = 0L,
    val physicsSeconds: Long = 0L,
    val chemistrySeconds: Long = 0L,
    val botanySeconds: Long = 0L,
    val zoologySeconds: Long = 0L,
    val totalSessions: Int = 0,
    val items: List<SubjectBreakdownItem> = StudySubject.entries.map {
        SubjectBreakdownItem(it, 0L, 0, 0)
    }
) {
    fun secondsFor(subject: StudySubject): Long = when (subject) {
        StudySubject.PHYSICS -> physicsSeconds
        StudySubject.CHEMISTRY -> chemistrySeconds
        StudySubject.BOTANY -> botanySeconds
        StudySubject.ZOOLOGY -> zoologySeconds
    }

    fun percentFor(subject: StudySubject): Int =
        items.firstOrNull { it.subject == subject }?.sharePercent ?: 0
}

data class ChapterStudyDuration(
    val chapterId: String,
    val chapterName: String,
    val subject: StudySubject,
    val totalSeconds: Long,
    val sessionCount: Int
)

data class SubjectPeriodRecord(
    val key: String,
    val label: String,
    val subtitle: String,
    val summary: SubjectBreakdownSummary
)

data class SubjectStudyAnalyticsData(
    val todayIso: String = "",
    val todaySummary: SubjectBreakdownSummary = SubjectBreakdownSummary(),
    val weeklySummary: SubjectBreakdownSummary = SubjectBreakdownSummary(),
    val monthlySummary: SubjectBreakdownSummary = SubjectBreakdownSummary(),
    val allTimeSummary: SubjectBreakdownSummary = SubjectBreakdownSummary(),
    val todayBars: List<SubjectDailyBar> = emptyList(),
    val last7DaysBars: List<SubjectDailyBar> = emptyList(),
    val last30DaysBars: List<SubjectDailyBar> = emptyList(),
    val dailyHistory: List<SubjectPeriodRecord> = emptyList(),
    val weeklyHistory: List<SubjectPeriodRecord> = emptyList(),
    val monthlyHistory: List<SubjectPeriodRecord> = emptyList(),
    val chapterDurations: List<ChapterStudyDuration> = emptyList(),
    val classifiedSessions: List<FocusSession> = emptyList(),
    val availableDateIsos: List<String> = emptyList()
) {
    fun barsFor(range: SubjectChartRange): List<SubjectDailyBar> = when (range) {
        SubjectChartRange.TODAY -> todayBars
        SubjectChartRange.SEVEN_DAYS -> last7DaysBars
        SubjectChartRange.THIRTY_DAYS -> last30DaysBars
    }
}

object SubjectStudyFormatters {
    fun formatDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        if (safe == 0L) return "0m"
        if (safe < 60L) return "${safe}s"
        val totalMinutes = safe / 60L
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours <= 0L -> "${mins}m"
            mins == 0L -> "${hours}h"
            else -> "${hours}h ${mins}m"
        }
    }

    fun formatDurationPrecise(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        if (safe == 0L) return "0m"
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return when {
            hours > 0L -> "${hours}h ${mins}m"
            mins > 0L && secs > 0L -> "${mins}m ${secs}s"
            mins > 0L -> "${mins}m"
            else -> "${secs}s"
        }
    }

    fun formatHoursAxis(hours: Float): String {
        if (hours <= 0.001f) return "0h"
        val rounded = (hours * 10f).roundToInt() / 10f
        return if (rounded % 1f == 0f) {
            "${rounded.toInt()}h"
        } else {
            String.format(Locale.US, "%.1fh", rounded)
        }
    }
}

/**
 * Pure JVM subject-wise study analytics engine.
 *
 * Strict accuracy guarantees:
 * 1. Only COMPLETED focus sessions classified under PHYSICS, CHEMISTRY, BOTANY, or ZOOLOGY enter analytics.
 * 2. Unclassified ("GENERAL", blank, "BIOLOGY") or ABANDONED sessions are excluded.
 * 3. Every daily, weekly, monthly, and summary total equals the exact sum of its four subject components.
 * 4. Zero fabricated, estimated, or screen-time-derived figures are ever introduced.
 */
object SubjectStudyAnalyticsEngine {

    fun compute(
        sessions: List<FocusSession>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): SubjectStudyAnalyticsData {
        val monthLabelFmt = SimpleDateFormat("MMMM yyyy", Locale.US).apply { this.timeZone = timeZone }

        fun dateIsoForOffset(offsetDays: Int): String =
            StudyDayClock.studyDateIsoOffset(offsetDays, nowMillis, timeZone)

        fun dayLabelForOffset(offsetDays: Int): String =
            StudyDayClock.studyDayShortLabel(offsetDays, nowMillis, timeZone)

        fun shortDateForOffset(offsetDays: Int): String =
            StudyDayClock.studyShortDateLabel(offsetDays, nowMillis, timeZone)

        val todayIso = dateIsoForOffset(0)

        // Strictly completed (including manual early finishes), classified 4-subject sessions with real positive active duration
        val classified = sessions
            .filter { session ->
                session.isCompletedForAnalytics() &&
                    StudySubject.fromKeyOrNull(session.subjectTag) != null &&
                    session.effectiveActiveSeconds() > 0L
            }
            .sortedByDescending { session ->
                when {
                    session.startedAtMillis > 0L -> session.startedAtMillis
                    session.endedAtMillis > 0L -> session.endedAtMillis
                    else -> (session.createdAt?.seconds ?: 0L) * 1000L
                }
            }

        val sessionsByDate = classified.groupBy { it.dateIso }

        fun buildBar(offset: Int): SubjectDailyBar {
            val iso = dateIsoForOffset(offset)
            val list = sessionsByDate[iso].orEmpty()
            var phy = 0L
            var chem = 0L
            var bot = 0L
            var zoo = 0L
            for (s in list) {
                val sec = s.effectiveActiveSeconds()
                when (StudySubject.fromKeyOrNull(s.subjectTag)) {
                    StudySubject.PHYSICS -> phy += sec
                    StudySubject.CHEMISTRY -> chem += sec
                    StudySubject.BOTANY -> bot += sec
                    StudySubject.ZOOLOGY -> zoo += sec
                    null -> Unit
                }
            }
            return SubjectDailyBar(
                dateIso = iso,
                dayLabel = dayLabelForOffset(offset),
                shortDateLabel = shortDateForOffset(offset),
                physicsSeconds = phy,
                chemistrySeconds = chem,
                botanySeconds = bot,
                zoologySeconds = zoo,
                sessionCount = list.size
            )
        }

        val todayBar = buildBar(0)
        val last7DaysBars = (-6..0).map { buildBar(it) }
        val last30DaysBars = (-29..0).map { buildBar(it) }

        val last7IsoSet = last7DaysBars.map { it.dateIso }.toSet()
        val last30IsoSet = last30DaysBars.map { it.dateIso }.toSet()

        val todaySummary = summarize(sessionsByDate[todayIso].orEmpty())
        val weeklySummary = summarize(classified.filter { it.dateIso in last7IsoSet })
        val monthlySummary = summarize(classified.filter { it.dateIso in last30IsoSet })
        val allTimeSummary = summarize(classified)

        // Daily history (newest first, dates with recorded study sessions)
        val availableDates = sessionsByDate.keys
            .filter { it.isNotBlank() }
            .sortedDescending()

        val dailyHistory = availableDates.map { iso ->
            val list = sessionsByDate[iso].orEmpty()
            val label = if (iso == todayIso) "Today ($iso)" else iso
            SubjectPeriodRecord(
                key = iso,
                label = label,
                subtitle = "${list.size} session${if (list.size == 1) "" else "s"}",
                summary = summarize(list)
            )
        }

        // Weekly history (rolling 7-day blocks going back 8 weeks, only non-empty weeks shown)
        val weeklyHistory = (0..7).mapNotNull { weekIdx ->
            val endOff = -(weekIdx * 7)
            val startOff = endOff - 6
            val isoRange = (startOff..endOff).map { dateIsoForOffset(it) }.toSet()
            val weekSessions = classified.filter { it.dateIso in isoRange }
            if (weekSessions.isEmpty()) return@mapNotNull null
            val startLabel = shortDateForOffset(startOff)
            val endLabel = shortDateForOffset(endOff)
            val title = if (weekIdx == 0) "This Week" else if (weekIdx == 1) "Last Week" else "$startLabel – $endLabel"
            SubjectPeriodRecord(
                key = "week_$weekIdx",
                label = title,
                subtitle = "$startLabel – $endLabel • ${weekSessions.size} sessions",
                summary = summarize(weekSessions)
            )
        }

        // Monthly history grouped by yyyy-MM
        val sessionsByMonth = classified
            .filter { it.dateIso.length >= 7 }
            .groupBy { it.dateIso.substring(0, 7) }
        val monthlyHistory = sessionsByMonth.keys.sortedDescending().map { ym ->
            val list = sessionsByMonth[ym].orEmpty()
            val parsedLabel = try {
                val parsed = SimpleDateFormat("yyyy-MM", Locale.US).apply { this.timeZone = timeZone }.parse(ym)
                if (parsed != null) monthLabelFmt.format(parsed) else ym
            } catch (_: Exception) {
                ym
            }
            SubjectPeriodRecord(
                key = ym,
                label = parsedLabel,
                subtitle = "${list.size} session${if (list.size == 1) "" else "s"}",
                summary = summarize(list)
            )
        }

        // Chapter-wise study durations where chapter tracking exists
        val chapterGroups = classified
            .filter { it.chapterId.isNotBlank() || it.chapterName.isNotBlank() }
            .groupBy { session ->
                val subj = StudySubject.fromKeyOrNull(session.subjectTag)!!
                val key = session.chapterId.ifBlank { session.chapterName.trim().lowercase(Locale.US) }
                subj.key + "|" + key
            }

        val chapterDurations = chapterGroups.values.mapNotNull { group ->
            val first = group.firstOrNull() ?: return@mapNotNull null
            val subj = StudySubject.fromKeyOrNull(first.subjectTag) ?: return@mapNotNull null
            val displayName = first.chapterName.ifBlank { first.chapterId }
            ChapterStudyDuration(
                chapterId = first.chapterId.ifBlank { displayName },
                chapterName = displayName,
                subject = subj,
                totalSeconds = group.sumOf { it.effectiveActiveSeconds() },
                sessionCount = group.size
            )
        }.sortedByDescending { it.totalSeconds }

        return SubjectStudyAnalyticsData(
            todayIso = todayIso,
            todaySummary = todaySummary,
            weeklySummary = weeklySummary,
            monthlySummary = monthlySummary,
            allTimeSummary = allTimeSummary,
            todayBars = listOf(todayBar),
            last7DaysBars = last7DaysBars,
            last30DaysBars = last30DaysBars,
            dailyHistory = dailyHistory,
            weeklyHistory = weeklyHistory,
            monthlyHistory = monthlyHistory,
            chapterDurations = chapterDurations,
            classifiedSessions = classified,
            availableDateIsos = availableDates
        )
    }

    fun summarize(sessions: List<FocusSession>): SubjectBreakdownSummary {
        var phySec = 0L
        var chemSec = 0L
        var botSec = 0L
        var zooSec = 0L
        var phyCount = 0
        var chemCount = 0
        var botCount = 0
        var zooCount = 0

        for (s in sessions) {
            val sec = s.effectiveActiveSeconds()
            if (sec <= 0L) continue
            when (StudySubject.fromKeyOrNull(s.subjectTag)) {
                StudySubject.PHYSICS -> {
                    phySec += sec
                    phyCount++
                }
                StudySubject.CHEMISTRY -> {
                    chemSec += sec
                    chemCount++
                }
                StudySubject.BOTANY -> {
                    botSec += sec
                    botCount++
                }
                StudySubject.ZOOLOGY -> {
                    zooSec += sec
                    zooCount++
                }
                null -> Unit
            }
        }

        val totalSec = phySec + chemSec + botSec + zooSec
        val totalCount = phyCount + chemCount + botCount + zooCount

        val rawMap = listOf(
            Triple(StudySubject.PHYSICS, phySec, phyCount),
            Triple(StudySubject.CHEMISTRY, chemSec, chemCount),
            Triple(StudySubject.BOTANY, botSec, botCount),
            Triple(StudySubject.ZOOLOGY, zooSec, zooCount)
        )

        val percentages = computeExactPercentages(rawMap.map { it.second }, totalSec)
        val items = rawMap.mapIndexed { idx, (subject, sec, count) ->
            SubjectBreakdownItem(
                subject = subject,
                durationSeconds = sec,
                sessionCount = count,
                sharePercent = percentages[idx]
            )
        }

        return SubjectBreakdownSummary(
            totalSeconds = totalSec,
            physicsSeconds = phySec,
            chemistrySeconds = chemSec,
            botanySeconds = botSec,
            zoologySeconds = zooSec,
            totalSessions = totalCount,
            items = items
        )
    }

    /**
     * Largest-remainder method so non-empty subject percentages always sum to 100%
     * without rounding drift, while empty data returns all 0%.
     */
    private fun computeExactPercentages(values: List<Long>, total: Long): List<Int> {
        if (total <= 0L) return values.map { 0 }
        val exact = values.map { (it.toDouble() * 100.0) / total.toDouble() }
        val floors = exact.map { it.toInt() }.toMutableList()
        var remainder = 100 - floors.sum()
        val order = exact.indices.sortedByDescending { exact[it] - floors[it] }
        for (i in order) {
            if (remainder <= 0) break
            if (values[i] > 0L) {
                floors[i] = floors[i] + 1
                remainder--
            }
        }
        return floors
    }
}
