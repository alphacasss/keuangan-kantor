package id.zoldy.kantorkeuangan.util

import kotlin.math.roundToInt

fun percentChange(current: Long, previous: Long): Double? =
    if (previous == 0L) null else (current - previous) * 100.0 / previous

fun formatChange(percent: Double?): String {
    if (percent == null) return "—"
    val rounded = percent.roundToInt()
    return if (rounded > 0) "+$rounded%" else "$rounded%"
}
