package id.zoldy.kantorkeuangan.model

import id.zoldy.kantorkeuangan.data.CustomCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryMergeTest {
    @Test fun `kategori kustom digabung sesuai tipe dan urutan`() {
        val custom = listOf(
            CustomCategory("custom_b", "Parkir", "🅿️", 0xFF112233.toInt(), -1, createdAt = 2),
            CustomCategory("custom_a", "Bonus", "🏆", 0xFF445566.toInt(), 1, createdAt = 1)
        )
        val merged = mergeCategories(custom)
        assertEquals(incomeCategories.size + expenseCategories.size + 2, merged.size)
        assertTrue(merged.any { it.key == "custom_a" && it.type == 1 })
        assertTrue(merged.any { it.key == "custom_b" && it.type == -1 })
        assertEquals("Parkir", categoryByKey("custom_b", merged).label)
        assertEquals(2L, categoryByKey("custom_b", merged).createdAt)
        assertEquals("custom_x", categoryByKey("custom_x", merged).label)
        assertEquals(1, categoriesFor(-1, merged).count { it.key.startsWith("custom_") })
        assertEquals(1, categoriesFor(1, merged).count { it.key.startsWith("custom_") })
    }
}
