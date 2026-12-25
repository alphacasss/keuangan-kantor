package id.zoldy.kantorkeuangan.export

import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.model.Category
import id.zoldy.kantorkeuangan.model.allCategories
import id.zoldy.kantorkeuangan.model.categoryByKey
import id.zoldy.kantorkeuangan.util.ReceiptStore
import org.apache.poi.ss.usermodel.BorderStyle
import org.apache.poi.ss.util.CellRangeAddress
import org.apache.poi.ss.usermodel.CellStyle
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.ss.usermodel.VerticalAlignment
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.xssf.usermodel.XSSFClientAnchor
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.io.File
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

object ExcelExporter {

    private val locale = Locale("id", "ID")
    private val fullDate = DateTimeFormatter.ofPattern("dd MMMM yyyy", locale)
    private val shortDate = DateTimeFormatter.ofPattern("dd/MM/yyyy", locale)
    private val stamp = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", locale)

    fun write(
        out: OutputStream,
        month: YearMonth,
        all: List<Transaction>,
        receiptsDir: File,
        categories: List<Category> = allCategories
    ) {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        val monthItems = all
            .filter { it.dateEpochDay in from..to }
            .sortedBy { it.dateEpochDay }
        val allSorted = all.sortedWith(compareBy({ it.dateEpochDay }, { it.id }))

        XSSFWorkbook().use { wb ->
            val s = Styles(wb)
            val rekap = wb.createSheet("Rekap")
            writeRekap(wb, s, rekap, month, monthItems, categories)
            val kategori = wb.createSheet("Kategori")
            writeKategori(s, kategori, month, monthItems, categories)
            val detail = wb.createSheet("Transaksi")
            writeDetail(wb, s, detail, allSorted, receiptsDir, categories)

            (wb as XSSFWorkbook).properties.coreProperties.apply {
                setSubjectProperty("Rekap keuangan kantor")
                creator = "Kantor Keuangan"
                description = "Diekspor otomatis dari aplikasi Keuangan Kantor"
            }
            wb.write(out)
        }
    }

    // ---------------------------------------------------------------- Rekap

