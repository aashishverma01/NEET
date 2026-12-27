package com.example.analytics

import com.example.data.FocusSession
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

enum class LeaderboardPeriod(val shortLabel: String) {
    TODAY("Today"),
    WEEKLY("7D")
}

enum class LeaderboardPeerFilter(val label: String) {
    ALL("All"),
    IDEAL("Ideal"),
    MIXED("Mixed")
}

enum class StudentArchetypeTier(val badgeLabel: String) {
    IDEAL("IDEAL"),
    MIXED("MIXED"),
    USER("YOU")
}

enum class LeaderboardLeague(val title: String, val badgeLabel: String) {
    CORE("Core Aspirants", "CHALLENGER"),
    ELITE("Apex Dedicated Cohort", "ELITE LEAGUE")
}

data class BenchmarkStudentSpec(
    val id: String,
    val displayName: String,
    val initials: String,
    val archetypeTag: String,
    val tier: StudentArchetypeTier,
    val dailyTargetMinutes: Int,
    val weeklyMinutes: Int,
    val streakDays: Int,
    val disciplineScore: Int
)

data class LeaderboardEntry(
    val id: String,
    val position: Int,
    val displayName: String,
    val initials: String,
    val archetypeTag: String,
    val tier: StudentArchetypeTier,
    val focusMinutes: Int,
    val streakDays: Int,
    val disciplineScore: Int,
    val isUser: Boolean,
    val leaderRatio: Float,
    val lastHourDeltaMinutes: Int = 0
)

data class StudyLeaderboardSnapshot(
    val period: LeaderboardPeriod,
    val filter: LeaderboardPeerFilter,
    val league: LeaderboardLeague,
    val coreBoardConquered: Boolean,
    val entries: List<LeaderboardEntry>,
    val compactEntries: List<LeaderboardEntry>,
    val userEntry: LeaderboardEntry,
    val totalCompetitors: Int,
    val idealCount: Int,
    val mixedCount: Int,
    val nextRival: LeaderboardEntry?,
    val minutesToOvertakeNext: Int?,
    val beatenCount: Int,
    val paceBandLabel: String,
    val feedHourLabel: String = "",
    val nextFeedInMinutes: Int = 60
)

/**
 * Deterministic competitive study board pairing real Focus & Discipline metrics against
 * Ideal (top medical-exam pace) and Mixed peers, feeding every 1 hour, resetting at 03:00 AM,
 * and automatically escalating to a dedicated Elite cohort once the Core board is beaten.
 *
 * Intentionally avoids rank numbers or rank terminology across all labels and outputs.
 */
object StudyLeaderboardEngine {

