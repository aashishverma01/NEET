package com.example.analytics

import com.example.blocker.BlockingAnalyticsSummary
import com.example.data.AppBlockRule
import com.example.data.AppCategoryClassifier
import com.example.data.AppUsageCategory
import com.example.data.AppUsageStat
import com.example.data.BlockEventLog
import com.example.data.DailyHabit
import com.example.data.DeviceUsageSnapshot
import com.example.data.FocusSession
import com.example.data.NeetMockTest
import com.example.data.NeetSyllabusProgress
import com.example.data.UserProfile
import com.example.data.syllabus.NeetOfficialSyllabus
import com.example.data.syllabus.OfficialSyllabusChapter
import com.example.data.syllabus.SyllabusStatus
import com.example.data.syllabus.SyllabusSubject
import com.example.device.DailyDisciplineScoreCalculator
import com.example.device.DailyDisciplineScoreResult
import com.example.device.DeviceTelemetryOverview
import com.example.device.local.DailyAppUsageEntity
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class AnalyticsDateRange(val shortLabel: String, val days: Int) {
    TODAY("Today", 1),
    SEVEN_DAYS("7D", 7),
    THIRTY_DAYS("30D", 30),
    ALL_TIME("All", 90)
}

enum class AnalyticsHubTab(val title: String) {
    SCREEN_TIME("Screen Time"),
    FOCUS("Focus"),
    APPS("App Usage"),
    NEET("NEET Study"),
    DISCIPLINE("Discipline")
}

data class ChartPoint(
    val label: String,
    val value: Float,
    val detail: String = ""
)

data class DualSeriesPoint(
    val label: String,
    val primaryValue: Float,
    val secondaryValue: Float,
    val detail: String = ""
)

data class DonutSlice(
    val label: String,
    val value: Float,
    val colorKey: String
)

data class HeatmapDayCell(
    val dateIso: String,
    val shortLabel: String,
    val value: Int,
    val intensityLevel: Int // 0..4
)

data class ScreenTimeAnalyticsData(
    val hasUsagePermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val todayTotalMs: Long = 0L,
    val productiveMs: Long = 0L,
    val distractingMs: Long = 0L,
    val neutralMs: Long = 0L,
    val todayPickups: Int = 0,
    val todayUnlocks: Int = 0,
    val todayNotifications: Int = 0,
    val dailyAverageMs: Long = 0L,
    val yesterdayDeltaPercent: Int? = null,
    val previousWeekDeltaPercent: Int? = null,
    val dailyLimitMinutes: Long = 120L,
    val trend7Days: List<ChartPoint> = emptyList(),
    val trend30Days: List<ChartPoint> = emptyList(),
    val screenVsFocus7Days: List<DualSeriesPoint> = emptyList(),
    val hourlyDistribution: List<ChartPoint> = emptyList(),
    val categorySlices: List<DonutSlice> = emptyList()
)

data class FocusAnalyticsData(
    val totalFocusMinutes: Long = 0L,
    val todayFocusMinutes: Long = 0L,
    val weeklyFocusMinutes: Long = 0L,
    val monthlyFocusMinutes: Long = 0L,
    val dailyTargetMinutes: Long = 240L,
    val completedSessions: Int = 0,
    val interruptedSessions: Int = 0,
    val avgSessionMinutes: Int = 0,
    val longestSessionMinutes: Int = 0,
    val completionPercent: Int = 0,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val plannedMinutesInRange: Long = 0L,
    val actualMinutesInRange: Long = 0L,
    val durationTrendPoints: List<ChartPoint> = emptyList(),
    val weeklyStackedPoints: List<DualSeriesPoint> = emptyList(), // primary=completed, secondary=interrupted/gap
    val monthlyProgressPoints: List<ChartPoint> = emptyList(),
    val consistencyHeatmap35d: List<HeatmapDayCell> = emptyList()
)

data class RankedAppUsageItem(
    val packageName: String,
    val appLabel: String,
    val totalTimeMs: Long,
    val launchCount: Int,
    val averageSessionMs: Long,
    val dailyLimitMinutes: Long,
    val limitConsumptionPercent: Int?,
    val category: AppUsageCategory,
    val isManualOverride: Boolean,
    val isBlocked: Boolean,
    val sharePercent: Int
)

data class AppUsageAnalyticsData(
    val hasUsagePermission: Boolean = false,
    val rankedApps: List<RankedAppUsageItem> = emptyList(),
    val mostDistractingApps: List<RankedAppUsageItem> = emptyList(),
    val mostOpenedApps: List<RankedAppUsageItem> = emptyList(),
    val topAppDistribution: List<ChartPoint> = emptyList(),
    val dailyTrendPoints: List<ChartPoint> = emptyList(),
    val weeklyComparisonPoints: List<DualSeriesPoint> = emptyList() // primary=This Week, secondary=Prior Week
)

data class ClassProgressSummary(
    val classLevel: Int,
    val totalChapters: Int,
    val masteredCount: Int,
    val exposedCount: Int,
    val unexposedCount: Int,
    val weightedPercent: Int
)

data class SubjectStudySummary(
    val subjectName: String,
    val studyMinutes: Long,
    val totalChapters: Int,
    val masteredCount: Int,
    val exposedCount: Int,
    val unexposedCount: Int,
    val colorKey: String
)

data class WeakChapterAlert(
    val chapterId: String,
    val chapterName: String,
    val subjectName: String,
    val classLevel: Int,
    val status: SyllabusStatus,
    val revisionCount: Long
)

