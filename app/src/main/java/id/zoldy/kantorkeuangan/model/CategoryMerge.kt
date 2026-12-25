package id.zoldy.kantorkeuangan.model

import id.zoldy.kantorkeuangan.data.CustomCategory

fun mergeCategories(custom: List<CustomCategory>): List<Category> {
    val income = incomeCategories + custom.filter { it.type > 0 }.sortedBy { it.createdAt }.map { it.toCategory() }
    val expense = expenseCategories + custom.filter { it.type < 0 }.sortedBy { it.createdAt }.map { it.toCategory() }
    return income + expense
}

fun CustomCategory.toCategory(): Category = Category(categoryKey, label, emoji, colorArgb, type, createdAt)

fun categoryByKey(key: String, categories: List<Category>): Category =
    categories.firstOrNull { it.key == key } ?: Category(key, key, "•", 0xFF475569.toInt())
