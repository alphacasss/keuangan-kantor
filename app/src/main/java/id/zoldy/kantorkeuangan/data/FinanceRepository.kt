package id.zoldy.kantorkeuangan.data

import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

class FinanceRepository(
    private val dao: FinanceDao,
    private val db: AppDatabase
) {

    fun observeAll(): Flow<List<Transaction>> = dao.observeAll()

    fun observeMonth(yearMonth: YearMonth): Flow<List<Transaction>> {
        val first = yearMonth.atDay(1).toEpochDay()
        val last = yearMonth.atEndOfMonth().toEpochDay()
        return dao.observeBetween(first, last)
    }

    fun observeById(id: Long): Flow<Transaction?> = dao.observeById(id)

    suspend fun add(transaction: Transaction) {
        dao.insert(transaction.copy(id = 0L, createdAt = System.currentTimeMillis()))
    }

    suspend fun addWithId(transaction: Transaction) {
        dao.insert(transaction)
    }

    suspend fun update(transaction: Transaction) = dao.updateTransaction(transaction)

    suspend fun delete(transaction: Transaction) = dao.delete(transaction)

    // ---------------------------------------------------------------- Budget

    fun observeBudgets(): Flow<List<Budget>> = dao.observeBudgets()

    suspend fun saveBudget(budget: Budget) = dao.upsertBudget(budget)

    suspend fun deleteBudget(category: String) = dao.deleteBudget(category)

    // ------------------------------------------------------------- Recurring

    fun observeRecurring(): Flow<List<RecurringTransaction>> = dao.observeRecurring()

    suspend fun activeRecurring(): List<RecurringTransaction> = dao.activeRecurring()

    suspend fun addRecurring(template: RecurringTransaction) {
        dao.insertRecurring(template)
    }

    suspend fun updateRecurring(template: RecurringTransaction) = dao.updateRecurring(template)

    suspend fun deleteRecurring(template: RecurringTransaction) = dao.deleteRecurring(template)

    // ------------------------------------------------------ Custom category

    fun observeCustomCategories(): Flow<List<CustomCategory>> = dao.observeCustomCategories()

    suspend fun addCustomCategory(category: CustomCategory) = dao.insertCustomCategory(category)

    suspend fun updateCustomCategory(category: CustomCategory) = dao.updateCustomCategory(category)

    suspend fun deleteCustomCategory(category: CustomCategory) = dao.deleteCustomCategory(category)

    suspend fun countTransactionsForCategory(key: String): Int = dao.countTransactionsForCategory(key)

    suspend fun countRecurringForCategory(key: String): Int = dao.countRecurringForCategory(key)
}