    private fun writeRekap(
        wb: Workbook,
        s: Styles,
        sheet: org.apache.poi.ss.usermodel.Sheet,
        month: YearMonth,
        items: List<Transaction>,
        categories: List<Category>
    ) {
        sheet.setColumnWidth(0, 5 * 256)
        sheet.setColumnWidth(1, 13 * 256)
        sheet.setColumnWidth(2, 22 * 256)
        sheet.setColumnWidth(3, 15 * 256)
        sheet.setColumnWidth(4, 42 * 256)
        sheet.setColumnWidth(5, 18 * 256)
        sheet.setColumnWidth(6, 18 * 256)

        val income = items.filter { it.type > 0 }.sumOf { it.amount }
        val expense = items.filter { it.type < 0 }.sumOf { it.amount }
        val balance = income - expense

        sheet.addMergedRegion(CellRangeAddress(0, 0, 0, 6))
        val title = sheet.createRow(0).apply { height = 34 }
        title.createCell(0).apply {
            setCellValue("REKAP KEUANGAN KANTOR")
            cellStyle = s.title
        }

        sheet.addMergedRegion(CellRangeAddress(1, 1, 0, 6))
        sheet.createRow(1).createCell(0).apply {
            setCellValue("Periode: ${fullDate.format(month.atDay(1))} - ${fullDate.format(month.atEndOfMonth())}")
            cellStyle = s.subtitle
        }

        sheet.addMergedRegion(CellRangeAddress(2, 2, 0, 6))
        sheet.createRow(2).createCell(0).apply {
            setCellValue(
                "Diekspor: ${stamp.format(Instant.now().atZone(ZoneId.systemDefault()))}   •   ${items.size} transaksi"
            )
            cellStyle = s.small
        }

        sheet.addMergedRegion(CellRangeAddress(4, 4, 0, 4))
        sheet.createRow(4).createCell(0).apply {
            setCellValue("RINGKASAN PERIODE")
            cellStyle = s.section
        }
        sheet.createRow(4).createCell(5).apply {
            setCellValue("Jumlah")
            cellStyle = s.section
        }

        summaryRow(sheet, s, 5, "Total Pemasukan", income, s.amount)
        summaryRow(sheet, s, 6, "Total Pengeluaran", expense, s.amount)
        summaryRow(sheet, s, 7, "Saldo Bersih", balance, s.balance)

        sheet.createRow(8).height = 8

        val headerRow = sheet.createRow(9)
        val headers = listOf("No", "Tanggal", "Kategori", "Jenis", "Keterangan", "Nominal", "Saldo")
        headers.forEachIndexed { index, label ->
            headerRow.createCell(index).apply {
                setCellValue(label)
                cellStyle = s.header
            }
        }
        sheet.createFreezePane(0, 10)
        sheet.setAutoFilter(CellRangeAddress(9, 9 + items.size, 0, 6))

        var running = 0L
        items.forEachIndexed { index, tx ->
            val rowIndex = 10 + index
            val row = sheet.createRow(rowIndex)
            val date = LocalDate.ofEpochDay(tx.dateEpochDay)
            val category = categoryByKey(tx.category, categories)
            val isIncome = tx.type > 0
            running += if (isIncome) tx.amount else -tx.amount

            row.createCell(0).apply {
                setCellValue((index + 1).toDouble())
                cellStyle = s.textCenter
            }
            row.createCell(1).apply {
                setCellValue(date)
                cellStyle = s.date
            }
            row.createCell(2).apply {
                setCellValue(category.label)
                cellStyle = s.text
            }
            row.createCell(3).apply {
                setCellValue(if (isIncome) "Pemasukan" else "Pengeluaran")
                cellStyle = if (isIncome) s.typeIncome else s.typeExpense
            }
            row.createCell(4).apply {
                setCellValue(tx.note.ifBlank { "-" })
                cellStyle = s.text
            }
            row.createCell(5).apply {
                setCellValue(tx.amount.toDouble())
                cellStyle = if (isIncome) s.amountIncome else s.amountExpense
            }
            row.createCell(6).apply {
                setCellValue(running.toDouble())
                cellStyle = s.amount
            }
        }

        val totalRowIndex = 10 + items.size
        val totalRow = sheet.createRow(totalRowIndex)
        sheet.addMergedRegion(CellRangeAddress(totalRowIndex, totalRowIndex, 0, 3))
        totalRow.createCell(0).apply {
            setCellValue("TOTAL")
            cellStyle = s.total
        }
        totalRow.createCell(4).apply {
            setCellValue("${items.size} transaksi")
            cellStyle = s.total
        }
        totalRow.createCell(5).apply {
            setCellValue((items.sumOf { it.amount }).toDouble())
            cellStyle = s.totalAmount
        }
        totalRow.createCell(6).apply {
            setCellValue(balance.toDouble())
            cellStyle = s.totalAmount
        }
    }

    private fun summaryRow(
        sheet: org.apache.poi.ss.usermodel.Sheet,
        s: Styles,
        rowIndex: Int,
        label: String,
        value: Long,
        style: CellStyle
    ) {
        sheet.addMergedRegion(CellRangeAddress(rowIndex, rowIndex, 0, 4))
        val row = sheet.getRow(rowIndex) ?: sheet.createRow(rowIndex)
        row.createCell(0).apply {
            setCellValue(label)
            cellStyle = s.summaryLabel
        }
        row.createCell(5).apply {
            setCellValue(value.toDouble())
            cellStyle = style
        }
    }

    // -------------------------------------------------------------- Kategori

