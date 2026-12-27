package com.example.blocker

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.example.device.UsageStatsEngine
import com.example.device.formatDurationShort
import com.example.device.local.LocalBlockAuditEntity
import com.example.device.local.RegenerationLocalDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

/**
 * Native event-driven Android AccessibilityService responsible for real-time app blocking enforcement.
 *
 * Key reliability guarantees:
 * 1. Event-driven (TYPE_WINDOW_STATE_CHANGED + TYPE_WINDOWS_CHANGED + ACTION_USER_PRESENT unlock)
 *    with exact one-shot boundary timers ONLY while inside an app approaching override/schedule/limit.
 * 2. Evaluates ALL visible TYPE_APPLICATION windows (split-screen & floating window safe).
 * 3. Privacy-strict: ONLY inspects active window package names; never reads screen text, inputs,
 *    notifications, or accessibility view hierarchy contents.
 * 4. Two-layer enforcement:
 *    - Synchronous instant opaque TYPE_ACCESSIBILITY_OVERLAY cover (zero frame leak, no SYSTEM_ALERT_WINDOW).
 *    - Clean GLOBAL_ACTION_HOME followed after settle delay by full-screen BlockShieldActivity.
 * 5. Never stalls the Accessibility main thread with UsageStatsManager.queryEvents(); daily-limit checks
 *    run asynchronously on serviceScope.
 */
class RegenerationAccessibilityService : AccessibilityService() {

    private lateinit var policyStore: BlockerPolicyStore
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var lastBlockedPkg: String = ""
    private var lastBlockedElapsedMs: Long = 0L
    private var pendingShieldLaunch: Runnable? = null
    private var pendingBoundaryCheck: Runnable? = null

    private var screenReceiverRetained = false
    private var unlockReceiverRegistered = false
    private var instantOverlayView: View? = null

    private val unlockCheckReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_USER_PRESENT,
                Intent.ACTION_SCREEN_ON -> {
                    // Screen unlocked or woken: immediately re-check whatever app is currently in foreground
                    mainHandler.postDelayed({ checkCurrentForegroundNow() }, 200L)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    // Cancel any pending UI timers immediately when screen turns off (zero background wakeups)
                    cancelPendingBoundaryCheck()
                    pendingShieldLaunch?.let { mainHandler.removeCallbacks(it) }
                    pendingShieldLaunch = null
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        policyStore = BlockerPolicyStore(applicationContext)
        BlockerRuntimeState.onServiceConnected(this)

        if (!screenReceiverRetained) {
            com.example.device.ScreenActivityBroadcastReceiver.retain(applicationContext)
            screenReceiverRetained = true
        }
        registerUnlockReceiver()
        hydrateRulesFromRoomIfNeeded()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        BlockerRuntimeState.onServiceDisconnected()
        cancelPendingBoundaryCheck()
        pendingShieldLaunch?.let { mainHandler.removeCallbacks(it) }
        pendingShieldLaunch = null
        dismissInstantOverlay()
        unregisterUnlockReceiver()
        val appCtx = applicationContext
        if (::policyStore.isInitialized) {
            val dl = policyStore.readDeepLockState()
            val hasRules = dl.active || policyStore.readAppRules().any { it.blocked || it.scheduleEnabled }
            if (hasRules) {
                val now = System.currentTimeMillis()
                val todayIso = UsageStatsEngine.todayIso()
                serviceScope.launch {
                    runCatching {
                        RegenerationLocalDatabase.getInstance(appCtx).blockerDao().insertAuditEvent(
                            LocalBlockAuditEntity(
                                id = UUID.randomUUID().toString(),
                                eventType = "SERVICE_DISCONNECTED",
                                packageName = appCtx.packageName,
                                appLabel = "Native Blocker Service Stopped",
                                reason = if (dl.active) {
                                    "AccessibilityService was unbound while Deep Lock was active."
                                } else {
                                    "AccessibilityService was unbound by Android OS or user settings."
                                },
                                durationMinutes = 0L,
                                dateIso = todayIso,
                                timestampMs = now
                            )
                        )
                    }
                }
            }
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        BlockerRuntimeState.onServiceDisconnected()
        cancelPendingBoundaryCheck()
        pendingShieldLaunch?.let { mainHandler.removeCallbacks(it) }
        pendingShieldLaunch = null
        dismissInstantOverlay()
        unregisterUnlockReceiver()
        if (screenReceiverRetained) {
            com.example.device.ScreenActivityBroadcastReceiver.release(applicationContext)
            screenReceiverRetained = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }

        val eventPkg = if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.packageName?.toString()?.takeIf { it.isNotBlank() && !isTransientOverlayPackage(it) }
        } else null

        val candidates = collectVisibleApplicationPackages(preferredEventPkg = eventPkg)
        if (candidates.isEmpty()) return
        evaluateCandidatesAndEnforce(candidates)
    }

