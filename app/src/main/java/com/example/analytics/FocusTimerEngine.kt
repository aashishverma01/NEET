package com.example.analytics

import com.example.data.FocusPreset
import com.example.data.FocusSession
import com.example.data.StudySubject
import com.example.device.local.ActiveFocusTimerEntity
import com.google.firebase.Timestamp

/**
 * Records an explicit pause/resume interval for auditability and exact exclusion from active focus time.
 */
data class PauseInterval(
    val pausedAtWallMs: Long,
    val resumedAtWallMs: Long? = null,
    val pausedAtElapsedMs: Long = 0L,
    val resumedAtElapsedMs: Long? = null
)

object PauseIntervalCodec {
    private val entryRegex = Regex("""\{"p":(-?\d+),"r":(-?\d+|null),"pe":(-?\d+),"re":(-?\d+|null)\}""")

    fun encode(intervals: List<PauseInterval>): String {
        if (intervals.isEmpty()) return "[]"
        val sb = StringBuilder("[")
        intervals.takeLast(24).forEachIndexed { idx, item ->
            if (idx > 0) sb.append(',')
            sb.append("{\"p\":").append(item.pausedAtWallMs)
            sb.append(",\"r\":").append(item.resumedAtWallMs?.toString() ?: "null")
            sb.append(",\"pe\":").append(item.pausedAtElapsedMs)
            sb.append(",\"re\":").append(item.resumedAtElapsedMs?.toString() ?: "null")
            sb.append('}')
        }
        sb.append(']')
        return sb.toString().take(2000)
    }

    fun decode(raw: String?): List<PauseInterval> {
        if (raw.isNullOrBlank() || raw == "[]") return emptyList()
        return entryRegex.findAll(raw).mapNotNull { m ->
            val p = m.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val r = m.groupValues[2].takeIf { it != "null" }?.toLongOrNull()
            val pe = m.groupValues[3].toLongOrNull() ?: 0L
            val re = m.groupValues[4].takeIf { it != "null" }?.toLongOrNull()
            PauseInterval(
                pausedAtWallMs = p,
                resumedAtWallMs = r,
                pausedAtElapsedMs = pe,
                resumedAtElapsedMs = re
            )
        }.toList()
    }
}

/**
 * Immutable clock-based state for an active or paused focus session.
 *
 * Primary time source during a boot: SystemClock.elapsedRealtime() monotonic anchors
 * (sessionStartElapsedMs / activeSegmentStartElapsedMs / pauseSegmentStartElapsedMs).
 * Wall-clock timestamps are stored alongside for display, history ordering, and audit trails.
 * Reboot detection compares bootCount and monotonic clock continuity so a device reboot
 * never invents duration or silently marks a session completed.
 */