    private fun writeKategori(
        s: Styles,
        sheet: org.apache.poi.ss.usermodel.Sheet,
        month: YearMonth,
        items: List<Transaction>,
        categories: List<Category>
    ) {
        sheet.setColumnWidth(0, 26 * 256)
        sheet.setColumnWidth(1, 16 * 256)
        sheet.setColumnWidth(2, 18 * 256)
        sheet.setColumnWidth(3, 20 * 256)
        sheet.setColumnWidth(4, 14 * 256)

        sheet.addMergedRegion(CellRangeAddress(0, 0, 0, 4))
        sheet.createRow(0).createCell(0).apply {
            setCellValue("RINGKASAN PER KATEGORI")
            cellStyle = s.title
        }
        sheet.addMergedRegion(CellRangeAddress(1, 1, 0, 4))
        sheet.createRow(1).createCell(0).apply {
            setCellValue("Periode: ${fullDate.format(month.atDay(1))} - ${fullDate.format(month.atEndOfMonth())}")
            cellStyle = s.subtitle
        }

        val header = sheet.createRow(3)
        listOf("Kategori", "Jenis", "Total", "Jumlah Transaksi", "Porsi").forEachIndexed { index, label ->
            header.createCell(index).apply {
                setCellValue(label)
                cellStyle = s.header
            }
        }
        sheet.createFreezePane(0, 4)

        val groups = items.groupBy { it.category to it.type }.map { (key, list) ->
            CatGroup(
                category = categoryByKey(key.first, categories),
                type = key.second,
                total = list.sumOf { it.amount },
                count = list.size
            )
        }.sortedWith(compareByDescending<CatGroup> { it.type }.thenByDescending { it.total })

        var incomeTotal = 0L
        var expenseTotal = 0L
        groups.forEach { (_, type, total, _) ->
            if (type > 0) incomeTotal += total else expenseTotal += total
        }

        var rowIndex = 4
        groups.forEach { (category, type, total, count) ->
            val isIncome = type > 0
            val denominator = if (isIncome) incomeTotal else expenseTotal
            val row = sheet.createRow(rowIndex++)
            row.createCell(0).apply {
                setCellValue(category.label)
                cellStyle = s.text
            }
            row.createCell(1).apply {
                setCellValue(if (isIncome) "Pemasukan" else "Pengeluaran")
                cellStyle = if (isIncome) s.typeIncome else s.typeExpense
            }
            row.createCell(2).apply {
                setCellValue(total.toDouble())
                cellStyle = if (isIncome) s.amountIncome else s.amountExpense
            }
            row.createCell(3).apply {
                setCellValue(count.toDouble())
                cellStyle = s.textCenter
            }
            row.createCell(4).apply {
                setCellValue(if (denominator > 0) total.toDouble() / denominator else 0.0)
                cellStyle = s.percent
            }
        }

        val totalRow = sheet.createRow(rowIndex)
        totalRow.createCell(0).apply {
            setCellValue("TOTAL")
            cellStyle = s.total
        }
        totalRow.createCell(1).apply {
            setCellValue("Semua kategori")
            cellStyle = s.total
        }
        totalRow.createCell(2).apply {
            setCellValue((incomeTotal + expenseTotal).toDouble())
            cellStyle = s.totalAmount
        }
        totalRow.createCell(3).apply {
            setCellValue(items.size.toDouble())
            cellStyle = s.total
        }
        totalRow.createCell(4).apply {
            setCellValue(1.0)
            cellStyle = s.percent
        }
    }

    // -------------------------------------------------------------- Transaksi

