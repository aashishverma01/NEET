package com.example.device.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.RegenerationRepository
import com.example.device.DeviceTelemetryManager
import com.example.device.local.SyncStatusCode

/**
 * Network-constrained WorkManager worker that synchronizes dirty local Room daily telemetry
 * summaries to Firestore whenever internet connectivity is available.
 */
class DeviceCloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val manager = DeviceTelemetryManager(applicationContext)
            val repository = RegenerationRepository(applicationContext)
            val outcome = manager.syncPendingDaysToCloud(repository)

            when (outcome.statusCode) {
                SyncStatusCode.SYNCED,
                SyncStatusCode.LOCAL_ONLY_SIGNED_OUT -> Result.success()
                SyncStatusCode.LOCAL_ONLY_OFFLINE -> Result.retry()
                else -> if (runAttemptCount < 3) Result.retry() else Result.failure()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cloud telemetry sync worker failed", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "TelemetryCloudSyncWrk"
    }
}
