package id.zoldy.kantorkeuangan.util

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetMathTest {
    @Test fun `status aman di bawah 75 persen`() {
        assertEquals(BudgetStatus.SAFE, budgetStatus(spent = 749, limit = 1000))
    }
    @Test fun `status waspada mulai 75 persen`() {
        assertEquals(BudgetStatus.WARNING, budgetStatus(spent = 750, limit = 1000))
        assertEquals(BudgetStatus.WARNING, budgetStatus(spent = 1000, limit = 1000))
    }
    @Test fun `status lewat saat melebihi limit`() {
        assertEquals(BudgetStatus.OVER, budgetStatus(spent = 1001, limit = 1000))
    }
    @Test fun `limit nol`() {
        assertEquals(BudgetStatus.SAFE, budgetStatus(spent = 0, limit = 0))
        assertEquals(BudgetStatus.OVER, budgetStatus(spent = 1, limit = 0))
        assertEquals(0f, budgetProgress(spent = 500, limit = 0))
    }
    @Test fun `progress dibatasi 0 sampai 1 dan sisa bisa negatif`() {
        assertEquals(0.5f, budgetProgress(spent = 500, limit = 1000))
        assertEquals(1f, budgetProgress(spent = 1500, limit = 1000))
        assertEquals(-500L, budgetRemaining(spent = 1500, limit = 1000))
    }
}
