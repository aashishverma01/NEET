package com.example.device.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.FocusSession
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusLocalDao {

    @Query(
        """
        SELECT * FROM local_focus_sessions
        WHERE userId = :userId OR userId = ''
        ORDER BY startedAtMillis DESC, updatedAtMillis DESC
        """
    )
    fun observeSessionsForUser(userId: String): Flow<List<LocalFocusSessionEntity>>

    @Query(
        """
        SELECT * FROM local_focus_sessions
        WHERE userId = :userId OR userId = ''
        ORDER BY startedAtMillis DESC, updatedAtMillis DESC
        """
    )
    suspend fun getSessionsForUser(userId: String): List<LocalFocusSessionEntity>

    @Query("SELECT * FROM local_focus_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): LocalFocusSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: LocalFocusSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(sessions: List<LocalFocusSessionEntity>)

    @Query("SELECT * FROM active_focus_timer_state WHERE id = 1 LIMIT 1")
    suspend fun getActiveTimer(): ActiveFocusTimerEntity?

    @Query("SELECT * FROM active_focus_timer_state WHERE id = 1 LIMIT 1")
    fun observeActiveTimer(): Flow<ActiveFocusTimerEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveTimer(timer: ActiveFocusTimerEntity)

    @Query("DELETE FROM active_focus_timer_state")
    suspend fun clearActiveTimer()

    /**
     * Atomically and idempotently finalizes a focus session in SQLite.
     * Returns true if this call wrote the terminal state, or false if the session was already
     * finalized earlier (guaranteeing a session is never counted or overwritten twice).
     */
    @Transaction
    suspend fun finalizeSessionIdempotently(
        session: LocalFocusSessionEntity,
        clearActiveTimerIfMatches: Boolean = true
    ): Boolean {
        val existing = getSessionById(session.id)
        val alreadyTerminal = existing != null && existing.status in TERMINAL_STATUSES
        if (clearActiveTimerIfMatches) {
            val active = getActiveTimer()
            if (active == null || active.sessionId == session.id) {
                clearActiveTimer()
            }
        }
        if (alreadyTerminal) {
            return false
        }
        upsertSession(session)
        return true
    }

    companion object {
        private val TERMINAL_STATUSES = setOf(
            FocusSession.STATUS_COMPLETED,
            FocusSession.STATUS_COMPLETED_EARLY,
            FocusSession.STATUS_INTERRUPTED,
            FocusSession.STATUS_ABANDONED
        )
    }
}
