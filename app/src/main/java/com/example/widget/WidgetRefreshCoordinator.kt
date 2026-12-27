package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.analytics.StudyDayClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

private const val TAG = "WidgetRefresh"

/**
 * Coordinates immediate widget refreshes across all 3 widgets (Study Graph, Leaderboard, Small Focus Time),
 * maintains the 1-hour WorkManager leaderboard feeding schedule, and schedules the automatic 03:00 AM daily reset.
 */
object WidgetRefreshCoordinator {

    const val HOURLY_LEADERBOARD_WORK_NAME = "regeneration_leaderboard_widget_1h_feed"
    const val THREE_AM_RESET_WORK_NAME = "regeneration_study_day_3am_reset"
    const val EXTRA_WIDGET_DESTINATION = "widget_destination"
    const val DEST_STUDY_CLOCK = "study_clock"
    const val DEST_LEADERBOARD = "leaderboard"
    const val DEST_ANALYTICS = "study_analytics"

    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun ensureHourlyFeedScheduled(context: Context) {
        val appCtx = context.applicationContext
        val request = PeriodicWorkRequestBuilder<LeaderboardWidgetSyncWorker>(
            1L,
            TimeUnit.HOURS
        )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5L, TimeUnit.MINUTES)
            .build()

        runCatching {
            WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                HOURLY_LEADERBOARD_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }.onFailure { err ->
            Log.w(TAG, "Unable to schedule 1h widget feed worker", err)
        }
    }

    fun ensureThreeAmDailyResetScheduled(context: Context) {
        val appCtx = context.applicationContext
        val nowMs = System.currentTimeMillis()
        val nextResetMs = StudyDayClock.nextResetMillis(nowMs)
        val delayMs = (nextResetMs - nowMs).coerceIn(60_000L, 25L * 3_600_000L)

        val request = OneTimeWorkRequestBuilder<ThreeAmDailyResetWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 2L, TimeUnit.MINUTES)
            .build()

        runCatching {
            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                THREE_AM_RESET_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }.onFailure { err ->
            Log.w(TAG, "Unable to schedule 3 AM daily reset worker", err)
        }
    }

    fun refreshAllWidgetsAsync(context: Context) {
        val appCtx = context.applicationContext
        bgScope.launch {
            refreshAllWidgetsNow(appCtx)
        }
    }

    suspend fun refreshAllWidgetsNow(context: Context) {
        val appCtx = context.applicationContext
        val manager = AppWidgetManager.getInstance(appCtx)
        val studyIds = runCatching {
            manager.getAppWidgetIds(ComponentName(appCtx, StudyGraphWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
        val leaderboardIds = runCatching {
            manager.getAppWidgetIds(ComponentName(appCtx, LeaderboardWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))
        val focusTimeIds = runCatching {
            manager.getAppWidgetIds(ComponentName(appCtx, FocusTimeWidgetProvider::class.java))
        }.getOrDefault(IntArray(0))

        if (studyIds.isEmpty() && leaderboardIds.isEmpty() && focusTimeIds.isEmpty()) return

        val store = WidgetSnapshotStore(appCtx)
        val inputs = store.loadWidgetInputs()

        if (studyIds.isNotEmpty()) {
            StudyGraphWidgetProvider.updateWidgetsWithInputs(appCtx, manager, studyIds, inputs)
        }
        if (focusTimeIds.isNotEmpty()) {
            FocusTimeWidgetProvider.updateWidgetsWithInputs(appCtx, manager, focusTimeIds, inputs)
        }
        if (leaderboardIds.isNotEmpty()) {
            store.markLeaderboardFeedUpdated()
            LeaderboardWidgetProvider.updateWidgetsWithInputs(appCtx, manager, leaderboardIds, inputs)
        }
    }

    fun createDestinationPendingIntent(
        context: Context,
        destination: String,
        requestCode: Int
    ): PendingIntent {
        val appCtx = context.applicationContext
        val intent = Intent(appCtx, MainActivity::class.java).apply {
            action = "com.example.widget.ACTION_NAVIGATE_$destination"
            putExtra(EXTRA_WIDGET_DESTINATION, destination)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(appCtx, requestCode, intent, flags)
    }
}
