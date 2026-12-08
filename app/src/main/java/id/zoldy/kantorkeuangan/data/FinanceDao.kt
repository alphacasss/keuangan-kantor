package id.zoldy.kantorkeuangan.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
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

    @Insert
    suspend fun insert(transaction: Transaction): Long

    @Update
    suspend fun updateTransaction(transaction: Transaction): Int

    @Delete
    suspend fun delete(transaction: Transaction)
}
