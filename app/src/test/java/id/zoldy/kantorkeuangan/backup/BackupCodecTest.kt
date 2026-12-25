package id.zoldy.kantorkeuangan.backup

import id.zoldy.kantorkeuangan.data.Budget
import id.zoldy.kantorkeuangan.data.CustomCategory
import id.zoldy.kantorkeuangan.data.RecurringTransaction
import id.zoldy.kantorkeuangan.data.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    private val data = BackupData(
        exportedAt = 123L,
        transactions = listOf(
            Transaction(1, -1, 5000, "transport", "Bensin", 20000, 111, "receipt_a.jpg"),
            Transaction(2, 1, 9000, "pendapatan", "", 20001, 112, null)
        ),
        budgets = listOf(Budget("transport", 100000)),
        recurring = listOf(RecurringTransaction(3, -1, 500000, "sewa", "Kantor", 1, "2026-12", true, 113)),
        customCategories = listOf(CustomCategory("custom_a", "Parkir", "🅿️", 0xFF112233.toInt(), -1, 114))
    )

    @Test fun `encode lalu decode menghasilkan data yang sama`() {
        val decoded = BackupCodec.decode(BackupCodec.encode(data))
        assertNotNull(decoded)
        assertEquals(data, decoded)
    }
    @Test fun `json rusak atau schema salah ditolak`() {
        assertNull(BackupCodec.decode("bukan json"))
        assertNull(BackupCodec.decode("""{"schema":2,"exportedAt":1,"transactions":[],"budgets":[],"recurring":[],"customCategories":[]}"""))
        assertNull(BackupCodec.decode("""{"schema":1}"""))
    }
    @Test fun `daftar kosong tetap valid`() {
        val empty = BackupData(exportedAt = 1, transactions = emptyList(), budgets = emptyList(), recurring = emptyList(), customCategories = emptyList())
        assertEquals(empty, BackupCodec.decode(BackupCodec.encode(empty)))
    }
    @Test fun `nama struk tidak aman ditolak`() {
        assertTrue(BackupCodec.isSafeReceiptName("receipt_a.jpg"))
        assertTrue(BackupCodec.isSafeReceiptName("pending_123.jpg"))
        assertFalse(BackupCodec.isSafeReceiptName(""))
        assertFalse(BackupCodec.isSafeReceiptName("   "))
        assertFalse(BackupCodec.isSafeReceiptName("."))
        assertFalse(BackupCodec.isSafeReceiptName(".."))
        assertFalse(BackupCodec.isSafeReceiptName("../evil.jpg"))
        assertFalse(BackupCodec.isSafeReceiptName("a/b.jpg"))
        assertFalse(BackupCodec.isSafeReceiptName("a\\b.jpg"))
    }
}
