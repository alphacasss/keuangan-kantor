package id.zoldy.kantorkeuangan.util

enum class BudgetStatus { SAFE, WARNING, OVER }

fun budgetStatus(spent: Long, limit: Long): BudgetStatus = when {
    limit <= 0L -> if (spent > 0L) BudgetStatus.OVER else BudgetStatus.SAFE
    spent > limit -> BudgetStatus.OVER
    spent.toDouble() / limit.toDouble() >= 0.75 -> BudgetStatus.WARNING
    else -> BudgetStatus.SAFE
}

fun budgetProgress(spent: Long, limit: Long): Float =
    if (limit <= 0L) 0f else (spent.toFloat() / limit.toFloat()).coerceIn(0f, 1f)

fun budgetRemaining(spent: Long, limit: Long): Long = limit - spent
