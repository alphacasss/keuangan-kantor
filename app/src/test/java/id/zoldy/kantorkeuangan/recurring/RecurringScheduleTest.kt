package id.zoldy.kantorkeuangan.recurring

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringScheduleTest {
    @Test fun `tanggal 31 di februari jatuh di hari terakhir`() {
        assertEquals(LocalDate.of(2026, 2, 28), scheduledDate(YearMonth.of(2026, 2), 31))
        assertEquals(LocalDate.of(2028, 2, 29), scheduledDate(YearMonth.of(2028, 2), 31))
    }
    @Test fun `template baru yang tanggalnya sudah lewat mulai bulan depan`() {
        val today = LocalDate.of(2026, 12, 25)
        assertEquals(YearMonth.of(2026, 12), initialLastRunMonth(1, today))
        assertEquals(YearMonth.of(2026, 11), initialLastRunMonth(28, today))
    }
    @Test fun `catch up beberapa bulan termasuk lintas tahun`() {
        val today = LocalDate.of(2027, 2, 15)
        val due = dueMonths(dayOfMonth = 5, lastRunMonth = YearMonth.of(2026, 11), today = today)
        assertEquals(listOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1), YearMonth.of(2027, 2)), due)
    }
    @Test fun `bulan berjalan belum jatuh tempo tidak dibuat`() {
        val today = LocalDate.of(2026, 12, 10)
        val due = dueMonths(dayOfMonth = 25, lastRunMonth = YearMonth.of(2026, 11), today = today)
        assertEquals(emptyList<YearMonth>(), due)
    }
    @Test fun `template yang baru jalan bulan ini tidak dobel`() {
        val today = LocalDate.of(2026, 12, 25)
        val due = dueMonths(dayOfMonth = 1, lastRunMonth = YearMonth.of(2026, 12), today = today)
        assertEquals(emptyList<YearMonth>(), due)
    }
}
