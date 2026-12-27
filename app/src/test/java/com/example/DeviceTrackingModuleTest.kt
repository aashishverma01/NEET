package com.example

import com.example.device.DailyDisciplineScoreCalculator
import com.example.device.DisciplineScoreProvenance
import com.example.device.UsageStatsEngine
import com.example.device.local.ActivityTypeCountRow
import com.example.device.local.AppSessionEntity
import com.example.device.local.DailyAppUsageEntity
import com.example.device.local.DailyTotalRow
import com.example.device.local.DeviceSyncStateEntity
import com.example.device.local.NotificationCountEntity
import com.example.device.local.PhoneActivityEventEntity
import com.example.device.local.PhoneActivityType
import com.example.device.local.TelemetryDao
import com.example.device.local.TelemetrySource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class DeviceTrackingModuleTest {

    /**
     * In-memory TelemetryDao mirroring Room's OnConflictStrategy.REPLACE and IGNORE constraints
     * so deduplication, dirty-date tracking, and privacy-safe notification counting run deterministically on JVM.
     */
    private class InMemoryTelemetryDao : TelemetryDao {
        val dailyUsage = LinkedHashMap<String, DailyAppUsageEntity>()
        val sessions = LinkedHashMap<String, AppSessionEntity>()
        val activityEvents = LinkedHashMap<String, PhoneActivityEventEntity>()
        val notifications = LinkedHashMap<String, NotificationCountEntity>()
        var syncState: DeviceSyncStateEntity? = null

        override suspend fun upsertDailyAppUsage(items: List<DailyAppUsageEntity>) {
            items.forEach { dailyUsage[it.id] = it }
        }

        override fun observeDailyUsage(dateIso: String): Flow<List<DailyAppUsageEntity>> =
            flowOf(dailyUsage.values.filter { it.dateIso == dateIso }.sortedByDescending { it.totalTimeMs })

        override suspend fun getDailyUsageOnce(dateIso: String): List<DailyAppUsageEntity> =
            dailyUsage.values.filter { it.dateIso == dateIso }.sortedByDescending { it.totalTimeMs }

        override fun observeUsageSince(fromDateIso: String): Flow<List<DailyAppUsageEntity>> =
            flowOf(dailyUsage.values.filter { it.dateIso >= fromDateIso })

        override fun observeDailyTotalsSince(fromDateIso: String): Flow<List<DailyTotalRow>> =
            flowOf(
                dailyUsage.values.filter { it.dateIso >= fromDateIso }
                    .groupBy { it.dateIso }
                    .map { (date, rows) -> DailyTotalRow(date, rows.sumOf { it.totalTimeMs }) }
                    .sortedBy { it.dateIso }
            )

        override suspend fun getDirtyUsageDates(): List<String> =
            dailyUsage.values.filter { it.syncDirty }.map { it.dateIso }.distinct()

        override suspend fun markUsageDateSynced(dateIso: String) {
            dailyUsage.entries.filter { it.value.dateIso == dateIso }.forEach {
                dailyUsage[it.key] = it.value.copy(syncDirty = false)
            }
        }

        override suspend fun insertSessionsIgnoreDuplicates(sessions: List<AppSessionEntity>) {
            sessions.forEach { s -> this.sessions.putIfAbsent(s.sessionKey, s) }
        }

        override fun observeSessionsForDate(dateIso: String, limit: Int): Flow<List<AppSessionEntity>> =
            flowOf(sessions.values.filter { it.dateIso == dateIso }.sortedByDescending { it.startTimeMs }.take(limit))

        override suspend fun getSessionsForDateOnce(dateIso: String): List<AppSessionEntity> =
            sessions.values.filter { it.dateIso == dateIso }.sortedByDescending { it.startTimeMs }

        override suspend fun insertActivityEventsIgnoreDuplicates(events: List<PhoneActivityEventEntity>) {
            events.forEach { e -> activityEvents.putIfAbsent(e.eventKey, e) }
        }

        override suspend fun insertActivityEventIgnoreDuplicate(event: PhoneActivityEventEntity) {
            activityEvents.putIfAbsent(event.eventKey, event)
        }

        override fun observeActivityCountsForDate(dateIso: String): Flow<List<ActivityTypeCountRow>> =
            flowOf(
                activityEvents.values.filter { it.dateIso == dateIso }
                    .groupBy { it.eventType }
                    .map { (type, list) -> ActivityTypeCountRow(type, list.size) }
            )

        override suspend fun getActivityCountsForDateOnce(dateIso: String): List<ActivityTypeCountRow> =
            activityEvents.values.filter { it.dateIso == dateIso }
                .groupBy { it.eventType }
                .map { (type, list) -> ActivityTypeCountRow(type, list.size) }

        override suspend fun countActivityEvents(dateIso: String, eventType: String): Int =
            activityEvents.values.count { it.dateIso == dateIso && it.eventType == eventType }

        override suspend fun getDirtyActivityDates(): List<String> =
            activityEvents.values.filter { it.syncDirty }.map { it.dateIso }.distinct()

        override suspend fun markActivityDateSynced(dateIso: String) {
            activityEvents.entries.filter { it.value.dateIso == dateIso }.forEach {
                activityEvents[it.key] = it.value.copy(syncDirty = false)
            }
        }

        override suspend fun getNotificationCountById(id: String): NotificationCountEntity? = notifications[id]

        override suspend fun upsertNotificationCount(entity: NotificationCountEntity) {
            notifications[entity.id] = entity
        }

        override fun observeNotificationsForDate(dateIso: String): Flow<List<NotificationCountEntity>> =
            flowOf(notifications.values.filter { it.dateIso == dateIso }.sortedByDescending { it.count })

        override suspend fun getNotificationsForDateOnce(dateIso: String): List<NotificationCountEntity> =
            notifications.values.filter { it.dateIso == dateIso }.sortedByDescending { it.count }

        override suspend fun getDirtyNotificationDates(): List<String> =
            notifications.values.filter { it.syncDirty }.map { it.dateIso }.distinct()

        override suspend fun markNotificationDateSynced(dateIso: String) {
            notifications.entries.filter { it.value.dateIso == dateIso }.forEach {
                notifications[it.key] = it.value.copy(syncDirty = false)
            }
        }

        override fun observeSyncState(): Flow<DeviceSyncStateEntity?> = flowOf(syncState)
        override suspend fun getSyncStateOnce(): DeviceSyncStateEntity? = syncState
        override suspend fun upsertSyncState(state: DeviceSyncStateEntity) {
            syncState = state
        }

        override suspend fun pruneOldDailyUsage(cutoffDateIso: String) {
            dailyUsage.entries.removeIf { it.value.dateIso < cutoffDateIso && !it.value.syncDirty }
        }

        override suspend fun pruneOldSessions(cutoffDateIso: String) {
            sessions.entries.removeIf { it.value.dateIso < cutoffDateIso }
        }

        override suspend fun pruneOldActivityEvents(cutoffDateIso: String) {
            activityEvents.entries.removeIf { it.value.dateIso < cutoffDateIso && !it.value.syncDirty }
        }

        override suspend fun pruneOldNotificationCounts(cutoffDateIso: String) {
            notifications.entries.removeIf { it.value.dateIso < cutoffDateIso && !it.value.syncDirty }
        }
    }

    @Test
    fun `deterministic telemetry keys prevent duplicate usage, sessions, and screen events`() = runBlocking {
        val dao = InMemoryTelemetryDao()
        val dateIso = "2026-12-08"
        val start1 = 1_765_200_000_000L
        val end1 = start1 + 600_000L

        val usageRow = DailyAppUsageEntity(
            id = DailyAppUsageEntity.buildId(dateIso, "com.instagram.android"),
            dateIso = dateIso,
            packageName = "com.instagram.android",
            appLabel = "Instagram",
            totalTimeMs = 600_000L,
            launchCount = 3,
            avgSessionMs = 200_000L,
            maxSessionMs = 350_000L,
            lastUsedMs = end1,
            distracting = true,
            timeZoneId = "Asia/Kolkata"
        )
        val sessionRow = AppSessionEntity(
            sessionKey = AppSessionEntity.buildKey("com.instagram.android", start1),
            dateIso = dateIso,
            packageName = "com.instagram.android",
            appLabel = "Instagram",
            startTimeMs = start1,
            endTimeMs = end1,
            durationMs = 600_000L,
            timeZoneId = "Asia/Kolkata"
        )
        // Same physical screen-on reported 500ms apart by BroadcastReceiver and UsageEvents -> identical 2s bucket key!
        val screenOnFromRx = PhoneActivityEventEntity(
            eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.SCREEN_ON, start1),
            dateIso = dateIso,
            eventType = PhoneActivityType.SCREEN_ON,
            timestampMs = start1,
            timeZoneId = "Asia/Kolkata",
            source = TelemetrySource.BROADCAST_RECEIVER
        )
        val screenOnFromUsage = PhoneActivityEventEntity(
            eventKey = PhoneActivityEventEntity.buildKey(PhoneActivityType.SCREEN_ON, start1 + 500L),
            dateIso = dateIso,
            eventType = PhoneActivityType.SCREEN_ON,
            timestampMs = start1 + 500L,
            timeZoneId = "Asia/Kolkata",
            source = TelemetrySource.USAGE_EVENTS
        )

        assertEquals(screenOnFromRx.eventKey, screenOnFromUsage.eventKey)

        // Persist twice to simulate overlapping WorkManager 30-min collection passes
        dao.upsertDailyAppUsage(listOf(usageRow))
        dao.upsertDailyAppUsage(listOf(usageRow))
        dao.insertSessionsIgnoreDuplicates(listOf(sessionRow))
        dao.insertSessionsIgnoreDuplicates(listOf(sessionRow))
        dao.insertActivityEventsIgnoreDuplicates(listOf(screenOnFromRx, screenOnFromUsage))

        assertEquals(1, dao.getDailyUsageOnce(dateIso).size)
        assertEquals(1, dao.getSessionsForDateOnce(dateIso).size)
        assertEquals(1, dao.countActivityEvents(dateIso, PhoneActivityType.SCREEN_ON))

        assertTrue(dateIso in dao.getDirtyUsageDates())
        dao.markUsageDateSynced(dateIso)
        dao.markActivityDateSynced(dateIso)
        assertTrue(dao.getDirtyUsageDates().isEmpty())
        assertTrue(dao.getDirtyActivityDates().isEmpty())
    }

    @Test
    fun `notification counter increments per app without storing any message content`() = runBlocking {
        val dao = InMemoryTelemetryDao()
        val dateIso = "2026-12-08"

        dao.incrementNotificationCount(dateIso, "com.whatsapp", "WhatsApp", 1_765_200_010_000L, "Asia/Kolkata")
        dao.incrementNotificationCount(dateIso, "com.whatsapp", "WhatsApp", 1_765_200_050_000L, "Asia/Kolkata")
        dao.incrementNotificationCount(dateIso, "org.telegram.messenger", "Telegram", 1_765_200_090_000L, "Asia/Kolkata")

        val rows = dao.getNotificationsForDateOnce(dateIso)
        assertEquals(2, rows.size)
        assertEquals("com.whatsapp", rows[0].packageName)
        assertEquals(2, rows[0].count)
        assertEquals("org.telegram.messenger", rows[1].packageName)
        assertEquals(1, rows[1].count)

        // Structural privacy verification: NotificationCountEntity declares zero message/title/body/content fields
        val fieldNames = NotificationCountEntity::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(fieldNames.any { "text" in it || "title" in it || "message" in it || "body" in it || "content" in it })
    }

    @Test
    fun `timezone conversion buckets identical UTC epoch accurately across timezones with 3am reset`() {
        // 2026-12-08 20:30:00 UTC -> 2026-12-09 02:00 IST (pre-03:00 AM reset -> still 2026-12-08), 2026-12-08 12:30 PST
        val preResetUtcMs = 1_796_761_800_000L
        assertEquals("2026-12-08", UsageStatsEngine.dateIsoForTimestamp(preResetUtcMs, TimeZone.getTimeZone("Asia/Kolkata")))
        assertEquals("2026-12-08", UsageStatsEngine.dateIsoForTimestamp(preResetUtcMs, TimeZone.getTimeZone("America/Los_Angeles")))

        // 2026-12-08 21:45:00 UTC -> 2026-12-09 03:15 IST (post-03:00 AM reset -> 2026-12-09), 2026-12-08 13:45 PST
        val postResetUtcMs = 1_796_766_300_000L
        val istDate = UsageStatsEngine.dateIsoForTimestamp(postResetUtcMs, TimeZone.getTimeZone("Asia/Kolkata"))
        val pstDate = UsageStatsEngine.dateIsoForTimestamp(postResetUtcMs, TimeZone.getTimeZone("America/Los_Angeles"))

        assertEquals("2026-12-09", istDate)
        assertEquals("2026-12-08", pstDate)
    }

    @Test
    fun `daily discipline score refuses to fabricate score when Usage Access is missing`() {
        val result = DailyDisciplineScoreCalculator.calculate(
            hasUsageAccess = false,
            hasNotificationAccess = false,
            todayScreenTimeMs = 0L,
            dailyScreenLimitMinutes = 120L,
            todayFocusMinutes = 180L,
            dailyFocusTargetMinutes = 240L,
            todayUnlockCount = 0,
            todayPickupCount = 0,
            todayNotificationCount = 0,
            todayOverridesCount = 0
        )

        assertFalse(result.isAvailable)
        assertNull(result.score)
        assertEquals(DisciplineScoreProvenance.UNAVAILABLE_USAGE_ACCESS, result.provenance)
    }

    @Test
    fun `daily discipline score computes balanced weights accurately for full and partial telemetry`() {
        val elite = DailyDisciplineScoreCalculator.calculate(
            hasUsageAccess = true,
            hasNotificationAccess = true,
            todayScreenTimeMs = 90 * 60_000L, // under 120m limit -> 35/35
            dailyScreenLimitMinutes = 120L,
            todayFocusMinutes = 240L,         // 100% of 240m goal -> 30/30
            dailyFocusTargetMinutes = 240L,
            todayUnlockCount = 15,            // <= 25 -> 12/12
            todayPickupCount = 18,
            todayNotificationCount = 25,      // <= 40 -> 8/8
            todayOverridesCount = 0           // 0 overrides -> 15/15
        )
        assertTrue(elite.isAvailable)
        assertEquals(100, elite.score)
        assertEquals(DisciplineScoreProvenance.FULL_REAL_TELEMETRY, elite.provenance)

        val partialNoNotif = DailyDisciplineScoreCalculator.calculate(
            hasUsageAccess = true,
            hasNotificationAccess = false,
            todayScreenTimeMs = 180 * 60_000L, // 1.5x limit -> 18/35
            dailyScreenLimitMinutes = 120L,
            todayFocusMinutes = 120L,          // 50% of 240m -> 15/30
            dailyFocusTargetMinutes = 240L,
            todayUnlockCount = 25,             // <= 25 -> 20/20
            todayPickupCount = 25,
            todayNotificationCount = 0,
            todayOverridesCount = 2            // -10 -> 5/15
        )
        assertTrue(partialNoNotif.isAvailable)
        assertEquals(DisciplineScoreProvenance.PARTIAL_NO_NOTIFICATION_ACCESS, partialNoNotif.provenance)
        assertEquals(18 + 15 + 20 + 5, partialNoNotif.score)
    }
}
