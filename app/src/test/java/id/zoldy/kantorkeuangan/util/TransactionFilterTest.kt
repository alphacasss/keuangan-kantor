package id.zoldy.kantorkeuangan.util

import id.zoldy.kantorkeuangan.data.Transaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionFilterTest {
    private val tx = Transaction(type = -1, amount = 50000, category = "transport", note = "Bensin mobil", dateEpochDay = 0)
    @Test fun `cocok kategori dan catatan`() {
        assertTrue(matchesQuery(tx, "transport", "Transport"))
        assertTrue(matchesQuery(tx, "bensin", "Transport"))
        assertTrue(matchesQuery(tx, "  ", "Transport"))
    }
    @Test fun `cocok nominal dengan atau tanpa titik`() {
        assertTrue(matchesQuery(tx, "50000", "Transport"))
        assertTrue(matchesQuery(tx, "50.000", "Transport"))
        assertFalse(matchesQuery(tx, "75000", "Transport"))
    }
}
