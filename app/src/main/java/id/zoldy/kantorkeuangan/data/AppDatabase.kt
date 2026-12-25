package id.zoldy.kantorkeuangan.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Transaction::class, Budget::class, RecurringTransaction::class, CustomCategory::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun financeDao(): FinanceDao

    companion object {
        const val ADD_RECEIPT_COLUMN_SQL = "ALTER TABLE transactions ADD COLUMN receiptFile TEXT"

        const val CREATE_BUDGETS_SQL =
            "CREATE TABLE IF NOT EXISTS budgets (" +
                "category TEXT NOT NULL, monthlyLimit INTEGER NOT NULL, PRIMARY KEY(category))"

        const val CREATE_RECURRING_SQL =
            "CREATE TABLE IF NOT EXISTS recurring (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "type INTEGER NOT NULL, amount INTEGER NOT NULL, category TEXT NOT NULL, " +
                "note TEXT NOT NULL, dayOfMonth INTEGER NOT NULL, lastRunMonth TEXT, " +
                "active INTEGER NOT NULL, createdAt INTEGER NOT NULL)"

        const val CREATE_CUSTOM_CATEGORIES_SQL =
            "CREATE TABLE IF NOT EXISTS custom_categories (" +
                "categoryKey TEXT NOT NULL, label TEXT NOT NULL, emoji TEXT NOT NULL, " +
                "colorArgb INTEGER NOT NULL, type INTEGER NOT NULL, createdAt INTEGER NOT NULL, " +
                "PRIMARY KEY(categoryKey))"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(ADD_RECEIPT_COLUMN_SQL)
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_BUDGETS_SQL)
                db.execSQL(CREATE_RECURRING_SQL)
                db.execSQL(CREATE_CUSTOM_CATEGORIES_SQL)
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "keuangan_kantor.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}
