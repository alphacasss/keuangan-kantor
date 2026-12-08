package id.zoldy.kantorkeuangan.model

data class Category(
    val key: String,
    val label: String,
    val emoji: String,
    val colorArgb: Int
)

val incomeCategories = listOf(
    Category("pendapatan", "Pendapatan", "💰", 0xFF0F766E.toInt()),
    Category("hibah", "Hibah & Donasi", "🎁", 0xFF1D4ED8.toInt()),
    Category("lainnya_masuk", "Lain-lain", "📦", 0xFF6D28D9.toInt())
)

val expenseCategories = listOf(
    Category("sewa", "Sewa", "🏢", 0xFFC2410C.toInt()),
    Category("utilitas", "Utilitas", "💡", 0xFFB45309.toInt()),
    Category("perlengkapan", "Perlengkapan", "📎", 0xFF1D4ED8.toInt()),
    Category("transport", "Transport", "🛻", 0xFF0E7490.toInt()),
    Category("gaji", "Gaji & Bonus", "💸", 0xFFBE123C.toInt()),
    Category("lainnya_keluar", "Lain-lain", "🧾", 0xFF475569.toInt())
)

val allCategories = incomeCategories + expenseCategories

fun categoriesFor(type: Int): List<Category> =
    if (type > 0) incomeCategories else expenseCategories

fun categoryByKey(key: String): Category =
    allCategories.firstOrNull { it.key == key }
        ?: Category(key, key, "•", 0xFF475569.toInt())
