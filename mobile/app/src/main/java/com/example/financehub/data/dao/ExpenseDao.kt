package com.example.financehub.data.dao
import androidx.paging.PagingSource
import androidx.room.*
import com.example.financehub.data.database.Expense
import com.example.financehub.data.database.ExpenseWithTags
import kotlinx.coroutines.flow.Flow


@Dao
interface ExpenseDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: Expense): Long

    @Query("SELECT * FROM expenses ORDER BY expenseID DESC")
    suspend fun getAllExpenses(): List<Expense>


    @Query("SELECT SUM(amount) FROM expenses WHERE year = :year AND month = :month")
    fun getTotalAmountForMonth(year: Int, month: Int): Flow<Int?>

    @Query("SELECT * FROM expenses ORDER BY year DESC, month DESC, date DESC")
    fun getPagedExpenses(): PagingSource<Int, Expense>

    @Transaction
    @Query("SELECT * FROM expenses ORDER BY year DESC, month DESC, date DESC")
    fun getPagedExpensesWithTags(): PagingSource<Int, ExpenseWithTags>

    @Update
    suspend fun updateExpense(expense: Expense)

    @Transaction
    @Query("""
        SELECT * FROM expenses 
        WHERE (year > :startYear OR (year = :startYear AND month > :startMonth) OR (year = :startYear AND month = :startMonth AND date >= :startDay))
        AND (year < :endYear OR (year = :endYear AND month < :endMonth) OR (year = :endYear AND month = :endMonth AND date <= :endDay))
        ORDER BY year DESC, month DESC, date DESC
    """)
    fun getExpensesWithTagsInDateRange(
        startYear: Int, startMonth: Int, startDay: Int,
        endYear: Int, endMonth: Int, endDay: Int
    ): Flow<List<ExpenseWithTags>>

    @Query("""
        SELECT * FROM expenses 
        WHERE (year > :startYear OR (year = :startYear AND month > :startMonth) OR (year = :startYear AND month = :startMonth AND date >= :startDay))
        AND (year < :endYear OR (year = :endYear AND month < :endMonth) OR (year = :endYear AND month = :endMonth AND date <= :endDay))
        ORDER BY year DESC, month DESC, date DESC
    """)
    fun getExpensesInDateRange(
        startYear: Int, startMonth: Int, startDay: Int,
        endYear: Int, endMonth: Int, endDay: Int
    ): Flow<List<ExpenseWithTags>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(parents: List<Expense>)

    @Query("SELECT COALESCE(SUM(e.amount),0) FROM expenses e INNER JOIN expense_tags et ON e.expenseID = et.expenseID WHERE et.tagID = :tagId AND e.month = :month AND e.year = :year")
    suspend fun getSumForTagMonthYear(tagId: Int, month: Int, year: Int): Int

    @Transaction
    @Query("""
SELECT * FROM expenses e
WHERE (:startYear IS NULL OR (e.year > :startYear OR (e.year = :startYear AND (e.month > :startMonth OR (e.month = :startMonth AND e.date >= :startDay)))))
AND (:endYear IS NULL OR (e.year < :endYear OR (e.year = :endYear AND (e.month < :endMonth OR (e.month = :endMonth AND e.date <= :endDay)))))
AND (
    :requiredCount = 0 OR e.expenseID IN (
        SELECT expenseID FROM expense_tags
        WHERE tagID IN (:requiredTagIds)
        GROUP BY expenseID
        HAVING COUNT(DISTINCT tagID) = :requiredCount
    )
)
AND (
    :minAmount IS NULL OR (e.amount > :minAmount)
)
AND (
:maxAmount IS NULL or (e.amount < :maxAmount)
)
ORDER BY year DESC, month DESC, date DESC
""")
    fun getPagedExpensesFiltered(
        startYear: Int?, startMonth: Int?, startDay: Int?,
        endYear: Int?, endMonth: Int?, endDay: Int?,
        minAmount: Int?, maxAmount: Int?,
        requiredTagIds: List<Int>,
        requiredCount: Int
    ): PagingSource<Int, ExpenseWithTags>

    // Sync-related methods
    @Query("SELECT * FROM expenses WHERE pendingSync = 1")
    suspend fun getPendingSyncExpenses(): List<Expense>

    @Query("SELECT * FROM expenses WHERE serverId = :serverId")
    suspend fun getExpenseByServerId(serverId: String): Expense?

    @Query("SELECT * FROM expenses WHERE expenseID = :expenseId")
    suspend fun getExpenseById(expenseId: Int): Expense?

    @Query("DELETE FROM expenses WHERE expenseID = :expenseId")
    suspend fun deleteExpenseById(expenseId: Int)

    @Query("""
        UPDATE expenses 
        SET serverId = :serverId, lastSyncedAt = :lastSyncedAt, pendingSync = :pendingSync, syncOperation = :syncOperation
        WHERE expenseID = :expenseId
    """)
    suspend fun updateSyncMetadata(
        expenseId: Int,
        serverId: String?,
        lastSyncedAt: Long?,
        pendingSync: Boolean,
        syncOperation: String?
    )

    @Query("""
        UPDATE expenses 
        SET title = :title, amount = :amount, year = :year, month = :month, date = :date, 
            updatedAt = :updatedAt, lastSyncedAt = :lastSyncedAt
        WHERE expenseID = :expenseId
    """)
    suspend fun updateFromServer(
        expenseId: Int,
        title: String,
        amount: Int,
        year: Int,
        month: Int,
        date: Int,
        updatedAt: Long,
        lastSyncedAt: Long
    )

    @Query("""
        UPDATE expenses 
        SET pendingSync = 1, syncOperation = :operation, updatedAt = :updatedAt
        WHERE expenseID = :expenseId
    """)
    suspend fun markForSync(expenseId: Int, operation: String, updatedAt: Long)

    @Query("DELETE FROM expenses WHERE createdAt < :cutoffTime")
    suspend fun deleteOldExpenses(cutoffTime: Long)

    @Query("""
        WITH   distinctMonths AS (
        SELECT DISTINCT month, year FROM expenses
        ) SELECT COUNT(*) FROM distinctMonths
    """ )
    suspend fun getMonthCount() : Int

    @Query("""
        WITH MonthlyTotals AS (
    SELECT year, month, SUM(amount) AS monthly_total
    FROM expenses
    GROUP BY year, month
)
SELECT AVG(monthly_total) AS average_monthly_spend
FROM MonthlyTotals;
    """)
    suspend fun  getTotalMonthlyAverage(): Float

    @Query("""
        WITH orderedExpenses AS (
            SELECT *, PERCENT_RANK() OVER(ORDER BY amount) as percentile_bucket FROM expenses WHERE month = :currentMonth AND year = :currentYear
        ), Q3 AS (
        SELECT MAX(amount) as Q3 FROM orderedExpenses WHERE percentile_bucket < 0.75
        ), Q1 AS (
        SELECT MAX(amount) as Q1 FROM orderedExpenses WHERE percentile_bucket < 0.25
        )
        SELECT SUM(amount) FROM orderedExpenses WHERE amount < (SELECT Q3 + 2.5 * (Q3 - Q1) FROM Q3, Q1) 
    """)
    fun getOperationalExpensesForTheMonth(currentMonth: Int, currentYear: Int): Flow<Int>

    @Query("SELECT MIN(year * 12 + month - 1) FROM expenses")
    suspend fun getEarliestMonthIndex(): Int?
}
