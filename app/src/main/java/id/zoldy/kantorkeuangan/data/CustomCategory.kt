package id.zoldy.kantorkeuangan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_categories")
data class CustomCategory(
    @PrimaryKey val categoryKey: String,
    val label: String,
    val emoji: String,
    val colorArgb: Int,
    val type: Int,
    val createdAt: Long = 0L
)
