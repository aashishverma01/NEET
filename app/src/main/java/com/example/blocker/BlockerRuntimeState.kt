package com.example.blocker

import com.example.data.AppBlockRule
import com.example.data.DeepLockLocalState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

/**
 * Truthful native blocker enforcement states.
 * ACTIVE is NEVER reported unless Android Accessibility permission is granted,
 * the native AccessibilityService is actually bound/connected, and at least one
 * blocking rule or session is actively enforcing right now.
 */
enum class BlockerEnforcementStatus(val badgeLabel: String, val headline: String) {
    ACTIVE("ACTIVE", "Enforcement Active"),
    SCHEDULED("SCHEDULED", "Scheduled (Armed)"),
    INACTIVE("INACTIVE", "Blocking Disabled"),
    PERMISSION_REQUIRED("PERMISSION REQUIRED", "Accessibility Permission Missing"),
    SERVICE_UNAVAILABLE("SERVICE UNAVAILABLE", "Native Enforcement Service Disconnected")
}

enum class BlockerModeLabel(val displayName: String) {
    NONE("None"),
    NORMAL("Normal Block"),
    SCHEDULED("Scheduled Block"),
    FOCUS_SHIELD("Focus Study Shield"),
    STRICT("Strict Block"),
    DEEP_LOCK("Deep Lock")
}

data class BlockerDiagnosticSnapshot(
    val status: BlockerEnforcementStatus = BlockerEnforcementStatus.PERMISSION_REQUIRED,
    val accessibilityPermissionGranted: Boolean = false,
    val nativeServiceConnected: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val notificationPermissionGranted: Boolean = false,
    val activeRulesCount: Int = 0,
    val scheduledRulesCount: Int = 0,
    val selectedAppsCount: Int = 0,
    val currentMode: BlockerModeLabel = BlockerModeLabel.NONE,
    val lastEnforcementCheckMs: Long = 0L,
    val lastCheckedPackage: String = "",
    val lastBlockedPackage: String = "",
    val lastBlockedAtMs: Long = 0L,
    val serviceConnectedAtMs: Long = 0L,
    val statusExplanation: String = ""
)

/**
 * Live in-process connection state reported strictly by [RegenerationAccessibilityService].
 * UI code MUST NEVER write to this object; only the real Android AccessibilityService lifecycle
 * callbacks update it so status reporting is always truthful.
 */
object BlockerRuntimeState {

    data class LiveServiceTelemetry(
        val serviceConnected: Boolean = false,
        val connectedAtMs: Long = 0L,
        val disconnectedAtMs: Long = 0L,
        val lastEnforcementCheckMs: Long = 0L,
        val lastCheckedPackage: String = "",
        val lastBlockedPackage: String = "",
        val lastBlockedAtMs: Long = 0L
    )

    private val _telemetry = MutableStateFlow(LiveServiceTelemetry())
    val telemetry: StateFlow<LiveServiceTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var activeServiceRef: java.lang.ref.WeakReference<RegenerationAccessibilityService>? = null

    @Volatile
    private var shieldActivityForeground: Boolean = false

    fun onServiceConnected(service: RegenerationAccessibilityService, nowMs: Long = System.currentTimeMillis()) {
        activeServiceRef = java.lang.ref.WeakReference(service)
        _telemetry.value = _telemetry.value.copy(
            serviceConnected = true,
            connectedAtMs = nowMs
        )
    }

    fun onServiceDisconnected(nowMs: Long = System.currentTimeMillis()) {
        activeServiceRef = null
        _telemetry.value = _telemetry.value.copy(
            serviceConnected = false,
            disconnectedAtMs = nowMs
        )
    }

    fun setShieldActivityForeground(visible: Boolean) {
        shieldActivityForeground = visible
    }

    fun isShieldActivityForeground(): Boolean = shieldActivityForeground

    fun onEnforcementCheck(
        packageName: String,
        blocked: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val prev = _telemetry.value
        _telemetry.value = prev.copy(
            lastEnforcementCheckMs = nowMs,
            lastCheckedPackage = packageName,
            lastBlockedPackage = if (blocked) packageName else prev.lastBlockedPackage,
            lastBlockedAtMs = if (blocked) nowMs else prev.lastBlockedAtMs
        )
    }

    fun isServiceConnected(): Boolean = _telemetry.value.serviceConnected && activeServiceRef?.get() != null

