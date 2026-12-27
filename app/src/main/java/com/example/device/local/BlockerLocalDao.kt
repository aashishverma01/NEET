package com.example.device.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockerLocalDao {

    @Query("SELECT * FROM local_app_block_rules ORDER BY appLabel ASC")
    fun observeAllRules(): Flow<List<LocalAppBlockRuleEntity>>

    @Query("SELECT * FROM local_app_block_rules")
    suspend fun getAllRules(): List<LocalAppBlockRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: LocalAppBlockRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<LocalAppBlockRuleEntity>)

    @Query("DELETE FROM local_app_block_rules WHERE packageName = :packageName")
    suspend fun deleteRule(packageName: String)

    @Query("SELECT * FROM local_blocking_sessions ORDER BY startedAtMs DESC LIMIT 200")
    fun observeBlockingSessions(): Flow<List<LocalBlockingSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockingSession(session: LocalBlockingSessionEntity)

    @Query("SELECT * FROM local_block_audit_events ORDER BY timestampMs DESC LIMIT 300")
    fun observeAuditEvents(): Flow<List<LocalBlockAuditEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditEvent(event: LocalBlockAuditEntity)
}
