package com.example.widget

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

private const val TAG = "LbWidgetSyncWorker"

/**
 * Hourly (every 1h) background worker feeding updated Ideal & Mixed peer study progress
 * alongside the user's real Room focus sessions into all pinned home-screen widgets.
 */
class LeaderboardWidgetSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            WidgetRefreshCoordinator.refreshAllWidgetsNow(applicationContext)
            Result.success()
        } catch (err: Exception) {
            Log.w(TAG, "Hourly leaderboard widget feed run failed", err)
            Result.retry()
        }
    }
}
