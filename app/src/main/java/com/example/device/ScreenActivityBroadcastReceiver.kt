package com.example.device

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import com.example.device.local.PhoneActivityEventEntity
import com.example.device.local.PhoneActivityType
import com.example.device.local.RegenerationLocalDatabase
import com.example.device.local.TelemetrySource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.TimeZone

/**
 * Dynamically registered BroadcastReceiver for Android's protected screen on/off and unlock broadcasts
 * (ACTION_SCREEN_ON, ACTION_SCREEN_OFF, ACTION_USER_PRESENT).
 * Attached by long-lived system-bound services (AccessibilityService / NotificationListenerService)
 * using reference counting so at most one receiver is active at any time.
 */
class ScreenActivityBroadcastReceiver : BroadcastReceiver() {

    private var lastScreenOffMs: Long = 0L

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action ?: return
        val now = System.currentTimeMillis()
        val tz = TimeZone.getDefault()
        val dateIso = UsageStatsEngine.dateIsoForTimestamp(now, tz)
        val tzId = tz.id

        val eventsToRecord = mutableListOf<PhoneActivityEventEntity>()
        when (action) {
            Intent.ACTION_SCREEN_ON -> {
                eventsToRecord += PhoneActivityEventEntity(
                    eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.SCREEN_ON, now),
                    dateIso = dateIso,
                    eventType = PhoneActivityType.SCREEN_ON,
                    timestampMs = now,
                    timeZoneId = tzId,
                    source = TelemetrySource.BROADCAST_RECEIVER
                )
                // Estimate a physical phone pickup when screen wakes after >= 15s off
                if (lastScreenOffMs == 0L || (now - lastScreenOffMs) >= PICKUP_GAP_MS) {
                    eventsToRecord += PhoneActivityEventEntity(
                        eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.PICKUP_ESTIMATE, now),
                        dateIso = dateIso,
                        eventType = PhoneActivityType.PICKUP_ESTIMATE,
                        timestampMs = now,
                        timeZoneId = tzId,
                        source = TelemetrySource.DERIVED
                    )
                }
            }
            Intent.ACTION_SCREEN_OFF -> {
                lastScreenOffMs = now
                eventsToRecord += PhoneActivityEventEntity(
                    eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.SCREEN_OFF, now),
                    dateIso = dateIso,
                    eventType = PhoneActivityType.SCREEN_OFF,
                    timestampMs = now,
                    timeZoneId = tzId,
                    source = TelemetrySource.BROADCAST_RECEIVER
                )
            }
            Intent.ACTION_USER_PRESENT -> {
                eventsToRecord += PhoneActivityEventEntity(
                    eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.UNLOCK, now),
                    dateIso = dateIso,
                    eventType = PhoneActivityType.UNLOCK,
                    timestampMs = now,
                    timeZoneId = tzId,
                    source = TelemetrySource.BROADCAST_RECEIVER
                )
            }
            else -> return
        }

        val appCtx = context.applicationContext
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                val dao = RegenerationLocalDatabase.getInstance(appCtx).telemetryDao()
                dao.insertActivityEventsIgnoreDuplicates(eventsToRecord)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to persist screen activity event ($action)", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ScreenActivityRx"
        private const val PICKUP_GAP_MS = 15_000L
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var instance: ScreenActivityBroadcastReceiver? = null
        private var attachCount: Int = 0

        @SuppressLint("UnspecifiedRegisterReceiverFlag")
        @Synchronized
        fun retain(context: Context) {
            attachCount++
            if (instance == null) {
                val rx = ScreenActivityBroadcastReceiver()
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_USER_PRESENT)
                }
                try {
                    // System broadcasts only: registering without a flag matches Android 14+ guidance
                    // and avoids OEMs dropping protected system broadcasts.
                    context.applicationContext.registerReceiver(rx, filter)
                    instance = rx
                } catch (e: Exception) {
                    Log.w(TAG, "Could not register ScreenActivityBroadcastReceiver", e)
                }
            }
        }

        @Synchronized
        fun release(context: Context) {
            if (attachCount > 0) attachCount--
            if (attachCount == 0) {
                val rx = instance
                instance = null
                if (rx != null) {
                    try {
                        context.applicationContext.unregisterReceiver(rx)
                    } catch (_: Exception) {
                        // Already unregistered
                    }
                }
            }
        }
    }
}