data class ActiveTimerSession(
    val sessionId: String,
    val userId: String,
    val subject: StudySubject,
    val chapterId: String = "",
    val chapterName: String = "",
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
    val sessionStartElapsedMs: Long = 0L,
    val activeSegmentStartElapsedMs: Long = 0L,
    val pauseSegmentStartElapsedMs: Long = 0L,
    val breakEndsAtElapsedMs: Long = 0L,
    val lastMonotonicCheckElapsedMs: Long = 0L,
    val bootCount: Int = -1,
    val pauseIntervals: List<PauseInterval> = emptyList(),
    val needsRecovery: Boolean = false
) {
    fun toEntity(
        nowWallMs: Long = System.currentTimeMillis(),
        nowElapsedMs: Long = lastMonotonicCheckElapsedMs
    ): ActiveFocusTimerEntity =
        ActiveFocusTimerEntity(
            id = 1,
            sessionId = sessionId,
            userId = userId,
            subjectTag = subject.key,
            chapterId = chapterId,
            chapterName = chapterName,
            taskTitle = taskTitle,
            presetType = presetType,
            plannedMinutes = plannedMinutes,
            breakMinutes = breakMinutes,
            blockAppsDuringSession = blockAppsDuringSession,
            sessionStartTimestampMs = sessionStartTimestampMs,
            activeSegmentStartMs = activeSegmentStartMs,
            accumulatedActiveMs = accumulatedActiveMs,
            pauseSegmentStartMs = pauseSegmentStartMs,
            accumulatedPauseMs = accumulatedPauseMs,
            paused = paused,
            onBreak = onBreak,
            breakEndsAtMs = breakEndsAtMs,
            interruptionsCount = interruptionsCount,
            dateIso = dateIso,
            updatedAtMs = nowWallMs,
            sessionStartElapsedMs = sessionStartElapsedMs,
            activeSegmentStartElapsedMs = activeSegmentStartElapsedMs,
            pauseSegmentStartElapsedMs = pauseSegmentStartElapsedMs,
            breakEndsAtElapsedMs = breakEndsAtElapsedMs,
            lastMonotonicCheckElapsedMs = maxOf(lastMonotonicCheckElapsedMs, nowElapsedMs),
            bootCount = bootCount,
            pauseResumeIntervalsJson = PauseIntervalCodec.encode(pauseIntervals),
            needsRecovery = needsRecovery
        )

    companion object {
        fun fromEntityOrNull(entity: ActiveFocusTimerEntity): ActiveTimerSession? {
            val subject = StudySubject.fromKeyOrNull(entity.subjectTag) ?: return null
            if (entity.sessionId.isBlank()) return null
            return ActiveTimerSession(
                sessionId = entity.sessionId,
                userId = entity.userId,
                subject = subject,
                chapterId = entity.chapterId,
                chapterName = entity.chapterName,
                taskTitle = entity.taskTitle,
                presetType = entity.presetType,
                plannedMinutes = entity.plannedMinutes.coerceIn(1, 360),
                breakMinutes = entity.breakMinutes.coerceIn(0, 60),
                blockAppsDuringSession = entity.blockAppsDuringSession,
                sessionStartTimestampMs = entity.sessionStartTimestampMs,
                activeSegmentStartMs = entity.activeSegmentStartMs,
                accumulatedActiveMs = entity.accumulatedActiveMs.coerceAtLeast(0L),
                pauseSegmentStartMs = entity.pauseSegmentStartMs,
                accumulatedPauseMs = entity.accumulatedPauseMs.coerceAtLeast(0L),
                paused = entity.paused,
                onBreak = entity.onBreak,
                breakEndsAtMs = entity.breakEndsAtMs,
                interruptionsCount = entity.interruptionsCount.coerceAtLeast(0),
                dateIso = entity.dateIso,
                sessionStartElapsedMs = entity.sessionStartElapsedMs.coerceAtLeast(0L),
                activeSegmentStartElapsedMs = entity.activeSegmentStartElapsedMs.coerceAtLeast(0L),
                pauseSegmentStartElapsedMs = entity.pauseSegmentStartElapsedMs.coerceAtLeast(0L),
                breakEndsAtElapsedMs = entity.breakEndsAtElapsedMs.coerceAtLeast(0L),
                lastMonotonicCheckElapsedMs = entity.lastMonotonicCheckElapsedMs.coerceAtLeast(0L),
                bootCount = entity.bootCount,
                pauseIntervals = PauseIntervalCodec.decode(entity.pauseResumeIntervalsJson),
                needsRecovery = entity.needsRecovery
            )
        }
    }
}

data class TimerSnapshot(
    val activeElapsedMs: Long,
    val activeElapsedSeconds: Int,
    val pauseElapsedMs: Long,
    val pauseElapsedSeconds: Int,
    val remainingMs: Long,
    val remainingSeconds: Int,
    val targetReached: Boolean,
    val breakFinished: Boolean,
    val rebootDetected: Boolean = false
)

