package com.example.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.analytics.ActiveTimerSession
import com.example.analytics.FocusTimerEngine
import com.example.analytics.SubjectStudyFormatters
import com.example.analytics.TimerSnapshot
import com.example.blocker.BlockerPolicyStore
import com.example.data.FocusSession
import com.example.data.RegenerationRepository
import com.example.device.local.LocalFocusSessionEntity
import com.example.device.local.RegenerationLocalDatabase
import com.example.widget.WidgetRefreshCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private const val TAG = "FocusTimerFGS"

/**
 * Battery-efficient Android Foreground Service for active REGENERATION focus sessions.
 *
 * Design guarantees:
 * - Zero permanent WakeLock and zero 1-second CPU polling loops while the screen is off.
 * - Uses native OS NotificationCompat chronometer countdown (setUsesChronometer + setChronometerCountDown)
 *   so SystemUI renders live remaining time in the notification shade without waking our process.
 * - Single authoritative source of truth is Room (active_focus_timer_state) + SystemClock.elapsedRealtime().
 * - Handles process death / START_STICKY service recreation cleanly without creating duplicate timers or
 *   duplicate sessions (all terminal writes go through FocusLocalDao.finalizeSessionIdempotently).
 */
class FocusSessionForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var completionScheduleJob: Job? = null

    private lateinit var clock: FocusClock
    private lateinit var localDb: RegenerationLocalDatabase
    private lateinit var policyStore: BlockerPolicyStore

    override fun onCreate() {
        super.onCreate()
        clock = AndroidFocusClock(applicationContext)
        localDb = RegenerationLocalDatabase.getInstance(applicationContext)
        policyStore = BlockerPolicyStore(applicationContext)
        ensureNotificationChannels()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Post a lightweight foreground notification immediately on start so Android 12+ never throws
        // ForegroundServiceDidNotStartInTimeException while Room loads asynchronously.
        startForegroundSafe(buildPlaceholderNotification())

        val action = intent?.action ?: ACTION_SYNC_STATE
        serviceScope.launch {
            when (action) {
                ACTION_STOP -> {
                    completionScheduleJob?.cancel()
                    stopForegroundAndSelf()
                }
                ACTION_TOGGLE_PAUSE -> handleNotificationTogglePause()
                ACTION_FINISH_EARLY -> handleNotificationFinishEarly()
                else -> reconcileFromRoomAndPublish()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        completionScheduleJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun reconcileFromRoomAndPublish() {
        val entity = runCatching { localDb.focusDao().getActiveTimer() }.getOrNull()
        val session = entity?.let { ActiveTimerSession.fromEntityOrNull(it) }
        if (session == null) {
            completionScheduleJob?.cancel()
            stopForegroundAndSelf()
            return
        }

        val nowWall = clock.wallTimeMs()
        val nowElapsed = clock.elapsedRealtimeMs()
        val bootCount = clock.bootCount()
        val snap = FocusTimerEngine.snapshot(
            session = session,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            currentBootCount = bootCount
        )

        // Reboot recovery: never silently complete or invent duration
        if (snap.rebootDetected) {
            val interrupted = FocusTimerEngine.markInterruptedForRecovery(session, nowWall)
            val savedFirstTime = runCatching {
                localDb.focusDao().finalizeSessionIdempotently(
                    session = LocalFocusSessionEntity.fromDomainSession(interrupted.toDomainSession(), nowWall),
                    clearActiveTimerIfMatches = true
                )
            }.getOrDefault(false)
            policyStore.setFocusSessionActive(false, "")
            if (savedFirstTime) {
                syncCompletedSessionToCloudBestEffort(interrupted)
            }
            completionScheduleJob?.cancel()
            stopForegroundAndSelf()
            return
        }

        // Break finished
        if (session.onBreak && snap.breakFinished) {
            runCatching { localDb.focusDao().clearActiveTimer() }
            policyStore.setFocusSessionActive(false, "")
            completionScheduleJob?.cancel()
            stopForegroundAndSelf()
            return
        }

        // Target reached while running (screen off / background / process recreated)
        if (!session.onBreak && !session.paused && snap.targetReached) {
            completeTargetReachedIdempotently(session, nowWall, nowElapsed, bootCount)
            return
        }

        // Persist updated monotonic watermark (guards reboot detection accurately across process death)
        runCatching {
            localDb.focusDao().upsertActiveTimer(
                session.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed)
            )
        }

        val shouldShieldNow = !session.onBreak && !session.paused && session.blockAppsDuringSession
        policyStore.setFocusSessionActive(
            active = shouldShieldNow,
            taskTitle = if (shouldShieldNow) session.taskTitle else "",
            remainingMillis = if (shouldShieldNow) snap.remainingMs else 0L
        )
        if (shouldShieldNow) {
            com.example.blocker.BlockerRuntimeState.requestImmediateForegroundCheck()
        }

        // Update foreground notification using native OS chronometer (zero CPU wakeups)
        val notification = buildActiveSessionNotification(session, snap, nowWall)
        startForegroundSafe(notification)

        // Schedule a single delayed check only when actively counting down (no 1s polling loop!)
        completionScheduleJob?.cancel()
        if (!session.paused && snap.remainingMs > 0L) {
            val waitMs = snap.remainingMs.coerceAtLeast(1000L)
            completionScheduleJob = serviceScope.launch {
                delay(waitMs)
                reconcileFromRoomAndPublish()
            }
        }
    }

    private suspend fun handleNotificationTogglePause() {
        val entity = runCatching { localDb.focusDao().getActiveTimer() }.getOrNull() ?: run {
            stopForegroundAndSelf()
            return
        }
        val session = ActiveTimerSession.fromEntityOrNull(entity) ?: run {
            stopForegroundAndSelf()
            return
        }
        if (session.onBreak) {
            reconcileFromRoomAndPublish()
            return
        }
        val nowWall = clock.wallTimeMs()
        val nowElapsed = clock.elapsedRealtimeMs()
        val updated = if (session.paused) {
            FocusTimerEngine.resume(session, nowWallMs = nowWall, nowElapsedMs = nowElapsed)
        } else {
            FocusTimerEngine.pause(session, nowWallMs = nowWall, nowElapsedMs = nowElapsed)
        }
        val snap = FocusTimerEngine.snapshot(
            session = updated,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            currentBootCount = clock.bootCount()
        )
        if (updated.blockAppsDuringSession) {
            policyStore.setFocusSessionActive(
                active = !updated.paused,
                taskTitle = if (updated.paused) "" else updated.taskTitle,
                remainingMillis = if (updated.paused) 0L else snap.remainingMs
            )
            if (!updated.paused) {
                com.example.blocker.BlockerRuntimeState.requestImmediateForegroundCheck()
            }
        }
        val checkpointStatus = if (updated.paused) FocusSession.STATUS_PAUSED else FocusSession.STATUS_ACTIVE
        val activeSec = snap.activeElapsedSeconds.toLong()
        val pauseSec = snap.pauseElapsedSeconds.toLong()
        val intervalsJson = com.example.analytics.PauseIntervalCodec.encode(updated.pauseIntervals)

        runCatching {
            localDb.focusDao().upsertActiveTimer(updated.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed))
            localDb.focusDao().upsertSession(
                LocalFocusSessionEntity(
                    id = updated.sessionId,
                    userId = updated.userId,
                    taskTitle = updated.taskTitle,
                    presetType = updated.presetType,
                    subjectTag = updated.subject.key,
                    chapterId = updated.chapterId,
                    chapterName = updated.chapterName,
                    plannedMinutes = updated.plannedMinutes.toLong(),
                    actualMinutes = activeSec / 60L,
                    breakMinutes = updated.breakMinutes.toLong(),
                    interruptionsCount = updated.interruptionsCount.toLong(),
                    startedAtMillis = updated.sessionStartTimestampMs,
                    endedAtMillis = 0L,
                    activeDurationSeconds = activeSec,
                    pauseDurationSeconds = pauseSec,
                    status = checkpointStatus,
                    dateIso = updated.dateIso,
                    updatedAtMillis = nowWall,
                    completedEarly = false,
                    pauseResumeIntervalsJson = intervalsJson,
                    needsRecovery = false
                )
            )
        }
        WidgetRefreshCoordinator.refreshAllWidgetsAsync(applicationContext)
        reconcileFromRoomAndPublish()
    }

    private suspend fun handleNotificationFinishEarly() {
        val entity = runCatching { localDb.focusDao().getActiveTimer() }.getOrNull() ?: run {
            stopForegroundAndSelf()
            return
        }
        val session = ActiveTimerSession.fromEntityOrNull(entity) ?: run {
            stopForegroundAndSelf()
            return
        }
        val nowWall = clock.wallTimeMs()
        val nowElapsed = clock.elapsedRealtimeMs()
        val bootCount = clock.bootCount()

        if (session.onBreak) {
            runCatching { localDb.focusDao().clearActiveTimer() }
            policyStore.setFocusSessionActive(false, "")
            stopForegroundAndSelf()
            return
        }

        val nativeInterruptions = if (session.blockAppsDuringSession) {
            policyStore.getFocusSessionInterruptions()
        } else 0
        val reconciled = session.copy(
            interruptionsCount = maxOf(session.interruptionsCount, nativeInterruptions)
        )
        val result = FocusTimerEngine.finish(
            session = reconciled,
            completed = true,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            capAtPlanned = false,
            currentBootCount = bootCount
        )
        policyStore.setFocusSessionActive(false, "")
        val savedFirstTime = runCatching {
            localDb.focusDao().finalizeSessionIdempotently(
                session = LocalFocusSessionEntity.fromDomainSession(result.toDomainSession(), result.endedAtMillis),
                clearActiveTimerIfMatches = true
            )
        }.getOrDefault(false)
        if (savedFirstTime) {
            WidgetRefreshCoordinator.refreshAllWidgetsAsync(applicationContext)
            syncCompletedSessionToCloudBestEffort(result)
            postCompletionNotification(
                title = "${result.subject.displayName} Session Saved",
                body = "Recorded ${SubjectStudyFormatters.formatDuration(result.activeDurationSeconds)} active study time."
            )
        }
        completionScheduleJob?.cancel()
        stopForegroundAndSelf()
    }

    private suspend fun completeTargetReachedIdempotently(
        session: ActiveTimerSession,
        nowWall: Long,
        nowElapsed: Long,
        bootCount: Int
    ) {
        val nativeInterruptions = if (session.blockAppsDuringSession) {
            policyStore.getFocusSessionInterruptions()
        } else 0
        val reconciled = session.copy(
            interruptionsCount = maxOf(session.interruptionsCount, nativeInterruptions)
        )
        val result = FocusTimerEngine.finish(
            session = reconciled,
            completed = true,
            nowWallMs = nowWall,
            nowElapsedMs = nowElapsed,
            capAtPlanned = true,
            currentBootCount = bootCount
        )
        policyStore.setFocusSessionActive(false, "")

        val clearActive = reconciled.breakMinutes <= 0
        val savedFirstTime = runCatching {
            localDb.focusDao().finalizeSessionIdempotently(
                session = LocalFocusSessionEntity.fromDomainSession(result.toDomainSession(), result.endedAtMillis),
                clearActiveTimerIfMatches = clearActive
            )
        }.getOrDefault(false)

        if (savedFirstTime) {
            WidgetRefreshCoordinator.refreshAllWidgetsAsync(applicationContext)
            syncCompletedSessionToCloudBestEffort(result)
            postCompletionNotification(
                title = "${result.subject.displayName} Focus Complete",
                body = "Logged ${SubjectStudyFormatters.formatDuration(result.activeDurationSeconds)} of focused study."
            )
        }

        if (reconciled.breakMinutes > 0) {
            val breakSession = FocusTimerEngine.enterBreak(
                session = reconciled,
                nowWallMs = nowWall,
                nowElapsedMs = nowElapsed
            )
            runCatching {
                localDb.focusDao().upsertActiveTimer(
                    breakSession.toEntity(nowWallMs = nowWall, nowElapsedMs = nowElapsed)
                )
            }
            reconcileFromRoomAndPublish()
        } else {
            completionScheduleJob?.cancel()
            stopForegroundAndSelf()
        }
    }

    private suspend fun syncCompletedSessionToCloudBestEffort(
        result: com.example.analytics.CompletedTimerResult
    ) {
        runCatching {
            val repo = RegenerationRepository(applicationContext)
            repo.finishFocusSession(
                sessionId = result.sessionId,
                completed = result.completed,
                actualMinutes = result.actualMinutes,
                interruptionsCount = result.interruptionsCount.toLong(),
                activeDurationSeconds = result.activeDurationSeconds,
                pauseDurationSeconds = result.pauseDurationSeconds,
                endedAtMillis = result.endedAtMillis,
                terminalStatusOverride = result.status,
                completedEarly = result.completedEarly,
                pauseResumeIntervalsJson = result.pauseResumeIntervalsJson,
                needsRecovery = result.needsRecovery,
                fallbackSession = result.toDomainSession()
            )
        }.onFailure { err ->
            Log.w(TAG, "Deferred cloud sync for focus session ${result.sessionId}: ${err.message}")
        }
    }

    private fun startForegroundSafe(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID_ONGOING,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID_ONGOING, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed safely: ${e.message}")
        }
    }

    private fun stopForegroundAndSelf() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ongoingChannel = NotificationChannel(
                CHANNEL_ID_ONGOING,
                "Active Focus Session",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows the active subject and live remaining countdown during Focus Mode."
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            val completeChannel = NotificationChannel(
                CHANNEL_ID_COMPLETE,
                "Focus Session Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies when a focus study session completes or is saved."
            }
            nm.createNotificationChannel(ongoingChannel)
            nm.createNotificationChannel(completeChannel)
        }
    }

    private fun buildPlaceholderNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("REGENERATION Focus Mode")
            .setContentText("Syncing active study session…")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppPendingIntent())
            .build()
    }

    private fun buildActiveSessionNotification(
        session: ActiveTimerSession,
        snap: TimerSnapshot,
        nowWallMs: Long
    ): Notification {
        val title = when {
            session.onBreak -> "Recovery Break • ${session.subject.displayName}"
            session.paused -> "${session.subject.displayName} • Paused"
            else -> "${session.subject.displayName} • Focus Active"
        }
        val remFormatted = formatMmSs(snap.remainingSeconds)
        val activeFormatted = SubjectStudyFormatters.formatDuration(snap.activeElapsedSeconds.toLong())
        val chapterSuffix = if (session.chapterName.isNotBlank()) " • ${session.chapterName}" else ""
        val contentText = when {
            session.onBreak -> "Break remaining: $remFormatted"
            session.paused -> "Paused • $remFormatted left • Active $activeFormatted$chapterSuffix"
            else -> "Target ${session.plannedMinutes}m$chapterSuffix"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID_ONGOING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(contentText)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppPendingIntent())

        if (!session.paused && snap.remainingMs > 0L) {
            builder
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setWhen(nowWallMs + snap.remainingMs)
        } else {
            builder
                .setUsesChronometer(false)
                .setShowWhen(false)
        }

        if (!session.onBreak) {
            val toggleIntent = Intent(this, FocusSessionForegroundService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            }
            val togglePending = PendingIntent.getService(
                this,
                REQ_TOGGLE_PAUSE,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                if (session.paused) "Resume" else "Pause",
                togglePending
            )

            val finishIntent = Intent(this, FocusSessionForegroundService::class.java).apply {
                action = ACTION_FINISH_EARLY
            }
            val finishPending = PendingIntent.getService(
                this,
                REQ_FINISH_EARLY,
                finishIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                "Finish & Save",
                finishPending
            )
        }

        return builder.build()
    }

    private fun postCompletionNotification(title: String, body: String) {
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notif = NotificationCompat.Builder(this, CHANNEL_ID_COMPLETE)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setContentIntent(openAppPendingIntent())
                .build()
            nm.notify(NOTIFICATION_ID_COMPLETE, notif)
        }
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun formatMmSs(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }

    companion object {
        const val CHANNEL_ID_ONGOING = "regeneration_focus_timer_channel"
        const val CHANNEL_ID_COMPLETE = "regeneration_focus_complete_channel"
        private const val NOTIFICATION_ID_ONGOING = 4201
        private const val NOTIFICATION_ID_COMPLETE = 4202
        private const val REQ_OPEN_APP = 4210
        private const val REQ_TOGGLE_PAUSE = 4211
        private const val REQ_FINISH_EARLY = 4212

        const val ACTION_SYNC_STATE = "com.example.focus.ACTION_SYNC_STATE"
        const val ACTION_TOGGLE_PAUSE = "com.example.focus.ACTION_TOGGLE_PAUSE"
        const val ACTION_FINISH_EARLY = "com.example.focus.ACTION_FINISH_EARLY"
        const val ACTION_STOP = "com.example.focus.ACTION_STOP"

        fun syncWithActiveState(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, FocusSessionForegroundService::class.java).apply {
                action = ACTION_SYNC_STATE
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start foreground service right now (background restriction): ${e.message}")
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, FocusSessionForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                appCtx.stopService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "stopService failed safely: ${e.message}")
            }
        }
    }
}
