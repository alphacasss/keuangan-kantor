package id.zoldy.kantorkeuangan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    /** 1 = pemasukan, -1 = pengeluaran. */
    val type: Int,
    /** Selalu positif, dalam Rupiah. */
    val amount: Long,
    val category: String,
    val note: String,
    val dateEpochDay: Long,
    val createdAt: Long = 0L,
    val receiptFile: String? = null
)
