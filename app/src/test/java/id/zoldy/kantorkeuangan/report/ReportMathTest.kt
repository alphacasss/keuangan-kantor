package id.zoldy.kantorkeuangan.report

import id.zoldy.kantorkeuangan.data.Transaction
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportMathTest {
    private fun tx(type: Int, amount: Long, date: LocalDate) =
        Transaction(type = type, amount = amount, category = "x", note = "", dateEpochDay = date.toEpochDay())

    @Test fun `enam bulan berakhir di bulan terpilih dan bulan kosong tetap ada`() {
        val all = listOf(tx(1, 100, LocalDate.of(2026, 12, 1)), tx(-1, 40, LocalDate.of(2026, 7, 1)))
        val points = monthlyPoints(all, YearMonth.of(2026, 12))
        assertEquals(6, points.size)
        assertEquals(YearMonth.of(2026, 7), points.first().month)
        assertEquals(40L, points.first().expense)
        assertEquals(100L, points.last().income)
        assertEquals(0L, points[1].income)
    }
    @Test fun `laporan tahunan hanya menghitung tahun terpilih`() {
        val all = listOf(
            tx(1, 500, LocalDate.of(2026, 1, 5)),
            tx(-1, 200, LocalDate.of(2026, 3, 5)),
            tx(1, 999, LocalDate.of(2025, 12, 31))
        )
        val summary = yearSummary(all, 2026)
        assertEquals(500L, summary.income)
        assertEquals(200L, summary.expense)
        assertEquals(300L, summary.balance)
        assertEquals(12, yearMonths(all, 2026).size)
        assertEquals(200L, yearMonths(all, 2026)[2].expense)
    }
}