data class CompletedTimerResult(
    val sessionId: String,
    val userId: String,
    val subject: StudySubject,
    val chapterId: String,
    val chapterName: String,
    val taskTitle: String,
    val presetType: String,
    val plannedMinutes: Int,
    val breakMinutes: Int,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val activeDurationSeconds: Long,
    val pauseDurationSeconds: Long,
    val actualMinutes: Long,
    val interruptionsCount: Int,
    val completed: Boolean,
    val completedEarly: Boolean,
    val status: String,
    val pauseResumeIntervalsJson: String,
    val needsRecovery: Boolean,
    val dateIso: String
) {
    fun toDomainSession(): FocusSession = FocusSession(
        id = sessionId,
        userId = userId,
        taskTitle = taskTitle,
        presetType = presetType,
        subjectTag = subject.key,
        chapterId = chapterId,
        chapterName = chapterName,
        plannedMinutes = plannedMinutes.toLong(),
        actualMinutes = actualMinutes,
        breakMinutes = breakMinutes.toLong(),
        interruptionsCount = interruptionsCount.toLong(),
        startedAtMillis = startedAtMillis,
        endedAtMillis = endedAtMillis,
        activeDurationSeconds = activeDurationSeconds,
        pauseDurationSeconds = pauseDurationSeconds,
        completedEarly = completedEarly,
        pauseResumeIntervalsJson = pauseResumeIntervalsJson,
        needsRecovery = needsRecovery,
        status = status,
        dateIso = dateIso,
        createdAt = Timestamp(startedAtMillis / 1000L, ((startedAtMillis % 1000L) * 1_000_000L).toInt()),
        updatedAt = Timestamp(endedAtMillis / 1000L, ((endedAtMillis % 1000L) * 1_000_000L).toInt())
    )
}

/**
 * Pure Kotlin monotonic-clock state machine for REGENERATION Focus Mode.
 *
 * Guarantees:
 * 1. Primary clock is SystemClock.elapsedRealtime() so wall-clock edits, NTP jumps, screen-off,
 *    phone lock, app switching, and Doze never corrupt elapsed time.
 * 2. Paused durations are explicitly recorded and NEVER accumulate into active study duration.
 * 3. Screen-off and background time continue counting as active focus unless explicitly paused.
 * 4. Partial / early finishes save exact active duration with status COMPLETED_EARLY and
 *    completedEarly = true while preserving plannedMinutes separately.
 * 5. Device reboots are detected explicitly; rebooted sessions are flagged INTERRUPTED /
 *    needsRecovery = true with confirmed pre-reboot duration (never silently completed or fabricated).
 */
object FocusTimerEngine {

    fun start(
        sessionId: String,
        userId: String,
        subject: StudySubject,
        chapterId: String,
        chapterName: String,
        taskTitle: String,
        preset: FocusPreset,
        plannedMinutes: Int,
        breakMinutes: Int,
        blockAppsDuringSession: Boolean,
        dateIso: String,
        nowWallMs: Long,
        nowElapsedMs: Long = nowWallMs,
        bootCount: Int = -1
    ): ActiveTimerSession {
        require(sessionId.isNotBlank()) { "Session ID must not be blank" }
        val safePlanned = plannedMinutes.coerceIn(1, 360)
        val safeBreak = breakMinutes.coerceIn(0, 60)
        val safeTitle = taskTitle.trim().ifBlank {
            if (chapterName.isNotBlank()) "${subject.displayName}: $chapterName"
            else "${subject.displayName} Focus Session"
        }.take(120)
        val safeElapsed = nowElapsedMs.coerceAtLeast(1L)
        return ActiveTimerSession(
            sessionId = sessionId,
            userId = userId,
            subject = subject,
            chapterId = chapterId.trim().take(64),
            chapterName = chapterName.trim().take(140),
            taskTitle = safeTitle,
            presetType = preset.id,
            plannedMinutes = safePlanned,
            breakMinutes = safeBreak,
            blockAppsDuringSession = blockAppsDuringSession,
            sessionStartTimestampMs = nowWallMs,
            activeSegmentStartMs = nowWallMs,
            accumulatedActiveMs = 0L,
            pauseSegmentStartMs = 0L,
            accumulatedPauseMs = 0L,
            paused = false,
            onBreak = false,
            breakEndsAtMs = 0L,
            interruptionsCount = 0,
            dateIso = dateIso,
            sessionStartElapsedMs = safeElapsed,
            activeSegmentStartElapsedMs = safeElapsed,
            pauseSegmentStartElapsedMs = 0L,
            breakEndsAtElapsedMs = 0L,
            lastMonotonicCheckElapsedMs = safeElapsed,
            bootCount = bootCount,
            pauseIntervals = emptyList(),
            needsRecovery = false
        )
    }