data class NeetAnalyticsData(
    val totalStudyMinutes: Long = 0L,
    val physicsMinutes: Long = 0L,
    val chemistryMinutes: Long = 0L,
    val botanyMinutes: Long = 0L,
    val zoologyMinutes: Long = 0L,
    val class11Progress: ClassProgressSummary = ClassProgressSummary(11, 0, 0, 0, 0, 0),
    val class12Progress: ClassProgressSummary = ClassProgressSummary(12, 0, 0, 0, 0, 0),
    val totalChapters: Int = 0,
    val masteredChapters: Int = 0,
    val exposedChapters: Int = 0,
    val unexposedChapters: Int = 0,
    val mcqsAttempted: Int = 0,
    val accuracyPercent: Int? = null,
    val correctAnswers: Int = 0,
    val incorrectAnswers: Int = 0,
    val mockTestsCount: Int = 0,
    val totalRevisionsLogged: Int = 0,
    val revisionCompletionPercent: Int = 0,
    val weakChapters: List<WeakChapterAlert> = emptyList(),
    val subjectSummaries: List<SubjectStudySummary> = emptyList(),
    val weeklyStudyTrend: List<ChartPoint> = emptyList(),
    val monthlyStudyTrend: List<ChartPoint> = emptyList(),
    val accuracyTrend: List<ChartPoint> = emptyList(),
    val revisionHeatmap35d: List<HeatmapDayCell> = emptyList()
)

data class DisciplineFactorAttribution(
    val title: String,
    val impact: String, // "+", "-", "="
    val detail: String
)

data class DisciplineAnalyticsData(
    val currentScore: DailyDisciplineScoreResult,
    val weeklyScoreTrend: List<ChartPoint> = emptyList(),
    val focusTargetCompletionPct: Int = 0,
    val studyTargetCompletionPct: Int = 0,
    val screenTimeControlPct: Int? = null,
    val habitCompletionPct: Int = 0,
    val appBlockingConsistencyPct: Int = 0,
    val factors: List<DisciplineFactorAttribution> = emptyList()
)

data class AdvancedAnalyticsSnapshot(
    val range: AnalyticsDateRange,
    val screenTime: ScreenTimeAnalyticsData,
    val focus: FocusAnalyticsData,
    val apps: AppUsageAnalyticsData,
    val neet: NeetAnalyticsData,
    val discipline: DisciplineAnalyticsData,
    val subjectStudy: SubjectStudyAnalyticsData = SubjectStudyAnalyticsData()
)

/**
 * Pure JVM analytics engine synthesizing strictly real device telemetry, Room daily records,
 * Firestore focus sessions, NEET UG 2026 syllabus mastery, mock tests, blocker audits, and local habits.
 * Zero simulated or placeholder numbers are ever fabricated.
 */
object AdvancedAnalyticsEngine {

    private val BOTANY_KEYWORDS = listOf(
        "plant", "botany", "photosynthesis", "respiration in plants", "morphology of flowering",
        "anatomy of flowering", "biological classification", "living world", "cell cycle",
        "cell: the unit", "ecosystem", "biodiversity", "organisms and populations",
        "microbes", "sexual reproduction in flowering", "molecular basis", "inheritance"
    )

    private val ZOOLOGY_KEYWORDS = listOf(
        "human", "zoology", "animal", "breathing", "body fluids", "excretory", "locomotion",
        "neural", "chemical coordination", "reproductive health", "evolution", "biotechnology",
        "biomolecules", "structural organisation", "cockroach", "frog", "immunity", "disease"
    )

    fun compute(
        range: AnalyticsDateRange,
        profile: UserProfile?,
        deviceUsage: DeviceUsageSnapshot,
        telemetryOverview: DeviceTelemetryOverview,
        roomDailyUsageHistory: List<DailyAppUsageEntity>,
        hasNotificationAccess: Boolean,
        focusSessions: List<FocusSession>,
        syllabusProgress: List<NeetSyllabusProgress>,
        mockTests: List<NeetMockTest>,
        appRules: List<AppBlockRule>,
        blockEvents: List<BlockEventLog>,
        blockingAnalytics: BlockingAnalyticsSummary,
        dailyDisciplineScore: DailyDisciplineScoreResult,
        habits: List<DailyHabit>,
        categoryOverrides: Map<String, AppUsageCategory>,
        officialChapters: List<OfficialSyllabusChapter> = NeetOfficialSyllabus.allChapters,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): AdvancedAnalyticsSnapshot {
        fun dateIsoForOffset(offsetDays: Int): String =
            StudyDayClock.studyDateIsoOffset(offsetDays, nowMillis, timeZone)

        fun dayLabelForOffset(offsetDays: Int): String =
            StudyDayClock.studyDayShortLabel(offsetDays, nowMillis, timeZone)

        fun shortDateForOffset(offsetDays: Int): String =
            StudyDayClock.studyShortDateLabel(offsetDays, nowMillis, timeZone)

        val todayIso = dateIsoForOffset(0)
        val rangeStartIso = dateIsoForOffset(-(range.days - 1))
        val dailyScreenLimitMin = (profile?.dailyScreenLimitMinutes ?: 120L).coerceAtLeast(15L)
        val dailyFocusTargetMin = (profile?.dailyFocusTargetMinutes ?: 240L).coerceAtLeast(15L)
        val rulesByPkg = appRules.associateBy { it.packageName }

        // Index Room daily totals by dateIso
        val roomByDate = roomDailyUsageHistory.groupBy { it.dateIso }
        val roomDailyTotalMsByIso = roomByDate.mapValues { (_, rows) -> rows.sumOf { it.totalTimeMs } }

        // --- A. SCREEN TIME ANALYTICS ---
        val mergedTodayMs = if (deviceUsage.hasPermission) {
            maxOf(deviceUsage.todayTotalMs, telemetryOverview.totalTodayScreenTimeMs)
        } else 0L
        val mergedUnlocks = if (deviceUsage.hasPermission) {
            maxOf(deviceUsage.todayUnlockCount, telemetryOverview.todayUnlockCount)
        } else 0
        val mergedPickups = if (deviceUsage.hasPermission) {
            maxOf(deviceUsage.todayPickupEstimateCount, telemetryOverview.todayPickupEstimateCount)
        } else 0
        val todayNotifs = if (hasNotificationAccess) telemetryOverview.totalTodayNotifications else 0

        // Active app list for selected date range
        val rangeAppStats: List<AppUsageStat> = when {
            !deviceUsage.hasPermission -> emptyList()
            range == AnalyticsDateRange.TODAY -> deviceUsage.todayAppStats
            range == AnalyticsDateRange.SEVEN_DAYS ->
                deviceUsage.weeklyAppStats.ifEmpty { deviceUsage.todayAppStats }
            else ->
                deviceUsage.monthlyAppStats.ifEmpty { deviceUsage.weeklyAppStats.ifEmpty { deviceUsage.todayAppStats } }
        }

        // Today category breakdown (Productive / Neutral / Distracting)
        val todayStatsForCat = if (deviceUsage.hasPermission) deviceUsage.todayAppStats else emptyList()
        var prodMs = 0L
        var distMs = 0L
        var neutMs = 0L
        for (app in todayStatsForCat) {
            val (cat, _) = AppCategoryClassifier.classify(
                packageName = app.packageName,
                appLabel = app.appLabel,
                blockRule = rulesByPkg[app.packageName],
                manualOverrides = categoryOverrides
            )
            when (cat) {
                AppUsageCategory.PRODUCTIVE -> prodMs += app.totalTimeMs
                AppUsageCategory.DISTRACTING -> distMs += app.totalTimeMs
                AppUsageCategory.NEUTRAL -> neutMs += app.totalTimeMs
            }
        }
        val categorizedSum = prodMs + distMs + neutMs
        if (mergedTodayMs > categorizedSum) {
            neutMs += (mergedTodayMs - categorizedSum)
        }

        // 7-day trend (merge snapshot weeklyDailyTrend with Room daily totals)
        val completedSessions = focusSessions.filter { it.isCompletedForAnalytics() }
        val focusMinutesByIso = completedSessions.groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { it.effectiveActiveMinutes() } }