    val CORE_BENCHMARK_STUDENTS: List<BenchmarkStudentSpec> = listOf(
        // Dedicated top-pace Ideal aspirants
        BenchmarkStudentSpec(
            id = "ideal_aarav",
            displayName = "Aarav S.",
            initials = "AS",
            archetypeTag = "Precision NCERT & PYQ",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 630,
            weeklyMinutes = 4410,
            streakDays = 52,
            disciplineScore = 97
        ),
        BenchmarkStudentSpec(
            id = "ideal_diya",
            displayName = "Diya K.",
            initials = "DK",
            archetypeTag = "Full Mock & Error Log",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 570,
            weeklyMinutes = 3920,
            streakDays = 39,
            disciplineScore = 95
        ),
        BenchmarkStudentSpec(
            id = "ideal_kabir",
            displayName = "Kabir M.",
            initials = "KM",
            archetypeTag = "High-Yield Revision",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 510,
            weeklyMinutes = 3500,
            streakDays = 31,
            disciplineScore = 92
        ),
        BenchmarkStudentSpec(
            id = "ideal_nandini",
            displayName = "Nandini B.",
            initials = "NB",
            archetypeTag = "Multi-Subject Blocks",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 450,
            weeklyMinutes = 3080,
            streakDays = 24,
            disciplineScore = 88
        ),
        BenchmarkStudentSpec(
            id = "ideal_siddharth",
            displayName = "Siddharth R.",
            initials = "SR",
            archetypeTag = "Revision Sprint",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 390,
            weeklyMinutes = 2680,
            streakDays = 19,
            disciplineScore = 85
        ),
        // Mixed-tier peer benchmarks
        BenchmarkStudentSpec(
            id = "mixed_rohan",
            displayName = "Rohan V.",
            initials = "RV",
            archetypeTag = "Steady Climber",
            tier = StudentArchetypeTier.MIXED,
            dailyTargetMinutes = 330,
            weeklyMinutes = 2210,
            streakDays = 15,
            disciplineScore = 81
        ),
        BenchmarkStudentSpec(
            id = "mixed_ananya",
            displayName = "Ananya R.",
            initials = "AR",
            archetypeTag = "Mock Analyzer",
            tier = StudentArchetypeTier.MIXED,
            dailyTargetMinutes = 255,
            weeklyMinutes = 1720,
            streakDays = 11,
            disciplineScore = 76
        ),
        BenchmarkStudentSpec(
            id = "mixed_vivaan",
            displayName = "Vivaan T.",
            initials = "VT",
            archetypeTag = "Concept Builder",
            tier = StudentArchetypeTier.MIXED,
            dailyTargetMinutes = 195,
            weeklyMinutes = 1310,
            streakDays = 8,
            disciplineScore = 71
        ),
        BenchmarkStudentSpec(
            id = "mixed_meera",
            displayName = "Meera N.",
            initials = "MN",
            archetypeTag = "Steady Recovery",
            tier = StudentArchetypeTier.MIXED,
            dailyTargetMinutes = 120,
            weeklyMinutes = 890,
            streakDays = 4,
            disciplineScore = 58
        ),
        BenchmarkStudentSpec(
            id = "mixed_arjun",
            displayName = "Arjun P.",
            initials = "AP",
            archetypeTag = "Building Momentum",
            tier = StudentArchetypeTier.MIXED,
            dailyTargetMinutes = 60,
            weeklyMinutes = 460,
            streakDays = 2,
            disciplineScore = 46
        )
    )

    /**
     * Unlocked automatically once the user surpasses the Core Board's top pace.
     */
    val ELITE_BENCHMARK_STUDENTS: List<BenchmarkStudentSpec> = listOf(
        BenchmarkStudentSpec(
            id = "elite_ishaan",
            displayName = "Ishaan V.",
            initials = "IV",
            archetypeTag = "Marathon Discipline",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 870,
            weeklyMinutes = 5980,
            streakDays = 96,
            disciplineScore = 99
        ),
        BenchmarkStudentSpec(
            id = "elite_meenakshi",
            displayName = "Meenakshi S.",
            initials = "MS",
            archetypeTag = "Triple Mock Cadence",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 810,
            weeklyMinutes = 5540,
            streakDays = 82,
            disciplineScore = 98
        ),
        BenchmarkStudentSpec(
            id = "elite_pranav",
            displayName = "Pranav K.",
            initials = "PK",
            archetypeTag = "Zero-Leak Focus",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 750,
            weeklyMinutes = 5120,
            streakDays = 71,
            disciplineScore = 97
        ),
        BenchmarkStudentSpec(
            id = "elite_rhea",
            displayName = "Rhea T.",
            initials = "RT",
            archetypeTag = "Deep Bio + Physics",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 708,
            weeklyMinutes = 4850,
            streakDays = 64,
            disciplineScore = 96
        ),
        BenchmarkStudentSpec(
            id = "elite_devansh",
            displayName = "Devansh M.",
            initials = "DM",
            archetypeTag = "Timed PYQ Drills",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 672,
            weeklyMinutes = 4590,
            streakDays = 58,
            disciplineScore = 95
        ),
        BenchmarkStudentSpec(
            id = "elite_aarav",
            displayName = "Aarav S.",
            initials = "AS",
            archetypeTag = "Precision NCERT & PYQ",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 630,
            weeklyMinutes = 4410,
            streakDays = 52,
            disciplineScore = 97
        ),
        BenchmarkStudentSpec(
            id = "elite_vedant",
            displayName = "Vedant G.",
            initials = "VG",
            archetypeTag = "High Endurance",
            tier = StudentArchetypeTier.MIXED,
            dailyTargetMinutes = 588,
            weeklyMinutes = 4020,
            streakDays = 43,
            disciplineScore = 93
        ),
        BenchmarkStudentSpec(
            id = "elite_diya",
            displayName = "Diya K.",
            initials = "DK",
            archetypeTag = "Full Mock & Error Log",
            tier = StudentArchetypeTier.IDEAL,
            dailyTargetMinutes = 570,
            weeklyMinutes = 3920,
            streakDays = 39,
            disciplineScore = 95
        ),
        BenchmarkStudentSpec(
            id = "elite_tanya",
            displayName = "Tanya L.",
            initials = "TL",
            archetypeTag = "Relentless Consistency",
            tier = StudentArchetypeTier.MIXED,
            dailyTargetMinutes = 528,
            weeklyMinutes = 3610,
            streakDays = 32,
            disciplineScore = 91
        ),
        BenchmarkStudentSpec(
            id = "elite_harsh",
            displayName = "Harsh P.",
            initials = "HP",
            archetypeTag = "Rapid Challenger",
            tier = StudentArchetypeTier.MIXED,
            dailyTargetMinutes = 480,
            weeklyMinutes = 3280,
            streakDays = 27,
            disciplineScore = 89
        )
    )