    /**
     * Detects whether the device has rebooted since the active session's monotonic anchors were stored.
     */
    fun isRebootDetected(
        session: ActiveTimerSession,
        nowElapsedMs: Long,
        currentBootCount: Int = -1
    ): Boolean {
        if (session.bootCount >= 0 && currentBootCount >= 0 && currentBootCount != session.bootCount) {
            return true
        }
        if (session.lastMonotonicCheckElapsedMs > 0L && nowElapsedMs < session.lastMonotonicCheckElapsedMs) {
            return true
        }
        if (!session.paused && !session.onBreak &&
            session.activeSegmentStartElapsedMs > 0L &&
            nowElapsedMs < session.activeSegmentStartElapsedMs
        ) {
            return true
        }
        if (session.paused &&
            session.pauseSegmentStartElapsedMs > 0L &&
            nowElapsedMs < session.pauseSegmentStartElapsedMs
        ) {
            return true
        }
        return false
    }

    fun snapshot(
        session: ActiveTimerSession,
        nowWallMs: Long,
        nowElapsedMs: Long = nowWallMs,
        currentBootCount: Int = -1
    ): TimerSnapshot {
        val plannedMs = session.plannedMinutes.toLong() * 60_000L

        if (isRebootDetected(session, nowElapsedMs, currentBootCount)) {
            val confirmedActiveMs = session.accumulatedActiveMs.coerceAtLeast(0L)
            val confirmedPauseMs = session.accumulatedPauseMs.coerceAtLeast(0L)
            val remainingMs = (plannedMs - confirmedActiveMs).coerceAtLeast(0L)
            return TimerSnapshot(
                activeElapsedMs = confirmedActiveMs,
                activeElapsedSeconds = (confirmedActiveMs / 1000L).toInt(),
                pauseElapsedMs = confirmedPauseMs,
                pauseElapsedSeconds = (confirmedPauseMs / 1000L).toInt(),
                remainingMs = remainingMs,
                remainingSeconds = (remainingMs / 1000L).toInt(),
                targetReached = false,
                breakFinished = session.onBreak,
                rebootDetected = true
            )
        }

        if (session.onBreak) {
            val activeMs = session.accumulatedActiveMs.coerceAtLeast(0L)
            val pauseMs = session.accumulatedPauseMs.coerceAtLeast(0L)
            val remainingBreakMs = if (session.breakEndsAtElapsedMs > 0L) {
                (session.breakEndsAtElapsedMs - nowElapsedMs).coerceAtLeast(0L)
            } else {
                (session.breakEndsAtMs - nowWallMs).coerceAtLeast(0L)
            }
            val breakDone = if (session.breakEndsAtElapsedMs > 0L) {
                nowElapsedMs >= session.breakEndsAtElapsedMs
            } else {
                nowWallMs >= session.breakEndsAtMs
            }
            return TimerSnapshot(
                activeElapsedMs = activeMs,
                activeElapsedSeconds = (activeMs / 1000L).toInt(),
                pauseElapsedMs = pauseMs,
                pauseElapsedSeconds = (pauseMs / 1000L).toInt(),
                remainingMs = remainingBreakMs,
                remainingSeconds = ((remainingBreakMs + 999L) / 1000L).toInt().coerceAtLeast(0),
                targetReached = true,
                breakFinished = breakDone,
                rebootDetected = false
            )
        }

        val activeDeltaMs = when {
            session.paused -> 0L
            session.activeSegmentStartElapsedMs > 0L ->
                (nowElapsedMs - session.activeSegmentStartElapsedMs).coerceAtLeast(0L)
            session.activeSegmentStartMs > 0L ->
                (nowWallMs - session.activeSegmentStartMs).coerceAtLeast(0L)
            else -> 0L
        }
        val activeMs = session.accumulatedActiveMs + activeDeltaMs

        val pauseDeltaMs = when {
            !session.paused -> 0L
            session.pauseSegmentStartElapsedMs > 0L ->
                (nowElapsedMs - session.pauseSegmentStartElapsedMs).coerceAtLeast(0L)
            session.pauseSegmentStartMs > 0L ->
                (nowWallMs - session.pauseSegmentStartMs).coerceAtLeast(0L)
            else -> 0L
        }
        val pauseMs = session.accumulatedPauseMs + pauseDeltaMs

        val remainingMs = (plannedMs - activeMs).coerceAtLeast(0L)
        return TimerSnapshot(
            activeElapsedMs = activeMs,
            activeElapsedSeconds = (activeMs / 1000L).toInt(),
            pauseElapsedMs = pauseMs,
            pauseElapsedSeconds = (pauseMs / 1000L).toInt(),
            remainingMs = remainingMs,
            remainingSeconds = (remainingMs / 1000L).toInt(),
            targetReached = activeMs >= plannedMs,
            breakFinished = false,
            rebootDetected = false
        )
    }

