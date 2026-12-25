package id.zoldy.kantorkeuangan.model

data class Category(
    val key: String,
    val label: String,
    val emoji: String,
    val colorArgb: Int,
    val type: Int = 0,
    val createdAt: Long = 0L
)

val incomeCategories = listOf(
    Category("pendapatan", "Pendapatan", "💰", 0xFF0F766E.toInt(), type = 1),
    Category("hibah", "Hibah & Donasi", "🎁", 0xFF1D4ED8.toInt(), type = 1),
    Category("lainnya_masuk", "Lain-lain", "📦", 0xFF6D28D9.toInt(), type = 1)
)

val expenseCategories = listOf(
    Category("sewa", "Sewa", "🏢", 0xFFC2410C.toInt(), type = -1),
    Category("utilitas", "Utilitas", "💡", 0xFFB45309.toInt(), type = -1),
    Category("perlengkapan", "Perlengkapan", "📎", 0xFF1D4ED8.toInt(), type = -1),
    Category("transport", "Transport", "🛻", 0xFF0E7490.toInt(), type = -1),
    Category("gaji", "Gaji & Bonus", "💸", 0xFFBE123C.toInt(), type = -1),
    Category("lainnya_keluar", "Lain-lain", "🧾", 0xFF475569.toInt(), type = -1)
)

val allCategories = incomeCategories + expenseCategories

fun categoriesFor(type: Int): List<Category> =
    if (type > 0) incomeCategories else expenseCategories

fun categoriesFor(type: Int, categories: List<Category>): List<Category> =
    categories.filter { it.type == type }

fun categoryByKey(key: String): Category =
    allCategories.firstOrNull { it.key == key }
        ?: Category(key, key, "•", 0xFF475569.toInt())
