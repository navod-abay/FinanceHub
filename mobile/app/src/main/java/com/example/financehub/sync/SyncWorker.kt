package com.example.financehub.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.financehub.data.dao.SyncGroupDao

/**
 * Worker responsible for performing actual data synchronization with the server.
 * It uses the SyncManager to orchestrate the entire sync process.
 */

class SyncWorker  constructor(
    context: Context,
    workerParams: WorkerParameters,
    private val syncManager: SyncManager,
    private val syncGroupDao: SyncGroupDao
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val TAG = "SyncWorker"
        private const val MAX_ATTEMPTS = 10
    }

    override suspend fun doWork(): Result {
        Log.d(TAG, "Starting sync operation")
        if (runAttemptCount >= MAX_ATTEMPTS) {
            Log.w(TAG, "Giving up after $runAttemptCount attempts")
            return Result.failure()
        }

        // Requests are collapsed and may outlive the changes that caused them (e.g. the
        // immediate sync after adding an expense already pushed them), so skip the network
        // entirely when there is nothing to push.
        if (!syncGroupDao.hasAnyPendingSync()) {
            Log.d(TAG, "No pending changes, skipping sync")
            return Result.success()
        }

        try {
            // Update global sync status
            ConnectivityState.updateSyncStatus(SyncStatus.SYNCING)

            // Perform the full sync using SyncManager
            val syncResult = syncManager.performFullSync()

            return when (syncResult) {
                is SyncResult.Success -> {
                    // On success, update status and save timestamp
                    ConnectivityState.updateSyncStatus(SyncStatus.SUCCESS)
                    ConnectivityState.updateServerReachability(true)
                    ConnectivityState.saveLastSyncTimestamp(
                        applicationContext,
                        System.currentTimeMillis()
                    )
                    Log.d(TAG, "Sync completed successfully")
                    Result.success()
                }

                is SyncResult.Failure -> {
                    // On failure, update status and log the error
                    ConnectivityState.updateSyncStatus(SyncStatus.ERROR)
                    Log.e(TAG, "Sync failed: ${syncResult.error}")
                    Result.retry() // Retry on failure
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "An unexpected error occurred during sync", e)
            ConnectivityState.updateSyncStatus(SyncStatus.ERROR)
            return Result.retry()
        }
    }
}