    // 23 active study hours after the 03:00 AM reset: 04:00 AM (index 0) .. 02:00 AM (index 22).
    // At 03:00 AM (elapsed = 0), peers reset to 0m. By 02:00 AM (elapsed = 23), cumulative sum = 1.0f.
    private val IDEAL_HOURLY_WEIGHTS_23H = floatArrayOf(
        0.015f, 0.025f, 0.045f, 0.060f, 0.065f, 0.065f,
        0.055f, 0.045f, 0.030f, 0.055f, 0.060f, 0.065f,
        0.055f, 0.045f, 0.035f, 0.055f, 0.060f, 0.055f,
        0.040f, 0.030f, 0.020f, 0.012f, 0.008f
    )

    private val MIXED_HOURLY_WEIGHTS_23H = floatArrayOf(
        0.005f, 0.010f, 0.020f, 0.035f, 0.050f, 0.060f,
        0.045f, 0.030f, 0.020f, 0.040f, 0.055f, 0.060f,
        0.050f, 0.040f, 0.045f, 0.070f, 0.085f, 0.085f,
        0.070f, 0.050f, 0.035f, 0.025f, 0.015f
    )

    /**
     * Scales daily study progress from the 03:00 AM reset (0%) through 02:59 AM (100%).
     */
    fun computeDayProgressFraction(hourOfDay: Int, minuteOfHour: Int = 0): Float {
        val elapsedHours = StudyDayClock.elapsedHoursSinceReset(hourOfDay)
        val elapsedMinutes = elapsedHours * 60f + minuteOfHour.coerceIn(0, 59)
        if (elapsedMinutes < 60f) return 0f
        val maxWindow = 23f * 60f
        return ((elapsedMinutes - 60f) / (maxWindow - 60f)).coerceIn(0f, 1f)
    }

