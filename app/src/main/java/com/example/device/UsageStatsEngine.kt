package com.example.device

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import androidx.core.app.NotificationManagerCompat
import com.example.blocker.RegenerationAccessibilityService
import com.example.data.AppUsageStat
import com.example.data.DeviceUsageSnapshot
import com.example.data.InstalledAppInfo
import com.example.data.UsageTrendPoint
import com.example.device.local.AppSessionEntity
import com.example.device.local.DailyAppUsageEntity
import com.example.device.local.PhoneActivityEventEntity
import com.example.device.local.PhoneActivityType
import com.example.device.local.TelemetrySource
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ExtractedDayTelemetry(
    val dateIso: String,
    val timeZoneId: String,
    val dailyAppUsage: List<DailyAppUsageEntity>,
    val sessions: List<AppSessionEntity>,
    val activityEvents: List<PhoneActivityEventEntity>,
    val totalScreenTimeMs: Long,
    val unlockCount: Int,
    val screenOnCount: Int,
    val screenOffCount: Int,
    val pickupEstimateCount: Int
)

object UsageStatsEngine {

    private const val PICKUP_GAP_MS = 15_000L

    private val COMMON_DISTRACTION_KEYWORDS = listOf(
        "instagram", "youtube", "facebook", "katana", "twitter", "reddit",
        "snapchat", "tiktok", "musically", "netflix", "primevideo", "hotstar",
        "twitch", "discord", "telegram", "whatsapp", "threads", "pinterest",
        "moj", "josh", "sharechat", "pubg", "bgmi", "freefire", "clash"
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        // 1. Verify Android's AccessibilityManager active enabled service list first
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
        val targetClassName = RegenerationAccessibilityService::class.java.name
        val expected = ComponentName(context, RegenerationAccessibilityService::class.java)

        if (am != null) {
            val enabledList = runCatching {
                am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            }.getOrNull().orEmpty()
            val matchedByManager = enabledList.any { info ->
                val svcInfo = info.resolveInfo?.serviceInfo
                svcInfo != null &&
                    svcInfo.packageName == context.packageName &&
                    svcInfo.name == targetClassName
            }
            if (matchedByManager) return true
        }

        // 2. Fallback to Settings.Secure check (verify master toggle + component match)
        val masterEnabled = runCatching {
            Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
        }.getOrDefault(0)
        if (masterEnabled != 1) return false

        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentNameString = splitter.next()
            val enabledComponent = ComponentName.unflattenFromString(componentNameString)
            if (enabledComponent != null &&
                (enabledComponent == expected ||
                    (enabledComponent.packageName == context.packageName &&
                        enabledComponent.className == targetClassName))
            ) {
                return true
            }
        }
        return false
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager ?: return false
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
    }

    fun hasPostNotificationsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        if (context.packageName in enabledPackages) return true

        val expected = ComponentName(context, RegenerationNotificationListenerService::class.java)
        val raw = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(raw)
        while (splitter.hasNext()) {
            val comp = ComponentName.unflattenFromString(splitter.next())
            if (comp != null && comp == expected) return true
        }
        return false
    }

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val primary = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(primary) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    fun openAppNotificationSettings(context: Context) {
        val fallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            fallback
        }
        runCatching { context.startActivity(intent) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun oemBatteryRestrictionGuidance(): String {
        val mfr = (Build.MANUFACTURER ?: "").lowercase(Locale.US)
        return when {
            "xiaomi" in mfr || "redmi" in mfr || "poco" in mfr ->
                "Xiaomi / HyperOS / MIUI: Enable Autostart for REGENERATION, set Battery Saver to 'No restrictions', and lock the app in Recents."
            "samsung" in mfr ->
                "Samsung One UI: Go to Battery -> Background usage limits -> Never auto sleeping apps -> add REGENERATION, and set Battery to Unrestricted."
            "oneplus" in mfr || "oppo" in mfr || "realme" in mfr ->
                "OnePlus / OPPO / Realme: Enable 'Allow background activity' and 'Allow auto-launch' in App Info -> Battery usage."
            "vivo" in mfr || "iqoo" in mfr ->
                "Vivo / iQOO: Enable 'High background power consumption' and Autostart for REGENERATION in iManager / Battery settings."
            "huawei" in mfr || "honor" in mfr ->
                "Huawei / Honor: Set App Launch to 'Manage manually' and enable Auto-launch, Secondary launch, and Run in background."
            else ->
                "Android Battery: Set REGENERATION Battery usage to 'Unrestricted' so the OS does not disconnect the Accessibility Blocker while the screen is off."
        }
    }

    fun dateIsoForTimestamp(timestampMs: Long, timeZone: TimeZone = TimeZone.getDefault()): String =
        com.example.analytics.StudyDayClock.studyDateIsoForTimestamp(timestampMs, timeZone)

    fun todayIso(timeZone: TimeZone = TimeZone.getDefault()): String =
        com.example.analytics.StudyDayClock.todayStudyIso(timeZone = timeZone)

    fun dateIsoOffset(dayOffset: Int, timeZone: TimeZone = TimeZone.getDefault()): String =
        com.example.analytics.StudyDayClock.studyDateIsoOffset(dayOffset, timeZone = timeZone)

    fun startOfDayMillis(dayOffset: Int, timeZone: TimeZone = TimeZone.getDefault()): Long =
        com.example.analytics.StudyDayClock.startOfStudyDayMillis(dayOffset, timeZone = timeZone)

    fun resolveAppLabel(context: Context, packageName: String): String {
        return try {
            val pm = context.packageManager
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai).toString().trim().ifBlank { packageName }
        } catch (_: Exception) {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }
        }
    }

    @Volatile
    private var cachedHomeLaunchers: Pair<Long, Set<String>>? = null

    fun resolveHomeLauncherPackages(context: Context): Set<String> {
        val now = android.os.SystemClock.elapsedRealtime()
        val cached = cachedHomeLaunchers
        if (cached != null && (now - cached.first) < 60_000L) {
            return cached.second
        }
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, 0)
            }
        }.getOrNull().orEmpty()

        val ownPkg = context.packageName
        val pkgs = resolveInfos
            .mapNotNull { it.activityInfo?.packageName }
            .filter { it.isNotBlank() && it != ownPkg }
            .toSet()
        cachedHomeLaunchers = now to pkgs
        return pkgs
    }

    fun isHomeLauncherPackage(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        if (packageName in resolveHomeLauncherPackages(context)) return true
        val lower = packageName.lowercase(Locale.US)
        return lower.contains("launcher") ||
            lower == "com.google.android.apps.nexuslauncher" ||
            lower == "com.sec.android.app.launcher" ||
            lower == "com.miui.home" ||
            lower == "com.oppo.launcher" ||
            lower == "com.bbk.launcher2" ||
            lower == "com.oneplus.launcher"
    }

    fun getInstalledLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val homeLaunchers = resolveHomeLauncherPackages(context)
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val ownPkg = context.packageName
        val seen = LinkedHashMap<String, InstalledAppInfo>()
        for (ri in resolveInfos) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == ownPkg) continue
            if (pkg in homeLaunchers || isEssentialSystemPackage(pkg)) continue
            if (!seen.containsKey(pkg)) {
                val label = ri.loadLabel(pm).toString().trim().ifBlank { pkg }
                seen[pkg] = InstalledAppInfo(
                    packageName = pkg,
                    appLabel = label,
                    isCommonDistraction = isLikelyDistraction(pkg, label)
                )
            }
        }
        return seen.values.sortedWith(
            compareByDescending<InstalledAppInfo> { it.isCommonDistraction }
                .thenBy { it.appLabel.lowercase(Locale.US) }
        )
    }

    fun isEssentialSystemPackage(pkg: String): Boolean {
        val lower = pkg.lowercase(Locale.US)
        return lower == "com.android.systemui" ||
            lower == "com.android.settings" ||
            lower == "android" ||
            lower.contains("dialer") ||
            lower.contains("telecom") ||
            lower.contains("emergency") ||
            lower.contains("safetyhub") ||
            lower.contains("cellbroadcast") ||
            lower.contains("accessibility") ||
            lower.contains("talkback") ||
            lower.contains("marvin") ||
            lower.contains("deskclock") ||
            lower == "com.google.android.deskclock" ||
            lower == "com.android.contacts" ||
            lower == "com.google.android.contacts" ||
            lower == "com.android.mms" ||
            lower == "com.google.android.apps.messaging" ||
            lower.contains("inputmethod") ||
            (lower.contains("phone") && (lower.startsWith("com.android") || lower.startsWith("com.google.android"))) ||
            lower.contains("launcher") ||
            lower == "com.google.android.apps.nexuslauncher" ||
            lower == "com.miui.home" ||
            lower == "com.bbk.launcher2" ||
            lower == "com.android.packageinstaller" ||
            lower == "com.android.permissioncontroller"
    }

    fun isLikelyDistraction(pkg: String, label: String): Boolean {
        val hay = "${pkg.lowercase(Locale.US)} ${label.lowercase(Locale.US)}"
        return COMMON_DISTRACTION_KEYWORDS.any { it in hay }
    }

    fun queryTodayPackageUsageMillis(context: Context, packageName: String): Long {
        if (!hasUsageStatsPermission(context)) return 0L
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return 0L
        val now = System.currentTimeMillis()
        val startOfToday = startOfDayMillis(0)
        val events = usm.queryEvents(startOfToday, now) ?: return 0L
        val event = UsageEvents.Event()
        var activeStart: Long? = null
        var total = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != packageName) continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    activeStart = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    if (activeStart != null && event.timeStamp >= activeStart) {
                        total += (event.timeStamp - activeStart)
                        activeStart = null
                    }
                }
            }
        }
        if (activeStart != null && now >= activeStart) {
            total += (now - activeStart)
        }
        return total
    }

    /**
     * Extracts normalized, deduplication-ready local Room entities for a single calendar day
     * in the specified TimeZone directly from Android UsageStatsManager.
     */
    fun extractDayTelemetry(
        context: Context,
        dayOffset: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ExtractedDayTelemetry? {
        if (!hasUsageStatsPermission(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null

        val now = System.currentTimeMillis()
        val startMs = startOfDayMillis(dayOffset, timeZone)
        val endMs = if (dayOffset == 0) now else startOfDayMillis(dayOffset + 1, timeZone)
        if (endMs <= startMs) return null

        val dateIso = dateIsoForTimestamp(startMs, timeZone)
        val tzId = timeZone.id
        val labelCache = HashMap<String, String>()
        fun labelFor(pkg: String): String = labelCache.getOrPut(pkg) { resolveAppLabel(context, pkg) }

        val window = computeWindowFromEvents(
            usm = usm,
            startMs = startMs,
            endMs = endMs,
            ownPkg = context.packageName,
            dateIso = dateIso,
            timeZone = timeZone,
            resolveLabel = ::labelFor
        )

        val dailyUsage = window.appStats.map { stat ->
            DailyAppUsageEntity(
                id = DailyAppUsageEntity.buildId(dateIso, stat.packageName),
                dateIso = dateIso,
                packageName = stat.packageName,
                appLabel = stat.appLabel,
                totalTimeMs = stat.totalTimeMs,
                launchCount = stat.launchCount,
                avgSessionMs = stat.averageSessionMs,
                maxSessionMs = stat.maxSessionMs,
                lastUsedMs = stat.lastTimeUsedMs,
                distracting = stat.isDistractingCategory,
                timeZoneId = tzId,
                syncDirty = true
            )
        }

        return ExtractedDayTelemetry(
            dateIso = dateIso,
            timeZoneId = tzId,
            dailyAppUsage = dailyUsage,
            sessions = window.sessions,
            activityEvents = window.activityEvents,
            totalScreenTimeMs = window.totalTimeMs,
            unlockCount = window.unlockCount,
            screenOnCount = window.screenOnCount,
            screenOffCount = window.screenOffCount,
            pickupEstimateCount = window.pickupEstimateCount
        )
    }

    fun collectSnapshot(context: Context): DeviceUsageSnapshot {
        val installed = getInstalledLaunchableApps(context)
        val hasPerm = hasUsageStatsPermission(context)
        if (!hasPerm) {
            return DeviceUsageSnapshot(
                hasPermission = false,
                lastSyncedMillis = System.currentTimeMillis(),
                installedApps = installed
            )
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return DeviceUsageSnapshot(
                hasPermission = false,
                lastSyncedMillis = System.currentTimeMillis(),
                installedApps = installed,
                errorNote = "UsageStatsManager unavailable on this device."
            )

        val pm = context.packageManager
        val labelCache = HashMap<String, String>()
        installed.forEach { labelCache[it.packageName] = it.appLabel }

        fun resolveLabel(pkg: String): String {
            return labelCache.getOrPut(pkg) {
                try {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString().ifBlank { pkg }
                } catch (_: Exception) {
                    pkg.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }
                }
            }
        }

        val tz = TimeZone.getDefault()
        val now = System.currentTimeMillis()
        val startToday = startOfDayMillis(0, tz)
        val startYesterday = startOfDayMillis(-1, tz)
        val todayDateIso = dateIsoForTimestamp(startToday, tz)
        val yesterdayDateIso = dateIsoForTimestamp(startYesterday, tz)

        // 1. Real today breakdown via UsageEvents
        val todayEvents = computeWindowFromEvents(
            usm = usm,
            startMs = startToday,
            endMs = now,
            ownPkg = context.packageName,
            dateIso = todayDateIso,
            timeZone = tz,
            resolveLabel = ::resolveLabel
        )

        // 2. Yesterday total for real previous-day comparison
        val yesterdayEvents = computeWindowFromEvents(
            usm = usm,
            startMs = startYesterday,
            endMs = startToday,
            ownPkg = context.packageName,
            dateIso = yesterdayDateIso,
            timeZone = tz,
            resolveLabel = ::resolveLabel
        )

        // 3. Weekly (7 days) daily buckets + aggregated apps
        val dayFmt = SimpleDateFormat("EEE", Locale.US).apply { timeZone = tz }
        val weeklyTrend = ArrayList<UsageTrendPoint>(7)
        val weeklyAggMap = HashMap<String, MutableAppAccum>()
        var weeklyTotal = 0L

        for (dayOffset in -6..0) {
            val dayStart = startOfDayMillis(dayOffset, tz)
            val dayEnd = if (dayOffset == 0) now else startOfDayMillis(dayOffset + 1, tz)
            val dayStats = when (dayOffset) {
                0 -> todayEvents
                -1 -> yesterdayEvents
                else -> computeWindowFromEvents(
                    usm = usm,
                    startMs = dayStart,
                    endMs = dayEnd,
                    ownPkg = context.packageName,
                    dateIso = dateIsoForTimestamp(dayStart, tz),
                    timeZone = tz,
                    resolveLabel = ::resolveLabel
                )
            }
            weeklyTotal += dayStats.totalTimeMs
            weeklyTrend.add(
                UsageTrendPoint(
                    label = dayFmt.format(Date(dayStart)),
                    minutes = (dayStats.totalTimeMs / 60_000L).toInt()
                )
            )
            for (stat in dayStats.appStats) {
                val acc = weeklyAggMap.getOrPut(stat.packageName) {
                    MutableAppAccum(stat.packageName, stat.appLabel)
                }
                acc.totalTimeMs += stat.totalTimeMs
                acc.launchCount += stat.launchCount
                acc.maxSessionMs = maxOf(acc.maxSessionMs, stat.maxSessionMs)
                acc.lastUsedMs = maxOf(acc.lastUsedMs, stat.lastTimeUsedMs)
            }
        }

        val weeklyAppStats = weeklyAggMap.values
            .map { it.toAppUsageStat() }
            .sortedByDescending { it.totalTimeMs }

        // 4. Monthly (30 days) via UsageStatsManager.INTERVAL_DAILY
        val startMonth = startOfDayMillis(-29, tz)
        val monthlyUsageRaw = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMonth, now).orEmpty()
        val monthlyAggMap = HashMap<String, MutableAppAccum>()
        val monthDayTotals = LinkedHashMap<String, Long>()
        val shortDateFmt = SimpleDateFormat("M/d", Locale.US).apply { timeZone = tz }
        for (offset in -29..0) {
            monthDayTotals[shortDateFmt.format(Date(startOfDayMillis(offset, tz)))] = 0L
        }
        var monthlyTotal = 0L
        for (u in monthlyUsageRaw) {
            val pkg = u.packageName ?: continue
            if (pkg == context.packageName || isEssentialSystemPackage(pkg)) continue
            val fg = u.totalTimeInForeground
            if (fg <= 0L) continue
            monthlyTotal += fg
            val bucketKey = shortDateFmt.format(Date(u.firstTimeStamp))
            if (monthDayTotals.containsKey(bucketKey)) {
                monthDayTotals[bucketKey] = (monthDayTotals[bucketKey] ?: 0L) + fg
            }
            val acc = monthlyAggMap.getOrPut(pkg) { MutableAppAccum(pkg, resolveLabel(pkg)) }
            acc.totalTimeMs += fg
            acc.launchCount += 1
            acc.lastUsedMs = maxOf(acc.lastUsedMs, u.lastTimeUsed)
        }
        val monthlyAppStats = monthlyAggMap.values
            .map { it.toAppUsageStat() }
            .sortedByDescending { it.totalTimeMs }

        val dayEntries = monthDayTotals.entries.toList()
        val monthlyTrend = dayEntries.chunked(5).map { chunk ->
            val avgMin = (chunk.sumOf { it.value } / 60_000L).toInt()
            UsageTrendPoint(label = chunk.first().key, minutes = avgMin)
        }

        return DeviceUsageSnapshot(
            hasPermission = true,
            lastSyncedMillis = now,
            todayTotalMs = todayEvents.totalTimeMs,
            yesterdayTotalMs = yesterdayEvents.totalTimeMs,
            todayUnlockCount = todayEvents.unlockCount,
            todayScreenOnCount = todayEvents.screenOnCount,
            todayScreenOffCount = todayEvents.screenOffCount,
            todayPickupEstimateCount = todayEvents.pickupEstimateCount,
            todayAppLaunchCount = todayEvents.appStats.sumOf { it.launchCount },
            weeklyTotalMs = weeklyTotal,
            monthlyTotalMs = maxOf(monthlyTotal, weeklyTotal),
            todayAppStats = todayEvents.appStats,
            weeklyAppStats = weeklyAppStats,
            monthlyAppStats = monthlyAppStats,
            dailyHourlyTrend = todayEvents.hourlyTrend,
            weeklyDailyTrend = weeklyTrend,
            monthlyTrend = monthlyTrend,
            installedApps = installed
        )
    }

    private data class EventWindowResult(
        val totalTimeMs: Long,
        val unlockCount: Int,
        val screenOnCount: Int,
        val screenOffCount: Int,
        val pickupEstimateCount: Int,
        val appStats: List<AppUsageStat>,
        val sessions: List<AppSessionEntity>,
        val activityEvents: List<PhoneActivityEventEntity>,
        val hourlyTrend: List<UsageTrendPoint>
    )

    private class MutableAppAccum(
        val packageName: String,
        val appLabel: String,
        var totalTimeMs: Long = 0L,
        var launchCount: Int = 0,
        var maxSessionMs: Long = 0L,
        var lastUsedMs: Long = 0L
    ) {
        fun toAppUsageStat(): AppUsageStat {
            val launches = launchCount.coerceAtLeast(1)
            return AppUsageStat(
                packageName = packageName,
                appLabel = appLabel,
                totalTimeMs = totalTimeMs,
                launchCount = launchCount,
                averageSessionMs = totalTimeMs / launches,
                lastTimeUsedMs = lastUsedMs,
                isDistractingCategory = isLikelyDistraction(packageName, appLabel),
                maxSessionMs = maxSessionMs
            )
        }
    }

    private fun computeWindowFromEvents(
        usm: UsageStatsManager,
        startMs: Long,
        endMs: Long,
        ownPkg: String,
        dateIso: String,
        timeZone: TimeZone,
        resolveLabel: (String) -> String
    ): EventWindowResult {
        val events = usm.queryEvents(startMs, endMs)
            ?: return EventWindowResult(
                totalTimeMs = 0L,
                unlockCount = 0,
                screenOnCount = 0,
                screenOffCount = 0,
                pickupEstimateCount = 0,
                appStats = emptyList(),
                sessions = emptyList(),
                activityEvents = emptyList(),
                hourlyTrend = emptyHourlyTrend()
            )

        val event = UsageEvents.Event()
        val activeStarts = HashMap<String, Long>()
        val accum = HashMap<String, MutableAppAccum>()
        val sessions = ArrayList<AppSessionEntity>()
        val activityEvents = ArrayList<PhoneActivityEventEntity>()
        val hourlyMs = LongArray(6)
        var unlockCount = 0
        var screenOnCount = 0
        var screenOffCount = 0
        var pickupEstimateCount = 0
        var lastScreenOffMs = 0L

        val cal = Calendar.getInstance(timeZone)
        val tzId = timeZone.id

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val ts = event.timeStamp
            when (event.eventType) {
                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    unlockCount++
                    activityEvents += PhoneActivityEventEntity(
                        eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.UNLOCK, ts),
                        dateIso = dateIso,
                        eventType = PhoneActivityType.UNLOCK,
                        timestampMs = ts,
                        timeZoneId = tzId,
                        source = TelemetrySource.USAGE_EVENTS
                    )
                }
                UsageEvents.Event.SCREEN_INTERACTIVE -> {
                    screenOnCount++
                    activityEvents += PhoneActivityEventEntity(
                        eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.SCREEN_ON, ts),
                        dateIso = dateIso,
                        eventType = PhoneActivityType.SCREEN_ON,
                        timestampMs = ts,
                        timeZoneId = tzId,
                        source = TelemetrySource.USAGE_EVENTS
                    )
                    if (lastScreenOffMs == 0L || (ts - lastScreenOffMs) >= PICKUP_GAP_MS) {
                        pickupEstimateCount++
                        activityEvents += PhoneActivityEventEntity(
                            eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.PICKUP_ESTIMATE, ts),
                            dateIso = dateIso,
                            eventType = PhoneActivityType.PICKUP_ESTIMATE,
                            timestampMs = ts,
                            timeZoneId = tzId,
                            source = TelemetrySource.DERIVED
                        )
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    screenOffCount++
                    lastScreenOffMs = ts
                    activityEvents += PhoneActivityEventEntity(
                        eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.SCREEN_OFF, ts),
                        dateIso = dateIso,
                        eventType = PhoneActivityType.SCREEN_OFF,
                        timestampMs = ts,
                        timeZoneId = tzId,
                        source = TelemetrySource.USAGE_EVENTS
                    )
                }
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    val pkg = event.packageName ?: continue
                    if (pkg == ownPkg || isEssentialSystemPackage(pkg)) continue
                    activeStarts[pkg] = ts
                    val acc = accum.getOrPut(pkg) { MutableAppAccum(pkg, resolveLabel(pkg)) }
                    acc.launchCount += 1
                    acc.lastUsedMs = maxOf(acc.lastUsedMs, ts)
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val pkg = event.packageName ?: continue
                    val started = activeStarts.remove(pkg) ?: continue
                    val delta = (ts - started).coerceIn(0L, 4 * 3_600_000L)
                    if (delta > 0L) {
                        val label = resolveLabel(pkg)
                        val acc = accum.getOrPut(pkg) { MutableAppAccum(pkg, label) }
                        acc.totalTimeMs += delta
                        acc.maxSessionMs = maxOf(acc.maxSessionMs, delta)
                        acc.lastUsedMs = maxOf(acc.lastUsedMs, ts)
                        cal.timeInMillis = started
                        val bucket = (cal.get(Calendar.HOUR_OF_DAY) / 4).coerceIn(0, 5)
                        hourlyMs[bucket] += delta

                        if (delta >= 2_000L) {
                            sessions += AppSessionEntity(
                                sessionKey = AppSessionEntity.buildKey(pkg, started),
                                dateIso = dateIso,
                                packageName = pkg,
                                appLabel = label,
                                startTimeMs = started,
                                endTimeMs = ts,
                                durationMs = delta,
                                timeZoneId = tzId
                            )
                        }
                    }
                }
            }
        }

        // If device OEM does not emit KEYGUARD_HIDDEN (e.g. swipe-to-unlock without PIN),
        // avoid fabricating unlocks; screenOnCount & pickupEstimateCount remain transparent.
        val stats = accum.values
            .filter { it.totalTimeMs > 0L || it.launchCount > 0 }
            .map { it.toAppUsageStat() }
            .sortedByDescending { it.totalTimeMs }

        val totalMs = stats.sumOf { it.totalTimeMs }
        val blockLabels = listOf("00h", "04h", "08h", "12h", "16h", "20h")
        val hourlyTrend = blockLabels.mapIndexed { idx, lbl ->
            UsageTrendPoint(label = lbl, minutes = (hourlyMs[idx] / 60_000L).toInt())
        }
        return EventWindowResult(
            totalTimeMs = totalMs,
            unlockCount = unlockCount,
            screenOnCount = screenOnCount,
            screenOffCount = screenOffCount,
            pickupEstimateCount = pickupEstimateCount,
            appStats = stats,
            sessions = sessions,
            activityEvents = activityEvents,
            hourlyTrend = hourlyTrend
        )
    }

    private fun emptyHourlyTrend(): List<UsageTrendPoint> =
        listOf("00h", "04h", "08h", "12h", "16h", "20h").map { UsageTrendPoint(it, 0) }
}

fun formatDurationShort(ms: Long): String {
    val totalMin = (ms / 60_000L).coerceAtLeast(0L)
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        totalMin > 0 -> "${m}m"
        ms > 0 -> "<1m"
        else -> "0m"
    }
}

fun formatMinutesShort(minutes: Long): String {
    val safe = minutes.coerceAtLeast(0L)
    val h = safe / 60
    val m = safe % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}
