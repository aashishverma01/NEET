package com.example.device

import android.content.Context
import android.util.Log
import com.example.data.RegenerationRepository
import com.example.device.local.AppSessionEntity
import com.example.device.local.DailyAppUsageEntity
import com.example.device.local.DailyTotalRow
import com.example.device.local.DeviceSyncStateEntity
import com.example.device.local.NotificationCountEntity
import com.example.device.local.PhoneActivityType
import com.example.device.local.RegenerationLocalDatabase
import com.example.device.local.SyncStatusCode
import com.example.device.local.TelemetryDao
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.util.TimeZone

data class DeviceConnectionStatus(
    val isOnline: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val hasNotificationAccess: Boolean = false,
    val hasAccessibilityAccess: Boolean = false,
    val lastLocalCaptureMs: Long = 0L,
    val lastCloudSyncMs: Long = 0L,
    val lastSyncStatus: String = SyncStatusCode.NEVER_SYNCED,
    val lastErrorMessage: String = "",
    val pendingDaysCount: Int = 0,
    val activeTimeZoneId: String = TimeZone.getDefault().id,
    val trackingStatusLabel: String = "Permissions Required"
) {
    val isFullTracking: Boolean
        get() = hasUsageAccess && hasNotificationAccess && hasAccessibilityAccess

    val isPartialTracking: Boolean
        get() = hasUsageAccess && !isFullTracking
}

data class DeviceTelemetryOverview(
    val dateIso: String = "",
    val todayAppUsage: List<DailyAppUsageEntity> = emptyList(),
    val todaySessions: List<AppSessionEntity> = emptyList(),
    val todayNotificationCounts: List<NotificationCountEntity> = emptyList(),
    val todayUnlockCount: Int = 0,
    val todayScreenOnCount: Int = 0,
    val todayScreenOffCount: Int = 0,
    val todayPickupEstimateCount: Int = 0,
    val weeklyDailyTotals: List<DailyTotalRow> = emptyList(),
    val syncState: DeviceSyncStateEntity = DeviceSyncStateEntity()
) {
    val totalTodayScreenTimeMs: Long
        get() = todayAppUsage.sumOf { it.totalTimeMs }

    val totalTodayAppLaunches: Int
        get() = todayAppUsage.sumOf { it.launchCount }

    val totalTodayNotifications: Int
        get() = todayNotificationCounts.sumOf { it.count }
}

data class LocalCaptureResult(
    val capturedDays: Int,
    val pendingDirtyDays: Int,
    val timezoneChanged: Boolean,
    val hasUsagePermission: Boolean
)

data class CloudSyncResult(
    val syncedDays: Int,
    val remainingDirtyDays: Int,
    val statusCode: String,
    val errorMessage: String = ""
)