    /**
     * Computes deterministic 1-hour quantized progress for [spec] anchored to the 03:00 AM daily reset:
     * - 03:00..03:59 AM -> 0.0f (daily reset)
     * - 04:00..02:59 AM -> feeds every 1 hour up to 1.0f at 02:00 AM
     */
    fun computeHourlyFedFraction(
        spec: BenchmarkStudentSpec,
        hourOfDay: Int,
        studyDayNumber: Int = StudyDayClock.studyDayNumber()
    ): Float {
        val elapsed = StudyDayClock.elapsedHoursSinceReset(hourOfDay)
        if (elapsed <= 0) return 0f
        if (elapsed >= 23) return 1f

        val weights = if (spec.tier == StudentArchetypeTier.IDEAL) {
            IDEAL_HOURLY_WEIGHTS_23H
        } else {
            MIXED_HOURLY_WEIGHTS_23H
        }
        val dayRotation = (((spec.id.hashCode() and 0x7FFFFFFF) + studyDayNumber.coerceAtLeast(0)) % 3) - 1
        var acc = 0f
        for (idx in 0 until elapsed.coerceAtMost(weights.size)) {
            val w = weights[idx]
            val jitterFactor = when {
                dayRotation == 0 -> 1f
                idx % 2 == 0 -> if (dayRotation > 0) 1.08f else 0.92f
                else -> if (dayRotation > 0) 0.92f else 1.08f
            }
            acc += w * jitterFactor
        }
        return acc.coerceIn(0f, 1f)
    }

    fun peerMinutesAtHour(
        spec: BenchmarkStudentSpec,
        hourOfDay: Int,
        studyDayNumber: Int = StudyDayClock.studyDayNumber()
    ): Int {
        val fraction = computeHourlyFedFraction(spec = spec, hourOfDay = hourOfDay, studyDayNumber = studyDayNumber)
        return (spec.dailyTargetMinutes * fraction).roundToInt()
    }

    fun peerLastHourDelta(
        spec: BenchmarkStudentSpec,
        hourOfDay: Int,
        studyDayNumber: Int = StudyDayClock.studyDayNumber()
    ): Int {
        val elapsed = StudyDayClock.elapsedHoursSinceReset(hourOfDay)
        if (elapsed <= 0) return 0
        val current = peerMinutesAtHour(spec, hourOfDay, studyDayNumber)
        val prevHour = (hourOfDay - 1 + 24) % 24
        val prev = peerMinutesAtHour(spec, prevHour, studyDayNumber)
        return (current - prev).coerceAtLeast(0)
    }

