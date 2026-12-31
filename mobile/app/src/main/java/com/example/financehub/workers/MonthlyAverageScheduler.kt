package com.example.financehub.workers

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

object MonthlyAverageScheduler{
    private const val MONTHLY_AVERAGE_WORK_NAME = "MonthlyAverageWorker"

    fun scheduleNextRun(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
        val now = Calendar.getInstance()
        val nextFirst  = (now.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val request = OneTimeWorkRequestBuilder<MonthlyAverageWorker>()
            .setInitialDelay(nextFirst.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(MONTHLY_AVERAGE_WORK_NAME, policy,request)

    }
}