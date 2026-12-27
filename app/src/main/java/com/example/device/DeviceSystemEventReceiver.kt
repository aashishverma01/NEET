package com.example.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.analytics.ActiveTimerSession
import com.example.analytics.FocusTimerEngine
import com.example.blocker.BlockerPolicyStore
import com.example.device.local.LocalFocusSessionEntity
import com.example.device.local.RegenerationLocalDatabase
import com.example.device.sync.TelemetryWorkScheduler
import com.example.widget.WidgetRefreshCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles Android timezone changes, manual clock changes, and device reboots
 * so WorkManager's 30-minute telemetry schedule remains active, day buckets
 * reconcile cleanly without duplicating records, and any in-flight focus session
 * interrupted by a device reboot is safely preserved as INTERRUPTED (needsRecovery = true)
 * without fabricating unverified duration or silently marking it completed.
 */
class DeviceSystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                val appCtx = context.applicationContext
                TelemetryWorkScheduler.ensurePeriodicCollectionScheduled(appCtx)
                TelemetryWorkScheduler.enqueueImmediateCollection(appCtx, daysBack = 3)
                WidgetRefreshCoordinator.ensureHourlyFeedScheduled(appCtx)
                WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(appCtx)
                WidgetRefreshCoordinator.refreshAllWidgetsAsync(appCtx)
                handleFocusTimerRebootRecovery(appCtx)
            }
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> {
                val appCtx = context.applicationContext
                TelemetryWorkScheduler.ensurePeriodicCollectionScheduled(appCtx)
                TelemetryWorkScheduler.enqueueImmediateCollection(appCtx, daysBack = 3)
                WidgetRefreshCoordinator.ensureHourlyFeedScheduled(appCtx)
                WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(appCtx)
                WidgetRefreshCoordinator.refreshAllWidgetsAsync(appCtx)
            }
        }
    }

    private fun handleFocusTimerRebootRecovery(appCtx: Context) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = RegenerationLocalDatabase.getInstance(appCtx)
                val activeEntity = db.focusDao().getActiveTimer()
                if (activeEntity != null) {
                    val session = ActiveTimerSession.fromEntityOrNull(activeEntity)
                    if (session != null && !session.onBreak) {
                        val nowWall = System.currentTimeMillis()
                        val interrupted = FocusTimerEngine.markInterruptedForRecovery(session, nowWall)
                        db.focusDao().finalizeSessionIdempotently(
                            session = LocalFocusSessionEntity.fromDomainSession(
                                interrupted.toDomainSession(),
                                nowWall
                            ),
                            clearActiveTimerIfMatches = true
                        )
                    } else {
                        db.focusDao().clearActiveTimer()
                    }
                    BlockerPolicyStore(appCtx).setFocusSessionActive(false, "")
                }
                // Restore persistent App Blocker rules from Room into fast PolicyStore after boot
                val policyStore = BlockerPolicyStore(appCtx)
                val roomEntities = db.blockerDao().getAllRules()
                val roomMaxUpdatedMs = roomEntities.maxOfOrNull { it.updatedAtMs } ?: 0L
                if (roomEntities.isNotEmpty() &&
                    (policyStore.readAppRules().isEmpty() || roomMaxUpdatedMs > policyStore.getLastPolicySyncMs())
                ) {
                    policyStore.syncAppRules(roomEntities.map { it.toDomainRule("") })
                }
                // Re-validate Deep Lock state across boot boundary (preserving remaining lock window)
                policyStore.readDeepLockState()
            } catch (_: Exception) {
                // Best-effort boot recovery; ViewModel/Service will also reconcile on launch/bind
            } finally {
                pendingResult.finish()
            }
        }
    }
}