    fun pause(
        session: ActiveTimerSession,
        nowWallMs: Long,
        nowElapsedMs: Long = nowWallMs
    ): ActiveTimerSession {
        if (session.paused || session.onBreak) return session
        val deltaActive = when {
            session.activeSegmentStartElapsedMs > 0L ->
                (nowElapsedMs - session.activeSegmentStartElapsedMs).coerceAtLeast(0L)
            session.activeSegmentStartMs > 0L ->
                (nowWallMs - session.activeSegmentStartMs).coerceAtLeast(0L)
            else -> 0L
        }
        val updatedIntervals = session.pauseIntervals + PauseInterval(
            pausedAtWallMs = nowWallMs,
            resumedAtWallMs = null,
            pausedAtElapsedMs = nowElapsedMs,
            resumedAtElapsedMs = null
        )
        return session.copy(
            accumulatedActiveMs = session.accumulatedActiveMs + deltaActive,
            activeSegmentStartMs = 0L,
            activeSegmentStartElapsedMs = 0L,
            paused = true,
            pauseSegmentStartMs = nowWallMs,
            pauseSegmentStartElapsedMs = nowElapsedMs,
            lastMonotonicCheckElapsedMs = maxOf(session.lastMonotonicCheckElapsedMs, nowElapsedMs),
            pauseIntervals = updatedIntervals
        )
    }

    fun resume(
        session: ActiveTimerSession,
        nowWallMs: Long,
        nowElapsedMs: Long = nowWallMs
    ): ActiveTimerSession {
        if (!session.paused || session.onBreak) return session
        val deltaPause = when {
            session.pauseSegmentStartElapsedMs > 0L ->
                (nowElapsedMs - session.pauseSegmentStartElapsedMs).coerceAtLeast(0L)
            session.pauseSegmentStartMs > 0L ->
                (nowWallMs - session.pauseSegmentStartMs).coerceAtLeast(0L)
            else -> 0L
        }
        val updatedIntervals = session.pauseIntervals.toMutableList()
        val lastIdx = updatedIntervals.indexOfLast { it.resumedAtWallMs == null }
        if (lastIdx >= 0) {
            updatedIntervals[lastIdx] = updatedIntervals[lastIdx].copy(
                resumedAtWallMs = nowWallMs,
                resumedAtElapsedMs = nowElapsedMs
            )
        }
        return session.copy(
            accumulatedPauseMs = session.accumulatedPauseMs + deltaPause,
            pauseSegmentStartMs = 0L,
            pauseSegmentStartElapsedMs = 0L,
            paused = false,
            activeSegmentStartMs = nowWallMs,
            activeSegmentStartElapsedMs = nowElapsedMs,
            lastMonotonicCheckElapsedMs = maxOf(session.lastMonotonicCheckElapsedMs, nowElapsedMs),
            pauseIntervals = updatedIntervals
        )
    }

    fun recordInterruption(session: ActiveTimerSession): ActiveTimerSession =
        session.copy(interruptionsCount = session.interruptionsCount + 1)