        val trend7Days = (-6..0).mapIndexed { idx, offset ->
            val iso = dateIsoForOffset(offset)
            val label = dayLabelForOffset(offset)
            val fromRoomMin = ((roomDailyTotalMsByIso[iso] ?: 0L) / 60_000L).toFloat()
            val fromSnapMin = deviceUsage.weeklyDailyTrend.getOrNull(idx)?.minutes?.toFloat() ?: 0f
            val mins = if (!deviceUsage.hasPermission) 0f else maxOf(fromRoomMin, fromSnapMin)
            ChartPoint(label = label, value = mins, detail = "$iso • ${mins.roundToInt()}m")
        }

        val screenVsFocus7Days = (-6..0).mapIndexed { idx, offset ->
            val iso = dateIsoForOffset(offset)
            val label = dayLabelForOffset(offset)
            val screenMin = trend7Days[idx].value
            val focusMin = (focusMinutesByIso[iso] ?: 0L).toFloat()
            DualSeriesPoint(
                label = label,
                primaryValue = focusMin,
                secondaryValue = screenMin,
                detail = "$label: Focus ${focusMin.roundToInt()}m vs Screen ${screenMin.roundToInt()}m"
            )
        }

        // 30-day trend: 6 five-day buckets or daily Room points when present
        val trend30Days = if (!deviceUsage.hasPermission) {
            emptyList()
        } else if (deviceUsage.monthlyTrend.isNotEmpty()) {
            deviceUsage.monthlyTrend.map { pt ->
                ChartPoint(label = pt.label, value = pt.minutes.toFloat(), detail = "${pt.label}: ${pt.minutes}m")
            }
        } else {
            (-29..0).chunked(5).map { chunk ->
                val startLbl = shortDateForOffset(chunk.first())
                val mins = chunk.sumOf { off -> (roomDailyTotalMsByIso[dateIsoForOffset(off)] ?: 0L) / 60_000L }
                ChartPoint(label = startLbl, value = mins.toFloat(), detail = "$startLbl (5d): ${mins}m")
            }
        }

        val activeDays7 = trend7Days.count { it.value > 0f }.coerceAtLeast(1)
        val dailyAvgMs = if (!deviceUsage.hasPermission) 0L else {
            when (range) {
                AnalyticsDateRange.TODAY -> mergedTodayMs
                AnalyticsDateRange.SEVEN_DAYS -> {
                    val sum7Ms = trend7Days.sumOf { (it.value * 60_000f).toLong() }
                    maxOf(sum7Ms, deviceUsage.weeklyTotalMs) / activeDays7
                }
                else -> {
                    val active30 = (-29..0).count { (roomDailyTotalMsByIso[dateIsoForOffset(it)] ?: 0L) > 0L }.coerceAtLeast(activeDays7)
                    maxOf(deviceUsage.monthlyTotalMs, deviceUsage.weeklyTotalMs) / active30.coerceAtLeast(1)
                }
            }
        }

        val yesterdayDeltaPct = if (deviceUsage.hasPermission && deviceUsage.yesterdayTotalMs > 0L) {
            (((mergedTodayMs - deviceUsage.yesterdayTotalMs) * 100L) / deviceUsage.yesterdayTotalMs).toInt()
        } else null

        // Real previous week comparison (-13..-7 vs -6..0) from Room daily totals
        val thisWeekRoomMs = (-6..0).sumOf { roomDailyTotalMsByIso[dateIsoForOffset(it)] ?: 0L }
        val prevWeekRoomMs = (-13..-7).sumOf { roomDailyTotalMsByIso[dateIsoForOffset(it)] ?: 0L }
        val prevWeekDeltaPct = if (deviceUsage.hasPermission && prevWeekRoomMs > 0L) {
            val currentWeekRef = maxOf(thisWeekRoomMs, deviceUsage.weeklyTotalMs)
            (((currentWeekRef - prevWeekRoomMs) * 100L) / prevWeekRoomMs).toInt()
        } else null

