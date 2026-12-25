package id.zoldy.kantorkeuangan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring")
data class RecurringTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: Int,
    val amount: Long,
    val category: String,
    val note: String,
    val dayOfMonth: Int,
    val lastRunMonth: String?,
    val active: Boolean = true,
    val createdAt: Long = 0L
)
