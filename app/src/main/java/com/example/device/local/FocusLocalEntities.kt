package com.example.device.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.FocusSession
import com.google.firebase.Timestamp

/**
 * Local durable mirror of subject-wise focus sessions.
 * Keyed by the same deterministic sessionId written to Firestore so local Room and cloud
 * Firestore merge with zero duplication and full offline/restart resilience.
 */
@Entity(
    tableName = "local_focus_sessions",
    indices = [
        Index(value = ["dateIso"]),
        Index(value = ["subjectTag"]),
        Index(value = ["startedAtMillis"]),
        Index(value = ["status"])
    ]
)
data class LocalFocusSessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val taskTitle: String,
    val presetType: String,
    val subjectTag: String,
    val chapterId: String,
    val chapterName: String,
    val plannedMinutes: Long,
    val actualMinutes: Long,
    val breakMinutes: Long,
    val interruptionsCount: Long,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val activeDurationSeconds: Long,
    val pauseDurationSeconds: Long,
    val status: String,
    val dateIso: String,
    val updatedAtMillis: Long,
    val completedEarly: Boolean = false,
    val pauseResumeIntervalsJson: String = "",
    val needsRecovery: Boolean = false
) {
    fun toDomainSession(): FocusSession {
        val createdTs = if (startedAtMillis > 0L) {
            Timestamp(startedAtMillis / 1000L, ((startedAtMillis % 1000L) * 1_000_000L).toInt())
        } else null
        val updatedTs = if (updatedAtMillis > 0L) {
            Timestamp(updatedAtMillis / 1000L, ((updatedAtMillis % 1000L) * 1_000_000L).toInt())
        } else createdTs

        return FocusSession(
            id = id,
            userId = userId,
            taskTitle = taskTitle,
            presetType = presetType,
            subjectTag = subjectTag,
            chapterId = chapterId,
            chapterName = chapterName,
            plannedMinutes = plannedMinutes,
            actualMinutes = actualMinutes,
            breakMinutes = breakMinutes,
            interruptionsCount = interruptionsCount,
            startedAtMillis = startedAtMillis,
            endedAtMillis = endedAtMillis,
            activeDurationSeconds = activeDurationSeconds,
            pauseDurationSeconds = pauseDurationSeconds,
            completedEarly = completedEarly,
            pauseResumeIntervalsJson = pauseResumeIntervalsJson,
            needsRecovery = needsRecovery,
            status = status,
            dateIso = dateIso,
            createdAt = createdTs,
            updatedAt = updatedTs
        )
    }

    companion object {
        fun fromDomainSession(
            session: FocusSession,
            nowMillis: Long = System.currentTimeMillis()
        ): LocalFocusSessionEntity {
            val startMs = if (session.startedAtMillis > 0L) {
                session.startedAtMillis
            } else {
                (session.createdAt?.seconds ?: 0L) * 1000L
            }
            val activeSec = session.effectiveActiveSeconds()
            return LocalFocusSessionEntity(
                id = session.id,
                userId = session.userId,
                taskTitle = session.taskTitle,
                presetType = session.presetType,
                subjectTag = session.subjectTag,
                chapterId = session.chapterId,
                chapterName = session.chapterName,
                plannedMinutes = session.plannedMinutes,
                actualMinutes = if (activeSec > 0L) activeSec / 60L else session.actualMinutes,
                breakMinutes = session.breakMinutes,
                interruptionsCount = session.interruptionsCount,
                startedAtMillis = startMs,
                endedAtMillis = session.endedAtMillis,
                activeDurationSeconds = activeSec,
                pauseDurationSeconds = session.pauseDurationSeconds.coerceAtLeast(0L),
                status = session.status,
                dateIso = session.dateIso,
                updatedAtMillis = nowMillis,
                completedEarly = session.completedEarly || session.status == FocusSession.STATUS_COMPLETED_EARLY,
                pauseResumeIntervalsJson = session.pauseResumeIntervalsJson,
                needsRecovery = session.needsRecovery
            )
        }
    }
}

/**
 * Singleton row storing the active/paused focus timer state using monotonic SystemClock.elapsedRealtime()
 * anchors alongside wall-clock timestamps and pause/resume intervals so the timer remains exact across
 * screen off, phone lock, app switching, process termination, and device reboots.
 */
@Entity(tableName = "active_focus_timer_state")
data class ActiveFocusTimerEntity(
    @PrimaryKey val id: Int = 1,
    val sessionId: String,
    val userId: String,
    val subjectTag: String,
    val chapterId: String,
    val chapterName: String,
    val taskTitle: String,
    val presetType: String,
    val plannedMinutes: Int,
    val breakMinutes: Int,
    val blockAppsDuringSession: Boolean,
    val sessionStartTimestampMs: Long,
    val activeSegmentStartMs: Long,
    val accumulatedActiveMs: Long,
    val pauseSegmentStartMs: Long,
    val accumulatedPauseMs: Long,
    val paused: Boolean,
    val onBreak: Boolean,
    val breakEndsAtMs: Long,
    val interruptionsCount: Int,
    val dateIso: String,
    val updatedAtMs: Long,
    val sessionStartElapsedMs: Long = 0L,
    val activeSegmentStartElapsedMs: Long = 0L,
    val pauseSegmentStartElapsedMs: Long = 0L,
    val breakEndsAtElapsedMs: Long = 0L,
    val lastMonotonicCheckElapsedMs: Long = 0L,
    val bootCount: Int = -1,
    val pauseResumeIntervalsJson: String = "",
    val needsRecovery: Boolean = false
)