    fun enterBreak(
        session: ActiveTimerSession,
        nowWallMs: Long,
        nowElapsedMs: Long = nowWallMs
    ): ActiveTimerSession {
        val breakMs = session.breakMinutes.toLong().coerceAtLeast(1L) * 60_000L
        val snap = snapshot(session, nowWallMs = nowWallMs, nowElapsedMs = nowElapsedMs)
        return session.copy(
            accumulatedActiveMs = snap.activeElapsedMs,
            accumulatedPauseMs = snap.pauseElapsedMs,
            activeSegmentStartMs = 0L,
            activeSegmentStartElapsedMs = 0L,
            pauseSegmentStartMs = 0L,
            pauseSegmentStartElapsedMs = 0L,
            paused = false,
            onBreak = true,
            breakEndsAtMs = nowWallMs + breakMs,
            breakEndsAtElapsedMs = nowElapsedMs + breakMs,
            lastMonotonicCheckElapsedMs = maxOf(session.lastMonotonicCheckElapsedMs, nowElapsedMs)
        )
    }

    /**
     * Finalizes the session at [nowElapsedMs]/[nowWallMs].
     *
     * - When [completed] is true and active duration < planned target: saves exact active duration
     *   with status = COMPLETED_EARLY and completedEarly = true while preserving plannedMinutes.
     * - When [completed] is true and active duration >= planned target: status = COMPLETED,
     *   completedEarly = false.
     * - When [capAtPlanned] is true (automatic completion after target reached while screen was off):
     *   caps active duration to plannedMinutes so overnight screen-off cannot inflate study totals.
     */
    fun finish(
        session: ActiveTimerSession,
        completed: Boolean,
        nowWallMs: Long,
        nowElapsedMs: Long = nowWallMs,
        capAtPlanned: Boolean = false,
        currentBootCount: Int = -1
    ): CompletedTimerResult {
        val snap = snapshot(
            session = session,
            nowWallMs = nowWallMs,
            nowElapsedMs = nowElapsedMs,
            currentBootCount = currentBootCount
        )
        if (snap.rebootDetected) {
            return markInterruptedForRecovery(session = session, nowWallMs = nowWallMs)
        }

        val plannedMs = session.plannedMinutes.toLong() * 60_000L
        val finalActiveMs = if (capAtPlanned && snap.activeElapsedMs > plannedMs) {
            plannedMs
        } else {
            snap.activeElapsedMs
        }
        val finalEndWallMs = if (capAtPlanned && snap.activeElapsedMs > plannedMs && !session.paused) {
            val overshootMs = (snap.activeElapsedMs - plannedMs).coerceAtLeast(0L)
            (nowWallMs - overshootMs).coerceAtLeast(session.sessionStartTimestampMs)
        } else {
            nowWallMs.coerceAtLeast(session.sessionStartTimestampMs)
        }

        // Close any open pause interval at finish time
        val closedIntervals = session.pauseIntervals.map { interval ->
            if (interval.resumedAtWallMs == null) {
                interval.copy(resumedAtWallMs = finalEndWallMs, resumedAtElapsedMs = nowElapsedMs)
            } else interval
        }

        val activeSeconds = (finalActiveMs / 1000L).coerceIn(0L, 86_400L)
        val pauseSeconds = (snap.pauseElapsedMs / 1000L).coerceIn(0L, 86_400L)
        val actualMinutes = (activeSeconds / 60L).coerceIn(0L, 720L)
        val plannedSeconds = session.plannedMinutes.toLong() * 60L

        val isValidCompletion = completed && activeSeconds > 0L
        val isEarly = isValidCompletion && !capAtPlanned && activeSeconds < plannedSeconds
        val finalStatus = when {
            !isValidCompletion -> FocusSession.STATUS_ABANDONED
            isEarly -> FocusSession.STATUS_COMPLETED_EARLY
            else -> FocusSession.STATUS_COMPLETED
        }

        return CompletedTimerResult(
            sessionId = session.sessionId,
            userId = session.userId,
            subject = session.subject,
            chapterId = session.chapterId,
            chapterName = session.chapterName,
            taskTitle = session.taskTitle,
            presetType = session.presetType,
            plannedMinutes = session.plannedMinutes,
            breakMinutes = session.breakMinutes,
            startedAtMillis = session.sessionStartTimestampMs,
            endedAtMillis = finalEndWallMs,
            activeDurationSeconds = activeSeconds,
            pauseDurationSeconds = pauseSeconds,
            actualMinutes = actualMinutes,
            interruptionsCount = session.interruptionsCount,
            completed = isValidCompletion,
            completedEarly = isEarly,
            status = finalStatus,
            pauseResumeIntervalsJson = PauseIntervalCodec.encode(closedIntervals),
            needsRecovery = false,
            dateIso = session.dateIso
        )
    }

