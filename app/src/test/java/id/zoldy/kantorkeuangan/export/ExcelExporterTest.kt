package id.zoldy.kantorkeuangan.export

import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.YearMonth
import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.model.Category
import id.zoldy.kantorkeuangan.model.allCategories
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
            assertEquals("Struk", detail.getRow(3).getCell(7).stringCellValue)
            assertEquals(24 * 256, detail.getColumnWidth(7))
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

    @Test
    fun `foto struk ditanam di baris transaksi`() {
        val dir = Files.createTempDirectory("struk-img").toFile()
        val img = java.awt.image.BufferedImage(40, 30, java.awt.image.BufferedImage.TYPE_INT_RGB)
        javax.imageio.ImageIO.write(img, "jpg", File(dir, "receipt_test.jpg"))
        val data = listOf(tx(1, 1, 10_000, "pendapatan", "Struk", LocalDate.of(2026, 12, 1).toEpochDay())
            .copy(receiptFile = "receipt_test.jpg"))
        val out = ByteArrayOutputStream()
        ExcelExporter.write(out, YearMonth.of(2026, 12), data, dir)
        val wb = XSSFWorkbook(ByteArrayInputStream(out.toByteArray()))
        try {
            assertEquals(1, wb.getSheetAt(2).drawingPatriarch.shapes.size)
            assertEquals(84f, wb.getSheetAt(2).getRow(4).heightInPoints, 0.001f)
        } finally {
            wb.close()
        }
    }

    @Test
    fun `file struk hilang tidak menggagalkan ekspor`() {
        val dir = Files.createTempDirectory("struk-missing").toFile()
        val data = listOf(tx(1, 1, 10_000, "pendapatan", "Struk", LocalDate.of(2026, 12, 1).toEpochDay())
            .copy(receiptFile = "tidak_ada.jpg"))
        val out = ByteArrayOutputStream()
        ExcelExporter.write(out, YearMonth.of(2026, 12), data, dir)
        XSSFWorkbook(ByteArrayInputStream(out.toByteArray())).use { wb ->
            assertEquals(3, wb.numberOfSheets)
        }
    }

    @Test
    fun `file struk rusak diabaikan`() {
        val dir = Files.createTempDirectory("struk-corrupt").toFile()
        File(dir, "receipt_rusak.jpg").writeText("bukan gambar")
        val data = listOf(tx(1, 1, 10_000, "pendapatan", "Struk", LocalDate.of(2026, 12, 1).toEpochDay())
            .copy(receiptFile = "receipt_rusak.jpg"))
        val out = ByteArrayOutputStream()
        ExcelExporter.write(out, YearMonth.of(2026, 12), data, dir)
        XSSFWorkbook(ByteArrayInputStream(out.toByteArray())).use { wb ->
            assertEquals(3, wb.numberOfSheets)
            assertEquals(null, wb.getSheetAt(2).drawingPatriarch)
        }
    }

    @Test
    fun `kategori kustom memakai label di sheet transaksi`() {
        val base = LocalDate.of(2026, 12, 1).toEpochDay()
        val data = listOf(
            tx(1, type = -1, amount = 20_000, category = "custom_parkir", note = "Parkir", day = base)
        )
        val categories = allCategories + Category(
            key = "custom_parkir",
            label = "Parkir",
            emoji = "🅿️",
            colorArgb = 0xFF112233.toInt(),
            type = -1
        )
        val out = ByteArrayOutputStream()
        val tempDir = Files.createTempDirectory("struk-custom").toFile()
        ExcelExporter.write(out, YearMonth.of(2026, 12), data, tempDir, categories = categories)
        XSSFWorkbook(ByteArrayInputStream(out.toByteArray())).use { wb ->
            val detail = wb.getSheetAt(2)
            assertEquals("Parkir", detail.getRow(4).getCell(2).stringCellValue)
            val rekap = wb.getSheetAt(0)
            assertEquals("Parkir", rekap.getRow(10).getCell(2).stringCellValue)
            val kategori = wb.getSheetAt(1)
            assertEquals("Parkir", kategori.getRow(4).getCell(0).stringCellValue)
        }
    }

    private fun write(data: List<Transaction>, month: YearMonth): ByteArray {
        val out = ByteArrayOutputStream()
        val tempDir = Files.createTempDirectory("struk-test").toFile()
        ExcelExporter.write(out, month, data, tempDir)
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
