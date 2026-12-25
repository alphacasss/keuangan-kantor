package id.zoldy.kantorkeuangan.report

import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.ui.Summary
import java.time.LocalDate
import java.time.YearMonth

data class MonthPoint(val month: YearMonth, val income: Long, val expense: Long)

fun monthlyPoints(all: List<Transaction>, endMonth: YearMonth, count: Int = 6): List<MonthPoint> {
    if (count <= 0) return emptyList()
    return (count - 1 downTo 0).map { offset -> pointFor(all, endMonth.minusMonths(offset.toLong())) }
}

fun yearMonths(all: List<Transaction>, year: Int): List<MonthPoint> =
    (1..12).map { month -> pointFor(all, YearMonth.of(year, month)) }

fun yearSummary(all: List<Transaction>, year: Int): Summary {
    val items = all.filter { LocalDate.ofEpochDay(it.dateEpochDay).year == year }
    return Summary(
        income = items.filter { it.type > 0 }.sumOf { it.amount },
        expense = items.filter { it.type < 0 }.sumOf { it.amount }
    )
}

private fun pointFor(all: List<Transaction>, month: YearMonth): MonthPoint {
    val from = month.atDay(1).toEpochDay()
    val to = month.atEndOfMonth().toEpochDay()
    val items = all.filter { it.dateEpochDay in from..to }
    return MonthPoint(
        month = month,
        income = items.filter { it.type > 0 }.sumOf { it.amount },
        expense = items.filter { it.type < 0 }.sumOf { it.amount }
    )
}
