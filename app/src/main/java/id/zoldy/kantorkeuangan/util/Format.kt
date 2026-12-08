package id.zoldy.kantorkeuangan.util

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val idLocale = Locale("id", "ID")

private val rupiahFormat: NumberFormat =
    NumberFormat.getNumberInstance(idLocale).apply {
        maximumFractionDigits = 0
    }

private val fullDateFormatter = DateTimeFormatter.ofPattern("dd MMMM yyyy", idLocale)
private val shortDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", idLocale)
private val numericDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", idLocale)
private val monthFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", idLocale)
private val monthShortFormatter = DateTimeFormatter.ofPattern("MMM yyyy", idLocale)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", idLocale)

fun rupiah(value: Long): String = "Rp " + rupiahFormat.format(value)

fun rupiahShort(value: Long): String {
    if (value >= 1_000_000_000) return "%.1fM".format(Locale.US, value / 1_000_000_000.0)
    if (value >= 1_000_000) return "%.1fjt".format(Locale.US, value / 1_000_000.0)
    if (value >= 1_000) return "%.1frb".format(Locale.US, value / 1_000.0)
    return value.toString()
}

fun tanggal(date: LocalDate): String = date.format(fullDateFormatter)

fun tanggalSingkat(date: LocalDate): String = date.format(shortDateFormatter)

fun tanggalNumeric(date: LocalDate): String = date.format(numericDateFormatter)

fun bulan(ym: YearMonth): String = ym.format(monthFormatter)

fun bulanPendek(ym: YearMonth): String = ym.format(monthShortFormatter)

fun hariIni(): LocalDate = LocalDate.now()

fun bulanIni(): YearMonth = YearMonth.now()

fun waktuSekarang(): String = Instant.now().atZone(ZoneId.systemDefault()).format(timeFormatter)

fun waktu(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(timeFormatter)

fun LocalDate.toEpochDayLong(): Long = toEpochDay()

fun startOfDayMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun LocalDate.minusDaysOrSelf(days: Long): LocalDate = minusDays(days)
