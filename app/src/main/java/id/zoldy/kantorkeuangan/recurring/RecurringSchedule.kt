package id.zoldy.kantorkeuangan.recurring

import java.time.LocalDate
import java.time.YearMonth

fun scheduledDate(month: YearMonth, dayOfMonth: Int): LocalDate =
    month.atDay(dayOfMonth.coerceIn(1, month.lengthOfMonth()))

fun initialLastRunMonth(dayOfMonth: Int, today: LocalDate): YearMonth {
    val current = YearMonth.from(today)
    return if (!scheduledDate(current, dayOfMonth).isAfter(today)) current else current.minusMonths(1)
}

fun dueMonths(dayOfMonth: Int, lastRunMonth: YearMonth?, today: LocalDate): List<YearMonth> {
    val current = YearMonth.from(today)
    val start = lastRunMonth?.plusMonths(1) ?: current
    val result = mutableListOf<YearMonth>()
    var month = start
    while (!month.isAfter(current)) {
        if (!scheduledDate(month, dayOfMonth).isAfter(today)) result += month
        month = month.plusMonths(1)
    }
    return result
}