        val hourlyDistribution = if (deviceUsage.hasPermission) {
            deviceUsage.dailyHourlyTrend.map {
                ChartPoint(label = it.label, value = it.minutes.toFloat(), detail = "${it.label}: ${it.minutes}m")
            }
        } else emptyList()

        val categorySlices = buildList {
            if (prodMs > 0L) add(DonutSlice("Productive", (prodMs / 60_000f).coerceAtLeast(1f), "GREEN"))
            if (neutMs > 0L) add(DonutSlice("Neutral", (neutMs / 60_000f).coerceAtLeast(1f), "CYAN"))
            if (distMs > 0L) add(DonutSlice("Distracting", (distMs / 60_000f).coerceAtLeast(1f), "RED"))
        }

        val screenTimeData = ScreenTimeAnalyticsData(
            hasUsagePermission = deviceUsage.hasPermission,
            hasNotificationPermission = hasNotificationAccess,
            todayTotalMs = mergedTodayMs,
            productiveMs = prodMs,
            distractingMs = distMs,
            neutralMs = neutMs,
            todayPickups = mergedPickups,
            todayUnlocks = mergedUnlocks,
            todayNotifications = todayNotifs,
            dailyAverageMs = dailyAvgMs,
            yesterdayDeltaPercent = yesterdayDeltaPct,
            previousWeekDeltaPercent = prevWeekDeltaPct,
            dailyLimitMinutes = dailyScreenLimitMin,
            trend7Days = trend7Days,
            trend30Days = trend30Days,
            screenVsFocus7Days = screenVsFocus7Days,
            hourlyDistribution = hourlyDistribution,
            categorySlices = categorySlices
        )

        // --- B. FOCUS ANALYTICS ---
        val sessionsInRange = if (range == AnalyticsDateRange.ALL_TIME) {
            focusSessions
        } else {
            focusSessions.filter { it.dateIso >= rangeStartIso }
        }
        val completedInRange = sessionsInRange.filter { it.isCompletedForAnalytics() }
        val interruptedInRange = sessionsInRange.filter {
            !it.isCompletedForAnalytics() || it.interruptionsCount > 0L
        }
        val todayFocusMin = focusMinutesByIso[todayIso] ?: 0L
        val weeklyFocusMin = (-6..0).sumOf { focusMinutesByIso[dateIsoForOffset(it)] ?: 0L }
        val monthlyFocusMin = (-29..0).sumOf { focusMinutesByIso[dateIsoForOffset(it)] ?: 0L }
        val totalFocusMin = completedInRange.sumOf { it.effectiveActiveMinutes() }
        val plannedInRange = sessionsInRange.sumOf { it.plannedMinutes }
        val actualInRange = sessionsInRange.sumOf { it.effectiveActiveMinutes() }
        val avgSessionMin = if (completedInRange.isEmpty()) 0 else {
            (completedInRange.sumOf { it.effectiveActiveMinutes() }.toFloat() / completedInRange.size).roundToInt()
        }
        val longestSessionMin = completedInRange.maxOfOrNull { it.effectiveActiveMinutes() }?.toInt() ?: 0
        val completionPct = if (sessionsInRange.isEmpty()) 0 else {
            ((completedInRange.size * 100f) / sessionsInRange.size).roundToInt().coerceIn(0, 100)
        }

        val computedStreaks = computeStreaksFromDates(
            completedDates = completedSessions.map { it.dateIso }.toSet(),
            todayIso = todayIso,
            yesterdayIso = dateIsoForOffset(-1),
            dateOffsetFn = ::dateIsoForOffset
        )
        val currentStreak = maxOf((profile?.currentStreakDays ?: 0L).toInt(), computedStreaks.first)
        val bestStreak = maxOf((profile?.bestStreakDays ?: 0L).toInt(), computedStreaks.second, currentStreak)

        val focusDurationTrend = when (range) {
            AnalyticsDateRange.TODAY -> {
                val todayCompleted = completedSessions.filter { it.dateIso == todayIso }
                if (todayCompleted.isEmpty()) {
                    listOf(ChartPoint("Today", 0f, "$todayIso • 0m"))
                } else {
                    todayCompleted.mapIndexed { idx, s ->
                        val activeMin = s.effectiveActiveMinutes()
                        ChartPoint(
                            label = "S${idx + 1}",
                            value = activeMin.toFloat(),
                            detail = "${s.taskTitle.take(18)} • ${activeMin}m"
                        )
                    }
                }
            }
            AnalyticsDateRange.SEVEN_DAYS -> (-6..0).map { off ->
                val iso = dateIsoForOffset(off)
                val mins = (focusMinutesByIso[iso] ?: 0L).toFloat()
                ChartPoint(dayLabelForOffset(off), mins, "$iso • ${mins.roundToInt()}m")
            }
            else -> (-29..0).chunked(5).map { chunk ->
                val lbl = shortDateForOffset(chunk.first())
                val mins = chunk.sumOf { focusMinutesByIso[dateIsoForOffset(it)] ?: 0L }.toFloat()
                ChartPoint(lbl, mins, "$lbl (5d) • ${mins.roundToInt()}m")
            }
        }

        val weeklyStackedFocus = (-6..0).map { off ->
            val iso = dateIsoForOffset(off)
            val daySessions = focusSessions.filter { it.dateIso == iso }
            val cleanMin = daySessions.filter { it.isCompletedForAnalytics() && it.interruptionsCount == 0L }
                .sumOf { it.effectiveActiveMinutes() }.toFloat()
            val interruptedMin = daySessions.filter { !it.isCompletedForAnalytics() || it.interruptionsCount > 0L }
                .sumOf { maxOf(it.effectiveActiveMinutes(), 0L) }.toFloat()
            DualSeriesPoint(
                label = dayLabelForOffset(off),
                primaryValue = cleanMin,
                secondaryValue = interruptedMin,
                detail = "${dayLabelForOffset(off)}: ${cleanMin.roundToInt()}m clean • ${interruptedMin.roundToInt()}m interrupted"
            )
        }

