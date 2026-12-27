package com.example.device.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.AppBlockRule

@Entity(tableName = "local_app_block_rules")
data class LocalAppBlockRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val blocked: Boolean = false,
    val strictMode: Boolean = false,
    val studySessionBlock: Boolean = true,
    val dailyLimitMinutes: Long = 0L,
    val cooldownSeconds: Long = 30L,
    val tempBlockUntilMillis: Long = 0L,
    val scheduleEnabled: Boolean = false,
    val scheduleStartMinute: Long = 360L,
    val scheduleEndMinute: Long = 1320L,
    val scheduleDaysCsv: String = "1,2,3,4,5,6,7",
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun toDomainRule(userId: String = ""): AppBlockRule = AppBlockRule(
        id = packageName,
        userId = userId,
        packageName = packageName,
        appLabel = appLabel,
        blocked = blocked,
        strictMode = strictMode,
        studySessionBlock = studySessionBlock,
        dailyLimitMinutes = dailyLimitMinutes,
        cooldownSeconds = cooldownSeconds,
        tempBlockUntilMillis = tempBlockUntilMillis,
        scheduleEnabled = scheduleEnabled,
        scheduleStartMinute = scheduleStartMinute,
        scheduleEndMinute = scheduleEndMinute,
        scheduleDaysCsv = scheduleDaysCsv
    )

    companion object {
        fun fromDomainRule(rule: AppBlockRule): LocalAppBlockRuleEntity = LocalAppBlockRuleEntity(
            packageName = rule.packageName,
            appLabel = rule.appLabel,
            blocked = rule.blocked,
            strictMode = rule.strictMode,
            studySessionBlock = rule.studySessionBlock,
            dailyLimitMinutes = rule.dailyLimitMinutes,
            cooldownSeconds = rule.cooldownSeconds,
            tempBlockUntilMillis = rule.tempBlockUntilMillis,
            scheduleEnabled = rule.scheduleEnabled,
            scheduleStartMinute = rule.scheduleStartMinute,
            scheduleEndMinute = rule.scheduleEndMinute,
            scheduleDaysCsv = rule.scheduleDaysCsv,
            updatedAtMs = System.currentTimeMillis()
        )
    }
}

@Entity(
    tableName = "local_blocking_sessions",
    indices = [Index(value = ["dateIso"]), Index(value = ["startedAtMs"])]
)
data class LocalBlockingSessionEntity(
    @PrimaryKey val id: String,
    val sessionType: String, // DEEP_LOCK, STUDY_BLOCK, TEMP_BLOCK
    val label: String,
    val dateIso: String,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationMinutes: Long,
    val targetAppsCount: Int,
    val strictMode: Boolean,
    val interruptionsBlocked: Int,
    val completedCleanly: Boolean
)

@Entity(
    tableName = "local_block_audit_events",
    indices = [Index(value = ["timestampMs"]), Index(value = ["eventType"]), Index(value = ["packageName"])]
)
data class LocalBlockAuditEntity(
    @PrimaryKey val id: String,
    val eventType: String, // BLOCK_TRIGGERED, OVERRIDE_ATTEMPT, OVERRIDE_USED, DEEP_LOCK_STARTED, DEEP_LOCK_COMPLETED
    val packageName: String,
    val appLabel: String,
    val reason: String,
    val durationMinutes: Long,
    val dateIso: String,
    val timestampMs: Long
)
