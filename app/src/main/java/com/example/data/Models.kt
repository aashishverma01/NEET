package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

// --- Firestore Domain Models (1:1 parity with firestore.rules) ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Scholar",
    val dailyScreenLimitMinutes: Long = 120L,
    val dailyFocusTargetMinutes: Long = 240L,
    val neetTargetScore: Long = 680L,
    val neetExamDateIso: String = "2027-05-03",
    val defaultCooldownSeconds: Long = 30L,
    val currentStreakDays: Long = 0L,
    val bestStreakDays: Long = 0L,
    val lastFocusDateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FocusSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val taskTitle: String = "",
    val presetType: String = "POMODORO_25",
    val subjectTag: String = "PHYSICS",
    val chapterId: String = "",
    val chapterName: String = "",
    val plannedMinutes: Long = 25L,
    val actualMinutes: Long = 0L,
    val breakMinutes: Long = 5L,
    val interruptionsCount: Long = 0L,
    val startedAtMillis: Long = 0L,
    val endedAtMillis: Long = 0L,
    val activeDurationSeconds: Long = 0L,
    val pauseDurationSeconds: Long = 0L,
    val completedEarly: Boolean = false,
    val pauseResumeIntervalsJson: String = "",
    val needsRecovery: Boolean = false,
    val status: String = "ACTIVE",
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Authoritative active study duration in seconds, falling back cleanly to legacy actualMinutes * 60
     * for historical documents created before second-level timing fields were added.
     */
    fun effectiveActiveSeconds(): Long = when {
        activeDurationSeconds > 0L -> activeDurationSeconds
        actualMinutes > 0L -> actualMinutes * 60L
        else -> 0L
    }

    /**
     * Authoritative active study duration in whole minutes (consistent across daily, weekly, monthly totals).
     */
    fun effectiveActiveMinutes(): Long = when {
        activeDurationSeconds > 0L -> activeDurationSeconds / 60L
        else -> actualMinutes.coerceAtLeast(0L)
    }

    /**
     * True for any valid completed study session (full target completion OR manual early completion).
     */
    fun isCompletedForAnalytics(): Boolean =
        status == STATUS_COMPLETED || status == STATUS_COMPLETED_EARLY

    /**
     * True once a session has reached a terminal state and must never be overwritten or double-counted.
     */
    fun isTerminalStatus(): Boolean =
        status == STATUS_COMPLETED ||
            status == STATUS_COMPLETED_EARLY ||
            status == STATUS_INTERRUPTED ||
            status == STATUS_ABANDONED

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_PAUSED = "PAUSED"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_COMPLETED_EARLY = "COMPLETED_EARLY"
        const val STATUS_INTERRUPTED = "INTERRUPTED"
        const val STATUS_ABANDONED = "ABANDONED"
    }
}

@Keep
@IgnoreExtraProperties
data class AppBlockRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val packageName: String = "",
    val appLabel: String = "",
    val blocked: Boolean = false,
    val strictMode: Boolean = false,
    val studySessionBlock: Boolean = true,
    val dailyLimitMinutes: Long = 0L,
    val cooldownSeconds: Long = 30L,
    val tempBlockUntilMillis: Long = 0L,
    val scheduleEnabled: Boolean = false,
    val scheduleStartMinute: Long = 360L,
    val scheduleEndMinute: Long = 1320L,
    val scheduleDaysCsv: String = "1,2,3,4,5,6,7",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockEventLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "BLOCK_TRIGGERED",
    val packageName: String = "",
    val appLabel: String = "",
    val reason: String = "",
    val durationMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NeetChapter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "BIOLOGY",
    val unitName: String = "",
    val chapterName: String = "",
    val status: String = "NOT_STARTED",
    val revisionCount: Long = 0L,
    val confidenceLevel: Long = 3L,
    val studyMinutes: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NeetSyllabusProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chapterId: String = "",
    val classLevel: Long = 11L,
    val subject: String = "PHYSICS",
    val chemistryBranch: String = "NONE",
    val officialUnit: String = "",
    val chapterName: String = "",
    val status: String = "UNEXPOSED",
    val completedTopicIds: List<String> = emptyList(),
    val totalTopicCount: Long = 1L,
    val revisionCount: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NeetMockTest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val testName: String = "",
    val physicsScore: Long = 0L,
    val chemistryScore: Long = 0L,
    val biologyScore: Long = 0L,
    val totalScore: Long = 0L,
    val accuracyPercent: Long = 0L,
    val dateIso: String = "",
    val reflection: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ManualUsageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val appLabel: String = "",
    val minutesSpent: Long = 1L,
    val dateIso: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeviceDailyTelemetry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateIso: String = "",
    val timeZoneId: String = "",
    val totalScreenTimeMs: Long = 0L,
    val unlockCount: Long = 0L,
    val screenOnCount: Long = 0L,
    val screenOffCount: Long = 0L,
    val pickupEstimateCount: Long = 0L,
    val appLaunchCount: Long = 0L,
    val totalNotificationCount: Long = 0L,
    val topAppsSummary: String = "",
    val topNotifAppsSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- Enums & UI State Models ---