    private fun writeDetail(
        wb: Workbook,
        s: Styles,
        sheet: org.apache.poi.ss.usermodel.Sheet,
        items: List<Transaction>,
        receiptsDir: File,
        categories: List<Category>
    ) {
        sheet.setColumnWidth(0, 5 * 256)
        sheet.setColumnWidth(1, 13 * 256)
        sheet.setColumnWidth(2, 22 * 256)
        sheet.setColumnWidth(3, 15 * 256)
        sheet.setColumnWidth(4, 42 * 256)
        sheet.setColumnWidth(5, 18 * 256)
        sheet.setColumnWidth(6, 18 * 256)
        sheet.setColumnWidth(7, 24 * 256)

        sheet.addMergedRegion(CellRangeAddress(0, 0, 0, 6))
        sheet.createRow(0).createCell(0).apply {
            setCellValue("DAFTAR TRANSAKSI")
            cellStyle = s.title
        }
        sheet.addMergedRegion(CellRangeAddress(1, 1, 0, 6))
        sheet.createRow(1).createCell(0).apply {
            setCellValue("Seluruh data • ${items.size} transaksi • diekspor ${stamp.format(Instant.now().atZone(ZoneId.systemDefault()))}")
            cellStyle = s.small
        }

        val header = sheet.createRow(3)
        listOf("No", "Tanggal", "Kategori", "Jenis", "Keterangan", "Nominal", "Saldo", "Struk").forEachIndexed { index, label ->
            header.createCell(index).apply {
                setCellValue(label)
                cellStyle = s.header
            }
        }
        sheet.createFreezePane(0, 4)

        var running = 0L
        items.forEachIndexed { index, tx ->
            val row = sheet.createRow(4 + index)
            val isIncome = tx.type > 0
            running += if (isIncome) tx.amount else -tx.amount
            row.createCell(0).apply {
                setCellValue((index + 1).toDouble())
                cellStyle = s.textCenter
            }
            row.createCell(1).apply {
                setCellValue(LocalDate.ofEpochDay(tx.dateEpochDay))
                cellStyle = s.date
            }
            row.createCell(2).apply {
                setCellValue(categoryByKey(tx.category, categories).label)
                cellStyle = s.text
            }
            row.createCell(3).apply {
                setCellValue(if (isIncome) "Pemasukan" else "Pengeluaran")
                cellStyle = if (isIncome) s.typeIncome else s.typeExpense
            }
            row.createCell(4).apply {
                setCellValue(tx.note.ifBlank { "-" })
                cellStyle = s.text
            }
            row.createCell(5).apply {
                setCellValue(tx.amount.toDouble())
                cellStyle = if (isIncome) s.amountIncome else s.amountExpense
            }
            row.createCell(6).apply {
                setCellValue(running.toDouble())
                cellStyle = s.amount
            }

            val receiptName = tx.receiptFile
            if (!receiptName.isNullOrBlank() && !receiptName.contains('/') && !receiptName.contains('\\')) {
                runCatching {
                    val bytes = ReceiptStore.thumbnailBytes(File(receiptsDir, receiptName))
                        ?: return@runCatching
                    val pictureId = wb.addPicture(bytes, Workbook.PICTURE_TYPE_JPEG)
                    val anchor = XSSFClientAnchor(0, 0, 0, 0, 7, row.rowNum, 8, row.rowNum + 1)
                    sheet.createDrawingPatriarch().createPicture(anchor, pictureId)
                    row.heightInPoints = 84f
                }
            }
        }

        val totalRow = sheet.createRow(4 + items.size)
        sheet.addMergedRegion(CellRangeAddress(totalRow.rowNum, totalRow.rowNum, 0, 3))
        totalRow.createCell(0).apply {
            setCellValue("TOTAL")
            cellStyle = s.total
        }
        totalRow.createCell(4).apply {
            setCellValue("${items.size} transaksi")
            cellStyle = s.total
        }
        totalRow.createCell(5).apply {
            setCellValue((items.sumOf { it.amount }).toDouble())
            cellStyle = s.totalAmount
        }
        totalRow.createCell(6).apply {
            setCellValue(running.toDouble())
            cellStyle = s.totalAmount
        }
    }
}

private data class CatGroup(
    val category: Category,
    val type: Int,
    val total: Long,
    val count: Int
)

private class Styles(private val wb: Workbook) {

    private fun style(block: (CellStyle) -> Unit): CellStyle = wb.createCellStyle().apply(block)

    private fun borderAll(s: CellStyle) {
        s.borderTop = BorderStyle.THIN
        s.borderBottom = BorderStyle.THIN
        s.borderLeft = BorderStyle.THIN
        s.borderRight = BorderStyle.THIN
        s.topBorderColor = IndexedColors.GREY_25_PERCENT.index
        s.bottomBorderColor = IndexedColors.GREY_25_PERCENT.index
        s.leftBorderColor = IndexedColors.GREY_25_PERCENT.index
        s.rightBorderColor = IndexedColors.GREY_25_PERCENT.index
    }

    private fun font(bold: Boolean = false, size: Int = 10, color: Short = IndexedColors.BLACK.index): org.apache.poi.ss.usermodel.Font =
        wb.createFont().apply {
            this.bold = bold
            fontHeightInPoints = size.toShort()
            this.color = color
        }

    val title: CellStyle = style {
        it.fillForegroundColor = IndexedColors.DARK_TEAL.index
        it.fillPattern = FillPatternType.SOLID_FOREGROUND
        it.setFont(font(bold = true, size = 16, color = IndexedColors.WHITE.index))
        it.alignment = HorizontalAlignment.CENTER
        it.verticalAlignment = VerticalAlignment.CENTER
    }

    val subtitle: CellStyle = style {
        it.setFont(font(size = 10, color = IndexedColors.GREY_50_PERCENT.index))
        it.alignment = HorizontalAlignment.CENTER
    }

    val small: CellStyle = style {
        it.setFont(font(size = 9, color = IndexedColors.GREY_50_PERCENT.index))
    }

