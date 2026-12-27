package com.example.device.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.device.DeviceTelemetryManager

/**
 * Periodic (every 30 minutes) and on-demand local telemetry collector.
 * Runs offline-safely: captures Android UsageStatsManager usage, sessions,
 * and screen/unlock events into Room SQLite, then schedules cloud sync if dirty records exist.
 */
class DeviceTelemetryCollectorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val daysBack = inputData.getInt(KEY_DAYS_BACK, DEFAULT_DAYS_BACK)
            val manager = DeviceTelemetryManager(applicationContext)
            val capture = manager.captureLocalTelemetry(daysBack = daysBack)

            if (capture.pendingDirtyDays > 0) {
                TelemetryWorkScheduler.enqueueCloudSyncWhenConnected(applicationContext)
            }
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Background telemetry capture failed, will retry", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "TelemetryCollectorWrk"
        const val KEY_DAYS_BACK = "days_back"
        const val DEFAULT_DAYS_BACK = 3
    }
}