enum class FocusPreset(val id: String, val label: String, val focusMin: Int, val breakMin: Int) {
    POMODORO_25("POMODORO_25", "25m Pomodoro", 25, 5),
    FOCUS_50("FOCUS_50", "50m Focus", 50, 10),
    DEEP_90("DEEP_90", "90m Deep Work", 90, 15),
    CUSTOM("CUSTOM", "Custom", 45, 10)
}

enum class StudySubject(
    val key: String,
    val displayName: String,
    val shortLabel: String,
    val colorKey: String
) {
    PHYSICS("PHYSICS", "Physics", "Phy", "SUBJECT_PHYSICS"),
    CHEMISTRY("CHEMISTRY", "Chemistry", "Chem", "SUBJECT_CHEMISTRY"),
    BOTANY("BOTANY", "Botany", "Bot", "SUBJECT_BOTANY"),
    ZOOLOGY("ZOOLOGY", "Zoology", "Zoo", "SUBJECT_ZOOLOGY");

    companion object {
        fun fromKeyOrNull(raw: String?): StudySubject? {
            if (raw.isNullOrBlank()) return null
            val normalized = raw.trim().uppercase()
            return entries.firstOrNull {
                it.key == normalized || it.displayName.uppercase() == normalized
            }
        }
    }
}

enum class NeetSubject(val key: String, val displayName: String, val maxMarks: Int) {
    PHYSICS("PHYSICS", "Physics", 180),
    CHEMISTRY("CHEMISTRY", "Chemistry", 180),
    BIOLOGY("BIOLOGY", "Biology", 360)
}

enum class ChapterStatus(val key: String, val label: String) {
    NOT_STARTED("NOT_STARTED", "Not Started"),
    IN_PROGRESS("IN_PROGRESS", "In Progress"),
    REVISED("REVISED", "Revised"),
    MASTERED("MASTERED", "Mastered");

    companion object {
        fun fromKey(raw: String): ChapterStatus =
            entries.firstOrNull { it.key == raw } ?: NOT_STARTED
    }
}

