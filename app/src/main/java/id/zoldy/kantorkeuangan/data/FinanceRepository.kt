package id.zoldy.kantorkeuangan.data

import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

class FinanceRepository(private val dao: FinanceDao) {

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

    suspend fun update(transaction: Transaction) = dao.updateTransaction(transaction)

    suspend fun delete(transaction: Transaction) = dao.delete(transaction)
}
