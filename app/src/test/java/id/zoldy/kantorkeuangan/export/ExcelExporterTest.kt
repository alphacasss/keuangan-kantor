package id.zoldy.kantorkeuangan.export

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import id.zoldy.kantorkeuangan.data.Transaction
import org.junit.Assert.assertEquals
import org.junit.Test

class ExcelExporterTest {

    @Test
    fun `membuat workbook 3 lembar dengan ringkasan dan total benar`() {
        val base = LocalDate.of(2026, 12, 1).toEpochDay()
        val data = listOf(
            tx(0, type = 1, amount = 150_000, category = "pendapatan", note = "Jasa konsultasi", day = base),
            tx(0, type = -1, amount = 50_000, category = "utilitas", note = "Listrik", day = base + 10),
            tx(0, type = -1, amount = 25_000, category = "transport", note = "Bensin", day = base + 11)
        )

        val bytes = write(data, YearMonth.of(2026, 12))
        val wb = XSSFWorkbook(ByteArrayInputStream(bytes))
        try {
            assertEquals(3, wb.numberOfSheets)
            assertEquals("Rekap", wb.getSheetAt(0).sheetName)
            assertEquals("Kategori", wb.getSheetAt(1).sheetName)
            assertEquals("Transaksi", wb.getSheetAt(2).sheetName)

            val rekap = wb.getSheetAt(0)
            assertEquals("Nominal", rekap.getRow(9).getCell(5).stringCellValue)
            assertEquals(150_000.0, rekap.getRow(5).getCell(5).numericCellValue, 0.001)
            assertEquals(75_000.0, rekap.getRow(6).getCell(5).numericCellValue, 0.001)
            assertEquals(75_000.0, rekap.getRow(7).getCell(5).numericCellValue, 0.001)
            assertEquals(225_000.0, rekap.getRow(13).getCell(5).numericCellValue, 0.001)
            assertEquals(75_000.0, rekap.getRow(13).getCell(6).numericCellValue, 0.001)

            val kategori = wb.getSheetAt(1)
            assertEquals("Kategori", kategori.getRow(3).getCell(0).stringCellValue)
            assertEquals("Pendapatan", kategori.getRow(4).getCell(0).stringCellValue)
            assertEquals(150_000.0, kategori.getRow(4).getCell(2).numericCellValue, 0.001)
            assertEquals(225_000.0, kategori.getRow(7).getCell(2).numericCellValue, 0.001)

            val detail = wb.getSheetAt(2)
            assertEquals("Tanggal", detail.getRow(3).getCell(1).stringCellValue)
            assertEquals(225_000.0, detail.getRow(7).getCell(5).numericCellValue, 0.001)
            assertEquals(75_000.0, detail.getRow(7).getCell(6).numericCellValue, 0.001)
        } finally {
            wb.close()
        }
    }

    @Test
    fun `bulan kosong tetap membuat file valid dengan nol`() {
        val bytes = write(emptyList(), YearMonth.of(2026, 12))
        val wb = XSSFWorkbook(ByteArrayInputStream(bytes))
        try {
            assertEquals(3, wb.numberOfSheets)
            val rekap = wb.getSheetAt(0)
            assertEquals(0.0, rekap.getRow(10).getCell(5).numericCellValue, 0.001)
            assertEquals(0.0, rekap.getRow(10).getCell(6).numericCellValue, 0.001)
            assertEquals(0.0, wb.getSheetAt(1).getRow(4).getCell(2).numericCellValue, 0.001)
            assertEquals(0.0, wb.getSheetAt(2).getRow(4).getCell(5).numericCellValue, 0.001)
        } finally {
            wb.close()
        }
    }

    private fun write(data: List<Transaction>, month: YearMonth): ByteArray {
        val out = ByteArrayOutputStream()
        ExcelExporter.write(out, month, data)
        return out.toByteArray()
    }

    private fun tx(
        id: Long,
        type: Int,
        amount: Long,
        category: String,
        note: String,
        day: Long
    ) = Transaction(
        id = id,
        type = type,
        amount = amount,
        category = category,
        note = note,
        dateEpochDay = day,
        createdAt = 0L
    )
}
