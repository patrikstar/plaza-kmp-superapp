package io.github.patrikstar.plaza.feature.budget.database

import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

/** Every query of the budget. Flows emit again whenever a table they read changes. */
@Dao
public interface BudgetDao {

    @Query("SELECT * FROM budget WHERE id = ${BudgetEntity.SINGLE_ROW_ID}")
    public fun observeBudget(): Flow<BudgetEntity?>

    @Query("SELECT * FROM budget WHERE id = ${BudgetEntity.SINGLE_ROW_ID}")
    public suspend fun budget(): BudgetEntity?

    /** `-1` when the budget already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertBudget(budget: BudgetEntity): Long

    /**
     * Creates the budget and its preset categories together, or nothing if it exists: two first opens at once
     * can't create it twice.
     */
    @Transaction
    public suspend fun createBudget(budget: BudgetEntity, presets: List<CategoryEntity>) {
        if (insertBudget(budget) == -1L) return
        insertCategories(presets)
    }

    @Query("SELECT * FROM budget_category ORDER BY position, id")
    public fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM budget_category WHERE id = :id")
    public suspend fun category(id: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertCategories(categories: List<CategoryEntity>)

    /** A new custom category goes last and takes the next color. */
    @Transaction
    public suspend fun appendCategory(name: String, monthlyLimitMinor: Long?, colorCount: Int): Long {
        val count = categoryCount()
        return insertCategory(
            CategoryEntity(
                name = name,
                presetKey = null,
                colorIndex = count % colorCount,
                monthlyLimitMinor = monthlyLimitMinor,
                position = (maxPosition() ?: -1) + 1,
            ),
        )
    }

    @Insert
    public suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    public suspend fun updateCategory(category: CategoryEntity): Int

    @Query("SELECT COUNT(*) FROM budget_category")
    public suspend fun categoryCount(): Int

    @Query("SELECT MAX(position) FROM budget_category")
    public suspend fun maxPosition(): Int?

    /** Expenses dated [fromEpochDay]..[toEpochDay], both included, newest first. */
    @Query(
        """
        SELECT * FROM budget_expense
        WHERE date_epoch_day BETWEEN :fromEpochDay AND :toEpochDay
        ORDER BY date_epoch_day DESC, id DESC
        """,
    )
    public fun observeExpenses(fromEpochDay: Long, toEpochDay: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM budget_expense WHERE id = :id")
    public fun observeExpense(id: Long): Flow<ExpenseEntity?>

    @Query("SELECT * FROM budget_expense WHERE id = :id")
    public suspend fun expense(id: Long): ExpenseEntity?

    @Insert
    public suspend fun insertExpense(expense: ExpenseEntity): Long

    /** `-1` for each expense that is already there (same Split pair or bank transaction). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public suspend fun insertExpensesIfAbsent(expenses: List<ExpenseEntity>): List<Long>

    @Update
    public suspend fun updateExpense(expense: ExpenseEntity): Int

    @Query("DELETE FROM budget_expense WHERE id = :id")
    public suspend fun deleteExpense(id: Long): Int

    @Query(
        """
        SELECT split_expense_id FROM budget_expense
        WHERE split_group_id = :groupId AND split_expense_id IS NOT NULL
        """,
    )
    public fun observeSplitExpenseIds(groupId: String): Flow<List<String>>

    @Query(
        """
        SELECT split_group_id, split_expense_id FROM budget_expense
        WHERE split_group_id IS NOT NULL AND split_expense_id IS NOT NULL
        """,
    )
    public fun observeSplitExpenses(): Flow<List<SplitExpenseRow>>

    @Query("SELECT bank_transaction_id FROM budget_expense WHERE bank_transaction_id IS NOT NULL")
    public fun observeBankTransactionIds(): Flow<List<String>>
}

public data class SplitExpenseRow(
    @ColumnInfo(name = "split_group_id") val groupId: String,
    @ColumnInfo(name = "split_expense_id") val expenseId: String,
)
