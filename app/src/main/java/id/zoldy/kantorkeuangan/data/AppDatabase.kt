package id.zoldy.kantorkeuangan.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Transaction::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun financeDao(): FinanceDao

    companion object {
        const val ADD_RECEIPT_COLUMN_SQL = "ALTER TABLE transactions ADD COLUMN receiptFile TEXT"

        /** Room 2.7.x names these startVersion/endVersion; keep the documented 1 -> 2 aliases. */
        class ReceiptMigration : Migration(1, 2) {
            val fromVersion: Int = startVersion
            val toVersion: Int = endVersion

            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(ADD_RECEIPT_COLUMN_SQL)
            }
        }

        val MIGRATION_1_2 = ReceiptMigration()

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "keuangan_kantor.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}
