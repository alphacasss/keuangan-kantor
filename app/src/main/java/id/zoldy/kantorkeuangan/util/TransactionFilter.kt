package id.zoldy.kantorkeuangan.util

import id.zoldy.kantorkeuangan.data.Transaction

fun matchesQuery(tx: Transaction, query: String, categoryLabel: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    if (categoryLabel.contains(q, ignoreCase = true)) return true
    if (tx.note.contains(q, ignoreCase = true)) return true
    val digits = q.filter { it.isDigit() }
    return digits.isNotEmpty() && tx.amount.toString().contains(digits)
}
