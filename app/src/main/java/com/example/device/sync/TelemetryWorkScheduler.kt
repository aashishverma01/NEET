package com.example.device.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * Schedules battery-balanced 30-minute WorkManager telemetry collection
 * and automatic network-constrained cloud synchronization.
 */
object TelemetryWorkScheduler {

    const val PERIODIC_COLLECTOR_WORK_NAME = "regeneration_periodic_telemetry_collector_30m"
    const val IMMEDIATE_COLLECTOR_WORK_NAME = "regeneration_immediate_telemetry_collector"
    const val CLOUD_SYNC_WORK_NAME = "regeneration_telemetry_cloud_sync"

    const val COLLECTION_INTERVAL_MINUTES = 30L

    fun ensurePeriodicCollectionScheduled(context: Context) {
        val request = PeriodicWorkRequestBuilder<DeviceTelemetryCollectorWorker>(
            COLLECTION_INTERVAL_MINUTES,
            TimeUnit.MINUTES
        )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .setInputData(workDataOf(DeviceTelemetryCollectorWorker.KEY_DAYS_BACK to 3))
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_COLLECTOR_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun enqueueImmediateCollection(context: Context, daysBack: Int = 7) {
        val request = OneTimeWorkRequestBuilder<DeviceTelemetryCollectorWorker>()
            .setInputData(workDataOf(DeviceTelemetryCollectorWorker.KEY_DAYS_BACK to daysBack))
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_COLLECTOR_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun enqueueCloudSyncWhenConnected(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<DeviceCloudSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            CLOUD_SYNC_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
