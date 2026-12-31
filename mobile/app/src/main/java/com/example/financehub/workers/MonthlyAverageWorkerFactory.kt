package com.example.financehub.workers

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.example.financehub.data.repository.ExpenseRepository

class MonthlyAverageWorkerFactory(
    private val expenseRepository: ExpenseRepository
): WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when(workerClassName){
            MonthlyAverageWorker::class.java.name -> {
                MonthlyAverageWorker(appContext, workerParameters, expenseRepository)
            }
            else -> null
        }
        }
    }