    val section: CellStyle = style {
        it.fillForegroundColor = IndexedColors.LIGHT_TURQUOISE.index
        it.fillPattern = FillPatternType.SOLID_FOREGROUND
        it.setFont(font(bold = true, size = 10, color = IndexedColors.DARK_TEAL.index))
        it.alignment = HorizontalAlignment.LEFT
        it.verticalAlignment = VerticalAlignment.CENTER
        borderAll(it)
    }

    val header: CellStyle = style {
        it.fillForegroundColor = IndexedColors.TEAL.index
        it.fillPattern = FillPatternType.SOLID_FOREGROUND
        it.setFont(font(bold = true, size = 10, color = IndexedColors.WHITE.index))
        it.alignment = HorizontalAlignment.CENTER
        it.verticalAlignment = VerticalAlignment.CENTER
        borderAll(it)
        it.wrapText = true
    }

    val text: CellStyle = style {
        it.setFont(font(size = 10))
        it.verticalAlignment = VerticalAlignment.CENTER
        borderAll(it)
    }

    val textCenter: CellStyle = style {
        it.setFont(font(size = 10))
        it.alignment = HorizontalAlignment.CENTER
        it.verticalAlignment = VerticalAlignment.CENTER
        borderAll(it)
    }

    val date: CellStyle = style {
        it.setFont(font(size = 10))
        it.alignment = HorizontalAlignment.CENTER
        it.verticalAlignment = VerticalAlignment.CENTER
        it.dataFormat = wb.createDataFormat().getFormat("dd/MM/yyyy")
        borderAll(it)
    }

    val amount: CellStyle = style {
        it.setFont(font(size = 10))
        it.alignment = HorizontalAlignment.RIGHT
        it.verticalAlignment = VerticalAlignment.CENTER
        it.dataFormat = wb.createDataFormat().getFormat("Rp #,##0")
        borderAll(it)
    }

    val amountIncome: CellStyle = style {
        it.setFont(font(size = 10, color = IndexedColors.DARK_GREEN.index))
        it.alignment = HorizontalAlignment.RIGHT
        it.verticalAlignment = VerticalAlignment.CENTER
        it.dataFormat = wb.createDataFormat().getFormat("Rp #,##0")
        borderAll(it)
    }

    val amountExpense: CellStyle = style {
        it.setFont(font(size = 10, color = IndexedColors.DARK_RED.index))
        it.alignment = HorizontalAlignment.RIGHT
        it.verticalAlignment = VerticalAlignment.CENTER
        it.dataFormat = wb.createDataFormat().getFormat("Rp #,##0")
        borderAll(it)
    }

    val typeIncome: CellStyle = style {
        it.setFont(font(size = 10, bold = true, color = IndexedColors.DARK_GREEN.index))
        it.verticalAlignment = VerticalAlignment.CENTER
        borderAll(it)
    }

    val typeExpense: CellStyle = style {
        it.setFont(font(size = 10, bold = true, color = IndexedColors.DARK_RED.index))
        it.verticalAlignment = VerticalAlignment.CENTER
        borderAll(it)
    }

    val percent: CellStyle = style {
        it.setFont(font(size = 10))
        it.alignment = HorizontalAlignment.RIGHT
        it.verticalAlignment = VerticalAlignment.CENTER
        it.dataFormat = wb.createDataFormat().getFormat("0.0%")
        borderAll(it)
    }

    val summaryLabel: CellStyle = style {
        it.setFont(font(size = 10, bold = true))
        it.verticalAlignment = VerticalAlignment.CENTER
        borderAll(it)
    }

    val balance: CellStyle = style {
        it.setFont(font(bold = true, size = 10))
        it.alignment = HorizontalAlignment.RIGHT
        it.verticalAlignment = VerticalAlignment.CENTER
        it.dataFormat = wb.createDataFormat().getFormat("Rp #,##0")
        borderAll(it)
    }

    val total: CellStyle = style {
        it.setFont(font(bold = true, size = 10))
        it.verticalAlignment = VerticalAlignment.CENTER
        borderAll(it)
    }

    val totalAmount: CellStyle = style {
        it.setFont(font(bold = true, size = 10))
        it.alignment = HorizontalAlignment.RIGHT
        it.verticalAlignment = VerticalAlignment.CENTER
        it.dataFormat = wb.createDataFormat().getFormat("Rp #,##0")
        borderAll(it)
    }
}
