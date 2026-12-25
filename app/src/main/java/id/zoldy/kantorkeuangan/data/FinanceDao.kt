package id.zoldy.kantorkeuangan.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC")
    fun observeAll(): Flow<List<Transaction>>

    @Query(
        "SELECT * FROM transactions " +
            "WHERE dateEpochDay BETWEEN :from AND :to " +
            "ORDER BY dateEpochDay DESC, id DESC"
    )
    fun observeBetween(from: Long, to: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    fun observeById(id: Long): Flow<Transaction?>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC")
    suspend fun getAllTransactionsOnce(): List<Transaction>

    @Insert
    suspend fun insert(transaction: Transaction): Long

    @Insert
    suspend fun insertAllTransactions(items: List<Transaction>)

    @Update
    suspend fun updateTransaction(transaction: Transaction): Int

    @Delete
    suspend fun delete(transaction: Transaction)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    // ---------------------------------------------------------------- Budget

    @Query("SELECT * FROM budgets")
    fun observeBudgets(): Flow<List<Budget>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgetsOnce(): List<Budget>

    @Upsert
    suspend fun upsertBudget(budget: Budget)

    @Query("DELETE FROM budgets WHERE category = :category")
    suspend fun deleteBudget(category: String)

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()

    @Insert
    suspend fun insertAllBudgets(items: List<Budget>)

    // ------------------------------------------------------------- Recurring

    @Query("SELECT * FROM recurring ORDER BY createdAt DESC, id DESC")
    fun observeRecurring(): Flow<List<RecurringTransaction>>

    @Query("SELECT * FROM recurring")
    suspend fun getAllRecurringOnce(): List<RecurringTransaction>

    @Query("SELECT * FROM recurring WHERE active = 1")
    suspend fun activeRecurring(): List<RecurringTransaction>

    @Query("SELECT * FROM recurring WHERE id = :id")
    suspend fun recurringById(id: Long): RecurringTransaction?

    @Query("UPDATE recurring SET lastRunMonth = :month WHERE id = :id AND active = 1")
    suspend fun updateRecurringLastRunMonth(id: Long, month: String): Int

    @Insert
    suspend fun insertRecurring(template: RecurringTransaction): Long

    @Update
    suspend fun updateRecurring(template: RecurringTransaction)

    @Delete
    suspend fun deleteRecurring(template: RecurringTransaction)

    @Query("DELETE FROM recurring")
    suspend fun deleteAllRecurring()

    @Insert
    suspend fun insertAllRecurring(items: List<RecurringTransaction>)

    // ------------------------------------------------------ Custom category

    @Query("SELECT * FROM custom_categories ORDER BY createdAt ASC")
    fun observeCustomCategories(): Flow<List<CustomCategory>>

    @Query("SELECT * FROM custom_categories")
    suspend fun getAllCustomCategoriesOnce(): List<CustomCategory>

    @Insert
    suspend fun insertCustomCategory(category: CustomCategory)

    @Update
    suspend fun updateCustomCategory(category: CustomCategory)

    @Delete
    suspend fun deleteCustomCategory(category: CustomCategory)

    @Query("DELETE FROM custom_categories")
    suspend fun deleteAllCustomCategories()

    @Insert
    suspend fun insertAllCustomCategories(items: List<CustomCategory>)

    @Query("SELECT COUNT(*) FROM transactions WHERE category = :key")
    suspend fun countTransactionsForCategory(key: String): Int

    @Query("SELECT COUNT(*) FROM recurring WHERE category = :key")
    suspend fun countRecurringForCategory(key: String): Int
}
