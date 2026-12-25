package id.zoldy.kantorkeuangan.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthComparisonTest {
    @Test fun `bulan lalu nol menghasilkan null`() {
        assertNull(percentChange(current = 100, previous = 0))
        assertEquals("—", formatChange(null))
    }
    @Test fun `naik dan turun diformat dengan tanda`() {
        assertEquals(50.0, percentChange(current = 150, previous = 100)!!, 0.001)
        assertEquals("+50%", formatChange(50.0))
        assertEquals("-25%", formatChange(-25.0))
        assertEquals("0%", formatChange(0.0))
        assertEquals("0%", formatChange(0.4))
        assertEquals("0%", formatChange(-0.4))
    }
}