    /**
     * Computes real completed focus minutes logged by the user during the trailing 60-minute
     * window (clipped to the 03:00 AM study-day reset so previous-day work never bleeds in).
     * Pro-rates active duration by overlap when a session spans the window boundary.
     */
    fun computeUserLastHourFocusMinutes(
        sessions: List<FocusSession>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Int {
        val studyDayStartMs = StudyDayClock.startOfStudyDayMillis(0, nowMillis, timeZone)
        val windowStartMs = maxOf(nowMillis - 3_600_000L, studyDayStartMs)
        if (windowStartMs >= nowMillis) return 0

        val todayIso = StudyDayClock.todayStudyIso(nowMillis, timeZone)
        var totalSecondsInWindow = 0.0

        for (session in sessions) {
            if (!session.isCompletedForAnalytics()) continue
            val activeSec = session.effectiveActiveSeconds()
            if (activeSec <= 0L) continue

            val startMs = session.startedAtMillis
            val endMs = session.endedAtMillis
            if (startMs > 0L && endMs > startMs) {
                val overlapStart = maxOf(startMs, windowStartMs)
                val overlapEnd = minOf(endMs, nowMillis)
                if (overlapEnd > overlapStart) {
                    val spanMs = (endMs - startMs).coerceAtLeast(1L)
                    val overlapFraction = ((overlapEnd - overlapStart).toDouble() / spanMs.toDouble()).coerceIn(0.0, 1.0)
                    totalSecondsInWindow += activeSec.toDouble() * overlapFraction
                }
            } else {
                val fallbackTs = when {
                    endMs > 0L -> endMs
                    session.createdAt != null -> session.createdAt.seconds * 1000L
                    else -> 0L
                }
                if (fallbackTs in windowStartMs..nowMillis && (session.dateIso.isBlank() || session.dateIso == todayIso)) {
                    totalSecondsInWindow += activeSec.toDouble()
                }
            }
        }
        return (totalSecondsInWindow / 60.0).roundToInt().coerceAtLeast(0)
    }

    fun buildSnapshot(
        userDisplayName: String,
        todayFocusMinutes: Long,
        weeklyFocusMinutes: Long,
        currentStreakDays: Int,
        disciplineScore: Int,
        period: LeaderboardPeriod = LeaderboardPeriod.TODAY,
        filter: LeaderboardPeerFilter = LeaderboardPeerFilter.ALL,
        userLastHourFocusMinutes: Int = 0,
        hourOfDay: Int = currentHourOfDay(),
        minuteOfHour: Int = currentMinuteOfHour(),
        studyDayNumber: Int = StudyDayClock.studyDayNumber()
    ): StudyLeaderboardSnapshot {
        val safeHour = hourOfDay.coerceIn(0, 23)
        val safeMinute = minuteOfHour.coerceIn(0, 59)

        val userFocusMinutes = when (period) {
            LeaderboardPeriod.TODAY -> todayFocusMinutes.coerceAtLeast(0L).toInt()
            LeaderboardPeriod.WEEKLY -> weeklyFocusMinutes.coerceAtLeast(0L).toInt()
        }

        // Check whether user has beaten the Core Board's top pace; if so, automatically escalate to Elite Cohort.
        val topCoreMinutes = CORE_BENCHMARK_STUDENTS.maxOf { spec ->
            when (period) {
                LeaderboardPeriod.TODAY -> peerMinutesAtHour(spec, safeHour, studyDayNumber)
                LeaderboardPeriod.WEEKLY -> spec.weeklyMinutes
            }
        }
        val coreConquered = userFocusMinutes > topCoreMinutes
        val league = if (coreConquered) LeaderboardLeague.ELITE else LeaderboardLeague.CORE
        val activeRoster = if (coreConquered) ELITE_BENCHMARK_STUDENTS else CORE_BENCHMARK_STUDENTS

        val filteredPeers = activeRoster.filter { spec ->
            when (filter) {
                LeaderboardPeerFilter.ALL -> true
                LeaderboardPeerFilter.IDEAL -> spec.tier == StudentArchetypeTier.IDEAL
                LeaderboardPeerFilter.MIXED -> spec.tier == StudentArchetypeTier.MIXED
            }
        }

        data class RawCandidate(
            val id: String,
            val displayName: String,
            val initials: String,
            val archetypeTag: String,
            val tier: StudentArchetypeTier,
            val focusMinutes: Int,
            val streakDays: Int,
            val disciplineScore: Int,
            val isUser: Boolean,
            val lastHourDeltaMinutes: Int
        )

        val candidates = buildList {
            filteredPeers.forEach { spec ->
                val minutes = when (period) {
                    LeaderboardPeriod.TODAY -> peerMinutesAtHour(spec, safeHour, studyDayNumber)
                    LeaderboardPeriod.WEEKLY -> spec.weeklyMinutes
                }
                val hourlyDelta = peerLastHourDelta(spec, safeHour, studyDayNumber)
                add(
                    RawCandidate(
                        id = spec.id,
                        displayName = spec.displayName,
                        initials = spec.initials,
                        archetypeTag = spec.archetypeTag,
                        tier = spec.tier,
                        focusMinutes = minutes,
                        streakDays = spec.streakDays,
                        disciplineScore = spec.disciplineScore,
                        isUser = false,
                        lastHourDeltaMinutes = hourlyDelta
                    )
                )
            }
            val cleanName = userDisplayName.trim().ifBlank { "Scholar" }
            add(
                RawCandidate(
                    id = "user_self",
                    displayName = "$cleanName (You)",
                    initials = extractInitials(cleanName),
                    archetypeTag = "Live Focus • ${currentStreakDays.coerceAtLeast(0)}d streak",
                    tier = StudentArchetypeTier.USER,
                    focusMinutes = userFocusMinutes,
                    streakDays = currentStreakDays.coerceAtLeast(0),
                    disciplineScore = disciplineScore.coerceIn(0, 100),
                    isUser = true,
                    lastHourDeltaMinutes = userLastHourFocusMinutes.coerceAtLeast(0)
                )
            )
        }

        val sorted = candidates.sortedWith(
            compareByDescending<RawCandidate> { it.focusMinutes }
                .thenByDescending { it.disciplineScore }
                .thenByDescending { it.streakDays }
                .thenByDescending { it.isUser }
                .thenBy { it.displayName }
        )

        val leaderMinutes = (sorted.firstOrNull()?.focusMinutes ?: 1).coerceAtLeast(1)
        val rankedEntries = sorted.mapIndexed { idx, raw ->
            LeaderboardEntry(
                id = raw.id,
                position = idx + 1,
                displayName = raw.displayName,
                initials = raw.initials,
                archetypeTag = raw.archetypeTag,
                tier = raw.tier,
                focusMinutes = raw.focusMinutes,
                streakDays = raw.streakDays,
                disciplineScore = raw.disciplineScore,
                isUser = raw.isUser,
                leaderRatio = (raw.focusMinutes.toFloat() / leaderMinutes.toFloat()).coerceIn(0f, 1f),
                lastHourDeltaMinutes = raw.lastHourDeltaMinutes
            )
        }

        val userEntry = rankedEntries.first { it.isUser }
        val userIdx = userEntry.position - 1
        val nextRival = if (userIdx > 0) rankedEntries[userIdx - 1] else null
        val gapToNext = nextRival?.let { rival ->
            (rival.focusMinutes - userEntry.focusMinutes).coerceAtLeast(0)
        }
        val beatenCount = (rankedEntries.size - userEntry.position).coerceAtLeast(0)

        // Compact 4-5 row spotlight window: top pace-setter, rival directly ahead, YOU, rival behind
        val compactIds = linkedSetOf<String>()
        rankedEntries.firstOrNull()?.let { compactIds.add(it.id) }
        if (userIdx - 1 >= 0) compactIds.add(rankedEntries[userIdx - 1].id)
        compactIds.add(userEntry.id)
        if (userIdx + 1 < rankedEntries.size) compactIds.add(rankedEntries[userIdx + 1].id)
        for (entry in rankedEntries) {
            if (compactIds.size >= 4) break
            compactIds.add(entry.id)
        }
        val compactEntries = rankedEntries.filter { it.id in compactIds }

        val paceBandLabel = when {
            userEntry.position == 1 && coreConquered -> "APEX LEADER"
            userEntry.position == 1 -> "PACESETTER"
            coreConquered -> "ELITE CONTENDER"
            userEntry.position <= 4 -> "TOP TIER"
            beatenCount >= 3 -> "SURGING"
            else -> "CHALLENGER"
        }

        val feedHourLabel = String.format(Locale.US, "%02d:00", safeHour)
        val nextFeedInMinutes = (60 - safeMinute).coerceIn(1, 60)

        return StudyLeaderboardSnapshot(
            period = period,
            filter = filter,
            league = league,
            coreBoardConquered = coreConquered,
            entries = rankedEntries,
            compactEntries = compactEntries,
            userEntry = userEntry,
            totalCompetitors = rankedEntries.size,
            idealCount = filteredPeers.count { it.tier == StudentArchetypeTier.IDEAL },
            mixedCount = filteredPeers.count { it.tier == StudentArchetypeTier.MIXED },
            nextRival = nextRival,
            minutesToOvertakeNext = gapToNext,
            beatenCount = beatenCount,
            paceBandLabel = paceBandLabel,
            feedHourLabel = feedHourLabel,
            nextFeedInMinutes = nextFeedInMinutes
        )
    }

    private fun extractInitials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "ME"
            parts.size == 1 -> parts.first().take(2).uppercase(Locale.US)
            else -> "${parts.first().first()}${parts.last().first()}".uppercase(Locale.US)
        }
    }

    private fun currentHourOfDay(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    private fun currentMinuteOfHour(): Int = Calendar.getInstance().get(Calendar.MINUTE)
}