    override fun onInterrupt() {
        // No continuous feedback channels to cancel.
    }

    fun checkCurrentForegroundNow() {
        mainHandler.post {
            val candidates = collectVisibleApplicationPackages(preferredEventPkg = null)
            if (candidates.isNotEmpty()) {
                evaluateCandidatesAndEnforce(candidates)
            }
        }
    }

    fun dismissInstantOverlay() {
        val action = {
            val view = instantOverlayView
            if (view != null) {
                instantOverlayView = null
                runCatching {
                    val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    wm?.removeViewImmediate(view)
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) action() else mainHandler.post(action)
    }

    private fun cancelPendingBoundaryCheck() {
        pendingBoundaryCheck?.let { mainHandler.removeCallbacks(it) }
        pendingBoundaryCheck = null
    }

    private fun evaluateCandidatesAndEnforce(candidates: List<String>) {
        if (!::policyStore.isInitialized) {
            policyStore = BlockerPolicyStore(applicationContext)
        }
        cancelPendingBoundaryCheck()

        val ownPkg = applicationContext.packageName
        val primaryPkg = candidates.first()

        // If user reached ANY Home launcher and no other visible window needs blocking, reset re-entry guard
        val allHomeOrSelf = candidates.all {
            it == ownPkg || UsageStatsEngine.isHomeLauncherPackage(applicationContext, it)
        }
        if (allHomeOrSelf) {
            lastBlockedPkg = ""
            pendingShieldLaunch?.let { mainHandler.removeCallbacks(it) }
            pendingShieldLaunch = null
            if (primaryPkg == ownPkg) {
                dismissInstantOverlay()
            }
            return
        }

        val cal = Calendar.getInstance()
        val nowWall = cal.timeInMillis
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val secondOfMinute = cal.get(Calendar.SECOND)

        val deepLock = policyStore.readDeepLockState()
        val rules = policyStore.readAppRules()
        val focusActive = policyStore.isFocusSessionActive(nowWall)
        val focusTask = policyStore.getFocusTaskTitle()
        val focusRemMs = policyStore.getFocusRemainingMillis(nowWall)
        val globalStrict = policyStore.isGlobalStrictMode()

        // 1. Evaluate ALL non-essential visible windows synchronously (< 1ms, zero UsageEvents scan)
        val evalCandidates = candidates.filter {
            it != ownPkg && !UsageStatsEngine.isEssentialSystemPackage(it) &&
                !UsageStatsEngine.isHomeLauncherPackage(applicationContext, it)
        }
        if (evalCandidates.isEmpty()) {
            return
        }

        val immediateMatch = BlockerPolicyEvaluator.evaluateWindowCandidates(
            candidatePackages = evalCandidates,
            todayUsageMillisByPkg = emptyMap(),
            nowMillis = nowWall,
            dayOfWeek = dayOfWeek,
            minuteOfDay = minuteOfDay,
            secondOfMinute = secondOfMinute,
            deepLock = deepLock,
            rules = rules,
            focusSessionActive = focusActive,
            focusTaskTitle = focusTask,
            focusRemainingMillis = focusRemMs,
            globalStrictMode = globalStrict,
            hasActiveOverride = { pkg -> policyStore.hasActiveOverride(pkg, nowWall) }
        )

        if (immediateMatch != null) {
            val (blockedPkg, decision) = immediateMatch
            BlockerRuntimeState.onEnforcementCheck(blockedPkg, true, nowWall)
            policyStore.recordLastEnforcementCheck(blockedPkg, true, nowWall)
            enforceBlockedPackage(blockedPkg, decision, nowWall)
            return
        }

        // 2. Check if any visible window has an active daily usage limit or timed boundary
        val primaryEvalPkg = evalCandidates.first()
        BlockerRuntimeState.onEnforcementCheck(primaryEvalPkg, false, nowWall)
        policyStore.recordLastEnforcementCheck(primaryEvalPkg, false, nowWall)
        if (primaryEvalPkg != lastBlockedPkg) {
            lastBlockedPkg = ""
        }

        val limitPkgs = evalCandidates.filter { pkg ->
            !policyStore.hasActiveOverride(pkg, nowWall) &&
                rules.any { it.packageName == pkg && it.dailyLimitMinutes > 0L }
        }

        if (limitPkgs.isEmpty()) {
            scheduleTargetedBoundaryCheck(primaryEvalPkg, todayUsedMillis = 0L)
            return
        }

        // Offload UsageStatsManager.queryEvents() strictly off the AccessibilityService main thread
        val appCtx = applicationContext
        serviceScope.launch {
            val usageMap = HashMap<String, Long>(limitPkgs.size)
            for (pkg in limitPkgs) {
                usageMap[pkg] = UsageStatsEngine.queryTodayPackageUsageMillis(appCtx, pkg)
            }
            mainHandler.post {
                if (!BlockerRuntimeState.isServiceConnected()) return@post
                val liveVisible = collectVisibleApplicationPackages(preferredEventPkg = null)
                val stillVisibleTargets = limitPkgs.filter { it in liveVisible }
                if (stillVisibleTargets.isEmpty()) return@post

                val limitCheckCal = Calendar.getInstance()
                val checkNow = limitCheckCal.timeInMillis
                val match = BlockerPolicyEvaluator.evaluateWindowCandidates(
                    candidatePackages = stillVisibleTargets,
                    todayUsageMillisByPkg = usageMap,
                    nowMillis = checkNow,
                    dayOfWeek = limitCheckCal.get(Calendar.DAY_OF_WEEK),
                    minuteOfDay = limitCheckCal.get(Calendar.HOUR_OF_DAY) * 60 + limitCheckCal.get(Calendar.MINUTE),
                    secondOfMinute = limitCheckCal.get(Calendar.SECOND),
                    deepLock = policyStore.readDeepLockState(),
                    rules = policyStore.readAppRules(),
                    focusSessionActive = policyStore.isFocusSessionActive(checkNow),
                    focusTaskTitle = policyStore.getFocusTaskTitle(),
                    focusRemainingMillis = policyStore.getFocusRemainingMillis(checkNow),
                    globalStrictMode = policyStore.isGlobalStrictMode(),
                    hasActiveOverride = { pkg -> policyStore.hasActiveOverride(pkg, checkNow) }
                )
                if (match != null) {
                    val (blockedPkg, decision) = match
                    BlockerRuntimeState.onEnforcementCheck(blockedPkg, true, checkNow)
                    policyStore.recordLastEnforcementCheck(blockedPkg, true, checkNow)
                    enforceBlockedPackage(blockedPkg, decision, checkNow)
                } else {
                    val firstTarget = stillVisibleTargets.first()
                    scheduleTargetedBoundaryCheck(firstTarget, usageMap[firstTarget] ?: 0L)
                }
            }
        }
    }

    private fun scheduleTargetedBoundaryCheck(pkg: String, todayUsedMillis: Long) {
        cancelPendingBoundaryCheck()
        val delayMs = policyStore.computeNextBoundaryDelayMs(pkg, todayUsedMillis) ?: return
        val runnable = Runnable {
            pendingBoundaryCheck = null
            checkCurrentForegroundNow()
        }
        pendingBoundaryCheck = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun enforceBlockedPackage(
        pkg: String,
        decision: BlockDecision,
        nowWall: Long
    ) {
        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        val shieldVisibleNow = instantOverlayView != null || BlockerRuntimeState.isShieldActivityForeground()

        // Deduplicate rapid burst events ONLY when a shield surface is already covering the screen;
        // if no shield UI is currently visible, ALWAYS enforce immediately to close any re-entry bypass.
        if (shieldVisibleNow &&
            pkg == lastBlockedPkg &&
            (nowElapsed - lastBlockedElapsedMs) < DUPLICATE_GUARD_MS
        ) {
            return
        }

        lastBlockedPkg = pkg
        lastBlockedElapsedMs = nowElapsed

        when (decision.reasonTitle) {
            "DEEP LOCK ACTIVE" -> policyStore.incrementDeepLockInterruptions()
            "FOCUS SESSION SHIELD" -> policyStore.incrementFocusSessionInterruptions()
        }

        policyStore.enqueueAuditEvent(
            PendingAuditEvent(
                eventType = "BLOCK_TRIGGERED",
                packageName = pkg,
                appLabel = decision.appLabel,
                reason = decision.reasonTitle,
                durationMinutes = 0L
            )
        )

        val appCtx = applicationContext
        val todayIso = UsageStatsEngine.todayIso()
        serviceScope.launch {
            runCatching {
                RegenerationLocalDatabase.getInstance(appCtx).blockerDao().insertAuditEvent(
                    LocalBlockAuditEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "BLOCK_TRIGGERED",
                        packageName = pkg,
                        appLabel = decision.appLabel,
                        reason = decision.reasonTitle,
                        durationMinutes = 0L,
                        dateIso = todayIso,
                        timestampMs = nowWall
                    )
                )
            }
        }

        // Layer 1: Synchronously cover screen with TYPE_ACCESSIBILITY_OVERLAY before GLOBAL_ACTION_HOME
        showInstantOverlay(pkg, decision)

        // Layer 2: Move blocked app out of foreground, then launch BlockShieldActivity cleanly after settle delay
        performGlobalAction(GLOBAL_ACTION_HOME)

        pendingShieldLaunch?.let { mainHandler.removeCallbacks(it) }
        val launchRunnable = Runnable {
            pendingShieldLaunch = null
            val shieldIntent = Intent(applicationContext, BlockShieldActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
                putExtra(BlockShieldActivity.EXTRA_PACKAGE_NAME, pkg)
                putExtra(BlockShieldActivity.EXTRA_APP_LABEL, decision.appLabel)
                putExtra(BlockShieldActivity.EXTRA_SESSION_NAME, decision.sessionName)
                putExtra(BlockShieldActivity.EXTRA_PROTECTION_MODE, resolveProtectionModeLabel(decision))
                putExtra(BlockShieldActivity.EXTRA_REASON_TITLE, decision.reasonTitle)
                putExtra(BlockShieldActivity.EXTRA_REASON_DETAIL, decision.reasonDetail)
                putExtra(BlockShieldActivity.EXTRA_STRICT_MODE, decision.strictMode)
                putExtra(BlockShieldActivity.EXTRA_COOLDOWN_SECONDS, decision.cooldownSeconds)
                putExtra(BlockShieldActivity.EXTRA_REMAINING_LOCK_MS, decision.remainingLockMillis)
            }
            runCatching {
                startActivity(shieldIntent)
            }.onFailure { err ->
                Log.w(TAG, "BlockShieldActivity launch deferred/blocked by OS; instant overlay remains active", err)
            }
        }
        pendingShieldLaunch = launchRunnable
        mainHandler.postDelayed(launchRunnable, HOME_SETTLE_DELAY_MS)
    }

    private fun showInstantOverlay(packageNameBlocked: String, decision: BlockDecision) {
        val attach = {
            val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            if (wm != null) {
                instantOverlayView?.let { prev ->
                    instantOverlayView = null
                    runCatching { wm.removeViewImmediate(prev) }
                }

                val dp = resources.displayMetrics.density
                val root = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setBackgroundColor(Color.BLACK)
                    setPadding((28 * dp).toInt(), (48 * dp).toInt(), (28 * dp).toInt(), (48 * dp).toInt())
                    isClickable = true
                    isFocusable = true
                    isFocusableInTouchMode = true
                    setOnKeyListener { _, keyCode, event ->
                        if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                            dismissInstantOverlay()
                            performGlobalAction(GLOBAL_ACTION_HOME)
                            true
                        } else {
                            false
                        }
                    }
                }

                val brandView = TextView(this).apply {
                    text = getString(com.example.R.string.blocker_overlay_brand)
                    setTextColor(Color.parseColor("#606060"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    letterSpacing = 0.24f
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, (20 * dp).toInt())
                }

                val badgeView = TextView(this).apply {
                    text = getString(
                        com.example.R.string.blocker_overlay_badge_format,
                        resolveProtectionModeLabel(decision).uppercase()
                    )
                    setTextColor(Color.parseColor("#C6283D"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    letterSpacing = 0.12f
                    gravity = Gravity.CENTER
                }

                val titleView = TextView(this).apply {
                    text = decision.appLabel.ifBlank { packageNameBlocked }
                    setTextColor(Color.parseColor("#F5F5F5"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(0, (12 * dp).toInt(), 0, (6 * dp).toInt())
                }

                val sessionView = TextView(this).apply {
                    val remText = if (decision.remainingLockMillis > 0L) {
                        "${formatDurationShort(decision.remainingLockMillis)} remaining"
                    } else {
                        decision.sessionName.ifBlank { decision.reasonTitle }
                    }
                    text = remText
                    setTextColor(Color.parseColor("#F5F5F5"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, (10 * dp).toInt())
                }

                val reasonView = TextView(this).apply {
                    text = decision.reasonDetail.ifBlank {
                        getString(com.example.R.string.blocker_overlay_default_reason)
                    }
                    setTextColor(Color.parseColor("#929292"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    gravity = Gravity.CENTER
                    setPadding(0, 0, 0, (28 * dp).toInt())
                }

                val returnBtn = Button(this).apply {
                    text = getString(com.example.R.string.blocker_overlay_return_home)
                    setTextColor(Color.parseColor("#F5F5F5"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    isAllCaps = false
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#8B1E2D"))
                        setStroke((1 * dp).toInt(), Color.parseColor("#C6283D"))
                        cornerRadius = 10f * dp
                    }
                    setPadding((24 * dp).toInt(), (14 * dp).toInt(), (24 * dp).toInt(), (14 * dp).toInt())
                    setOnClickListener {
                        dismissInstantOverlay()
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }
                }

                root.addView(brandView)
                root.addView(badgeView)
                root.addView(titleView)
                root.addView(sessionView)
                root.addView(reasonView)
                root.addView(
                    returnBtn,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                    PixelFormat.OPAQUE
                ).apply {
                    gravity = Gravity.CENTER
                }

                runCatching {
                    wm.addView(root, params)
                    root.requestFocus()
                    instantOverlayView = root
                }.onFailure { err ->
                    Log.w(TAG, "Unable to attach TYPE_ACCESSIBILITY_OVERLAY", err)
                }
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) attach() else mainHandler.post(attach)
    }

    /**
     * Collects ALL visible TYPE_APPLICATION window package names in priority order
     * (active/focused windows first, plus split-screen / freeform / floating app windows),
     * reading ONLY package names — never text or UI hierarchy contents.
     */
    private fun collectVisibleApplicationPackages(preferredEventPkg: String?): List<String> {
        val result = LinkedHashSet<String>()
        if (!preferredEventPkg.isNullOrBlank() && !isTransientOverlayPackage(preferredEventPkg)) {
            result.add(preferredEventPkg)
        }

        val winList = runCatching { windows }.getOrNull().orEmpty()
        val secondaryWindows = ArrayList<String>()
        for (window in winList) {
            if (window.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                val rootNode = runCatching { window.root }.getOrNull()
                val pkg = rootNode?.packageName?.toString()
                if (rootNode != null) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        rootNode.recycle()
                    }
                }
                if (!pkg.isNullOrBlank() && !isTransientOverlayPackage(pkg)) {
                    if (window.isActive || window.isFocused) {
                        result.add(pkg)
                    } else {
                        secondaryWindows.add(pkg)
                    }
                }
            }
        }
        for (pkg in secondaryWindows) {
            result.add(pkg)
        }

        val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
        if (activeRoot != null) {
            val pkg = activeRoot.packageName?.toString()
            runCatching {
                @Suppress("DEPRECATION")
                activeRoot.recycle()
            }
            if (!pkg.isNullOrBlank() && !isTransientOverlayPackage(pkg)) {
                result.add(pkg)
            }
        }
        return result.toList()
    }

    private fun isTransientOverlayPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower == "com.android.systemui" ||
            lower == "android" ||
            lower.contains("inputmethod") ||
            lower.contains("gboard") ||
            lower.contains("keyboard") ||
            lower.contains("honeyboard")
    }

    private fun hydrateRulesFromRoomIfNeeded() {
        val appCtx = applicationContext
        serviceScope.launch {
            runCatching {
                val roomEntities = RegenerationLocalDatabase.getInstance(appCtx)
                    .blockerDao()
                    .getAllRules()
                val roomMaxUpdatedMs = roomEntities.maxOfOrNull { it.updatedAtMs } ?: 0L
                if (roomEntities.isNotEmpty() &&
                    (policyStore.readAppRules().isEmpty() || roomMaxUpdatedMs > policyStore.getLastPolicySyncMs())
                ) {
                    policyStore.syncAppRules(roomEntities.map { it.toDomainRule("") })
                }
            }
            checkCurrentForegroundNow()
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerUnlockReceiver() {
        if (unlockReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        runCatching {
            // System broadcasts only: omit RECEIVER_NOT_EXPORTED per Android 14 guidance so OEM OS
            // builds deliver screen-unlock events reliably to long-lived AccessibilityService.
            applicationContext.registerReceiver(unlockCheckReceiver, filter)
            unlockReceiverRegistered = true
        }
    }

    private fun unregisterUnlockReceiver() {
        if (!unlockReceiverRegistered) return
        unlockReceiverRegistered = false
        runCatching { applicationContext.unregisterReceiver(unlockCheckReceiver) }
    }

    private fun resolveProtectionModeLabel(decision: BlockDecision): String = when (decision.reasonTitle) {
        "DEEP LOCK ACTIVE" -> if (decision.strictMode) "Strict Deep Lock" else "Deep Lock"
        "FOCUS SESSION SHIELD" -> "Focus Study Shield"
        "SCHEDULED RESTRICTION" -> if (decision.strictMode) "Strict Schedule" else "Scheduled Block"
        "DAILY LIMIT REACHED" -> if (decision.strictMode) "Strict Daily Limit" else "Daily Limit"
        "TEMPORARY BLOCK ACTIVE" -> if (decision.strictMode) "Strict Timed Block" else "Temporary Block"
        else -> if (decision.strictMode) "Strict Mode" else "Normal Block"
    }

    companion object {
        private const val TAG = "RegenA11yBlocker"
        private const val DUPLICATE_GUARD_MS = 650L
        private const val HOME_SETTLE_DELAY_MS = 140L
    }
}