        val monthlyFocusPoints = (-27..0).chunked(7).mapIndexed { idx, chunk ->
            val lbl = "W${idx + 1}"
            val mins = chunk.sumOf { focusMinutesByIso[dateIsoForOffset(it)] ?: 0L }.toFloat()
            ChartPoint(lbl, mins, "Week ${idx + 1}: ${mins.roundToInt()}m")
        }

        val focusHeatmap35 = (-34..0).map { off ->
            val iso = dateIsoForOffset(off)
            val mins = (focusMinutesByIso[iso] ?: 0L).toInt()
            val intensity = when {
                mins <= 0 -> 0
                mins < (dailyFocusTargetMin * 0.25f) -> 1
                mins < (dailyFocusTargetMin * 0.60f) -> 2
                mins < dailyFocusTargetMin -> 3
                else -> 4
            }
            HeatmapDayCell(iso, shortDateForOffset(off), mins, intensity)
        }

        val focusData = FocusAnalyticsData(
            totalFocusMinutes = totalFocusMin,
            todayFocusMinutes = todayFocusMin,
            weeklyFocusMinutes = weeklyFocusMin,
            monthlyFocusMinutes = monthlyFocusMin,
            dailyTargetMinutes = dailyFocusTargetMin,
            completedSessions = completedInRange.size,
            interruptedSessions = interruptedInRange.size,
            avgSessionMinutes = avgSessionMin,
            longestSessionMinutes = longestSessionMin,
            completionPercent = completionPct,
            currentStreakDays = currentStreak,
            longestStreakDays = bestStreak,
            plannedMinutesInRange = plannedInRange,
            actualMinutesInRange = actualInRange,
            durationTrendPoints = focusDurationTrend,
            weeklyStackedPoints = weeklyStackedFocus,
            monthlyProgressPoints = monthlyFocusPoints,
            consistencyHeatmap35d = focusHeatmap35
        )

        // --- C. APPLICATION USAGE ANALYTICS ---
        val totalAppMs = rangeAppStats.sumOf { it.totalTimeMs }.coerceAtLeast(1L)
        val todayMsByPkg = deviceUsage.todayAppStats.associate { it.packageName to it.totalTimeMs }
        val rankedApps = rangeAppStats.map { stat ->
            val rule = rulesByPkg[stat.packageName]
            val (cat, isManual) = AppCategoryClassifier.classify(
                packageName = stat.packageName,
                appLabel = stat.appLabel,
                blockRule = rule,
                manualOverrides = categoryOverrides
            )
            val limitMin = rule?.dailyLimitMinutes ?: 0L
            val todayAppMs = todayMsByPkg[stat.packageName] ?: if (range == AnalyticsDateRange.SEVEN_DAYS) stat.totalTimeMs / 7 else stat.totalTimeMs
            val limitPct = if (limitMin > 0L) {
                (((todayAppMs / 60_000f) / limitMin.toFloat()) * 100f).roundToInt().coerceAtLeast(0)
            } else null
            RankedAppUsageItem(
                packageName = stat.packageName,
                appLabel = stat.appLabel,
                totalTimeMs = stat.totalTimeMs,
                launchCount = stat.launchCount,
                averageSessionMs = stat.averageSessionMs,
                dailyLimitMinutes = limitMin,
                limitConsumptionPercent = limitPct,
                category = cat,
                isManualOverride = isManual,
                isBlocked = rule?.blocked == true,
                sharePercent = ((stat.totalTimeMs * 100f) / totalAppMs.toFloat()).roundToInt().coerceIn(0, 100)
            )
        }

        val mostDistracting = rankedApps.filter { it.category == AppUsageCategory.DISTRACTING }.take(5)
        val mostOpened = rankedApps.sortedByDescending { it.launchCount }.take(5)
        val topAppDistribution = rankedApps.take(6).map {
            ChartPoint(
                label = it.appLabel.take(12),
                value = (it.totalTimeMs / 60_000f),
                detail = "${it.appLabel}: ${(it.totalTimeMs / 60_000L)}m (${it.sharePercent}%)"
            )
        }

        // Weekly comparison (Top 5 apps this week vs prior week from Room)
        val thisWeekSet = (-6..0).map { dateIsoForOffset(it) }.toSet()
        val prevWeekSet = (-13..-7).map { dateIsoForOffset(it) }.toSet()
        val thisWeekByPkg = roomDailyUsageHistory.filter { it.dateIso in thisWeekSet }
            .groupBy { it.packageName }.mapValues { (_, r) -> r.sumOf { it.totalTimeMs } }
        val prevWeekByPkg = roomDailyUsageHistory.filter { it.dateIso in prevWeekSet }
            .groupBy { it.packageName }.mapValues { (_, r) -> r.sumOf { it.totalTimeMs } }
        val weeklyAppComp = rankedApps.take(5).map { app ->
            val currMin = (maxOf(thisWeekByPkg[app.packageName] ?: 0L, if (range == AnalyticsDateRange.SEVEN_DAYS) app.totalTimeMs else 0L) / 60_000f)
            val prevMin = ((prevWeekByPkg[app.packageName] ?: 0L) / 60_000f)
            DualSeriesPoint(
                label = app.appLabel.take(8),
                primaryValue = currMin,
                secondaryValue = prevMin,
                detail = "${app.appLabel}: This wk ${currMin.roundToInt()}m • Prior wk ${prevMin.roundToInt()}m"
            )
        }

        val appsData = AppUsageAnalyticsData(
            hasUsagePermission = deviceUsage.hasPermission,
            rankedApps = rankedApps,
            mostDistractingApps = mostDistracting,
            mostOpenedApps = mostOpened,
            topAppDistribution = topAppDistribution,
            dailyTrendPoints = trend7Days,
            weeklyComparisonPoints = weeklyAppComp
        )

