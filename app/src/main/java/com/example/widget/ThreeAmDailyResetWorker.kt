package com.example.widget

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

private const val TAG = "ThreeAmResetWorker"

/**
 * Fires automatically around 03:00 AM daily reset to zero out today's study widgets,
 * switch goal glow outlines to the new day's state, reset the 1h leaderboard cycle,
 * and arm the next day's 03:00 AM reset.
 */
class ThreeAmDailyResetWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            WidgetRefreshCoordinator.refreshAllWidgetsNow(applicationContext)
            WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(applicationContext)
            Result.success()
        } catch (err: Exception) {
            Log.w(TAG, "3 AM daily reset widget refresh failed", err)
            Result.retry()
        }
    }
}
