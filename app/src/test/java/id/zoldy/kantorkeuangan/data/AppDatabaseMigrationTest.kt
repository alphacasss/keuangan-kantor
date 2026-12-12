package id.zoldy.kantorkeuangan.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