class DeviceTelemetryManager(
    private val appContext: Context,
    private val dao: TelemetryDao = RegenerationLocalDatabase.getInstance(appContext).telemetryDao()
) {

    fun observeTodayOverview(
        todayIso: String = UsageStatsEngine.todayIso(),
        weekStartIso: String = UsageStatsEngine.dateIsoOffset(-6)
    ): Flow<DeviceTelemetryOverview> {
        val baseFlow = combine(
            dao.observeDailyUsage(todayIso),
            dao.observeSessionsForDate(todayIso, limit = 60),
            dao.observeActivityCountsForDate(todayIso),
            dao.observeNotificationsForDate(todayIso)
        ) { usage, sessions, activityRows, notifs ->
            val counts = activityRows.associate { it.eventType to it.count }
            DeviceTelemetryOverview(
                dateIso = todayIso,
                todayAppUsage = usage,
                todaySessions = sessions,
                todayNotificationCounts = notifs,
                todayUnlockCount = counts[PhoneActivityType.UNLOCK] ?: 0,
                todayScreenOnCount = counts[PhoneActivityType.SCREEN_ON] ?: 0,
                todayScreenOffCount = counts[PhoneActivityType.SCREEN_OFF] ?: 0,
                todayPickupEstimateCount = counts[PhoneActivityType.PICKUP_ESTIMATE] ?: 0
            )
        }
        return combine(
            baseFlow,
            dao.observeDailyTotalsSince(weekStartIso),
            dao.observeSyncState()
        ) { overview, weeklyTotals, syncState ->
            overview.copy(
                weeklyDailyTotals = weeklyTotals,
                syncState = syncState ?: DeviceSyncStateEntity()
            )
        }
    }

    fun observeRecentDailyUsage(daysBack: Int = 30): Flow<List<DailyAppUsageEntity>> {
        val fromIso = UsageStatsEngine.dateIsoOffset(-(daysBack.coerceIn(1, 90) - 1))
        return dao.observeUsageSince(fromIso)
    }

    fun inspectConnectionStatus(syncState: DeviceSyncStateEntity): DeviceConnectionStatus {
        val hasUsage = UsageStatsEngine.hasUsageStatsPermission(appContext)
        val hasNotif = UsageStatsEngine.isNotificationListenerEnabled(appContext)
        val hasA11y = UsageStatsEngine.isAccessibilityServiceEnabled(appContext)
        val online = UsageStatsEngine.isNetworkConnected(appContext)

        val trackingLabel = when {
            hasUsage && hasNotif && hasA11y -> "Full Native Tracking Active"
            hasUsage && (hasNotif || hasA11y) -> "Partial Tracking Active"
            hasUsage -> "Screen Time Active (Enable Notif & Blocker)"
            else -> "Usage Access Required"
        }

        return DeviceConnectionStatus(
            isOnline = online,
            hasUsageAccess = hasUsage,
            hasNotificationAccess = hasNotif,
            hasAccessibilityAccess = hasA11y,
            lastLocalCaptureMs = syncState.lastLocalCaptureMs,
            lastCloudSyncMs = syncState.lastCloudSyncMs,
            lastSyncStatus = syncState.lastSyncStatus,
            lastErrorMessage = syncState.lastErrorMessage,
            pendingDaysCount = syncState.pendingDaysCount,
            activeTimeZoneId = TimeZone.getDefault().id,
            trackingStatusLabel = trackingLabel
        )
    }

    /**
     * Collects real Android UsageStatsManager telemetry into local Room SQLite.
     * Safe to invoke repeatedly (idempotent deterministic keys prevent duplicate records)
     * and handles timezone changes cleanly.
     */
    suspend fun captureLocalTelemetry(daysBack: Int = 7): LocalCaptureResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val currentTz = TimeZone.getDefault()
        val prevState = dao.getSyncStateOnce() ?: DeviceSyncStateEntity()
        val tzChanged = prevState.lastTimeZoneId.isNotBlank() && prevState.lastTimeZoneId != currentTz.id

        val hasUsage = UsageStatsEngine.hasUsageStatsPermission(appContext)
        if (!hasUsage) {
            val dirty = computeDirtyDates().size
            dao.upsertSyncState(
                prevState.copy(
                    lastTimeZoneId = currentTz.id,
                    lastSyncStatus = SyncStatusCode.PERMISSIONS_REQUIRED,
                    lastErrorMessage = "Grant Android Usage Access to collect real device telemetry.",
                    pendingDaysCount = dirty,
                    trackingActive = false
                )
            )
            return@withContext LocalCaptureResult(
                capturedDays = 0,
                pendingDirtyDays = dirty,
                timezoneChanged = tzChanged,
                hasUsagePermission = false
            )
        }

        val scanDays = if (tzChanged) maxOf(daysBack, 3) else daysBack.coerceIn(1, 14)
        var capturedDays = 0

        for (offset in -(scanDays - 1)..0) {
            val extracted = UsageStatsEngine.extractDayTelemetry(appContext, offset, currentTz)
                ?: continue
            persistExtractedDay(extracted)
            capturedDays++
        }

        // Prune already-synced local rows older than 90 days
        val cutoffIso = UsageStatsEngine.dateIsoOffset(-90, currentTz)
        dao.pruneOldDailyUsage(cutoffIso)
        dao.pruneOldSessions(cutoffIso)
        dao.pruneOldActivityEvents(cutoffIso)
        dao.pruneOldNotificationCounts(cutoffIso)

        val dirtyDays = computeDirtyDates().size
        val nextStatus = if (!UsageStatsEngine.isNetworkConnected(appContext) && dirtyDays > 0) {
            SyncStatusCode.LOCAL_ONLY_OFFLINE
        } else if (prevState.lastSyncStatus == SyncStatusCode.PERMISSIONS_REQUIRED) {
            SyncStatusCode.NEVER_SYNCED
        } else {
            prevState.lastSyncStatus
        }

        dao.upsertSyncState(
            prevState.copy(
                lastLocalCaptureMs = now,
                lastTimeZoneId = currentTz.id,
                lastSyncStatus = nextStatus,
                lastErrorMessage = "",
                pendingDaysCount = dirtyDays,
                trackingActive = true
            )
        )

        LocalCaptureResult(
            capturedDays = capturedDays,
            pendingDirtyDays = dirtyDays,
            timezoneChanged = tzChanged,
            hasUsagePermission = true
        )
    }

    /**
     * Persists a single day's extracted telemetry into Room idempotently.
     * Exposed internally for deterministic Robolectric unit tests.
     */
    internal suspend fun persistExtractedDay(extracted: ExtractedDayTelemetry) {
        if (extracted.dailyAppUsage.isNotEmpty()) {
            dao.upsertDailyAppUsage(extracted.dailyAppUsage)
        }
        if (extracted.sessions.isNotEmpty()) {
            dao.insertSessionsIgnoreDuplicates(extracted.sessions)
        }
        if (extracted.activityEvents.isNotEmpty()) {
            dao.insertActivityEventsIgnoreDuplicates(extracted.activityEvents)
        }
    }

    /**
     * Synchronizes all dirty local Room days to Firestore under
     * `/users/{uid}/device_daily_telemetry/{dateIso}` (deterministic doc ID prevents cloud duplicates).
     */
    suspend fun syncPendingDaysToCloud(repository: RegenerationRepository): CloudSyncResult =
        withContext(Dispatchers.IO) {
            val prevState = dao.getSyncStateOnce() ?: DeviceSyncStateEntity()
            val dirtyDates = computeDirtyDates()
            val currentTzId = TimeZone.getDefault().id

            if (!UsageStatsEngine.isNetworkConnected(appContext)) {
                dao.upsertSyncState(
                    prevState.copy(
                        lastSyncStatus = SyncStatusCode.LOCAL_ONLY_OFFLINE,
                        lastErrorMessage = "Offline — saved locally in Room; will sync automatically when online.",
                        pendingDaysCount = dirtyDates.size,
                        lastTimeZoneId = currentTzId
                    )
                )
                return@withContext CloudSyncResult(
                    syncedDays = 0,
                    remainingDirtyDays = dirtyDates.size,
                    statusCode = SyncStatusCode.LOCAL_ONLY_OFFLINE
                )
            }

            if (Firebase.auth.currentUser == null) {
                dao.upsertSyncState(
                    prevState.copy(
                        lastSyncStatus = SyncStatusCode.LOCAL_ONLY_SIGNED_OUT,
                        lastErrorMessage = "Sign in with Google to synchronize telemetry to cloud.",
                        pendingDaysCount = dirtyDates.size,
                        lastTimeZoneId = currentTzId
                    )
                )
                return@withContext CloudSyncResult(
                    syncedDays = 0,
                    remainingDirtyDays = dirtyDates.size,
                    statusCode = SyncStatusCode.LOCAL_ONLY_SIGNED_OUT
                )
            }

            if (dirtyDates.isEmpty()) {
                val now = System.currentTimeMillis()
                dao.upsertSyncState(
                    prevState.copy(
                        lastCloudSyncMs = maxOf(prevState.lastCloudSyncMs, now),
                        lastSyncStatus = SyncStatusCode.SYNCED,
                        lastErrorMessage = "",
                        pendingDaysCount = 0,
                        lastTimeZoneId = currentTzId
                    )
                )
                return@withContext CloudSyncResult(
                    syncedDays = 0,
                    remainingDirtyDays = 0,
                    statusCode = SyncStatusCode.SYNCED
                )
            }

            var syncedCount = 0
            var firstError = ""

            for (dateIso in dirtyDates.sorted()) {
                val usageRows = dao.getDailyUsageOnce(dateIso)
                val activityRows = dao.getActivityCountsForDateOnce(dateIso)
                    .associate { it.eventType to it.count }
                val notifRows = dao.getNotificationsForDateOnce(dateIso)

                val totalScreenMs = usageRows.sumOf { it.totalTimeMs }
                val appLaunches = usageRows.sumOf { it.launchCount }.toLong()
                val unlocks = (activityRows[PhoneActivityType.UNLOCK] ?: 0).toLong()
                val screenOn = (activityRows[PhoneActivityType.SCREEN_ON] ?: 0).toLong()
                val screenOff = (activityRows[PhoneActivityType.SCREEN_OFF] ?: 0).toLong()
                val pickups = (activityRows[PhoneActivityType.PICKUP_ESTIMATE] ?: 0).toLong()
                val totalNotifs = notifRows.sumOf { it.count }.toLong()

                val topApps = usageRows.take(5)
                    .joinToString(", ") { "${it.appLabel}:${it.totalTimeMs / 60_000L}m" }
                    .take(450)
                val topNotifs = notifRows.take(5)
                    .joinToString(", ") { "${it.appLabel}:${it.count}" }
                    .take(450)
                val dayTz = usageRows.firstOrNull()?.timeZoneId
                    ?: notifRows.firstOrNull()?.timeZoneId
                    ?: currentTzId

                val result = repository.upsertDeviceDailyTelemetry(
                    dateIso = dateIso,
                    timeZoneId = dayTz,
                    totalScreenTimeMs = totalScreenMs,
                    unlockCount = unlocks,
                    screenOnCount = screenOn,
                    screenOffCount = screenOff,
                    pickupEstimateCount = pickups,
                    appLaunchCount = appLaunches,
                    totalNotificationCount = totalNotifs,
                    topAppsSummary = topApps,
                    topNotifAppsSummary = topNotifs
                )

                if (result.isSuccess) {
                    dao.markUsageDateSynced(dateIso)
                    dao.markActivityDateSynced(dateIso)
                    dao.markNotificationDateSynced(dateIso)
                    syncedCount++
                } else {
                    val msg = result.exceptionOrNull()?.localizedMessage ?: "Cloud telemetry sync failed."
                    Log.w(TAG, "Failed to sync telemetry for $dateIso: $msg")
                    if (firstError.isBlank()) firstError = msg
                }
            }

            val remaining = computeDirtyDates().size
            val now = System.currentTimeMillis()
            val finalStatus = when {
                remaining == 0 -> SyncStatusCode.SYNCED
                firstError.isNotBlank() -> SyncStatusCode.ERROR
                else -> SyncStatusCode.LOCAL_ONLY_OFFLINE
            }

            dao.upsertSyncState(
                prevState.copy(
                    lastCloudSyncMs = if (syncedCount > 0 || remaining == 0) now else prevState.lastCloudSyncMs,
                    lastSyncStatus = finalStatus,
                    lastErrorMessage = firstError.take(200),
                    pendingDaysCount = remaining,
                    lastTimeZoneId = currentTzId,
                    trackingActive = UsageStatsEngine.hasUsageStatsPermission(appContext)
                )
            )

            CloudSyncResult(
                syncedDays = syncedCount,
                remainingDirtyDays = remaining,
                statusCode = finalStatus,
                errorMessage = firstError
            )
        }

    suspend fun computeDirtyDates(): Set<String> {
        val dates = LinkedHashSet<String>()
        dates += dao.getDirtyUsageDates()
        dates += dao.getDirtyActivityDates()
        dates += dao.getDirtyNotificationDates()
        return dates
    }

    companion object {
        private const val TAG = "DeviceTelemetryMgr"
    }
}
