package com.example.financehub.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.example.financehub.data.repository.ExpenseRepository

class MonthlyAverageWorker(
    context: Context,
    parameters: WorkerParameters,
    private val expenseRepository: ExpenseRepository
): CoroutineWorker(context, parameters) {

    override suspend fun doWork(): ListenableWorker.Result {
        return try {
            expenseRepository.rollUpMonthlyAverages()
            MonthlyAverageScheduler.scheduleNextRun(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}