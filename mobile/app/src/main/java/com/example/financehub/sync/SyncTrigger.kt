package com.example.financehub.sync

import android.content.Context
import android.util.Log
import androidx.work.*
import java.util.concurrent.TimeUnit

/**
 * Utility class for triggering and managing sync operations
 */
object SyncTrigger {

    private const val TAG = "SyncTrigger"
    private const val CONNECTIVITY_CHECK_WORK_NAME = "connectivity_check"
    private const val SYNC_WORK_NAME = "pending_sync"

    // Work scheduled by older app versions: a 15-minute periodic health check and a sync
    // slot that could get stuck retrying. Cancelled on startup so they don't linger.
    private const val LEGACY_CONNECTIVITY_WORK_NAME = "connectivity_monitor"
    private const val LEGACY_SYNC_WORK_NAME = "data_sync"

    /**
     * Ask for a background sync of pending local changes.
     *
     * WorkManager holds the request until an unmetered network (normally Wi-Fi) is available,
     * even if the app is not running. KEEP collapses repeated requests into one queued sync,
     * so this is cheap to call on every local change.
     */
    fun requestSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .build()

        val syncWorkRequest = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            // Gives the immediate sync after adding an expense time to finish first
            .setInitialDelay(1, TimeUnit.MINUTES)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            SYNC_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            syncWorkRequest
        )

        Log.d(TAG, "Requested background sync")
    }

    /**
     * Run a one-off server health check to refresh the connectivity indicator
     */
    fun checkConnectivityNow(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val immediateWorkRequest = OneTimeWorkRequestBuilder<ConnectivityMonitorWorker>()
            .setConstraints(constraints)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            CONNECTIVITY_CHECK_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            immediateWorkRequest
        )
        Log.d(TAG, "Triggered immediate connectivity check")
    }

    /**
     * Cancel work scheduled by older app versions
     */
    fun cancelLegacyWork(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(LEGACY_CONNECTIVITY_WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork(LEGACY_SYNC_WORK_NAME)
    }

    /**
     * Cancel all sync-related work
     */
    fun cancelAllSyncWork(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(CONNECTIVITY_CHECK_WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork(SYNC_WORK_NAME)
        Log.d(TAG, "Cancelled all sync work")
    }

    /**
     * Get the status of sync work
     */
    fun getSyncWorkStatus(context: Context) =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(SYNC_WORK_NAME)

    /**
     * Get the status of the connectivity check work
     */
    fun getConnectivityWorkStatus(context: Context) =
        WorkManager.getInstance(context).getWorkInfosForUniqueWorkLiveData(CONNECTIVITY_CHECK_WORK_NAME)
}