    fun currentServiceOrNull(): RegenerationAccessibilityService? = activeServiceRef?.get()

    fun dismissOverlayIfShowing() {
        activeServiceRef?.get()?.dismissInstantOverlay()
    }

    fun requestImmediateForegroundCheck() {
        activeServiceRef?.get()?.checkCurrentForegroundNow()
    }
}

/**
 * Pure, deterministic evaluator that computes truthful blocker status, mode, and active counts.
 */
object BlockerStatusEvaluator {

    fun evaluate(
        accessibilityPermissionGranted: Boolean,
        nativeServiceConnected: Boolean,
        batteryOptimizationIgnored: Boolean,
        notificationPermissionGranted: Boolean,
        rules: List<AppBlockRule>,
        deepLock: DeepLockLocalState,
        focusSessionActive: Boolean,
        globalStrictMode: Boolean,
        nowMillis: Long,
        dayOfWeek: Int = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.DAY_OF_WEEK),
        minuteOfDay: Int = Calendar.getInstance().apply { timeInMillis = nowMillis }.let {
            it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
        },
        lastEnforcementCheckMs: Long = 0L,
        lastCheckedPackage: String = "",
        lastBlockedPackage: String = "",
        lastBlockedAtMs: Long = 0L,
        serviceConnectedAtMs: Long = 0L
    ): BlockerDiagnosticSnapshot {
        val deepLockActive = deepLock.active && deepLock.endsAtMillis > nowMillis && deepLock.lockedPackages.isNotEmpty()
        val selectedApps = LinkedHashSet<String>()
        var activeRuleCount = 0
        var scheduledOnlyCount = 0
        var anyActiveStrictRule = false
        var anyActiveSchedule = false
        var anyActiveFocusShield = false
        var anyActiveNormalOrTemp = false

        if (deepLockActive) {
            selectedApps.addAll(deepLock.lockedPackages)
            activeRuleCount += deepLock.lockedPackages.size
        }

        for (rule in rules) {
            val isPermanent = rule.blocked
            val isTempActive = rule.tempBlockUntilMillis > nowMillis
            val isScheduleArmed = rule.scheduleEnabled
            val isScheduleActiveNow = isScheduleArmed &&
                BlockerPolicyEvaluator.isWithinScheduleWindow(rule, dayOfWeek, minuteOfDay)
            val isStudyArmed = rule.studySessionBlock
            val isStudyActiveNow = isStudyArmed && focusSessionActive
            val hasDailyLimit = rule.dailyLimitMinutes > 0L

            val isConfigured = isPermanent || isTempActive || isScheduleArmed || isStudyArmed || hasDailyLimit
            if (isConfigured) {
                selectedApps.add(rule.packageName)
            }

            val isEnforcingRightNow = isPermanent || isTempActive || isScheduleActiveNow || isStudyActiveNow
            if (isEnforcingRightNow) {
                // Avoid double-counting a package already counted by Deep Lock
                if (!deepLockActive || rule.packageName !in deepLock.lockedPackages) {
                    activeRuleCount++
                }
                if (rule.strictMode || globalStrictMode) anyActiveStrictRule = true
                if (isScheduleActiveNow) anyActiveSchedule = true
                if (isStudyActiveNow) anyActiveFocusShield = true
                if (isPermanent || isTempActive) anyActiveNormalOrTemp = true
            } else if (isScheduleArmed || isStudyArmed || hasDailyLimit) {
                scheduledOnlyCount++
            }
        }

        val currentMode = when {
            deepLockActive -> BlockerModeLabel.DEEP_LOCK
            activeRuleCount > 0 && (globalStrictMode || anyActiveStrictRule) -> BlockerModeLabel.STRICT
            anyActiveFocusShield -> BlockerModeLabel.FOCUS_SHIELD
            anyActiveSchedule && !anyActiveNormalOrTemp -> BlockerModeLabel.SCHEDULED
            activeRuleCount > 0 -> BlockerModeLabel.NORMAL
            scheduledOnlyCount > 0 -> BlockerModeLabel.SCHEDULED
            else -> BlockerModeLabel.NONE
        }

        val status = when {
            !accessibilityPermissionGranted -> BlockerEnforcementStatus.PERMISSION_REQUIRED
            !nativeServiceConnected -> BlockerEnforcementStatus.SERVICE_UNAVAILABLE
            activeRuleCount > 0 -> BlockerEnforcementStatus.ACTIVE
            scheduledOnlyCount > 0 -> BlockerEnforcementStatus.SCHEDULED
            else -> BlockerEnforcementStatus.INACTIVE
        }

        val explanation = when (status) {
            BlockerEnforcementStatus.ACTIVE ->
                "Native Accessibility Service is connected and enforcing $activeRuleCount active restriction(s)."
            BlockerEnforcementStatus.SCHEDULED ->
                "Native Accessibility Service is connected. $scheduledOnlyCount scheduled/study/limit rule(s) are armed and will enforce automatically when triggered."
            BlockerEnforcementStatus.INACTIVE ->
                "Native Accessibility Service is connected, but no apps are currently selected for blocking."
            BlockerEnforcementStatus.PERMISSION_REQUIRED ->
                "Android Accessibility permission is OFF. Apps CANNOT be blocked until you enable REGENERATION in Android Accessibility Settings."
            BlockerEnforcementStatus.SERVICE_UNAVAILABLE ->
                "Accessibility permission is toggled ON in Settings, but Android has disconnected the native service (often due to battery optimization or crash). Re-toggle REGENERATION in Accessibility Settings and set Battery to Unrestricted."
        }

        return BlockerDiagnosticSnapshot(
            status = status,
            accessibilityPermissionGranted = accessibilityPermissionGranted,
            nativeServiceConnected = nativeServiceConnected,
            batteryOptimizationIgnored = batteryOptimizationIgnored,
            notificationPermissionGranted = notificationPermissionGranted,
            activeRulesCount = activeRuleCount,
            scheduledRulesCount = scheduledOnlyCount,
            selectedAppsCount = selectedApps.size,
            currentMode = currentMode,
            lastEnforcementCheckMs = lastEnforcementCheckMs,
            lastCheckedPackage = lastCheckedPackage,
            lastBlockedPackage = lastBlockedPackage,
            lastBlockedAtMs = lastBlockedAtMs,
            serviceConnectedAtMs = serviceConnectedAtMs,
            statusExplanation = explanation
        )
    }

    /**
     * Returns true when a rule for [packageName] is protected against ordinary single-tap disabling
     * due to an active Deep Lock or active Strict Block.
     */
    fun isRuleProtectedByStrictOrDeepLock(
        packageName: String,
        existingRule: AppBlockRule?,
        deepLock: DeepLockLocalState,
        globalStrictMode: Boolean,
        nowMillis: Long,
        dayOfWeek: Int = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.DAY_OF_WEEK),
        minuteOfDay: Int = Calendar.getInstance().apply { timeInMillis = nowMillis }.let {
            it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
        }
    ): Boolean {
        if (deepLock.active && deepLock.endsAtMillis > nowMillis && packageName in deepLock.lockedPackages) {
            return true
        }
        if (existingRule == null) return false
        val isStrictRule = globalStrictMode || existingRule.strictMode
        if (!isStrictRule) return false

        val isActivelyRestricted = existingRule.blocked ||
            existingRule.tempBlockUntilMillis > nowMillis ||
            (existingRule.scheduleEnabled && BlockerPolicyEvaluator.isWithinScheduleWindow(existingRule, dayOfWeek, minuteOfDay)) ||
            existingRule.dailyLimitMinutes > 0L
        return isActivelyRestricted
    }

    /**
     * Returns true when disabling Global Strict Mode requires deliberate friction recovery
     * (because Deep Lock or at least one active blocking rule is currently enforcing under Strict Mode).
     */
    fun isGlobalStrictDisableProtected(
        rules: List<AppBlockRule>,
        deepLock: DeepLockLocalState,
        focusSessionActive: Boolean,
        nowMillis: Long,
        dayOfWeek: Int = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.DAY_OF_WEEK),
        minuteOfDay: Int = Calendar.getInstance().apply { timeInMillis = nowMillis }.let {
            it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
        }
    ): Boolean {
        if (deepLock.active && deepLock.endsAtMillis > nowMillis) return true
        return rules.any { r ->
            r.blocked ||
                r.tempBlockUntilMillis > nowMillis ||
                (r.scheduleEnabled && BlockerPolicyEvaluator.isWithinScheduleWindow(r, dayOfWeek, minuteOfDay)) ||
                (focusSessionActive && r.studySessionBlock)
        }
    }
}
