package com.example.device.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object PhoneActivityType {
    const val SCREEN_ON = "SCREEN_ON"
    const val SCREEN_OFF = "SCREEN_OFF"
    const val UNLOCK = "UNLOCK"
    const val PICKUP_ESTIMATE = "PICKUP_ESTIMATE"
}

object TelemetrySource {
    const val USAGE_EVENTS = "USAGE_EVENTS"
    const val BROADCAST_RECEIVER = "BROADCAST_RECEIVER"
    const val DERIVED = "DERIVED"
}

object SyncStatusCode {
    const val NEVER_SYNCED = "NEVER_SYNCED"
    const val SYNCED = "SYNCED"
    const val LOCAL_ONLY_OFFLINE = "LOCAL_ONLY_OFFLINE"
    const val LOCAL_ONLY_SIGNED_OUT = "LOCAL_ONLY_SIGNED_OUT"
    const val PERMISSIONS_REQUIRED = "PERMISSIONS_REQUIRED"
    const val ERROR = "ERROR"
}

@Entity(
    tableName = "daily_app_usage",
    indices = [Index(value = ["dateIso"]), Index(value = ["syncDirty"])]
)
data class DailyAppUsageEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val packageName: String,
    val appLabel: String,
    val totalTimeMs: Long,
    val launchCount: Int,
    val avgSessionMs: Long,
    val maxSessionMs: Long,
    val lastUsedMs: Long,
    val distracting: Boolean,
    val timeZoneId: String,
    val syncDirty: Boolean = true
) {
    companion object {
        fun buildId(dateIso: String, packageName: String): String = "${dateIso}_${packageName}"
    }
}

@Entity(
    tableName = "app_sessions",
    indices = [Index(value = ["dateIso"]), Index(value = ["packageName"])]
)
data class AppSessionEntity(
    @PrimaryKey val sessionKey: String,
    val dateIso: String,
    val packageName: String,
    val appLabel: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val durationMs: Long,
    val timeZoneId: String
) {
    companion object {
        fun buildKey(packageName: String, startTimeMs: Long): String = "${packageName}_${startTimeMs}"
    }
}

@Entity(
    tableName = "phone_activity_events",
    indices = [Index(value = ["dateIso"]), Index(value = ["eventType"]), Index(value = ["syncDirty"])]
)
data class PhoneActivityEventEntity(
    @PrimaryKey val eventKey: String,
    val dateIso: String,
    val eventType: String,
    val timestampMs: Long,
    val timeZoneId: String,
    val source: String,
    val syncDirty: Boolean = true
) {
    companion object {
        /**
         * Deterministic 2-second bucket key prevents duplicates when both a live BroadcastReceiver
         * and Android UsageEvents report the same screen on/off or unlock event.
         */
        fun buildKey(eventType: String, timestampMs: Long): String = "${eventType}_${timestampMs / 2000L}"
    }
}

/**
 * Privacy-first per-app notification counter.
 * Strictly stores package name, label, count, and timestamp — NEVER message content, titles, or extras.
 */
@Entity(
    tableName = "notification_counts",
    indices = [Index(value = ["dateIso"]), Index(value = ["syncDirty"])]
)
data class NotificationCountEntity(
    @PrimaryKey val id: String,
    val dateIso: String,
    val packageName: String,
    val appLabel: String,
    val count: Int,
    val lastPostedMs: Long,
    val timeZoneId: String,
    val syncDirty: Boolean = true
) {
    companion object {
        fun buildId(dateIso: String, packageName: String): String = "${dateIso}_${packageName}"
    }
}

@Entity(tableName = "device_sync_state")
data class DeviceSyncStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val lastLocalCaptureMs: Long = 0L,
    val lastCloudSyncMs: Long = 0L,
    val lastTimeZoneId: String = "",
    val lastSyncStatus: String = SyncStatusCode.NEVER_SYNCED,
    val lastErrorMessage: String = "",
    val pendingDaysCount: Int = 0,
    val trackingActive: Boolean = false
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

data class DailyTotalRow(
    val dateIso: String,
    val totalTimeMs: Long
)

data class ActivityTypeCountRow(
    val eventType: String,
    val count: Int
)
