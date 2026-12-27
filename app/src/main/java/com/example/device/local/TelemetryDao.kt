package com.example.device.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TelemetryDao {

    // --- Daily App Usage ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyAppUsage(items: List<DailyAppUsageEntity>)

    @Query("SELECT * FROM daily_app_usage WHERE dateIso = :dateIso ORDER BY totalTimeMs DESC")
    fun observeDailyUsage(dateIso: String): Flow<List<DailyAppUsageEntity>>

    @Query("SELECT * FROM daily_app_usage WHERE dateIso = :dateIso ORDER BY totalTimeMs DESC")
    suspend fun getDailyUsageOnce(dateIso: String): List<DailyAppUsageEntity>

    @Query("SELECT * FROM daily_app_usage WHERE dateIso >= :fromDateIso ORDER BY dateIso DESC, totalTimeMs DESC")
    fun observeUsageSince(fromDateIso: String): Flow<List<DailyAppUsageEntity>>

    @Query(
        "SELECT dateIso, SUM(totalTimeMs) AS totalTimeMs FROM daily_app_usage " +
            "WHERE dateIso >= :fromDateIso GROUP BY dateIso ORDER BY dateIso ASC"
    )
    fun observeDailyTotalsSince(fromDateIso: String): Flow<List<DailyTotalRow>>

    @Query("SELECT DISTINCT dateIso FROM daily_app_usage WHERE syncDirty = 1")
    suspend fun getDirtyUsageDates(): List<String>

    @Query("UPDATE daily_app_usage SET syncDirty = 0 WHERE dateIso = :dateIso")
    suspend fun markUsageDateSynced(dateIso: String)

    // --- App Sessions ---

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSessionsIgnoreDuplicates(sessions: List<AppSessionEntity>)

    @Query("SELECT * FROM app_sessions WHERE dateIso = :dateIso ORDER BY startTimeMs DESC LIMIT :limit")
    fun observeSessionsForDate(dateIso: String, limit: Int = 50): Flow<List<AppSessionEntity>>

    @Query("SELECT * FROM app_sessions WHERE dateIso = :dateIso ORDER BY startTimeMs DESC")
    suspend fun getSessionsForDateOnce(dateIso: String): List<AppSessionEntity>

    // --- Phone Activity Events (Screen On/Off, Unlocks, Pickups) ---

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActivityEventsIgnoreDuplicates(events: List<PhoneActivityEventEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActivityEventIgnoreDuplicate(event: PhoneActivityEventEntity)

    @Query(
        "SELECT eventType, COUNT(*) AS count FROM phone_activity_events " +
            "WHERE dateIso = :dateIso GROUP BY eventType"
    )
    fun observeActivityCountsForDate(dateIso: String): Flow<List<ActivityTypeCountRow>>

    @Query(
        "SELECT eventType, COUNT(*) AS count FROM phone_activity_events " +
            "WHERE dateIso = :dateIso GROUP BY eventType"
    )
    suspend fun getActivityCountsForDateOnce(dateIso: String): List<ActivityTypeCountRow>

    @Query("SELECT COUNT(*) FROM phone_activity_events WHERE dateIso = :dateIso AND eventType = :eventType")
    suspend fun countActivityEvents(dateIso: String, eventType: String): Int

    @Query("SELECT DISTINCT dateIso FROM phone_activity_events WHERE syncDirty = 1")
    suspend fun getDirtyActivityDates(): List<String>

    @Query("UPDATE phone_activity_events SET syncDirty = 0 WHERE dateIso = :dateIso")
    suspend fun markActivityDateSynced(dateIso: String)

    // --- Notification Counts (Counts Only — Zero Content) ---

    @Query("SELECT * FROM notification_counts WHERE id = :id LIMIT 1")
    suspend fun getNotificationCountById(id: String): NotificationCountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotificationCount(entity: NotificationCountEntity)

    @Transaction
    suspend fun incrementNotificationCount(
        dateIso: String,
        packageName: String,
        appLabel: String,
        postedAtMs: Long,
        timeZoneId: String
    ) {
        val id = NotificationCountEntity.buildId(dateIso, packageName)
        val existing = getNotificationCountById(id)
        if (existing == null) {
            upsertNotificationCount(
                NotificationCountEntity(
                    id = id,
                    dateIso = dateIso,
                    packageName = packageName,
                    appLabel = appLabel,
                    count = 1,
                    lastPostedMs = postedAtMs,
                    timeZoneId = timeZoneId,
                    syncDirty = true
                )
            )
        } else {
            upsertNotificationCount(
                existing.copy(
                    appLabel = appLabel.ifBlank { existing.appLabel },
                    count = existing.count + 1,
                    lastPostedMs = maxOf(existing.lastPostedMs, postedAtMs),
                    timeZoneId = timeZoneId,
                    syncDirty = true
                )
            )
        }
    }

    @Query("SELECT * FROM notification_counts WHERE dateIso = :dateIso ORDER BY count DESC")
    fun observeNotificationsForDate(dateIso: String): Flow<List<NotificationCountEntity>>

    @Query("SELECT * FROM notification_counts WHERE dateIso = :dateIso ORDER BY count DESC")
    suspend fun getNotificationsForDateOnce(dateIso: String): List<NotificationCountEntity>

    @Query("SELECT DISTINCT dateIso FROM notification_counts WHERE syncDirty = 1")
    suspend fun getDirtyNotificationDates(): List<String>

    @Query("UPDATE notification_counts SET syncDirty = 0 WHERE dateIso = :dateIso")
    suspend fun markNotificationDateSynced(dateIso: String)

    // --- Sync State ---

    @Query("SELECT * FROM device_sync_state WHERE id = 1 LIMIT 1")
    fun observeSyncState(): Flow<DeviceSyncStateEntity?>

    @Query("SELECT * FROM device_sync_state WHERE id = 1 LIMIT 1")
    suspend fun getSyncStateOnce(): DeviceSyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncState(state: DeviceSyncStateEntity)

    // --- Retention Cleanup ---

    @Query("DELETE FROM daily_app_usage WHERE dateIso < :cutoffDateIso AND syncDirty = 0")
    suspend fun pruneOldDailyUsage(cutoffDateIso: String)

    @Query("DELETE FROM app_sessions WHERE dateIso < :cutoffDateIso")
    suspend fun pruneOldSessions(cutoffDateIso: String)

    @Query("DELETE FROM phone_activity_events WHERE dateIso < :cutoffDateIso AND syncDirty = 0")
    suspend fun pruneOldActivityEvents(cutoffDateIso: String)

    @Query("DELETE FROM notification_counts WHERE dateIso < :cutoffDateIso AND syncDirty = 0")
    suspend fun pruneOldNotificationCounts(cutoffDateIso: String)
}