enum class UsageTimeframe(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

data class InstalledAppInfo(
    val packageName: String,
    val appLabel: String,
    val isCommonDistraction: Boolean = false
)

data class AppUsageStat(
    val packageName: String,
    val appLabel: String,
    val totalTimeMs: Long,
    val launchCount: Int,
    val averageSessionMs: Long,
    val lastTimeUsedMs: Long,
    val isDistractingCategory: Boolean,
    val maxSessionMs: Long = 0L
)

data class UsageTrendPoint(
    val label: String,
    val minutes: Int
)

data class DeviceUsageSnapshot(
    val hasPermission: Boolean = false,
    val lastSyncedMillis: Long = 0L,
    val todayTotalMs: Long = 0L,
    val yesterdayTotalMs: Long = 0L,
    val todayUnlockCount: Int = 0,
    val todayScreenOnCount: Int = 0,
    val todayScreenOffCount: Int = 0,
    val todayPickupEstimateCount: Int = 0,
    val todayAppLaunchCount: Int = 0,
    val weeklyTotalMs: Long = 0L,
    val monthlyTotalMs: Long = 0L,
    val todayAppStats: List<AppUsageStat> = emptyList(),
    val weeklyAppStats: List<AppUsageStat> = emptyList(),
    val monthlyAppStats: List<AppUsageStat> = emptyList(),
    val dailyHourlyTrend: List<UsageTrendPoint> = emptyList(),
    val weeklyDailyTrend: List<UsageTrendPoint> = emptyList(),
    val monthlyTrend: List<UsageTrendPoint> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val errorNote: String? = null
)

data class DeepLockLocalState(
    val active: Boolean = false,
    val endsAtMillis: Long = 0L,
    val totalDurationMinutes: Int = 60,
    val strictMode: Boolean = true,
    val cooldownSeconds: Int = 30,
    val lockedPackages: Set<String> = emptySet(),
    val interruptions: Int = 0
)

data class FocusTimerUiState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val onBreak: Boolean = false,
    val activeSessionId: String? = null,
    val preset: FocusPreset = FocusPreset.FOCUS_50,
    val taskTitle: String = "",
    val selectedSubject: StudySubject? = null,
    val subjectTag: String = "",
    val selectedChapterId: String? = null,
    val selectedChapterName: String = "",
    val plannedMinutes: Int = 50,
    val breakMinutes: Int = 10,
    val remainingSeconds: Int = 50 * 60,
    val elapsedFocusSeconds: Int = 0,
    val pausedSeconds: Int = 0,
    val sessionStartTimestampMs: Long = 0L,
    val interruptions: Int = 0,
    val blockAppsDuringSession: Boolean = true
)

data class AiCoachMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object NeetCurriculumTemplates {
    data class ChapterSeed(val subject: String, val unit: String, val chapter: String)

    val starterChapters = listOf(
        // Physics High-Yield
        ChapterSeed("PHYSICS", "Mechanics", "Laws of Motion & Friction"),
        ChapterSeed("PHYSICS", "Mechanics", "Rotational Motion"),
        ChapterSeed("PHYSICS", "Electrodynamics", "Electrostatics & Capacitance"),
        ChapterSeed("PHYSICS", "Electrodynamics", "Current Electricity"),
        ChapterSeed("PHYSICS", "Optics", "Ray Optics & Optical Instruments"),
        ChapterSeed("PHYSICS", "Modern Physics", "Semiconductor Electronics"),
        // Chemistry High-Yield
        ChapterSeed("CHEMISTRY", "Physical Chemistry", "Chemical Kinetics & Equilibrium"),
        ChapterSeed("CHEMISTRY", "Physical Chemistry", "Electrochemistry"),
        ChapterSeed("CHEMISTRY", "Inorganic Chemistry", "Chemical Bonding & Molecular Structure"),
        ChapterSeed("CHEMISTRY", "Inorganic Chemistry", "Coordination Compounds"),
        ChapterSeed("CHEMISTRY", "Organic Chemistry", "Aldehydes, Ketones & Carboxylic Acids"),
        ChapterSeed("CHEMISTRY", "Organic Chemistry", "Biomolecules & Polymers"),
        // Biology High-Yield
        ChapterSeed("BIOLOGY", "Genetics", "Molecular Basis of Inheritance"),
        ChapterSeed("BIOLOGY", "Genetics", "Principles of Inheritance & Variation"),
        ChapterSeed("BIOLOGY", "Human Physiology", "Neural Control & Coordination"),
        ChapterSeed("BIOLOGY", "Human Physiology", "Body Fluids & Circulation"),
        ChapterSeed("BIOLOGY", "Biotechnology", "Biotechnology: Principles & Processes"),
        ChapterSeed("BIOLOGY", "Plant Physiology", "Photosynthesis in Higher Plants")
    )
}

fun sanitizeRuleId(packageName: String): String {
    val cleaned = packageName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return cleaned.take(120).ifBlank { "app_rule" }
}
