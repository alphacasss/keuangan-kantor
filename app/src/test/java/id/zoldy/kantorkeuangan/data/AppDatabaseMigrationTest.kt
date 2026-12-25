package id.zoldy.kantorkeuangan.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDatabaseMigrationTest {
    @Test fun `migrasi 1 ke 2 menambah kolom receiptFile`() {
        assertEquals(1, AppDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, AppDatabase.MIGRATION_1_2.endVersion)
        assertEquals(
            "ALTER TABLE transactions ADD COLUMN receiptFile TEXT",
            AppDatabase.ADD_RECEIPT_COLUMN_SQL
        )
    }

    @Test fun `transaksi baru tidak punya struk secara default`() {
        val tx = Transaction(type = 1, amount = 1000, category = "pendapatan", note = "", dateEpochDay = 0)
        assertNull(tx.receiptFile)
    }

    @Test fun `migrasi 2 ke 3 membuat tiga tabel baru`() {
        assertEquals(2, AppDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, AppDatabase.MIGRATION_2_3.endVersion)
        assertTrue(AppDatabase.CREATE_BUDGETS_SQL.contains("CREATE TABLE IF NOT EXISTS budgets"))
        assertTrue(AppDatabase.CREATE_BUDGETS_SQL.contains("monthlyLimit INTEGER NOT NULL"))
        assertTrue(AppDatabase.CREATE_RECURRING_SQL.contains("CREATE TABLE IF NOT EXISTS recurring"))
        assertTrue(AppDatabase.CREATE_RECURRING_SQL.contains("lastRunMonth TEXT"))
        assertTrue(AppDatabase.CREATE_CUSTOM_CATEGORIES_SQL.contains("CREATE TABLE IF NOT EXISTS custom_categories"))
        assertTrue(AppDatabase.CREATE_CUSTOM_CATEGORIES_SQL.contains("categoryKey TEXT NOT NULL"))
    }

    @Test fun `template berulang aktif secara default`() {
        val t = RecurringTransaction(type = -1, amount = 1000, category = "sewa", note = "", dayOfMonth = 1, lastRunMonth = null)
        assertTrue(t.active)
        assertEquals(0L, t.id)
    }
}
