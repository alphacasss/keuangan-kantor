package id.zoldy.kantorkeuangan.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun `rupiahShort memformat singkatan tanpa suffix ganda`() {
        assertEquals("500", rupiahShort(500))
        assertEquals("1.5rb", rupiahShort(1_500))
        assertEquals("1.5jt", rupiahShort(1_500_000))
        assertEquals("1.5M", rupiahShort(1_500_000_000))
    }
}
