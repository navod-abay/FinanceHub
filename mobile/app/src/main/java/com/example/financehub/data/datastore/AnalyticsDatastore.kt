package com.example.financehub.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map


val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class PersistentAnalyticData (
    val operationalExpenseMonthlyAvgAllTime: Float,
    val monthlyAverageAllTime  : Float,
    val numMonths : Int,
    val maxExpenseAmount: Int,
    val minExpenseAmount: Int
)

class AnalyticsDatastore(private val context: Context) {
    private object Keys {
        val ROLLING_AVERAGE = floatPreferencesKey("monthly_rolling_average")
        val MONTH_COUNT = intPreferencesKey("number_of_months")
        val OPERATIONAL_EXPENSE_AVG = floatPreferencesKey("operational_expense_avg")
        val MAX_EXPENSE_AMOUNT = intPreferencesKey("max_expense_amount")
        val MIN_EXPENSE_AMOUNT = intPreferencesKey("min_expense_amount")
        val LAST_ROLLED_MONTH = intPreferencesKey("last_rolled_month")
    }

    val analyticDataFlow: Flow<PersistentAnalyticData> = context.dataStore.data.map { prefs ->
        PersistentAnalyticData (
            monthlyAverageAllTime = prefs[Keys.ROLLING_AVERAGE] ?: 0.0f,
            numMonths = prefs[Keys.MONTH_COUNT] ?: 0,
            operationalExpenseMonthlyAvgAllTime = prefs[Keys.OPERATIONAL_EXPENSE_AVG] ?: 0.0f,
            maxExpenseAmount = prefs[Keys.MAX_EXPENSE_AMOUNT] ?: 10000,
            minExpenseAmount = prefs[Keys.MIN_EXPENSE_AMOUNT] ?: 0
        )
    }

    suspend fun getLastRolledMonth(): Int? = context.dataStore.data.first()[Keys.LAST_ROLLED_MONTH]

    suspend fun addMonthToAverages(monthIndex: Int, monthTotal: Int, operationsTotal: Int) {
        context.dataStore.edit { prefs ->
            val lastRolled = prefs[Keys.LAST_ROLLED_MONTH]
            if (lastRolled != null && monthIndex <= lastRolled) return@edit

            val n = if(lastRolled==null) 0 else prefs[Keys.MONTH_COUNT] ?: 0
            val average = if (lastRolled == null) 0f else prefs[Keys.ROLLING_AVERAGE] ?: 0f
            val operationalAverage = if (lastRolled == null) 0f else prefs[Keys.OPERATIONAL_EXPENSE_AVG] ?: 0f

            prefs[Keys.ROLLING_AVERAGE] = (average * n + monthTotal) / (n + 1)
            prefs[Keys.OPERATIONAL_EXPENSE_AVG] = (operationalAverage *n + operationsTotal) / (n + 1)
            prefs[Keys.MONTH_COUNT] = n + 1
            prefs[Keys.LAST_ROLLED_MONTH] = monthIndex

        }
    }

    suspend fun     updateAnalyticData(newAverage: Float, newMonthCount: Int, newOperationalExpenseAvg: Float) {
        context.dataStore.edit {prefs ->
            prefs[Keys.ROLLING_AVERAGE] = newAverage
            prefs[Keys.MONTH_COUNT] = newMonthCount
            prefs[Keys.OPERATIONAL_EXPENSE_AVG] = newOperationalExpenseAvg
        }
    }
}