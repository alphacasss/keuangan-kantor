package id.zoldy.kantorkeuangan.util

import kotlin.math.roundToInt

fun percentChange(current: Long, previous: Long): Double? =
    if (previous == 0L) null else (current - previous) * 100.0 / previous

fun formatChange(percent: Double?): String = when {
    percent == null -> "—"
    percent > 0 -> "+${percent.roundToInt()}%"
    else -> "${percent.roundToInt()}%"
}