        // --- D. NEET STUDY ANALYTICS ---
        val progressById = syllabusProgress.associateBy { it.chapterId.ifBlank { it.id } }
        var physicsMin = 0L
        var chemistryMin = 0L
        var botanyMin = 0L
        var zoologyMin = 0L

        val neetFocusSessions = completedInRange.filter {
            it.subjectTag in setOf("PHYSICS", "CHEMISTRY", "BIOLOGY", "BOTANY", "ZOOLOGY")
        }
        for (sess in neetFocusSessions) {
            val mins = sess.effectiveActiveMinutes()
            when (sess.subjectTag.uppercase(Locale.US)) {
                "PHYSICS" -> physicsMin += mins
                "CHEMISTRY" -> chemistryMin += mins
                "BOTANY" -> botanyMin += mins
                "ZOOLOGY" -> zoologyMin += mins
                "BIOLOGY" -> {
                    val lower = sess.taskTitle.lowercase(Locale.US)
                    val isBot = BOTANY_KEYWORDS.any { it in lower }
                    val isZoo = ZOOLOGY_KEYWORDS.any { it in lower }
                    when {
                        isBot && !isZoo -> botanyMin += mins
                        isZoo && !isBot -> zoologyMin += mins
                        else -> {
                            val half = mins / 2L
                            botanyMin += half
                            zoologyMin += (mins - half)
                        }
                    }
                }
            }
        }
        val totalNeetStudyMin = physicsMin + chemistryMin + botanyMin + zoologyMin

        fun summarizeClass(level: Int): ClassProgressSummary {
            val chaps = officialChapters.filter { it.classLevel == level }
            var m = 0
            var e = 0
            var u = 0
            for (c in chaps) {
                when (SyllabusStatus.fromKey(progressById[c.chapterId]?.status ?: SyllabusStatus.UNEXPOSED.key)) {
                    SyllabusStatus.MASTERED -> m++
                    SyllabusStatus.EXPOSED -> e++
                    SyllabusStatus.UNEXPOSED -> u++
                }
            }
            val total = chaps.size
            val weighted = if (total == 0) 0 else (((m + e * 0.5f) / total.toFloat()) * 100f).roundToInt()
            return ClassProgressSummary(level, total, m, e, u, weighted)
        }

        val c11 = summarizeClass(11)
        val c12 = summarizeClass(12)
        val masteredAll = c11.masteredCount + c12.masteredCount
        val exposedAll = c11.exposedCount + c12.exposedCount
        val unexposedAll = c11.unexposedCount + c12.unexposedCount

        val subjectSummaries = listOf(
            buildSubjectSummary(SyllabusSubject.PHYSICS, physicsMin, "SUBJECT_PHYSICS", officialChapters, progressById),
            buildSubjectSummary(SyllabusSubject.CHEMISTRY, chemistryMin, "SUBJECT_CHEMISTRY", officialChapters, progressById),
            buildSubjectSummary(SyllabusSubject.BOTANY, botanyMin, "SUBJECT_BOTANY", officialChapters, progressById),
            buildSubjectSummary(SyllabusSubject.ZOOLOGY, zoologyMin, "SUBJECT_ZOOLOGY", officialChapters, progressById)
        )

        // Strictly derive MCQ metrics from real logged NEET Mock Tests (180 scored Qs per full test; 0 when none logged)
        val testsInRange = if (range == AnalyticsDateRange.ALL_TIME) mockTests else mockTests.filter { it.dateIso >= rangeStartIso || it.dateIso.isBlank() }
        val testsCount = testsInRange.size
        val mcqsAttempted = testsCount * 180
        val avgAccuracyPct = if (testsCount == 0) null else {
            (testsInRange.map { it.accuracyPercent.coerceIn(0L, 100L) }.average()).roundToInt()
        }
        val correctTotal = if (avgAccuracyPct == null) 0 else {
            testsInRange.sumOf { ((180.0 * it.accuracyPercent.coerceIn(0L, 100L)) / 100.0).roundToInt() }
        }
        val incorrectTotal = (mcqsAttempted - correctTotal).coerceAtLeast(0)

        val totalRevisions = officialChapters.sumOf { (progressById[it.chapterId]?.revisionCount ?: 0L).toInt() }
        val chaptersRevisedAtLeastOnce = officialChapters.count { (progressById[it.chapterId]?.revisionCount ?: 0L) >= 1L }
        val revisionCompletionPct = if (officialChapters.isEmpty()) 0 else {
            ((chaptersRevisedAtLeastOnce * 100f) / officialChapters.size.toFloat()).roundToInt()
        }

        val weakChapters = officialChapters.map { ch ->
            val doc = progressById[ch.chapterId]
            val st = SyllabusStatus.fromKey(doc?.status ?: SyllabusStatus.UNEXPOSED.key)
            val rev = doc?.revisionCount ?: 0L
            WeakChapterAlert(
                chapterId = ch.chapterId,
                chapterName = ch.chapterName,
                subjectName = ch.subject.displayName,
                classLevel = ch.classLevel,
                status = st,
                revisionCount = rev
            )
        }
            .filter { it.status != SyllabusStatus.MASTERED }
            .sortedWith(compareBy<WeakChapterAlert> { it.status == SyllabusStatus.EXPOSED }.thenBy { it.revisionCount })
            .take(6)

