package com.example.device.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DailyAppUsageEntity::class,
        AppSessionEntity::class,
        PhoneActivityEventEntity::class,
        NotificationCountEntity::class,
        DeviceSyncStateEntity::class,
        LocalAppBlockRuleEntity::class,
        LocalBlockingSessionEntity::class,
        LocalBlockAuditEntity::class,
        LocalFocusSessionEntity::class,
        ActiveFocusTimerEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class RegenerationLocalDatabase : RoomDatabase() {
    abstract fun telemetryDao(): TelemetryDao
    abstract fun blockerDao(): BlockerLocalDao
    abstract fun focusDao(): FocusLocalDao

    companion object {
        private const val DB_NAME = "regeneration_device_telemetry.db"

        /**
         * Non-destructive migration from v1 (device telemetry) to v2 (adds local app blocker
         * rules, blocking sessions, and enforcement audit tables without touching telemetry rows).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_app_block_rules` (
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `blocked` INTEGER NOT NULL,
                        `strictMode` INTEGER NOT NULL,
                        `studySessionBlock` INTEGER NOT NULL,
                        `dailyLimitMinutes` INTEGER NOT NULL,
                        `cooldownSeconds` INTEGER NOT NULL,
                        `tempBlockUntilMillis` INTEGER NOT NULL,
                        `scheduleEnabled` INTEGER NOT NULL,
                        `scheduleStartMinute` INTEGER NOT NULL,
                        `scheduleEndMinute` INTEGER NOT NULL,
                        `scheduleDaysCsv` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_blocking_sessions` (
                        `id` TEXT NOT NULL,
                        `sessionType` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `startedAtMs` INTEGER NOT NULL,
                        `endedAtMs` INTEGER NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `targetAppsCount` INTEGER NOT NULL,
                        `strictMode` INTEGER NOT NULL,
                        `interruptionsBlocked` INTEGER NOT NULL,
                        `completedCleanly` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_blocking_sessions_dateIso` ON `local_blocking_sessions` (`dateIso`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_blocking_sessions_startedAtMs` ON `local_blocking_sessions` (`startedAtMs`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_block_audit_events` (
                        `id` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `packageName` TEXT NOT NULL,
                        `appLabel` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_block_audit_events_timestampMs` ON `local_block_audit_events` (`timestampMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_block_audit_events_eventType` ON `local_block_audit_events` (`eventType`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_block_audit_events_packageName` ON `local_block_audit_events` (`packageName`)"
                )
            }
        }

        /**
         * Non-destructive migration from v2 to v3 (adds local_focus_sessions and
         * active_focus_timer_state without altering existing telemetry or blocker rows).
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_focus_sessions` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `taskTitle` TEXT NOT NULL,
                        `presetType` TEXT NOT NULL,
                        `subjectTag` TEXT NOT NULL,
                        `chapterId` TEXT NOT NULL,
                        `chapterName` TEXT NOT NULL,
                        `plannedMinutes` INTEGER NOT NULL,
                        `actualMinutes` INTEGER NOT NULL,
                        `breakMinutes` INTEGER NOT NULL,
                        `interruptionsCount` INTEGER NOT NULL,
                        `startedAtMillis` INTEGER NOT NULL,
                        `endedAtMillis` INTEGER NOT NULL,
                        `activeDurationSeconds` INTEGER NOT NULL,
                        `pauseDurationSeconds` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_focus_sessions_dateIso` ON `local_focus_sessions` (`dateIso`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_focus_sessions_subjectTag` ON `local_focus_sessions` (`subjectTag`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_focus_sessions_startedAtMillis` ON `local_focus_sessions` (`startedAtMillis`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_focus_sessions_status` ON `local_focus_sessions` (`status`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `active_focus_timer_state` (
                        `id` INTEGER NOT NULL,
                        `sessionId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `subjectTag` TEXT NOT NULL,
                        `chapterId` TEXT NOT NULL,
                        `chapterName` TEXT NOT NULL,
                        `taskTitle` TEXT NOT NULL,
                        `presetType` TEXT NOT NULL,
                        `plannedMinutes` INTEGER NOT NULL,
                        `breakMinutes` INTEGER NOT NULL,
                        `blockAppsDuringSession` INTEGER NOT NULL,
                        `sessionStartTimestampMs` INTEGER NOT NULL,
                        `activeSegmentStartMs` INTEGER NOT NULL,
                        `accumulatedActiveMs` INTEGER NOT NULL,
                        `pauseSegmentStartMs` INTEGER NOT NULL,
                        `accumulatedPauseMs` INTEGER NOT NULL,
                        `paused` INTEGER NOT NULL,
                        `onBreak` INTEGER NOT NULL,
                        `breakEndsAtMs` INTEGER NOT NULL,
                        `interruptionsCount` INTEGER NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Non-destructive migration from v3 to v4 (adds monotonic SystemClock.elapsedRealtime()
         * anchors, bootCount reboot detection, pause/resume intervals, completedEarly, and
         * needsRecovery columns while preserving 100% of existing historical records).
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `local_focus_sessions` ADD COLUMN `completedEarly` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `local_focus_sessions` ADD COLUMN `pauseResumeIntervalsJson` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `local_focus_sessions` ADD COLUMN `needsRecovery` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `active_focus_timer_state` ADD COLUMN `sessionStartElapsedMs` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `active_focus_timer_state` ADD COLUMN `activeSegmentStartElapsedMs` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `active_focus_timer_state` ADD COLUMN `pauseSegmentStartElapsedMs` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `active_focus_timer_state` ADD COLUMN `breakEndsAtElapsedMs` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `active_focus_timer_state` ADD COLUMN `lastMonotonicCheckElapsedMs` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `active_focus_timer_state` ADD COLUMN `bootCount` INTEGER NOT NULL DEFAULT -1"
                )
                db.execSQL(
                    "ALTER TABLE `active_focus_timer_state` ADD COLUMN `pauseResumeIntervalsJson` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `active_focus_timer_state` ADD COLUMN `needsRecovery` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        @Volatile
        private var INSTANCE: RegenerationLocalDatabase? = null

        fun getInstance(context: Context): RegenerationLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RegenerationLocalDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun createInMemory(context: Context): RegenerationLocalDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                RegenerationLocalDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }
}
