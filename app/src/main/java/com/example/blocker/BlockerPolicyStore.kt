package com.example.blocker

import android.content.Context
import com.example.data.AppBlockRule
import com.example.data.DeepLockLocalState
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class PendingAuditEvent(
    val eventType: String,
    val packageName: String,
    val appLabel: String,
    val reason: String,
    val durationMinutes: Long
)

data class BlockDecision(
    val shouldBlock: Boolean,
    val sessionName: String = "",
    val reasonTitle: String = "",
    val reasonDetail: String = "",
    val strictMode: Boolean = false,
    val cooldownSeconds: Int = 30,
    val remainingLockMillis: Long = 0L,
    val appLabel: String = ""
)

class BlockerPolicyStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val focusClock = com.example.focus.AndroidFocusClock(appContext)

    fun syncAppRules(rules: List<AppBlockRule>) {
        val arr = JSONArray()
        for (r in rules) {
            val obj = JSONObject().apply {
                put("packageName", r.packageName)
                put("appLabel", r.appLabel)
                put("blocked", r.blocked)
                put("strictMode", r.strictMode)
                put("studySessionBlock", r.studySessionBlock)
                put("dailyLimitMinutes", r.dailyLimitMinutes)
                put("cooldownSeconds", r.cooldownSeconds)
                put("tempBlockUntilMillis", r.tempBlockUntilMillis)
                put("scheduleEnabled", r.scheduleEnabled)
                put("scheduleStartMinute", r.scheduleStartMinute)
                put("scheduleEndMinute", r.scheduleEndMinute)
                put("scheduleDaysCsv", r.scheduleDaysCsv)
            }
            arr.put(obj)
        }
        prefs.edit()
            .putString(KEY_RULES_JSON, arr.toString())
            .putLong(KEY_LAST_POLICY_SYNC_MS, System.currentTimeMillis())
            .commit()
    }

    fun readAppRules(): List<AppBlockRule> {
        val raw = prefs.getString(KEY_RULES_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<AppBlockRule>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    AppBlockRule(
                        packageName = obj.optString("packageName"),
                        appLabel = obj.optString("appLabel"),
                        blocked = obj.optBoolean("blocked"),
                        strictMode = obj.optBoolean("strictMode"),
                        studySessionBlock = obj.optBoolean("studySessionBlock"),
                        dailyLimitMinutes = obj.optLong("dailyLimitMinutes"),
                        cooldownSeconds = obj.optLong("cooldownSeconds", 30L),
                        tempBlockUntilMillis = obj.optLong("tempBlockUntilMillis"),
                        scheduleEnabled = obj.optBoolean("scheduleEnabled"),
                        scheduleStartMinute = obj.optLong("scheduleStartMinute", 360L),
                        scheduleEndMinute = obj.optLong("scheduleEndMinute", 1320L),
                        scheduleDaysCsv = obj.optString("scheduleDaysCsv", "1,2,3,4,5,6,7")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getLastPolicySyncMs(): Long = prefs.getLong(KEY_LAST_POLICY_SYNC_MS, 0L)

    fun setGlobalStrictMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GLOBAL_STRICT_MODE, enabled).commit()
    }

    fun isGlobalStrictMode(): Boolean = prefs.getBoolean(KEY_GLOBAL_STRICT_MODE, false)

    fun setFocusSessionActive(
        active: Boolean,
        taskTitle: String,
        remainingMillis: Long = 0L,
        resetInterruptions: Boolean = false
    ) {
        val nowWall = System.currentTimeMillis()
        val wasActive = prefs.getBoolean(KEY_FOCUS_ACTIVE, false)
        val editor = prefs.edit()
            .putBoolean(KEY_FOCUS_ACTIVE, active)
            .putString(KEY_FOCUS_TASK, taskTitle)
            .putLong(KEY_FOCUS_ENDS_AT_MS, if (active && remainingMillis > 0L) nowWall + remainingMillis else 0L)
        if (active && (!wasActive || resetInterruptions)) {
            editor.putInt(KEY_FOCUS_INTERRUPTIONS, 0)
        }
        editor.commit()
    }

    fun isFocusSessionActive(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!prefs.getBoolean(KEY_FOCUS_ACTIVE, false)) return false
        val endsAt = prefs.getLong(KEY_FOCUS_ENDS_AT_MS, 0L)
        if (endsAt > 0L && nowMillis >= endsAt + 2_000L) {
            return false
        }
        return true
    }

    fun getFocusTaskTitle(): String = prefs.getString(KEY_FOCUS_TASK, "Active Focus Session").orEmpty()

    fun getFocusRemainingMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        if (!isFocusSessionActive(nowMillis)) return 0L
        val endsAt = prefs.getLong(KEY_FOCUS_ENDS_AT_MS, 0L)
        return if (endsAt > nowMillis) endsAt - nowMillis else 0L
    }

    fun incrementFocusSessionInterruptions(): Int {
        val next = prefs.getInt(KEY_FOCUS_INTERRUPTIONS, 0) + 1
        prefs.edit().putInt(KEY_FOCUS_INTERRUPTIONS, next).apply()
        return next
    }

    fun getFocusSessionInterruptions(): Int = prefs.getInt(KEY_FOCUS_INTERRUPTIONS, 0)

    fun saveDeepLockState(state: DeepLockLocalState) {
        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        val bootCount = focusClock.bootCount()
        val remainingMs = (state.endsAtMillis - nowWall).coerceAtLeast(0L)
        val endElapsedMs = if (state.active && remainingMs > 0L) nowElapsed + remainingMs else 0L

        prefs.edit()
            .putBoolean(KEY_DEEPLOCK_ACTIVE, state.active)
            .putLong(KEY_DEEPLOCK_ENDS, state.endsAtMillis)
            .putLong(KEY_DEEPLOCK_END_ELAPSED, endElapsedMs)
            .putInt(KEY_DEEPLOCK_BOOT_COUNT, bootCount)
            .putInt(KEY_DEEPLOCK_TOTAL_MIN, state.totalDurationMinutes)
            .putBoolean(KEY_DEEPLOCK_STRICT, state.strictMode)
            .putInt(KEY_DEEPLOCK_COOLDOWN, state.cooldownSeconds)
            .putStringSet(KEY_DEEPLOCK_PACKAGES, state.lockedPackages.toSet())
            .putInt(KEY_DEEPLOCK_INTERRUPTIONS, state.interruptions)
            .commit()
    }

    fun readDeepLockState(): DeepLockLocalState {
        val active = prefs.getBoolean(KEY_DEEPLOCK_ACTIVE, false)
        val storedEndsWall = prefs.getLong(KEY_DEEPLOCK_ENDS, 0L)
        val storedEndElapsed = prefs.getLong(KEY_DEEPLOCK_END_ELAPSED, 0L)
        val storedBootCount = prefs.getInt(KEY_DEEPLOCK_BOOT_COUNT, -1)

        val nowWall = focusClock.wallTimeMs()
        val nowElapsed = focusClock.elapsedRealtimeMs()
        val currentBootCount = focusClock.bootCount()

        // Prefer monotonic remaining calculation within the same device boot so wall-clock
        // adjustments cannot prematurely disable Deep Lock; fall back to wall clock across reboots.
        val effectiveEndsWall = if (
            active &&
            storedEndElapsed > 0L &&
            storedBootCount >= 0 &&
            storedBootCount == currentBootCount
        ) {
            val remainingMonotonic = (storedEndElapsed - nowElapsed).coerceAtLeast(0L)
            nowWall + remainingMonotonic
        } else {
            storedEndsWall
        }

        val effectiveActive = active && effectiveEndsWall > nowWall
        if (active && !effectiveActive) {
            prefs.edit()
                .putBoolean(KEY_DEEPLOCK_ACTIVE, false)
                .putLong(KEY_DEEPLOCK_END_ELAPSED, 0L)
                .commit()
        }
        return DeepLockLocalState(
            active = effectiveActive,
            endsAtMillis = if (effectiveActive) effectiveEndsWall else 0L,
            totalDurationMinutes = prefs.getInt(KEY_DEEPLOCK_TOTAL_MIN, 60),
            strictMode = prefs.getBoolean(KEY_DEEPLOCK_STRICT, true),
            cooldownSeconds = prefs.getInt(KEY_DEEPLOCK_COOLDOWN, 30),
            lockedPackages = prefs.getStringSet(KEY_DEEPLOCK_PACKAGES, emptySet())?.toSet() ?: emptySet(),
            interruptions = prefs.getInt(KEY_DEEPLOCK_INTERRUPTIONS, 0)
        )
    }

    fun incrementDeepLockInterruptions() {
        val current = prefs.getInt(KEY_DEEPLOCK_INTERRUPTIONS, 0)
        prefs.edit().putInt(KEY_DEEPLOCK_INTERRUPTIONS, current + 1).apply()
    }

    fun recordOverrideAttempt(): Int {
        val next = prefs.getInt(KEY_OVERRIDE_ATTEMPTS_COUNT, 0) + 1
        prefs.edit().putInt(KEY_OVERRIDE_ATTEMPTS_COUNT, next).apply()
        return next
    }

    fun getLocalOverrideAttemptsCount(): Int = prefs.getInt(KEY_OVERRIDE_ATTEMPTS_COUNT, 0)

    fun grantTemporaryOverride(packageName: String, durationMinutes: Int = 5) {
        val until = System.currentTimeMillis() + durationMinutes * 60_000L
        prefs.edit().putLong("$KEY_OVERRIDE_PREFIX$packageName", until).commit()
    }

    fun getOverrideUntilMillis(packageName: String): Long =
        prefs.getLong("$KEY_OVERRIDE_PREFIX$packageName", 0L)

    fun hasActiveOverride(packageName: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val until = getOverrideUntilMillis(packageName)
        return until > nowMillis
    }

    fun recordLastEnforcementCheck(packageName: String, blocked: Boolean, nowMillis: Long = System.currentTimeMillis()) {
        val editor = prefs.edit()
            .putLong(KEY_LAST_CHECK_MS, nowMillis)
            .putString(KEY_LAST_CHECK_PKG, packageName)
        if (blocked) {
            editor
                .putString(KEY_LAST_BLOCKED_PKG, packageName)
                .putLong(KEY_LAST_BLOCKED_MS, nowMillis)
        }
        editor.apply()
    }

    fun getLastEnforcementCheckMs(): Long = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
    fun getLastCheckedPackage(): String = prefs.getString(KEY_LAST_CHECK_PKG, "").orEmpty()
    fun getLastBlockedPackage(): String = prefs.getString(KEY_LAST_BLOCKED_PKG, "").orEmpty()
    fun getLastBlockedAtMs(): Long = prefs.getLong(KEY_LAST_BLOCKED_MS, 0L)

    fun enqueueAuditEvent(event: PendingAuditEvent) {
        val existingRaw = prefs.getString(KEY_PENDING_EVENTS, "[]") ?: "[]"
        val arr = try {
            JSONArray(existingRaw)
        } catch (_: Exception) {
            JSONArray()
        }
        arr.put(
            JSONObject().apply {
                put("eventType", event.eventType)
                put("packageName", event.packageName)
                put("appLabel", event.appLabel)
                put("reason", event.reason)
                put("durationMinutes", event.durationMinutes)
            }
        )
        prefs.edit().putString(KEY_PENDING_EVENTS, arr.toString()).apply()
    }

    fun drainPendingAuditEvents(): List<PendingAuditEvent> {
        val raw = prefs.getString(KEY_PENDING_EVENTS, null) ?: return emptyList()
        prefs.edit().remove(KEY_PENDING_EVENTS).apply()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                PendingAuditEvent(
                    eventType = obj.optString("eventType", "BLOCK_TRIGGERED"),
                    packageName = obj.optString("packageName", ""),
                    appLabel = obj.optString("appLabel", "App"),
                    reason = obj.optString("reason", ""),
                    durationMinutes = obj.optLong("durationMinutes", 0L)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun evaluatePackage(packageName: String, todayUsedMillis: Long): BlockDecision {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val secondOfMinute = cal.get(Calendar.SECOND)
        return BlockerPolicyEvaluator.evaluate(
            packageName = packageName,
            todayUsedMillis = todayUsedMillis,
            nowMillis = now,
            dayOfWeek = dayOfWeek,
            minuteOfDay = minuteOfDay,
            secondOfMinute = secondOfMinute,
            deepLock = readDeepLockState(),
            rules = readAppRules(),
            focusSessionActive = isFocusSessionActive(now),
            focusTaskTitle = getFocusTaskTitle(),
            focusRemainingMillis = getFocusRemainingMillis(now),
            globalStrictMode = isGlobalStrictMode(),
            hasActiveOverride = hasActiveOverride(packageName, now)
        )
    }

    fun computeNextBoundaryDelayMs(packageName: String, todayUsedMillis: Long): Long? {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val secondOfMinute = cal.get(Calendar.SECOND)
        return BlockerPolicyEvaluator.computeNextBoundaryDelayMs(
            packageName = packageName,
            todayUsedMillis = todayUsedMillis,
            nowMillis = now,
            dayOfWeek = dayOfWeek,
            minuteOfDay = minuteOfDay,
            secondOfMinute = secondOfMinute,
            overrideUntilMillis = getOverrideUntilMillis(packageName),
            rules = readAppRules()
        )
    }

    companion object {
        private const val PREFS_NAME = "regeneration_blocker_policy_store"
        private const val KEY_RULES_JSON = "rules_json"
        private const val KEY_LAST_POLICY_SYNC_MS = "last_policy_sync_ms"
        private const val KEY_GLOBAL_STRICT_MODE = "global_strict_mode"
        private const val KEY_FOCUS_ACTIVE = "focus_active"
        private const val KEY_FOCUS_TASK = "focus_task"
        private const val KEY_FOCUS_ENDS_AT_MS = "focus_ends_at_ms"
        private const val KEY_FOCUS_INTERRUPTIONS = "focus_interruptions"
        private const val KEY_DEEPLOCK_ACTIVE = "deeplock_active"
        private const val KEY_DEEPLOCK_ENDS = "deeplock_ends"
        private const val KEY_DEEPLOCK_END_ELAPSED = "deeplock_end_elapsed"
        private const val KEY_DEEPLOCK_BOOT_COUNT = "deeplock_boot_count"
        private const val KEY_DEEPLOCK_TOTAL_MIN = "deeplock_total_min"
        private const val KEY_DEEPLOCK_STRICT = "deeplock_strict"
        private const val KEY_DEEPLOCK_COOLDOWN = "deeplock_cooldown"
        private const val KEY_DEEPLOCK_PACKAGES = "deeplock_packages"
        private const val KEY_DEEPLOCK_INTERRUPTIONS = "deeplock_interruptions"
        private const val KEY_OVERRIDE_ATTEMPTS_COUNT = "override_attempts_count"
        private const val KEY_OVERRIDE_PREFIX = "override_until_"
        private const val KEY_PENDING_EVENTS = "pending_events_json"
        private const val KEY_LAST_CHECK_MS = "last_enforcement_check_ms"
        private const val KEY_LAST_CHECK_PKG = "last_checked_pkg"
        private const val KEY_LAST_BLOCKED_PKG = "last_blocked_pkg"
        private const val KEY_LAST_BLOCKED_MS = "last_blocked_ms"
    }
}