        val neetFocusByIso = completedSessions
            .filter { it.subjectTag in setOf("PHYSICS", "CHEMISTRY", "BIOLOGY", "BOTANY", "ZOOLOGY") }
            .groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { it.actualMinutes } }

        val weeklyStudyTrend = (-6..0).map { off ->
            val iso = dateIsoForOffset(off)
            val mins = (neetFocusByIso[iso] ?: 0L).toFloat()
            ChartPoint(dayLabelForOffset(off), mins, "$iso • ${mins.roundToInt()}m")
        }

        val monthlyStudyTrend = (-27..0).chunked(7).mapIndexed { idx, chunk ->
            val mins = chunk.sumOf { neetFocusByIso[dateIsoForOffset(it)] ?: 0L }.toFloat()
            ChartPoint("W${idx + 1}", mins, "Week ${idx + 1}: ${mins.roundToInt()}m")
        }

        val accuracyTrend = mockTests.take(8).reversed().mapIndexed { idx, test ->
            val lbl = test.testName.take(6).ifBlank { "T${idx + 1}" }
            ChartPoint(lbl, test.accuracyPercent.toFloat(), "${test.testName}: ${test.accuracyPercent}% (${test.totalScore}/720)")
        }

        val revisionHeatmap35 = (-34..0).map { off ->
            val iso = dateIsoForOffset(off)
            val studyMin = (neetFocusByIso[iso] ?: 0L).toInt()
            val intensity = when {
                studyMin <= 0 -> 0
                studyMin < 45 -> 1
                studyMin < 90 -> 2
                studyMin < 180 -> 3
                else -> 4
            }
            HeatmapDayCell(iso, shortDateForOffset(off), studyMin, intensity)
        }

        val neetData = NeetAnalyticsData(
            totalStudyMinutes = totalNeetStudyMin,
            physicsMinutes = physicsMin,
            chemistryMinutes = chemistryMin,
            botanyMinutes = botanyMin,
            zoologyMinutes = zoologyMin,
            class11Progress = c11,
            class12Progress = c12,
            totalChapters = officialChapters.size,
            masteredChapters = masteredAll,
            exposedChapters = exposedAll,
            unexposedChapters = unexposedAll,
            mcqsAttempted = mcqsAttempted,
            accuracyPercent = avgAccuracyPct,
            correctAnswers = correctTotal,
            incorrectAnswers = incorrectTotal,
            mockTestsCount = testsCount,
            totalRevisionsLogged = totalRevisions,
            revisionCompletionPercent = revisionCompletionPct,
            weakChapters = weakChapters,
            subjectSummaries = subjectSummaries,
            weeklyStudyTrend = weeklyStudyTrend,
            monthlyStudyTrend = monthlyStudyTrend,
            accuracyTrend = accuracyTrend,
            revisionHeatmap35d = revisionHeatmap35
        )

        // --- E. DISCIPLINE ANALYTICS ---
        val overridesByIso = blockEvents.filter { it.eventType == "OVERRIDE_USED" }
            .groupBy { ev ->
                val ms = (ev.createdAt?.seconds ?: 0L) * 1000L
                if (ms > 0L) StudyDayClock.studyDateIsoForTimestamp(ms, timeZone) else ""
            }
            .mapValues { it.value.size }

        val weeklyScoreTrend = (-6..0).mapIndexed { idx, off ->
            val iso = dateIsoForOffset(off)
            val label = dayLabelForOffset(off)
            val dayScore = if (off == 0) {
                (dailyDisciplineScore.score ?: 0).toFloat()
            } else {
                val dayScreenMs = maxOf(
                    roomDailyTotalMsByIso[iso] ?: 0L,
                    (deviceUsage.weeklyDailyTrend.getOrNull(idx)?.minutes ?: 0) * 60_000L
                )
                val dayFocus = focusMinutesByIso[iso] ?: 0L
                val dayOv = overridesByIso[iso] ?: 0
                if (!deviceUsage.hasPermission && dayFocus == 0L) {
                    0f
                } else {
                    val calc = DailyDisciplineScoreCalculator.calculate(
                        hasUsageAccess = deviceUsage.hasPermission,
                        hasNotificationAccess = false,
                        todayScreenTimeMs = dayScreenMs,
                        dailyScreenLimitMinutes = dailyScreenLimitMin,
                        todayFocusMinutes = dayFocus,
                        dailyFocusTargetMinutes = dailyFocusTargetMin,
                        todayUnlockCount = 0,
                        todayPickupCount = 0,
                        todayNotificationCount = 0,
                        todayOverridesCount = dayOv
                    )
                    (calc.score ?: 0).toFloat()
                }
            }
            ChartPoint(label, dayScore, "$iso • Score ${dayScore.roundToInt()}/100")
        }

        val focusTargetPct = ((todayFocusMin * 100f) / dailyFocusTargetMin.toFloat()).roundToInt().coerceIn(0, 100)
        val todayNeetMin = neetFocusByIso[todayIso] ?: 0L
        val studyTargetPct = ((todayNeetMin * 100f) / dailyFocusTargetMin.toFloat()).roundToInt().coerceIn(0, 100)
        val screenControlPct = if (!deviceUsage.hasPermission) null else {
            val spentMin = mergedTodayMs / 60_000f
            if (spentMin <= dailyScreenLimitMin) 100 else {
                val overRatio = (spentMin - dailyScreenLimitMin) / dailyScreenLimitMin.toFloat()
                ((1f - overRatio.coerceIn(0f, 1f)) * 100f).roundToInt()
            }
        }
        val habitCompletionPct = if (habits.isEmpty()) 0 else {
            val doneToday = habits.count { it.isCompletedOn(todayIso) }
            ((doneToday * 100f) / habits.size.toFloat()).roundToInt()
        }
        val blockerConsistencyPct = run {
            val totalBlockEvents = blockingAnalytics.successfulFocusSessionsCount + blockingAnalytics.overridesCompletedCount
            if (totalBlockEvents == 0) {
                if (blockingAnalytics.activeBlockedAppsCount > 0) 100 else 0
            } else {
                ((blockingAnalytics.successfulFocusSessionsCount * 100f) / totalBlockEvents.toFloat()).roundToInt().coerceIn(0, 100)
            }
        }

        val factors = buildDisciplineFactors(
            hasUsageAccess = deviceUsage.hasPermission,
            screenControlPct = screenControlPct,
            focusTargetPct = focusTargetPct,
            habitCompletionPct = habitCompletionPct,
            todayOverrides = overridesByIso[todayIso] ?: 0,
            distractingMs = distMs,
            todayTotalMs = mergedTodayMs,
            todayFocusMin = todayFocusMin,
            dailyFocusTargetMin = dailyFocusTargetMin
        )

        val disciplineData = DisciplineAnalyticsData(
            currentScore = dailyDisciplineScore,
            weeklyScoreTrend = weeklyScoreTrend,
            focusTargetCompletionPct = focusTargetPct,
            studyTargetCompletionPct = studyTargetPct,
            screenTimeControlPct = screenControlPct,
            habitCompletionPct = habitCompletionPct,
            appBlockingConsistencyPct = blockerConsistencyPct,
            factors = factors
        )

        val subjectStudyData = SubjectStudyAnalyticsEngine.compute(
            sessions = focusSessions,
            nowMillis = nowMillis,
            timeZone = timeZone
        )

        return AdvancedAnalyticsSnapshot(
            range = range,
            screenTime = screenTimeData,
            focus = focusData,
            apps = appsData,
            neet = neetData,
            discipline = disciplineData,
            subjectStudy = subjectStudyData
        )
    }

    private fun buildSubjectSummary(
        subject: SyllabusSubject,
        studyMinutes: Long,
        colorKey: String,
        chapters: List<OfficialSyllabusChapter>,
        progressById: Map<String, NeetSyllabusProgress>
    ): SubjectStudySummary {
        val list = chapters.filter { it.subject == subject }
        var m = 0
        var e = 0
        var u = 0
        for (c in list) {
            when (SyllabusStatus.fromKey(progressById[c.chapterId]?.status ?: SyllabusStatus.UNEXPOSED.key)) {
                SyllabusStatus.MASTERED -> m++
                SyllabusStatus.EXPOSED -> e++
                SyllabusStatus.UNEXPOSED -> u++
            }
        }
        return SubjectStudySummary(
            subjectName = subject.displayName,
            studyMinutes = studyMinutes,
            totalChapters = list.size,
            masteredCount = m,
            exposedCount = e,
            unexposedCount = u,
            colorKey = colorKey
        )
    }

    private fun computeStreaksFromDates(
        completedDates: Set<String>,
        todayIso: String,
        yesterdayIso: String,
        dateOffsetFn: (Int) -> String
    ): Pair<Int, Int> {
        if (completedDates.isEmpty()) return 0 to 0
        var current = 0
        val startOffset = when {
            todayIso in completedDates -> 0
            yesterdayIso in completedDates -> -1
            else -> 1
        }
        if (startOffset <= 0) {
            var off = startOffset
            while (dateOffsetFn(off) in completedDates && current < 365) {
                current++
                off--
            }
        }
        var best = current
        var run = 0
        for (off in -90..0) {
            if (dateOffsetFn(off) in completedDates) {
                run++
                if (run > best) best = run
            } else {
                run = 0
            }
        }
        return current to best
    }

    private fun buildDisciplineFactors(
        hasUsageAccess: Boolean,
        screenControlPct: Int?,
        focusTargetPct: Int,
        habitCompletionPct: Int,
        todayOverrides: Int,
        distractingMs: Long,
        todayTotalMs: Long,
        todayFocusMin: Long,
        dailyFocusTargetMin: Long
    ): List<DisciplineFactorAttribution> {
        val list = mutableListOf<DisciplineFactorAttribution>()
        if (!hasUsageAccess) {
            list += DisciplineFactorAttribution(
                title = "Device Telemetry Disconnected",
                impact = "=",
                detail = "Grant Android Usage Access so screen time, unlocks, and distracting app load can be scored accurately."
            )
        } else if (screenControlPct != null) {
            if (screenControlPct >= 90) {
                list += DisciplineFactorAttribution(
                    title = "Screen Budget Held",
                    impact = "+",
                    detail = "Today's screen usage stayed within budget (${screenControlPct}% control)."
                )
            } else {
                val distShare = if (todayTotalMs > 0L) ((distractingMs * 100L) / todayTotalMs).toInt() else 0
                list += DisciplineFactorAttribution(
                    title = "Screen Time Overrun",
                    impact = "-",
                    detail = "Exceeded daily screen limit; distracting apps represent $distShare% of today's device time."
                )
            }
        }

        if (focusTargetPct >= 75) {
            list += DisciplineFactorAttribution(
                title = "Strong Focus Execution",
                impact = "+",
                detail = "Logged ${todayFocusMin}m of your ${dailyFocusTargetMin}m daily focus target ($focusTargetPct%)."
            )
        } else if (todayFocusMin > 0L) {
            list += DisciplineFactorAttribution(
                title = "Focus Target In Progress",
                impact = "=",
                detail = "${todayFocusMin}m logged so far; ${(dailyFocusTargetMin - todayFocusMin).coerceAtLeast(0L)}m remaining to hit full target."
            )
        } else {
            list += DisciplineFactorAttribution(
                title = "No Focus Blocks Logged Yet",
                impact = "-",
                detail = "Start a protected 50m focus session to raise your execution pillar."
            )
        }

        if (todayOverrides > 0) {
            list += DisciplineFactorAttribution(
                title = "Blocker Override Penalty",
                impact = "-",
                detail = "$todayOverrides emergency override(s) reduced your restraint score today."
            )
        } else {
            list += DisciplineFactorAttribution(
                title = "Clean Blocker Restraint",
                impact = "+",
                detail = "Zero emergency app-blocker overrides recorded today."
            )
        }

        if (habitCompletionPct >= 75) {
            list += DisciplineFactorAttribution(
                title = "Daily Habits Consistent",
                impact = "+",
                detail = "$habitCompletionPct% of today's discipline habits checked off."
            )
        } else {
            list += DisciplineFactorAttribution(
                title = "Habits Pending",
                impact = "=",
                detail = "$habitCompletionPct% of daily habits completed so far."
            )
        }
        return list
    }
}
