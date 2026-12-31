package com.example.financehub.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.financehub.network.ApiServiceFactory
import com.example.financehub.network.safeApiCall
import com.example.financehub.network.NetworkResult

/**
 * One-off server health check that updates the reachability shown in the sync indicator.
 * Syncing itself is triggered by local changes (see SyncTrigger.requestSync), not by this check.
 */
class ConnectivityMonitorWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        const val TAG = "ConnectivityMonitorWorker"
    }

    override suspend fun doWork(): Result {
        Log.d(TAG, "Starting connectivity monitoring")
        
        try {
            // test server reachability
            testServerReachability()
            return Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error in connectivity monitoring", e)
            return Result.retry()
        }
    }


    /**
     * Test if the server is reachable using the actual API
     */
    private suspend fun testServerReachability() {
        val apiService = ApiServiceFactory.apiService
        val result = safeApiCall { apiService.healthCheck() }
        val isReachable = result is NetworkResult.Success<*>
        Log.d(TAG, "Server reachability test result: $isReachable")
        ConnectivityState.updateServerReachability(isReachable)
        if (result is NetworkResult.Error) {
            Log.d(TAG, "Server is not reachable: ${result.exception.message}")
        }
    }
}