package com.example.financehub

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.util.Log
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import com.example.financehub.data.database.AppDatabase
import com.example.financehub.data.datastore.AnalyticsDatastore
import com.example.financehub.data.repository.ExpenseRepository
import com.example.financehub.network.ApiServiceFactory
import com.example.financehub.notifications.NotificationsScheduler
import com.example.financehub.sync.SyncWorkerFactory
import com.example.financehub.notifications.ReminderNotificationService
import com.example.financehub.sync.SyncManager
import com.example.financehub.workers.MonthlyAverageScheduler
import com.example.financehub.workers.MonthlyAverageWorkerFactory

class FinanceHubApplication: Application(), Configuration.Provider {

    override val workManagerConfiguration: Configuration by lazy {
        val database = AppDatabase.getDatabase(this)
        val syncManager = SyncManager(database, ApiServiceFactory.apiService, this)
        val expenseRepository = ExpenseRepository(
            database.expenseDao(),
            database.tagsDao(),
            database.expenseTagsCrossRefDao(),
            database.targetDao(),
            database.graphEdgeDAO(),
            database.TagRefDao(),
            syncManager,
            AnalyticsDatastore(this)
        )

        val workerFactory = DelegatingWorkerFactory().apply {
            addFactory(SyncWorkerFactory(this@FinanceHubApplication))
            addFactory(MonthlyAverageWorkerFactory(expenseRepository))
        }

        Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(Log.INFO)
            .build()
    }
       
    override fun onCreate() {
        super.onCreate()
        Log.d("FinanceHubApplication", "Application started, setting up notification channel and scheduling reminders")
        createNotificationChannel()
        NotificationsScheduler.scheduleDailyReminder(this)
        MonthlyAverageScheduler.scheduleNextRun(this)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            ReminderNotificationService.REMINDER_NOTIFICATION_CHANNEL_ID,
            "Reminders",
            android.app.NotificationManager.IMPORTANCE_DEFAULT
        )
        channel.description = "Channel for expense reminders"

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
        }
}