    /**
     * Explicit reboot / unverified-clock recovery policy:
     * Never silently completes or invents unverified duration. Preserves only confirmed
     * pre-interruption active duration and flags the session as INTERRUPTED with needsRecovery = true.
     */
    fun markInterruptedForRecovery(
        session: ActiveTimerSession,
        nowWallMs: Long
    ): CompletedTimerResult {
        val confirmedActiveSeconds = (session.accumulatedActiveMs / 1000L).coerceIn(0L, 86_400L)
        val confirmedPauseSeconds = (session.accumulatedPauseMs / 1000L).coerceIn(0L, 86_400L)
        val safeEndMs = maxOf(session.sessionStartTimestampMs, nowWallMs)
        return CompletedTimerResult(
            sessionId = session.sessionId,
            userId = session.userId,
            subject = session.subject,
            chapterId = session.chapterId,
            chapterName = session.chapterName,
            taskTitle = session.taskTitle,
            presetType = session.presetType,
            plannedMinutes = session.plannedMinutes,
            breakMinutes = session.breakMinutes,
            startedAtMillis = session.sessionStartTimestampMs,
            endedAtMillis = safeEndMs,
            activeDurationSeconds = confirmedActiveSeconds,
            pauseDurationSeconds = confirmedPauseSeconds,
            actualMinutes = (confirmedActiveSeconds / 60L).coerceIn(0L, 720L),
            interruptionsCount = session.interruptionsCount,
            completed = false,
            completedEarly = false,
            status = FocusSession.STATUS_INTERRUPTED,
            pauseResumeIntervalsJson = PauseIntervalCodec.encode(session.pauseIntervals),
            needsRecovery = true,
            dateIso = session.dateIso
        )
    }

    /**
     * Atomically closes the current subject session (recording COMPLETED_EARLY or COMPLETED with
     * exact elapsed duration) and starts a fresh monotonic-clock session for [newSubject].
     */
    fun switchSubject(
        currentSession: ActiveTimerSession,
        newSessionId: String,
        newSubject: StudySubject,
        newChapterId: String = "",
        newChapterName: String = "",
        newTaskTitle: String = "",
        newDateIso: String = currentSession.dateIso,
        nowWallMs: Long,
        nowElapsedMs: Long = nowWallMs,
        bootCount: Int = currentSession.bootCount
    ): Pair<CompletedTimerResult, ActiveTimerSession> {
        val finishedPrevious = finish(
            session = currentSession,
            completed = true,
            nowWallMs = nowWallMs,
            nowElapsedMs = nowElapsedMs,
            capAtPlanned = false,
            currentBootCount = bootCount
        )
        val preset = FocusPreset.entries.firstOrNull { it.id == currentSession.presetType }
            ?: FocusPreset.FOCUS_50
        val startedNext = start(
            sessionId = newSessionId,
            userId = currentSession.userId,
            subject = newSubject,
            chapterId = newChapterId,
            chapterName = newChapterName,
            taskTitle = newTaskTitle,
            preset = preset,
            plannedMinutes = currentSession.plannedMinutes,
            breakMinutes = currentSession.breakMinutes,
            blockAppsDuringSession = currentSession.blockAppsDuringSession,
            dateIso = newDateIso,
            nowWallMs = nowWallMs,
            nowElapsedMs = nowElapsedMs,
            bootCount = bootCount
        )
        return finishedPrevious to startedNext
    }
}
