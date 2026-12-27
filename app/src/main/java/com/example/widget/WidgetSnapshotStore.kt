package com.example.widget

import android.content.Context
import com.example.analytics.ActiveTimerSession
import com.example.analytics.FocusTimerEngine
import com.example.data.FocusSession
import com.example.device.local.RegenerationLocalDatabase
import com.example.focus.AndroidFocusClock
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WidgetResolvedInputs(
    val userDisplayName: String,
    val dailyTargetMinutes: Long,
    val profileStreakDays: Int,
    val disciplineScore: Int,
    val sessions: List<FocusSession>,
    val lastFeedEpochMs: Long,
    val isTimerRunning: Boolean = false,
    val isTimerPaused: Boolean = false,
    val activeSubjectLabel: String = "",
    val activeRemainingSeconds: Int = 0
)

/**
 * Lightweight SharedPreferences + Room bridge so Home Screen Widgets can render
 * authoritative focus sessions, streaks, active focus timers, daily goals, and 1h leaderboard
 * updates even when the main Activity process is not active.
 */
class WidgetSnapshotStore(context: Context) {

    private val appCtx = context.applicationContext
    private val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveUserMetadata(
        userId: String,
        displayName: String,
        dailyFocusTargetMinutes: Long,
        profileStreakDays: Int,
        disciplineScore: Int
    ) {
        prefs.edit()
            .putString(KEY_USER_ID, userId.trim())
            .putString(KEY_DISPLAY_NAME, displayName.trim().ifBlank { "Scholar" })
            .putLong(KEY_DAILY_TARGET_MIN, dailyFocusTargetMinutes.coerceIn(15L, 720L))
            .putInt(KEY_PROFILE_STREAK, profileStreakDays.coerceAtLeast(0))
            .putInt(KEY_DISCIPLINE_SCORE, disciplineScore.coerceIn(0, 100))
            .apply()
    }

    fun markLeaderboardFeedUpdated(nowMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_LB_FEED_MS, nowMillis).apply()
    }

    suspend fun loadWidgetInputs(): WidgetResolvedInputs = withContext(Dispatchers.IO) {
        val authUid = runCatching { Firebase.auth.currentUser?.uid.orEmpty() }.getOrDefault("")
        val cachedUid = prefs.getString(KEY_USER_ID, "").orEmpty()
        val effectiveUid = authUid.ifBlank { cachedUid }

        val authName = runCatching { Firebase.auth.currentUser?.displayName.orEmpty() }.getOrDefault("")
        val cachedName = prefs.getString(KEY_DISPLAY_NAME, "Scholar").orEmpty()
        val displayName = cachedName.ifBlank { authName }.ifBlank { "Scholar" }

        val dailyTarget = prefs.getLong(KEY_DAILY_TARGET_MIN, 240L).coerceIn(15L, 720L)
        val profileStreak = prefs.getInt(KEY_PROFILE_STREAK, 0).coerceAtLeast(0)
        val disciplineScore = prefs.getInt(KEY_DISCIPLINE_SCORE, 0).coerceIn(0, 100)
        val lastFeedMs = prefs.getLong(KEY_LAST_LB_FEED_MS, 0L)

        val localDb = RegenerationLocalDatabase.getInstance(appCtx)
        val entities = runCatching {
            localDb.focusDao().getSessionsForUser(effectiveUid)
        }.getOrDefault(emptyList())

        val activeEntity = runCatching { localDb.focusDao().getActiveTimer() }.getOrNull()
        val activeSession = activeEntity?.let { ActiveTimerSession.fromEntityOrNull(it) }
        var timerRunning = false
        var timerPaused = false
        var activeSubject = ""
        var activeRemainingSec = 0
        if (activeSession != null && !activeSession.onBreak) {
            val clock = AndroidFocusClock(appCtx)
            val snap = FocusTimerEngine.snapshot(
                session = activeSession,
                nowWallMs = clock.wallTimeMs(),
                nowElapsedMs = clock.elapsedRealtimeMs(),
                currentBootCount = clock.bootCount()
            )
            if (!snap.rebootDetected && !snap.targetReached) {
                timerRunning = true
                timerPaused = activeSession.paused
                activeSubject = activeSession.subject.displayName
                activeRemainingSec = snap.remainingSeconds
            }
        }

        WidgetResolvedInputs(
            userDisplayName = displayName,
            dailyTargetMinutes = dailyTarget,
            profileStreakDays = profileStreak,
            disciplineScore = disciplineScore,
            sessions = entities.map { it.toDomainSession() },
            lastFeedEpochMs = lastFeedMs,
            isTimerRunning = timerRunning,
            isTimerPaused = timerPaused,
            activeSubjectLabel = activeSubject,
            activeRemainingSeconds = activeRemainingSec
        )
    }

    companion object {
        private const val PREFS_NAME = "regeneration_widget_cache"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_DAILY_TARGET_MIN = "daily_focus_target_min"
        private const val KEY_PROFILE_STREAK = "profile_streak_days"
        private const val KEY_DISCIPLINE_SCORE = "discipline_score"
        private const val KEY_LAST_LB_FEED_MS = "last_lb_feed_ms"
    }
}
