package com.example.device

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.device.local.RegenerationLocalDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.TimeZone

/**
 * Privacy-first NotificationListenerService.
 *
 * STRICT PRIVACY GUARANTEE:
 * - Only reads packageName and postTime to increment per-app notification counts in Room.
 * - NEVER reads, logs, caches, or transmits notification titles, message text, extras,
 *   sender names, or notification content of any kind.
 */
class RegenerationNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recentNotificationFingerprints = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
            return size > 120
        }
    }
    private var screenReceiverRetained = false

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (!screenReceiverRetained) {
            ScreenActivityBroadcastReceiver.retain(applicationContext)
            screenReceiverRetained = true
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (screenReceiverRetained) {
            ScreenActivityBroadcastReceiver.release(applicationContext)
            screenReceiverRetained = false
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        // Ignore ongoing persistent system/media/progress notifications
        if (sbn.isOngoing) return

        val pkg = sbn.packageName?.trim().orEmpty()
        if (pkg.isBlank() || pkg == applicationContext.packageName) return
        if (UsageStatsEngine.isEssentialSystemPackage(pkg)) return

        val postTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        // Deduplicate rapid in-place updates of the exact same notification key within 5 seconds
        val dedupeKey = "${pkg}_${sbn.key.hashCode()}"
        synchronized(recentNotificationFingerprints) {
            val prevTime = recentNotificationFingerprints[dedupeKey]
            if (prevTime != null && (postTime - prevTime) in 0L..5_000L) {
                return
            }
            recentNotificationFingerprints[dedupeKey] = postTime
        }

        val appCtx = applicationContext
        serviceScope.launch {
            try {
                val tz = TimeZone.getDefault()
                val dateIso = UsageStatsEngine.dateIsoForTimestamp(postTime, tz)
                val label = UsageStatsEngine.resolveAppLabel(appCtx, pkg)
                val dao = RegenerationLocalDatabase.getInstance(appCtx).telemetryDao()
                dao.incrementNotificationCount(
                    dateIso = dateIso,
                    packageName = pkg,
                    appLabel = label,
                    postedAtMs = postTime,
                    timeZoneId = tz.id
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed to record notification count for $pkg", e)
            }
        }
    }

    override fun onDestroy() {
        if (screenReceiverRetained) {
            ScreenActivityBroadcastReceiver.release(applicationContext)
            screenReceiverRetained = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "RegenNotifCounter"
    }
}
