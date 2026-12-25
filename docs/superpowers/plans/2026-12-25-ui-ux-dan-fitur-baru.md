# Upgrade UI/UX dan Fitur Baru Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Merapikan UI/UX dan menambah anggaran bulanan, transaksi berulang, backup/restore, laporan tahunan, kategori kustom, undo hapus, duplikat, dan mode gelap manual ke aplikasi Keuangan Kantor.

**Architecture:** Data baru disimpan di 3 tabel Room (DB v3, migrasi 2→3) dan diakses lewat `FinanceDao`/`FinanceRepository`/`FinanceViewModel`. Semua logika bisnis murni dipisah ke file tanpa import Android agar bisa diuji di JVM. UI Compose menambah tab "Atur" dan beberapa layar baru; `MainScreen` menjadi pemilik snackbar global (undo hapus, notifikasi transaksi berulang) dan dialog update.

**Tech Stack:** Kotlin, Jetpack Compose Material3 (BOM 2024.10.01, material-icons-core), Room 2.7.1, kotlinx-coroutines, org.json, java.util.zip, SharedPreferences, Apache POI 5.2.5.

**Spec:** `docs/superpowers/specs/2026-12-25-ui-ux-dan-fitur-baru-design.md`

## Global Constraints

- Tanpa dependency baru: tidak ada WorkManager, DataStore, Gson, Hilt, atau library baru di `app/build.gradle.kts`.
- `minSdk 26`, `targetSdk 35`, `compileSdk 36`, Kotlin 2.1.21, Compose BOM `2024.10.01`, hanya `material-icons-core` (jangan pakai ikon di luar core; pakai emoji/teks bila ragu).
- Room `2.7.1`, DB `keuangan_kantor.db` naik dari versi 2 ke versi 3 lewat `MIGRATION_2_3`; SQL harus cocok persis dengan entity Room.
- Unit test JVM (`isReturnDefaultValues = true`): logika murni tidak boleh mengimpor Android/Compose. `org.json` tersedia di Android dan test.
- Semua teks UI berbahasa Indonesia, konsisten dengan gaya aplikasi (emoji + MaterialTheme).
- Warna UI dari `MaterialTheme.colorScheme` (aman mode gelap), kecuali kartu saldo yang sudah ada.
- Jangan mengubah mekanisme auto-update, struk, keyboard fix, dan date picker yang sudah berfungsi.
- Build Gradle lambat (10–16 menit): verifikasi per task dengan `.\gradlew.bat compileDebugKotlin` atau test terarah; `.\gradlew.bat test assembleDebug` sekali di akhir.
- Versi akhir rilis: `versionName = "1.3.0"`, `versionCode = 10300`.

## Review Focus

1. **Tanggal 31 di bulan pendek & lintas tahun** — template tanggal 31 di Februari harus jatuh pada hari terakhir bulan itu; catch-up dari Desember ke Januari tidak boleh dobel. Test di `RecurringScheduleTest`.
2. **Restore backup rusak / struk hilang** — JSON tidak valid, schema salah, atau zip tanpa entri struk tidak boleh merusak data lama; transaksi tetap pulih dengan `receiptFile = null`. Test di `BackupCodecTest`; validasi zip di `BackupManager`.
3. **Batas anggaran** — limit 0, pemakaian tepat 75%, tepat 100%, dan lewat 100% harus memberi status yang benar. Test di `BudgetMathTest`.
4. **Duplikat transaksi berstruk** — transaksi duplikat tidak boleh berbagi nama file struk dengan aslinya (harus `receiptFile = null`), agar hapus salah satu tidak menghapus struk yang lain. Dicek manual di Task 9.
5. **Undo hapus** — file struk harus bertahan selama jendela undo dan baru dihapus setelah snackbar selesai; undo setelah restore harus dibersihkan. Dicek manual di Task 9 & 14.
6. **Kategori kustom terhapus saat masih dipakai** — transaksi/template berulang memblokir hapus; anggaran ikut terhapus bila hanya dipakai anggaran. Dicek di Task 12.

---

### Task 1: Data model, migrasi DB v3, DAO, repository

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/data/Budget.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/data/RecurringTransaction.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/data/CustomCategory.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/data/AppDatabase.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/data/FinanceDao.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/data/FinanceRepository.kt`
- Test: `app/src/test/java/id/zoldy/kantorkeuangan/data/AppDatabaseMigrationTest.kt`

**Interfaces:**
- Consumes: `Transaction` (existing), `FinanceDao`, `FinanceRepository`, `AppDatabase`.
- Produces: entity `Budget(category: String, monthlyLimit: Long)`, `RecurringTransaction(id, type, amount, category, note, dayOfMonth, lastRunMonth: String?, active: Boolean = true, createdAt: Long = 0L)`, `CustomCategory(categoryKey, label, emoji, colorArgb, type, createdAt = 0L)`; `AppDatabase.CREATE_BUDGETS_SQL`, `CREATE_RECURRING_SQL`, `CREATE_CUSTOM_CATEGORIES_SQL`, `MIGRATION_2_3`; DAO methods di bawah; `FinanceRepository(dao: FinanceDao, db: AppDatabase)`.

- [ ] **Step 1: Tulis test migrasi yang gagal**

Tambahkan ke `AppDatabaseMigrationTest.kt`:

```kotlin
@Test fun `migrasi 2 ke 3 membuat tiga tabel baru`() {
    assertEquals(2, AppDatabase.MIGRATION_2_3.startVersion)
    assertEquals(3, AppDatabase.MIGRATION_2_3.endVersion)
    assertTrue(AppDatabase.CREATE_BUDGETS_SQL.contains("CREATE TABLE IF NOT EXISTS budgets"))
    assertTrue(AppDatabase.CREATE_BUDGETS_SQL.contains("monthlyLimit INTEGER NOT NULL"))
    assertTrue(AppDatabase.CREATE_RECURRING_SQL.contains("CREATE TABLE IF NOT EXISTS recurring"))
    assertTrue(AppDatabase.CREATE_RECURRING_SQL.contains("lastRunMonth TEXT"))
    assertTrue(AppDatabase.CREATE_CUSTOM_CATEGORIES_SQL.contains("CREATE TABLE IF NOT EXISTS custom_categories"))
    assertTrue(AppDatabase.CREATE_CUSTOM_CATEGORIES_SQL.contains("categoryKey TEXT NOT NULL"))
}

@Test fun `template berulang aktif secara default`() {
    val t = RecurringTransaction(type = -1, amount = 1000, category = "sewa", note = "", dayOfMonth = 1, lastRunMonth = null)
    assertTrue(t.active)
    assertEquals(0L, t.id)
}
```

- [ ] **Step 2: Jalankan test untuk memastikan gagal**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.data.AppDatabaseMigrationTest"`
Expected: FAIL — `MIGRATION_2_3` / `RecurringTransaction` belum ada.

- [ ] **Step 3: Buat entity dan migrasi**

`Budget.kt`:
```kotlin
package id.zoldy.kantorkeuangan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val category: String,
    val monthlyLimit: Long
)
```

`RecurringTransaction.kt`:
```kotlin
package id.zoldy.kantorkeuangan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring")
data class RecurringTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: Int,
    val amount: Long,
    val category: String,
    val note: String,
    val dayOfMonth: Int,
    val lastRunMonth: String?,
    val active: Boolean = true,
    val createdAt: Long = 0L
)
```

`CustomCategory.kt`:
```kotlin
package id.zoldy.kantorkeuangan.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_categories")
data class CustomCategory(
    @PrimaryKey val categoryKey: String,
    val label: String,
    val emoji: String,
    val colorArgb: Int,
    val type: Int,
    val createdAt: Long = 0L
)
```

`AppDatabase.kt`: `@Database(entities = [Transaction::class, Budget::class, RecurringTransaction::class, CustomCategory::class], version = 3, exportSchema = false)`, tambah konstanta SQL persis seperti di spec (bagian 1), `MIGRATION_2_3` yang mengeksekusi ketiganya, dan `.addMigrations(MIGRATION_1_2, MIGRATION_2_3)`.

- [ ] **Step 4: Tambah method DAO & repository**

`FinanceDao.kt` tambahkan (import `androidx.room.Upsert`):
```kotlin
@Query("SELECT * FROM budgets") fun observeBudgets(): Flow<List<Budget>>
@Query("SELECT * FROM budgets") suspend fun getAllBudgetsOnce(): List<Budget>
@Upsert suspend fun upsertBudget(budget: Budget)
@Query("DELETE FROM budgets WHERE category = :category") suspend fun deleteBudget(category: String)
@Query("DELETE FROM budgets") suspend fun deleteAllBudgets()
@Insert suspend fun insertAllBudgets(items: List<Budget>)

@Query("SELECT * FROM recurring ORDER BY createdAt DESC, id DESC") fun observeRecurring(): Flow<List<RecurringTransaction>>
@Query("SELECT * FROM recurring") suspend fun getAllRecurringOnce(): List<RecurringTransaction>
@Query("SELECT * FROM recurring WHERE active = 1") suspend fun activeRecurring(): List<RecurringTransaction>
@Insert suspend fun insertRecurring(template: RecurringTransaction): Long
@Update suspend fun updateRecurring(template: RecurringTransaction)
@Delete suspend fun deleteRecurring(template: RecurringTransaction)
@Query("DELETE FROM recurring") suspend fun deleteAllRecurring()
@Insert suspend fun insertAllRecurring(items: List<RecurringTransaction>)

@Query("SELECT * FROM custom_categories ORDER BY createdAt ASC") fun observeCustomCategories(): Flow<List<CustomCategory>>
@Query("SELECT * FROM custom_categories") suspend fun getAllCustomCategoriesOnce(): List<CustomCategory>
@Insert suspend fun insertCustomCategory(category: CustomCategory)
@Update suspend fun updateCustomCategory(category: CustomCategory)
@Delete suspend fun deleteCustomCategory(category: CustomCategory)
@Query("DELETE FROM custom_categories") suspend fun deleteAllCustomCategories()
@Insert suspend fun insertAllCustomCategories(items: List<CustomCategory>)
@Query("SELECT COUNT(*) FROM transactions WHERE category = :key") suspend fun countTransactionsForCategory(key: String): Int
@Query("SELECT COUNT(*) FROM recurring WHERE category = :key") suspend fun countRecurringForCategory(key: String): Int

@Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, id DESC") suspend fun getAllTransactionsOnce(): List<Transaction>
@Query("DELETE FROM transactions") suspend fun deleteAllTransactions()
@Insert suspend fun insertAllTransactions(items: List<Transaction>)
```

`FinanceRepository.kt`: ubah konstruktor menjadi `class FinanceRepository(private val dao: FinanceDao, private val db: AppDatabase)` (import `androidx.room.withTransaction`, `kotlinx.coroutines.Dispatchers`, `kotlinx.coroutines.withContext`). Tambah:
```kotlin
fun observeBudgets(): Flow<List<Budget>> = dao.observeBudgets()
suspend fun saveBudget(budget: Budget) = dao.upsertBudget(budget)
suspend fun deleteBudget(category: String) = dao.deleteBudget(category)

fun observeRecurring(): Flow<List<RecurringTransaction>> = dao.observeRecurring()
suspend fun activeRecurring(): List<RecurringTransaction> = dao.activeRecurring()
suspend fun addRecurring(template: RecurringTransaction) { dao.insertRecurring(template) }
suspend fun updateRecurring(template: RecurringTransaction) = dao.updateRecurring(template)
suspend fun deleteRecurring(template: RecurringTransaction) = dao.deleteRecurring(template)

fun observeCustomCategories(): Flow<List<CustomCategory>> = dao.observeCustomCategories()
suspend fun addCustomCategory(category: CustomCategory) = dao.insertCustomCategory(category)
suspend fun updateCustomCategory(category: CustomCategory) = dao.updateCustomCategory(category)
suspend fun deleteCustomCategory(category: CustomCategory) = dao.deleteCustomCategory(category)
suspend fun countTransactionsForCategory(key: String): Int = dao.countTransactionsForCategory(key)
suspend fun countRecurringForCategory(key: String): Int = dao.countRecurringForCategory(key)

suspend fun addWithId(transaction: Transaction) { dao.insert(transaction) }
```
(`applyRecurring` ditambahkan di Task 4 setelah `RecurringSchedule.kt` ada.)

- [ ] **Step 5: Jalankan test & kompilasi**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.data.AppDatabaseMigrationTest"` lalu `.\gradlew.bat compileDebugKotlin`
Expected: PASS dan kompilasi sukses.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/data app/src/test/java/id/zoldy/kantorkeuangan/data/AppDatabaseMigrationTest.kt
git commit -m "feat: add budget, recurring, and custom category tables with DB migration 2 to 3"
```

---

### Task 2: Logika murni (anggaran, perbandingan, jadwal berulang, laporan, filter, kategori)

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/model/Category.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/model/CategoryMerge.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/util/BudgetMath.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/util/MonthComparison.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/recurring/RecurringSchedule.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/report/ReportMath.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/util/TransactionFilter.kt`
- Tests: `model/CategoryMergeTest.kt`, `util/BudgetMathTest.kt`, `util/MonthComparisonTest.kt`, `recurring/RecurringScheduleTest.kt`, `report/ReportMathTest.kt`, `util/TransactionFilterTest.kt`

**Interfaces:**
- Consumes: `Transaction`, `CustomCategory`, `Category`, `Summary` (dari `ui/UiComponents.kt`), `incomeCategories`, `expenseCategories`.
- Produces: `Category.type: Int = 0`; `categoriesFor(type: Int, categories: List<Category>): List<Category>`; `mergeCategories(custom): List<Category>`; `categoryByKey(key, categories): Category`; `BudgetStatus`, `budgetStatus`, `budgetProgress`, `budgetRemaining`; `percentChange`, `formatChange`; `scheduledDate`, `initialLastRunMonth`, `dueMonths`; `MonthPoint(month, income, expense)`, `monthlyPoints`, `yearMonths`, `yearSummary`; `matchesQuery(tx, query, categoryLabel)`.

- [ ] **Step 1: Tulis test yang gagal**

`BudgetMathTest.kt`:
```kotlin
package id.zoldy.kantorkeuangan.util

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetMathTest {
    @Test fun `status aman di bawah 75 persen`() {
        assertEquals(BudgetStatus.SAFE, budgetStatus(spent = 749, limit = 1000))
    }
    @Test fun `status waspada mulai 75 persen`() {
        assertEquals(BudgetStatus.WARNING, budgetStatus(spent = 750, limit = 1000))
        assertEquals(BudgetStatus.WARNING, budgetStatus(spent = 1000, limit = 1000))
    }
    @Test fun `status lewat saat melebihi limit`() {
        assertEquals(BudgetStatus.OVER, budgetStatus(spent = 1001, limit = 1000))
    }
    @Test fun `limit nol`() {
        assertEquals(BudgetStatus.SAFE, budgetStatus(spent = 0, limit = 0))
        assertEquals(BudgetStatus.OVER, budgetStatus(spent = 1, limit = 0))
        assertEquals(0f, budgetProgress(spent = 500, limit = 0))
    }
    @Test fun `progress dibatasi 0 sampai 1 dan sisa bisa negatif`() {
        assertEquals(0.5f, budgetProgress(spent = 500, limit = 1000))
        assertEquals(1f, budgetProgress(spent = 1500, limit = 1000))
        assertEquals(-500L, budgetRemaining(spent = 1500, limit = 1000))
    }
}
```

`MonthComparisonTest.kt`:
```kotlin
package id.zoldy.kantorkeuangan.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthComparisonTest {
    @Test fun `bulan lalu nol menghasilkan null`() {
        assertNull(percentChange(current = 100, previous = 0))
        assertEquals("—", formatChange(null))
    }
    @Test fun `naik dan turun diformat dengan tanda`() {
        assertEquals(50.0, percentChange(current = 150, previous = 100)!!, 0.001)
        assertEquals("+50%", formatChange(50.0))
        assertEquals("-25%", formatChange(-25.0))
        assertEquals("0%", formatChange(0.0))
    }
}
```

`RecurringScheduleTest.kt`:
```kotlin
package id.zoldy.kantorkeuangan.recurring

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringScheduleTest {
    @Test fun `tanggal 31 di februari jatuh di hari terakhir`() {
        assertEquals(LocalDate.of(2026, 2, 28), scheduledDate(YearMonth.of(2026, 2), 31))
        assertEquals(LocalDate.of(2028, 2, 29), scheduledDate(YearMonth.of(2028, 2), 31))
    }
    @Test fun `template baru yang tanggalnya sudah lewat mulai bulan depan`() {
        val today = LocalDate.of(2026, 12, 25)
        assertEquals(YearMonth.of(2026, 12), initialLastRunMonth(1, today))
        assertEquals(YearMonth.of(2026, 11), initialLastRunMonth(28, today))
    }
    @Test fun `catch up beberapa bulan termasuk lintas tahun`() {
        val today = LocalDate.of(2027, 2, 15)
        val due = dueMonths(dayOfMonth = 5, lastRunMonth = YearMonth.of(2026, 11), today = today)
        assertEquals(listOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1), YearMonth.of(2027, 2)), due)
    }
    @Test fun `bulan berjalan belum jatuh tempo tidak dibuat`() {
        val today = LocalDate.of(2026, 12, 10)
        val due = dueMonths(dayOfMonth = 25, lastRunMonth = YearMonth.of(2026, 11), today = today)
        assertEquals(emptyList<YearMonth>(), due)
    }
    @Test fun `template yang baru jalan bulan ini tidak dobel`() {
        val today = LocalDate.of(2026, 12, 25)
        val due = dueMonths(dayOfMonth = 1, lastRunMonth = YearMonth.of(2026, 12), today = today)
        assertEquals(emptyList<YearMonth>(), due)
    }
}
```

`ReportMathTest.kt`:
```kotlin
package id.zoldy.kantorkeuangan.report

import id.zoldy.kantorkeuangan.data.Transaction
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportMathTest {
    private fun tx(type: Int, amount: Long, date: LocalDate) =
        Transaction(type = type, amount = amount, category = "x", note = "", dateEpochDay = date.toEpochDay())

    @Test fun `enam bulan berakhir di bulan terpilih dan bulan kosong tetap ada`() {
        val all = listOf(tx(1, 100, LocalDate.of(2026, 12, 1)), tx(-1, 40, LocalDate.of(2026, 7, 1)))
        val points = monthlyPoints(all, YearMonth.of(2026, 12))
        assertEquals(6, points.size)
        assertEquals(YearMonth.of(2026, 7), points.first().month)
        assertEquals(40L, points.first().expense)
        assertEquals(100L, points.last().income)
        assertEquals(0L, points[1].income)
    }
    @Test fun `laporan tahunan hanya menghitung tahun terpilih`() {
        val all = listOf(
            tx(1, 500, LocalDate.of(2026, 1, 5)),
            tx(-1, 200, LocalDate.of(2026, 3, 5)),
            tx(1, 999, LocalDate.of(2025, 12, 31))
        )
        val summary = yearSummary(all, 2026)
        assertEquals(500L, summary.income)
        assertEquals(200L, summary.expense)
        assertEquals(300L, summary.balance)
        assertEquals(12, yearMonths(all, 2026).size)
        assertEquals(200L, yearMonths(all, 2026)[2].expense)
    }
}
```

`TransactionFilterTest.kt`:
```kotlin
package id.zoldy.kantorkeuangan.util

import id.zoldy.kantorkeuangan.data.Transaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionFilterTest {
    private val tx = Transaction(type = -1, amount = 50000, category = "transport", note = "Bensin mobil", dateEpochDay = 0)
    @Test fun `cocok kategori dan catatan`() {
        assertTrue(matchesQuery(tx, "transport", "Transport"))
        assertTrue(matchesQuery(tx, "bensin", "Transport"))
        assertTrue(matchesQuery(tx, "  ", "Transport"))
    }
    @Test fun `cocok nominal dengan atau tanpa titik`() {
        assertTrue(matchesQuery(tx, "50000", "Transport"))
        assertTrue(matchesQuery(tx, "50.000", "Transport"))
        assertFalse(matchesQuery(tx, "75000", "Transport"))
    }
}
```

`CategoryMergeTest.kt`:
```kotlin
package id.zoldy.kantorkeuangan.model

import id.zoldy.kantorkeuangan.data.CustomCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryMergeTest {
    @Test fun `kategori kustom digabung sesuai tipe dan urutan`() {
        val custom = listOf(
            CustomCategory("custom_b", "Parkir", "🅿️", 0xFF112233.toInt(), -1, createdAt = 2),
            CustomCategory("custom_a", "Bonus", "🏆", 0xFF445566.toInt(), 1, createdAt = 1)
        )
        val merged = mergeCategories(custom)
        assertEquals(incomeCategories.size + expenseCategories.size + 2, merged.size)
        assertTrue(merged.any { it.key == "custom_a" && it.type == 1 })
        assertTrue(merged.any { it.key == "custom_b" && it.type == -1 })
        assertEquals("Parkir", categoryByKey("custom_b", merged).label)
        assertEquals("custom_x", categoryByKey("custom_x", merged).label)
        assertEquals(2, categoriesFor(-1, merged).count { it.key.startsWith("custom_") })
    }
}
```

- [ ] **Step 2: Jalankan test untuk memastikan gagal**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.util.BudgetMathTest"`
Expected: FAIL — fungsi belum ada.

- [ ] **Step 3: Implementasikan semua file logika murni**

`Category.kt`: tambah `val type: Int = 0` di `Category`; isi `type = 1` untuk `incomeCategories` dan `type = -1` untuk `expenseCategories`; tambah:
```kotlin
fun categoriesFor(type: Int, categories: List<Category>): List<Category> =
    categories.filter { it.type == type }
```

`CategoryMerge.kt`:
```kotlin
package id.zoldy.kantorkeuangan.model

import id.zoldy.kantorkeuangan.data.CustomCategory

fun mergeCategories(custom: List<CustomCategory>): List<Category> {
    val income = incomeCategories + custom.filter { it.type > 0 }.sortedBy { it.createdAt }.map { it.toCategory() }
    val expense = expenseCategories + custom.filter { it.type < 0 }.sortedBy { it.createdAt }.map { it.toCategory() }
    return income + expense
}

fun CustomCategory.toCategory(): Category = Category(categoryKey, label, emoji, colorArgb, type)

fun categoryByKey(key: String, categories: List<Category>): Category =
    categories.firstOrNull { it.key == key } ?: Category(key, key, "•", 0xFF475569.toInt())
```

`BudgetMath.kt`:
```kotlin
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
```

`MonthComparison.kt`:
```kotlin
package id.zoldy.kantorkeuangan.util

import kotlin.math.roundToInt

fun percentChange(current: Long, previous: Long): Double? =
    if (previous == 0L) null else (current - previous) * 100.0 / previous

fun formatChange(percent: Double?): String = when {
    percent == null -> "—"
    percent > 0 -> "+${percent.roundToInt()}%"
    else -> "${percent.roundToInt()}%"
}
```

`RecurringSchedule.kt`:
```kotlin
package id.zoldy.kantorkeuangan.recurring

import java.time.LocalDate
import java.time.YearMonth

fun scheduledDate(month: YearMonth, dayOfMonth: Int): LocalDate =
    month.atDay(dayOfMonth.coerceIn(1, month.lengthOfMonth()))

fun initialLastRunMonth(dayOfMonth: Int, today: LocalDate): YearMonth =
    if (!scheduledDate(today.yearMonth, dayOfMonth).isAfter(today)) today.yearMonth
    else today.yearMonth.minusMonths(1)

fun dueMonths(dayOfMonth: Int, lastRunMonth: YearMonth?, today: LocalDate): List<YearMonth> {
    val start = lastRunMonth?.plusMonths(1) ?: today.yearMonth
    val result = mutableListOf<YearMonth>()
    var month = start
    while (!month.isAfter(today.yearMonth)) {
        if (!scheduledDate(month, dayOfMonth).isAfter(today)) result += month
        month = month.plusMonths(1)
    }
    return result
}
```

`ReportMath.kt`:
```kotlin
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
```

`TransactionFilter.kt`:
```kotlin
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
```

- [ ] **Step 4: Jalankan semua test logika murni**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.util.*" --tests "id.zoldy.kantorkeuangan.recurring.*" --tests "id.zoldy.kantorkeuangan.report.*" --tests "id.zoldy.kantorkeuangan.model.*"`
Expected: PASS semua.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/model app/src/main/java/id/zoldy/kantorkeuangan/util app/src/main/java/id/zoldy/kantorkeuangan/recurring app/src/main/java/id/zoldy/kantorkeuangan/report app/src/test/java/id/zoldy/kantorkeuangan
git commit -m "feat: add pure logic for budgets, recurring schedule, reports, filters, and category merge"
```

---

### Task 3: BackupCodec (JSON backup murni)

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/backup/BackupCodec.kt`
- Test: `app/src/test/java/id/zoldy/kantorkeuangan/backup/BackupCodecTest.kt`

**Interfaces:**
- Consumes: `Transaction`, `Budget`, `RecurringTransaction`, `CustomCategory`.
- Produces: `data class BackupData(schema: Int = 1, exportedAt: Long, transactions: List<Transaction>, budgets: List<Budget>, recurring: List<RecurringTransaction>, customCategories: List<CustomCategory>)`; `BackupCodec.SCHEMA = 1`; `BackupCodec.encode(data): String`; `BackupCodec.decode(json): BackupData?`.

- [ ] **Step 1: Tulis test yang gagal**

```kotlin
package id.zoldy.kantorkeuangan.backup

import id.zoldy.kantorkeuangan.data.Budget
import id.zoldy.kantorkeuangan.data.CustomCategory
import id.zoldy.kantorkeuangan.data.RecurringTransaction
import id.zoldy.kantorkeuangan.data.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupCodecTest {
    private val data = BackupData(
        exportedAt = 123L,
        transactions = listOf(
            Transaction(1, -1, 5000, "transport", "Bensin", 20000, 111, "receipt_a.jpg"),
            Transaction(2, 1, 9000, "pendapatan", "", 20001, 112, null)
        ),
        budgets = listOf(Budget("transport", 100000)),
        recurring = listOf(RecurringTransaction(3, -1, 500000, "sewa", "Kantor", 1, "2026-12", true, 113)),
        customCategories = listOf(CustomCategory("custom_a", "Parkir", "🅿️", 0xFF112233.toInt(), -1, 114))
    )

    @Test fun `encode lalu decode menghasilkan data yang sama`() {
        val decoded = BackupCodec.decode(BackupCodec.encode(data))
        assertNotNull(decoded)
        assertEquals(data, decoded)
    }
    @Test fun `json rusak atau schema salah ditolak`() {
        assertNull(BackupCodec.decode("bukan json"))
        assertNull(BackupCodec.decode("""{"schema":2,"exportedAt":1,"transactions":[],"budgets":[],"recurring":[],"customCategories":[]}"""))
        assertNull(BackupCodec.decode("""{"schema":1}"""))
    }
    @Test fun `daftar kosong tetap valid`() {
        val empty = BackupData(exportedAt = 1, transactions = emptyList(), budgets = emptyList(), recurring = emptyList(), customCategories = emptyList())
        assertEquals(empty, BackupCodec.decode(BackupCodec.encode(empty)))
    }
}
```

- [ ] **Step 2: Jalankan test untuk memastikan gagal**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.backup.BackupCodecTest"`
Expected: FAIL — `BackupCodec` belum ada.

- [ ] **Step 3: Implementasikan `BackupCodec.kt`**

Pakai `org.json.JSONObject`/`JSONArray`. Key JSON persis seperti spec bagian 10: `schema`, `exportedAt`, `transactions` (`id,type,amount,category,note,dateEpochDay,createdAt,receiptFile`), `budgets` (`category,monthlyLimit`), `recurring` (`id,type,amount,category,note,dayOfMonth,lastRunMonth,active,createdAt`), `customCategories` (`categoryKey,label,emoji,colorArgb,type,createdAt`). `receiptFile` dan `lastRunMonth` ditulis `JSONObject.NULL` bila null dan dibaca `if (o.isNull(k)) null else o.getString(k)`. `decode` membungkus semuanya dalam `try { ... } catch (e: Exception) { null }` dan memeriksa `schema == SCHEMA` serta keberadaan array wajib (`has` + `JSONArray`).

- [ ] **Step 4: Jalankan test**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.backup.BackupCodecTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/backup/BackupCodec.kt app/src/test/java/id/zoldy/kantorkeuangan/backup/BackupCodecTest.kt
git commit -m "feat: add backup JSON codec"
```

---

### Task 4: FinanceViewModel (kategori dinamis, anggaran, berulang, undo hapus, notifikasi)

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/FinanceViewModel.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/data/FinanceRepository.kt`

**Interfaces:**
- Consumes: `FinanceRepository(dao, db)`, `mergeCategories`, `dueMonths`, `initialLastRunMonth`, `scheduledDate`, `YearMonth.parse`.
- Produces: `categories: StateFlow<List<Category>>`, `budgets: StateFlow<List<Budget>>`, `recurring: StateFlow<List<RecurringTransaction>>`, `pendingUndo: StateFlow<Transaction?>`, `notice: StateFlow<String?>`, `clearNotice()`, `deleteWithUndo(tx)`, `undoDelete()`, `commitDelete()`, `clearPendingUndo()`, `runDueRecurring()`, `saveBudget(budget)`, `deleteBudget(category)`, `addRecurring(template)`, `updateRecurring(template)`, `deleteRecurring(template)`, `setRecurringActive(template, active)`, `addCustomCategory(category)`, `updateCustomCategory(category)`, `deleteCustomCategory(category)`, `countTransactionsForCategory(key): Int` (suspend), `countRecurringForCategory(key): Int` (suspend).

- [ ] **Step 1: Implementasikan perubahan ViewModel**

- Tambah `applyRecurring` di `FinanceRepository.kt` (import `id.zoldy.kantorkeuangan.recurring.scheduledDate`):
```kotlin
suspend fun applyRecurring(template: RecurringTransaction, months: List<YearMonth>): Int {
    if (months.isEmpty()) return 0
    val now = System.currentTimeMillis()
    db.withTransaction {
        months.forEach { month ->
            val date = scheduledDate(month, template.dayOfMonth)
            dao.insert(Transaction(type = template.type, amount = template.amount, category = template.category, note = template.note, dateEpochDay = date.toEpochDay(), createdAt = now, receiptFile = null))
        }
        dao.updateRecurring(template.copy(lastRunMonth = months.last().toString()))
    }
    return months.size
}
```
- Konstruktor repo: `private val db = AppDatabase.get(application); private val repo = FinanceRepository(db.financeDao(), db)`.
- Tambah flow:
```kotlin
val categories: StateFlow<List<Category>> = repo.observeCustomCategories()
    .map { mergeCategories(it) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), mergeCategories(emptyList()))
val budgets: StateFlow<List<Budget>> = repo.observeBudgets()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
val recurring: StateFlow<List<RecurringTransaction>> = repo.observeRecurring()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
```
- Undo hapus:
```kotlin
private val _pendingUndo = MutableStateFlow<Transaction?>(null)
val pendingUndo: StateFlow<Transaction?> = _pendingUndo.asStateFlow()
private val _notice = MutableStateFlow<String?>(null)
val notice: StateFlow<String?> = _notice.asStateFlow()
fun clearNotice() { _notice.value = null }

fun deleteWithUndo(transaction: Transaction) {
    viewModelScope.launch {
        commitPendingDelete()
        repo.delete(transaction)
        _pendingUndo.value = transaction
    }
}
fun undoDelete() {
    val tx = _pendingUndo.value ?: return
    _pendingUndo.value = null
    viewModelScope.launch { repo.addWithId(tx) }
}
fun commitDelete() { viewModelScope.launch { commitPendingDelete() } }
fun clearPendingUndo() { viewModelScope.launch { commitPendingDelete() } }
private suspend fun commitPendingDelete() {
    val tx = _pendingUndo.value ?: return
    _pendingUndo.value = null
    receiptStore.delete(tx.receiptFile)
}
```
- Transaksi berulang:
```kotlin
fun runDueRecurring() {
    viewModelScope.launch {
        val created = withContext(Dispatchers.IO) {
            val today = LocalDate.now()
            var count = 0
            repo.activeRecurring().forEach { template ->
                val last = template.lastRunMonth?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                val months = dueMonths(template.dayOfMonth, last, today)
                if (months.isNotEmpty()) count += repo.applyRecurring(template, months)
            }
            count
        }
        if (created > 0) _notice.value = "$created transaksi berulang dicatat"
    }
}
fun addRecurring(template: RecurringTransaction) { viewModelScope.launch { repo.addRecurring(template) } }
fun updateRecurring(template: RecurringTransaction) { viewModelScope.launch { repo.updateRecurring(template) } }
fun deleteRecurring(template: RecurringTransaction) { viewModelScope.launch { repo.deleteRecurring(template) } }
fun setRecurringActive(template: RecurringTransaction, active: Boolean) {
    val updated = if (active && !template.active) {
        template.copy(active = true, lastRunMonth = initialLastRunMonth(template.dayOfMonth, LocalDate.now()).toString())
    } else {
        template.copy(active = active)
    }
    viewModelScope.launch { repo.updateRecurring(updated) }
}
```
- Anggaran & kategori:
```kotlin
fun saveBudget(budget: Budget) { viewModelScope.launch { repo.saveBudget(budget) } }
fun deleteBudget(category: String) { viewModelScope.launch { repo.deleteBudget(category) } }
fun addCustomCategory(category: CustomCategory) { viewModelScope.launch { repo.addCustomCategory(category) } }
fun updateCustomCategory(category: CustomCategory) { viewModelScope.launch { repo.updateCustomCategory(category) } }
fun deleteCustomCategory(category: CustomCategory) {
    viewModelScope.launch {
        repo.deleteBudget(category.categoryKey)
        repo.deleteCustomCategory(category)
    }
}
suspend fun countTransactionsForCategory(key: String): Int = repo.countTransactionsForCategory(key)
suspend fun countRecurringForCategory(key: String): Int = repo.countRecurringForCategory(key)
```
- `delete(transaction)` lama tetap ada (dipakai bila perlu), tapi AddEdit akan memakai `deleteWithUndo`.

- [ ] **Step 2: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/FinanceViewModel.kt app/src/main/java/id/zoldy/kantorkeuangan/data/FinanceRepository.kt
git commit -m "feat: extend FinanceViewModel with budgets, recurring, undo delete, and dynamic categories"
```

---

### Task 5: Mode tema manual + SettingsViewModel + MainActivity

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/theme/ThemeMode.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/SettingsViewModel.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/MainActivity.kt`
- Test: `app/src/test/java/id/zoldy/kantorkeuangan/ui/theme/ThemeModeTest.kt`

**Interfaces:**
- Consumes: `KantorKeuanganTheme`.
- Produces: `enum class ThemeMode { SYSTEM, LIGHT, DARK }`; `resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean`; `SettingsViewModel.themeMode: StateFlow<ThemeMode>`, `setThemeMode(mode: ThemeMode)`.

- [ ] **Step 1: Tulis test yang gagal**

```kotlin
package id.zoldy.kantorkeuangan.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test fun `mode sistem mengikuti tema perangkat`() {
        assertTrue(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = true))
        assertFalse(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = false))
    }
    @Test fun `mode manual mengabaikan tema perangkat`() {
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemDark = true))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemDark = false))
    }
}
```

- [ ] **Step 2: Jalankan test untuk memastikan gagal**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.ui.theme.ThemeModeTest"`
Expected: FAIL.

- [ ] **Step 3: Implementasikan**

`ThemeMode.kt`:
```kotlin
package id.zoldy.kantorkeuangan.ui.theme

enum class ThemeMode { SYSTEM, LIGHT, DARK }

fun resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
```

`SettingsViewModel.kt`:
```kotlin
package id.zoldy.kantorkeuangan.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import id.zoldy.kantorkeuangan.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("app_prefs", android.content.Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(readTheme())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    private fun readTheme(): ThemeMode =
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)

    private companion object { const val KEY_THEME = "theme_mode" }
}
```

`MainActivity.kt`: di dalam `setContent`:
```kotlin
val settingsVm: SettingsViewModel = viewModel()
val themeMode by settingsVm.themeMode.collectAsStateWithLifecycle()
KantorKeuanganTheme(darkTheme = resolveDarkTheme(themeMode, isSystemInDarkTheme())) { ... }
```
(import `androidx.compose.foundation.isSystemInDarkTheme`, `androidx.lifecycle.compose.collectAsStateWithLifecycle`, `androidx.lifecycle.viewmodel.compose.viewModel`, `id.zoldy.kantorkeuangan.ui.theme.resolveDarkTheme`).

- [ ] **Step 4: Jalankan test & kompilasi**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.ui.theme.ThemeModeTest"` lalu `.\gradlew.bat compileDebugKotlin`
Expected: PASS dan kompilasi sukses.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/theme/ThemeMode.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/SettingsViewModel.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/MainActivity.kt app/src/test/java/id/zoldy/kantorkeuangan/ui/theme/ThemeModeTest.kt
git commit -m "feat: add manual theme mode setting"
```

---

### Task 6: MainScreen (4 tab, snackbar global, update dialog) + SettingsScreen + MonthSelector

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/MainScreen.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/SettingsScreen.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/UiComponents.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/Dashboard.kt` (hapus parameter `updateVm` dan kode update dari dashboard)

**Interfaces:**
- Consumes: `SettingsViewModel`, `UpdateViewModel`, `FinanceViewModel`, `resolveDarkTheme`, `ThemeMode`.
- Produces: route `settings`, `budgets`, `recurring`, `recurring/edit?id={id}`, `categories`, `backup`, `report`; `MonthSelector(month, onShift, modifier)` dengan `IconButton`; `SettingsScreen(vm, settingsVm, updateVm, onOpenBudgets, onOpenRecurring, onOpenCategories, onOpenBackup, onOpenReport)`; `DashboardScreen(vm, onAdd, onOpen)`.

- [ ] **Step 1: Perbarui `MonthSelector` di `UiComponents.kt`**

Ganti teks `‹`/`›` dengan `IconButton(onClick = { onShift(-1) }) { Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya") }` dan `KeyboardArrowRight` ("Bulan berikutnya"). Pertahankan teks bulan di tengah (`Modifier.weight(1f)`).

- [ ] **Step 2: Pindahkan dialog update ke `MainScreen`**

- `MainScreen`: tambah `val settingsVm: SettingsViewModel = viewModel()`, `val snackbarHostState = remember { SnackbarHostState() }`, `val context = LocalContext.current`.
- `Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }, ...)`.
- `LaunchedEffect(Unit) { updateVm.checkIfNeeded(); vm.runDueRecurring() }`.
- Pindahkan blok `updateInfo`/`updateMessage`/Toast/`UpdateDialog` dari `DashboardScreen` ke `MainScreen` (kumpulkan `updateVm.available` & `updateVm.message`, tampilkan Toast lalu `updateVm.clearMessage()`).
- Undo hapus: kumpulkan `vm.pendingUndo`; `LaunchedEffect(pendingUndo?.id)` → bila tidak null: `val result = snackbarHostState.showSnackbar("Transaksi dihapus", actionLabel = "Urungkan", duration = SnackbarDuration.Long)`; `if (result == SnackbarResult.ActionPerformed) vm.undoDelete() else vm.commitDelete()`.
- Notifikasi berulang: kumpulkan `vm.notice`; `LaunchedEffect(notice)` → bila tidak null: `snackbarHostState.showSnackbar(notice); vm.clearNotice()`.
- `NAV_ITEMS`: tambah `NavItem("settings", "Atur", Icons.Default.Settings)`.
- Route baru di `NavHost`:
  - `settings` → `SettingsScreen(vm, settingsVm, updateVm, onOpenBudgets = { nav.navigate("budgets") }, onOpenRecurring = { nav.navigate("recurring") }, onOpenCategories = { nav.navigate("categories") }, onOpenBackup = { nav.navigate("backup") }, onOpenReport = { nav.navigate("report") })`
  - `budgets` → `BudgetsScreen(vm, onBack = { nav.popBackStack() })`
  - `recurring` → `RecurringScreen(vm, onBack = { nav.popBackStack() }, onEdit = { id -> nav.navigate(if (id == null) "recurring/edit" else "recurring/edit?id=$id") })`
  - `recurring/edit?id={id}` (arg `LongType`, defaultValue `0L`) → `RecurringEditScreen(vm, templateId = id.takeIf { it != 0L }, onBack = { nav.popBackStack() })`
  - `categories` → `CategoriesScreen(vm, onBack = { nav.popBackStack() })`
  - `backup` → `BackupScreen(vm, onBack = { nav.popBackStack() })`
  - `report` → `ReportScreen(vm, onBack = { nav.popBackStack() })`
  - `dashboard` → `DashboardScreen(vm, onAdd = { nav.navigate("add") }, onOpen = { nav.navigate("edit/${it.id}") })`
  - `transactions` → `TransactionsScreen(...)` (tetap)
  - `export` → `ExportScreen(vm)` (tetap)
- Layar yang belum ada (`BudgetsScreen`, `RecurringScreen`, `RecurringEditScreen`, `CategoriesScreen`, `BackupScreen`, `ReportScreen`) dibuat di task masing-masing; untuk menjaga kompilasi di task ini, buat file stub sementara di task ini lalu isi di task terkait (atau kerjakan task UI berurutan tanpa kompilasi penuh sampai semua ada). **Keputusan:** buat stub minimal di task ini (TopAppBar + judul + tombol kembali) agar `compileDebugKotlin` hijau, lalu task terkait mengganti isinya.

- [ ] **Step 3: Buat `SettingsScreen.kt`**

`Scaffold` + `TopAppBar(title = { Text("Pengaturan") })`. Isi `Column` scroll:
- "Tampilan": 3 `FilterChip` (Ikuti sistem / Terang / Gelap) memanggil `settingsVm.setThemeMode(...)`.
- "Keuangan": baris kartu klik → Anggaran (💰), Transaksi Berulang (🔁), Kategori (🏷️), Laporan Tahunan (📊).
- "Data": baris → Backup & Restore (💾).
- "Aplikasi": `TextButton("Cek update") { updateVm.checkIfNeeded(force = true) }`, `Text("Versi ${BuildConfig.VERSION_NAME}")`, `AutoUpdatePill()`.
Gunakan `SectionTitle` yang sudah ada dan kartu `RoundedCornerShape(20.dp)`.

- [ ] **Step 4: Hapus kode update dari `DashboardScreen`**

Hapus parameter `updateVm`, import update, state `updateInfo`/`updateMessage`, `LaunchedEffect` update, Toast, dan `UpdateDialog` dari `Dashboard.kt`. Hapus juga baris "Versi", "Cek update", "Auto-update", "Diperbarui" dari dashboard (termasuk `lastUpdated`/`updatedText` bila tidak terpakai).

- [ ] **Step 5: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses (dengan stub layar baru).

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui
git commit -m "feat: add settings tab, global snackbar, and update dialog in main screen"
```

---

### Task 7: Dashboard (perbandingan bulan lalu, anggaran, toggle grafik 7 hari/6 bulan, kategori dinamis)

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/Dashboard.kt`

**Interfaces:**
- Consumes: `vm.allTransactions`, `vm.categories`, `vm.budgets`, `percentChange`, `formatChange`, `budgetStatus`, `budgetProgress`, `budgetRemaining`, `monthlyPoints`, `MonthPoint`, `categoryByKey(key, categories)`, `TransactionRow(tx, category, onClick)`.
- Produces: `BalanceCard(summary: Summary, previous: Summary?)`; `MonthlyBarChart(points: List<MonthPoint>, modifier: Modifier = Modifier)`; `TransactionRow(tx: Transaction, category: Category, onClick: () -> Unit)` (dipindah ke signature baru di `Transactions.kt` Task 8 — ubah sekaligus di task ini agar kompilasi tetap jalan).

- [ ] **Step 1: Ubah `TransactionRow` di `Transactions.kt`**

Signature menjadi `fun TransactionRow(tx: Transaction, category: Category, onClick: () -> Unit)`; hapus `val category = categoryByKey(tx.category)` di dalamnya. Perbarui pemanggil di `Transactions.kt` (sementara `categoryByKey(tx.category)` dulu; Task 8 mengganti ke daftar dinamis) dan `Dashboard.kt`.

- [ ] **Step 2: Perbarui Dashboard**

- Kumpulkan `allTransactions`, `categories`, `budgets` via `collectAsStateWithLifecycle`.
- `previousSummary = remember(allTransactions, month) { summarize(allTransactions.filter { LocalDate.ofEpochDay(it.dateEpochDay) in month.minusMonths(1).atDay(1).toEpochDay()..month.minusMonths(1).atEndOfMonth().toEpochDay() }) }`.
- `BalanceCard(summary, previousSummary)`: di bawah baris "Catatan" tambah teks perbandingan: "Pemasukan ${formatChange(percentChange(summary.income, previous.income))} · Pengeluaran ${formatChange(percentChange(summary.expense, previous.expense))} dari bulan lalu"; bila `previous.income == 0L && previous.expense == 0L` tampil "Belum ada data bulan lalu".
- **Anggaran**: setelah BalanceCard, bila `budgets.isNotEmpty()`: `SectionTitle("Anggaran", subtitle = bulan(month))`; hitung `spentByCategory = txs.filter { it.type < 0 }.groupBy { it.category }.mapValues { it.value.sumOf { t -> t.amount } }`; tampilkan banner error bila ada `budgetStatus(spent, limit) == OVER` ("⚠️ N kategori melewati anggaran"); untuk tiap budget (urutkan sesuai urutan kategori di `categories`) tampilkan kartu: emoji + label, "Rp spent dari Rp limit", `LinearProgressIndicator(progress = { budgetProgress(spent, limit) })` dengan warna `when(status) { SAFE -> financeColors().income; WARNING -> Color(0xFFD97706); OVER -> MaterialTheme.colorScheme.error }`, dan teks "Sisa Rp X" atau "Lewat Rp X" (pakai `rupiah`).
- **Grafik**: state `var chartMode by rememberSaveable { mutableStateOf(0) }`; di kartu grafik tambah `Row` dua `FilterChip` "7 hari" / "6 bulan". Mode 0 → `MiniBarChart(chartDays)`; mode 1 → `MonthlyBarChart(monthlyPoints(allTransactions, month))` + legenda yang sama.
- `MonthlyBarChart`: Canvas tinggi 140dp, batang pemasukan/pengeluaran per bulan (gaya sama dengan `MiniBarChart`), label bawah `bulanPendek(point.month)` (mis. "Des 26" — ambil 3 huruf pertama bulan + 2 digit tahun, atau `bulanPendek` langsung bila muat).
- `categoryRows` & `recent`: lookup kategori dengan `categoryByKey(key, categories)`; `TransactionRow(tx, categoryByKey(tx.category, categories), onClick)`.
- Kartu lebih lega: `BalanceCard` padding 20dp, `CategoryRowCard` padding 14dp.

- [ ] **Step 3: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/Dashboard.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/Transactions.kt
git commit -m "feat: upgrade dashboard with budget progress, month comparison, and 6-month chart"
```

---

### Task 8: Transaksi (cari nominal + kategori dinamis)

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/Transactions.kt`

**Interfaces:**
- Consumes: `matchesQuery`, `vm.categories`, `categoryByKey(key, categories)`, `TransactionRow(tx, category, onClick)`.
- Produces: `TransactionsScreen(vm, onAdd, onOpen)` (signature tetap).

- [ ] **Step 1: Implementasikan**

- Kumpulkan `val categories by vm.categories.collectAsStateWithLifecycle()`.
- `filtered`: `matchesQuery(tx, query, categoryByKey(tx.category, categories).label)`.
- `TransactionRow(tx = entry.transaction, category = categoryByKey(entry.transaction.category, categories), onClick = ...)`.
- Placeholder pencarian: "Cari kategori, catatan, atau nominal".

- [ ] **Step 2: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/Transactions.kt
git commit -m "feat: search transactions by amount and use dynamic categories"
```

---

### Task 9: AddEdit (konfirmasi hapus + undo, duplikat, kategori dinamis)

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/AddEdit.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/UiComponents.kt` (pindahkan `TypeCard` & `CategoryCard` ke sini agar bisa dipakai ulang)

**Interfaces:**
- Consumes: `vm.categories`, `categoriesFor(type, categories)`, `vm.deleteWithUndo(tx)`, `vm.pendingUndo`, `TypeCard`, `CategoryCard`.
- Produces: `AddEditScreen(vm, transactionId: Long?, duplicateId: Long? = null, onBack, onSaved, onDuplicate: (Long) -> Unit)`; `TypeCard(...)` dan `CategoryCard(...)` publik di `UiComponents.kt`.

- [ ] **Step 1: Pindahkan `TypeCard` & `CategoryCard` ke `UiComponents.kt`**

Salin kedua composable dari `AddEdit.kt` ke `UiComponents.kt` sebagai fungsi publik (hapus `private`), lalu hapus dari `AddEdit.kt`. Import yang dibutuhkan di `UiComponents.kt`: `Card`, `CardDefaults`, `RoundedCornerShape`, `Column`, `Arrangement`, `Alignment`, `height`, `TextAlign`, `TextOverflow`, `Category`.

- [ ] **Step 2: Kategori dinamis**

- Kumpulkan `val categories by vm.categories.collectAsStateWithLifecycle()`.
- Ganti `categoriesFor(type)` → `categoriesFor(type, categories)`.
- Saat ganti jenis, pilih kategori pertama dari `categoriesFor(type, categories)` (bukan hardcode "pendapatan"/"sewa").

- [ ] **Step 3: Hapus dengan konfirmasi + undo**

- State `var showDeleteConfirm by remember { mutableStateOf(false) }`.
- Tombol "Hapus" → `showDeleteConfirm = true`.
- `AlertDialog` konfirmasi: title "Hapus transaksi ini?", text "Transaksi akan dihapus. Kamu bisa membatalkannya lewat tombol Urungkan.", confirm "Hapus" → `current?.let { vm.deleteWithUndo(it) }; onSaved()`, dismiss "Batal".
- Jangan memanggil `vm.delete` langsung.

- [ ] **Step 4: Duplikat**

- Parameter baru `duplicateId: Long? = null`, `onDuplicate: (Long) -> Unit`.
- `val sourceId = transactionId ?: duplicateId`; `produceState` memakai `sourceId` (bila null tidak collect). `loaded` awal = `sourceId == null`.
- `isEdit = transactionId != null`; `isDuplicate = duplicateId != null`.
- `LaunchedEffect(editTx?.id)`: untuk edit seperti sekarang; untuk duplicate: `type = tx.type; amountText = tx.amount.toString(); categoryKey = tx.category; note = tx.note; dateDay = LocalDate.now().toEpochDay(); receiptFile = null; pendingName = null; receiptRemoved = false; loadedId = tx.id`.
- Judul: `if (isEdit) "Edit Transaksi" else if (isDuplicate) "Duplikat Transaksi" else "Transaksi Baru"`.
- `TopAppBar(actions = { if (isEdit && current != null) { TextButton(onClick = { onDuplicate(current.id) }) { Text("Duplikat") } } })`.
- `performSave()`: `val original = if (isEdit) editTx else null`; `toSave` memakai `id = original?.id ?: 0L`, `createdAt = original?.createdAt ?: System.currentTimeMillis()`, `receiptFile = finalName` (untuk duplicate `receiptFile`/`pendingName` null sehingga `finalName` null). `val write = if (original == null) vm.add(toSave) else vm.update(toSave)`.

- [ ] **Step 5: Sambungkan route duplikat di `MainScreen.kt`**

- Tambah route `add?duplicateId={duplicateId}` (arg `LongType`, defaultValue `0L`) → `AddEditScreen(vm, transactionId = null, duplicateId = duplicateId.takeIf { it != 0L }, onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() }, onDuplicate = { nav.navigate("add?duplicateId=$it") })`.
- Route `edit/{id}` → tambah `onDuplicate = { nav.navigate("add?duplicateId=$it") }`.

- [ ] **Step 6: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/AddEdit.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/UiComponents.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/MainScreen.kt
git commit -m "feat: add delete confirmation with undo and duplicate transaction"
```

---

### Task 10: Layar Anggaran

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/BudgetsScreen.kt`

**Interfaces:**
- Consumes: `vm.budgets`, `vm.categories`, `vm.saveBudget(Budget)`, `vm.deleteBudget(String)`, `rupiah`.
- Produces: `BudgetsScreen(vm: FinanceViewModel, onBack: () -> Unit)`.

- [ ] **Step 1: Implementasikan `BudgetsScreen.kt`**

- `Scaffold` + `TopAppBar(title = { Text("Anggaran Bulanan") }, navigationIcon = IconButton(onBack) { Icon(Icons.Default.ArrowBack, "Kembali") })`.
- Teks penjelasan: "Batas pengeluaran per kategori setiap bulan. Berlaku untuk semua bulan."
- Daftar `categories.filter { it.type < 0 }`; tiap baris kartu: emoji + label, limit (`rupiah(limit)` atau "Belum diatur"), klik membuka dialog.
- Dialog state `var editing by remember { mutableStateOf<Category?>(null) }`, `var amountText by remember { mutableStateOf("") }`:
  - `AlertDialog` title "Anggaran ${category.label}", `OutlinedTextField` angka (filter digit, `KeyboardType.Number`), tombol dismiss "Batal", confirm "Simpan" (enabled bila amount > 0) → `vm.saveBudget(Budget(category.key, amount))`, dan `TextButton("Hapus")` bila budget sudah ada → `vm.deleteBudget(category.key)`.
- Kumpulkan `budgets` → `val budgetMap = remember(budgets) { budgets.associateBy { it.category } }`.

- [ ] **Step 2: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/BudgetsScreen.kt
git commit -m "feat: add monthly budget screen"
```

---

### Task 11: Layar Transaksi Berulang

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/RecurringScreen.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/RecurringEditScreen.kt`

**Interfaces:**
- Consumes: `vm.recurring`, `vm.categories`, `vm.addRecurring`, `vm.updateRecurring`, `vm.deleteRecurring`, `vm.setRecurringActive`, `initialLastRunMonth`, `TypeCard`, `CategoryCard`, `categoriesFor(type, categories)`.
- Produces: `RecurringScreen(vm, onBack, onEdit: (Long?) -> Unit)`; `RecurringEditScreen(vm, templateId: Long?, onBack)`.

- [ ] **Step 1: Implementasikan `RecurringScreen.kt`**

- `Scaffold` + `TopAppBar("Transaksi Berulang")` + FAB `Icons.Default.Add` → `onEdit(null)`.
- Kumpulkan `recurring`, `categories`. Bila kosong → `EmptyState(title = "Belum ada transaksi berulang", subtitle = "Simpan template untuk sewa, gaji, atau tagihan bulanan agar tercatat otomatis.", buttonText = "Tambah template", onAdd = { onEdit(null) })`.
- Tiap template kartu: emoji + label kategori (`categoryByKey(template.category, categories)`), nominal (`rupiah`), catatan atau "Tanpa catatan", "Setiap tanggal ${template.dayOfMonth}", `Switch(checked = template.active, onCheckedChange = { vm.setRecurringActive(template, it) })`, klik kartu → `onEdit(template.id)`.

- [ ] **Step 2: Implementasikan `RecurringEditScreen.kt`**

- `Scaffold` + `TopAppBar(title = if (templateId == null) "Template Baru" else "Edit Template", navigationIcon = back)`.
- State: `type`, `amountText`, `categoryKey`, `note`, `dayText`, `active`; `var loaded by remember { mutableStateOf(templateId == null) }`.
- Bila `templateId != null`: cari template dari `vm.recurring` (collect) via `LaunchedEffect(recurring, templateId)`; prefill sekali (`loaded`).
- Form: `FieldLabel` (bisa disalin lokal atau jadikan publik di `AddEdit.kt` — pilih: buat `FieldLabel` publik di `UiComponents.kt` dan hapus dari `AddEdit.kt`), `TypeCard` Pemasukan/Pengeluaran, `OutlinedTextField` Nominal (digit), `CategoryCard` grid 2 kolom dari `categoriesFor(type, categories)`, `OutlinedTextField` Keterangan, `OutlinedTextField` Tanggal (digit, maks 2, validasi 1..31), `Row` "Aktif" + `Switch`.
- Validasi: amount > 0, categoryKey tidak kosong, day in 1..31; error text bila gagal.
- Simpan: bila baru → `RecurringTransaction(type, amount, categoryKey, note.trim(), day, lastRunMonth = initialLastRunMonth(day, LocalDate.now()).toString(), active = active, createdAt = System.currentTimeMillis())` → `vm.addRecurring`; bila edit → `template.copy(type=..., amount=..., category=..., note=..., dayOfMonth=day, active=active)` (jangan ubah `lastRunMonth`/`createdAt`) → `vm.updateRecurring`; lalu `onBack()`.
- Mode edit: tombol "Hapus" dengan `AlertDialog` konfirmasi → `vm.deleteRecurring(template)` → `onBack()`.

- [ ] **Step 3: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/RecurringScreen.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/RecurringEditScreen.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/UiComponents.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/AddEdit.kt
git commit -m "feat: add recurring transaction templates and editor"
```

---

### Task 12: Layar Kategori Kustom

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/CategoriesScreen.kt`

**Interfaces:**
- Consumes: `vm.categories`, `vm.addCustomCategory`, `vm.updateCustomCategory`, `vm.deleteCustomCategory`, `vm.countTransactionsForCategory`, `vm.countRecurringForCategory`, `CustomCategory`, `incomeCategories`, `expenseCategories`.
- Produces: `CategoriesScreen(vm: FinanceViewModel, onBack: () -> Unit)`.

- [ ] **Step 1: Implementasikan `CategoriesScreen.kt`**

- `Scaffold` + `TopAppBar("Kategori")` + `SnackbarHost` + FAB tambah.
- State `var tab by rememberSaveable { mutableIntStateOf(1) }` (1 = Pemasukan, -1 = Pengeluaran); dua `FilterChip` "Pemasukan" / "Pengeluaran".
- Daftar: kategori bawaan (`incomeCategories`/`expenseCategories`) dengan label kecil "Bawaan"; lalu kategori kustom dari `vm.categories.filter { it.type == tab && it.key.startsWith("custom_") }` dengan tombol edit & hapus (pakai `IconButton` `Icons.Default.Edit` / `Icons.Default.Delete` — verifikasi ada di core; jika tidak, pakai `TextButton("Edit")` / `TextButton("Hapus")`).
- Dialog tambah/edit: `var editing by remember { mutableStateOf<CustomCategory?>(null) }`, `var showDialog by remember { mutableStateOf(false) }`, `var label by ...`, `var emoji by ...`, `var color by ...`, `var dialogType by ...`.
  - Preset emoji: `listOf("📁","🛒","🍽️","☕","🏠","🚗","📱","💻","🧾","🎓","🏥","🎉","🔧","✈️","📦","💡")`.
  - Preset warna (ARGB Int): `listOf(0xFF0F766E, 0xFF1D4ED8, 0xFF6D28D9, 0xFFC2410C, 0xFFB45309, 0xFFBE123C, 0xFF0E7490, 0xFF475569).map { it.toInt() }`.
  - Field: Jenis (hanya saat tambah), Nama (wajib, maks 30), pilihan emoji (grid/chips), pilihan warna (lingkaran).
  - Simpan: baru → `CustomCategory("custom_" + UUID.randomUUID(), label.trim(), emoji, color, dialogType, System.currentTimeMillis())` → `vm.addCustomCategory`; edit → `editing.copy(label=..., emoji=..., colorArgb=...)` → `vm.updateCustomCategory`.
- Hapus kustom: di `scope.launch` hitung `txCount = vm.countTransactionsForCategory(key)` dan `recCount = vm.countRecurringForCategory(key)`; bila `txCount > 0` → snackbar "Kategori masih dipakai $txCount transaksi"; bila `recCount > 0` → snackbar "Kategori masih dipakai transaksi berulang"; selain itu → `vm.deleteCustomCategory(category)` (anggaran ikut terhapus di ViewModel).

- [ ] **Step 2: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/CategoriesScreen.kt
git commit -m "feat: add custom category management screen"
```

---

### Task 13: Layar Laporan Tahunan

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/ReportScreen.kt`

**Interfaces:**
- Consumes: `vm.allTransactions`, `vm.categories`, `yearSummary`, `yearMonths`, `MonthPoint`, `CategoryRow`, `CategoryRowCard`, `rupiah`, `rupiahShort`, `bulanPendek`.
- Produces: `ReportScreen(vm: FinanceViewModel, onBack: () -> Unit)`.

- [ ] **Step 1: Implementasikan `ReportScreen.kt`**

- `Scaffold` + `TopAppBar("Laporan Tahunan")` + back.
- State `var year by rememberSaveable { mutableIntStateOf(LocalDate.now().year) }`; pemilih tahun dengan `IconButton` panah kiri/kanan dan teks tahun di tengah.
- Kumpulkan `allTransactions`, `categories`.
- Ringkasan: `yearSummary(all, year)` → kartu dengan Pemasukan, Pengeluaran, Saldo (`rupiah`).
- Grafik batang 12 bulan: Canvas tinggi 140dp dari `yearMonths(all, year)`, batang pemasukan/pengeluaran, label bawah 3 huruf bulan (`point.month.month.getDisplayName(TextStyle.SHORT, Locale("id","ID")).take(3)`).
- Daftar 12 bulan: baris `bulanPendek(point.month)` (tanpa tahun, mis. "Jan"), pemasukan, pengeluaran, saldo (warna hijau/merah sesuai tanda).
- Ringkasan kategori setahun: `all.filter { LocalDate.ofEpochDay(it.dateEpochDay).year == year }.groupBy { it.category to it.type }` → `CategoryRow(categoryByKey(key.first, categories), key.second, total, count)` diurutkan total menurun → `CategoryRowCard(row, maxTotal)`.
- Bungkus `Column` dengan `verticalScroll`.

- [ ] **Step 2: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/ReportScreen.kt
git commit -m "feat: add yearly report screen"
```

---

### Task 14: BackupManager, helper ReceiptStore, dan BackupScreen

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/util/ReceiptStore.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/backup/BackupManager.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/BackupScreen.kt`

**Interfaces:**
- Consumes: `BackupCodec`, `BackupData`, `AppDatabase`, `ReceiptStore`, `initialLastRunMonth`, `vm.clearPendingUndo()`.
- Produces: `ReceiptStore.allFiles(): List<File>`, `clearAll()`, `writeBytes(name: String, bytes: ByteArray): Boolean`; `BackupManager(context, db, receiptStore)` dengan `data class RestoreResult(val transactions: Int, val missingReceipts: Int)`, `suspend fun exportTo(uri: Uri): Boolean`, `suspend fun importFrom(uri: Uri): RestoreResult?`; `BackupScreen(vm, onBack)`.

- [ ] **Step 1: Tambah helper `ReceiptStore`**

```kotlin
fun allFiles(): List<File> = receiptsDir.listFiles()?.filter { it.isFile } ?: emptyList()
fun clearAll() { allFiles().forEach { it.delete() } }
fun writeBytes(name: String, bytes: ByteArray): Boolean {
    if (name.isBlank() || name.contains('/') || name.contains('\\')) return false
    return try {
        File(receiptsDir, name).writeBytes(bytes)
        true
    } catch (e: Exception) { false }
}
```

- [ ] **Step 2: Implementasikan `BackupManager.kt`**

```kotlin
package id.zoldy.kantorkeuangan.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import id.zoldy.kantorkeuangan.data.AppDatabase
import id.zoldy.kantorkeuangan.recurring.initialLastRunMonth
import id.zoldy.kantorkeuangan.util.ReceiptStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val receiptStore: ReceiptStore
) {
    data class RestoreResult(val transactions: Int, val missingReceipts: Int)

    suspend fun exportTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dao = db.financeDao()
            val data = BackupData(
                exportedAt = System.currentTimeMillis(),
                transactions = dao.getAllTransactionsOnce(),
                budgets = dao.getAllBudgetsOnce(),
                recurring = dao.getAllRecurringOnce(),
                customCategories = dao.getAllCustomCategoriesOnce()
            )
            val out = context.contentResolver.openOutputStream(uri) ?: error("stream")
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(BackupCodec.encode(data).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                data.transactions.mapNotNull { it.receiptFile }.distinct().forEach { name ->
                    val file = receiptStore.get(name) ?: return@forEach
                    zip.putNextEntry(ZipEntry("receipts/$name"))
                    zip.write(file.readBytes())
                    zip.closeEntry()
                }
            }
            true
        }.getOrDefault(false)
    }

    suspend fun importFrom(uri: Uri): RestoreResult? = withContext(Dispatchers.IO) {
        runCatching {
            val entries = mutableMapOf<String, ByteArray>()
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
                        entry = zip.nextEntry
                    }
                }
            } ?: error("stream")
            val json = entries["backup.json"]?.toString(Charsets.UTF_8) ?: return@runCatching null
            val data = BackupCodec.decode(json) ?: return@runCatching null
            val receiptEntries = entries.filterKeys { it.startsWith("receipts/") }
                .mapKeys { it.key.removePrefix("receipts/") }
                .filterKeys { it.isNotBlank() && !it.contains('/') && !it.contains('\\') }
            var missing = 0
            val restoredTx = data.transactions.map { tx ->
                val name = tx.receiptFile
                if (name != null && !receiptEntries.containsKey(name)) {
                    missing++
                    tx.copy(receiptFile = null)
                } else tx
            }
            val today = LocalDate.now()
            val restoredRecurring = data.recurring.map {
                it.copy(lastRunMonth = initialLastRunMonth(it.dayOfMonth, today).toString())
            }
            val dao = db.financeDao()
            db.withTransaction {
                dao.deleteAllTransactions()
                dao.deleteAllBudgets()
                dao.deleteAllRecurring()
                dao.deleteAllCustomCategories()
                dao.insertAllTransactions(restoredTx)
                dao.insertAllBudgets(data.budgets)
                dao.insertAllRecurring(restoredRecurring)
                dao.insertAllCustomCategories(data.customCategories)
            }
            receiptStore.clearAll()
            receiptEntries.forEach { (name, bytes) -> receiptStore.writeBytes(name, bytes) }
            RestoreResult(restoredTx.size, missing)
        }.getOrNull()
    }
}
```
Catatan: `readBytes()` pada `ZipInputStream` membaca sampai akhir entry saat ini (aman untuk zip standar). Bila `backup.json` tidak ada / decode gagal → return null tanpa menyentuh DB atau file.

- [ ] **Step 3: Implementasikan `BackupScreen.kt`**

- `Scaffold` + `TopAppBar("Backup & Restore")` + back + `SnackbarHost`.
- Teks penjelasan: "Backup menyimpan semua transaksi, anggaran, transaksi berulang, kategori kustom, dan foto struk ke satu file .zip. Restore mengganti seluruh data di aplikasi dengan isi file."
- `val manager = remember { BackupManager(context.applicationContext, AppDatabase.get(context), ReceiptStore(context.applicationContext)) }`.
- Tombol "Buat Backup" → `rememberLauncherForActivityResult(CreateDocument("application/zip"))` dengan nama saran `"KeuanganKantor_backup_${DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(LocalDateTime.now())}.zip"`; di callback `scope.launch { busy = true; val ok = manager.exportTo(uri); busy = false; snackbar("Backup tersimpan" / "Gagal membuat backup") }`.
- Tombol "Restore dari Backup" → `rememberLauncherForActivityResult(OpenDocument())` (mime `arrayOf("application/zip", "application/octet-stream", "*/*")`); simpan `pendingRestoreUri`; tampilkan `AlertDialog` konfirmasi "Ganti semua data sekarang?" / "Data saat ini akan diganti dengan isi backup. Tindakan ini tidak bisa dibatalkan." → "Restore" → `scope.launch { busy = true; val result = manager.importFrom(uri); busy = false; if (result != null) { vm.clearPendingUndo(); snackbar("Data dipulihkan: ${result.transactions} transaksi" + if (result.missingReceipts > 0) " · ${result.missingReceipts} struk tidak ditemukan" else "") } else snackbar("File backup tidak valid") }`.
- Tombol dinonaktifkan saat `busy`.

- [ ] **Step 4: Kompilasi**

Run: `.\gradlew.bat compileDebugKotlin`
Expected: sukses.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/util/ReceiptStore.kt app/src/main/java/id/zoldy/kantorkeuangan/backup/BackupManager.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/BackupScreen.kt
git commit -m "feat: add backup and restore with receipts"
```

---

### Task 15: ExcelExporter & ExportScreen memakai kategori dinamis

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/export/ExcelExporter.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/ExportScreen.kt`
- Test: `app/src/test/java/id/zoldy/kantorkeuangan/export/ExcelExporterTest.kt`

**Interfaces:**
- Consumes: `Category`, `allCategories`, `categoryByKey(key, categories)`, `vm.categories`.
- Produces: `ExcelExporter.write(out, month, all, receiptsDir, categories: List<Category> = allCategories)`.

- [ ] **Step 1: Tulis test yang gagal**

Tambahkan ke `ExcelExporterTest.kt` (sesuaikan helper yang sudah ada): buat transaksi dengan kategori `"custom_parkir"`, panggil `ExcelExporter.write(..., categories = allCategories + Category("custom_parkir", "Parkir", "🅿️", 0xFF112233.toInt(), -1))`, lalu baca workbook dan pastikan sel kategori di sheet Transaksi berisi "Parkir".

- [ ] **Step 2: Jalankan test untuk memastikan gagal**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.export.ExcelExporterTest"`
Expected: FAIL — parameter `categories` belum ada / label masih key.

- [ ] **Step 3: Implementasikan**

- `ExcelExporter.write` tambah parameter `categories: List<Category> = allCategories`; teruskan ke `writeRekap`, `writeKategori`, `writeDetail`; ganti semua `categoryByKey(tx.category)` / `categoryByKey(key.first)` menjadi `categoryByKey(..., categories)`.
- `ExportScreen`: kumpulkan `val categories by vm.categories.collectAsStateWithLifecycle()`; di dalam `withContext(Dispatchers.IO)` panggil `ExcelExporter.write(it, monthSnapshot, allSnapshot, File(context.filesDir, "receipts"), categories)` (snapshot `val categoriesSnapshot = vm.categories.value` sebelum launch).

- [ ] **Step 4: Jalankan test**

Run: `.\gradlew.bat testDebugUnitTest --tests "id.zoldy.kantorkeuangan.export.ExcelExporterTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/zoldy/kantorkeuangan/export/ExcelExporter.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/ExportScreen.kt app/src/test/java/id/zoldy/kantorkeuangan/export/ExcelExporterTest.kt
git commit -m "feat: export custom category labels to Excel"
```

---

### Task 16: Verifikasi penuh, bump versi 1.3.0, rilis

**Files:**
- Modify: `app/build.gradle.kts` (versi)

**Interfaces:**
- Consumes: semua task sebelumnya.
- Produces: rilis `v1.3.0` dengan `Keuangan-Kantor-v1.3.0.apk`.

- [ ] **Step 1: Jalankan semua test + build debug**

Run: `.\gradlew.bat test assembleDebug`
Expected: `BUILD SUCCESSFUL`, semua test PASS. Perbaiki error kompilasi/test bila ada.

- [ ] **Step 2: Cek manual di perangkat (checklist)**

1. Dashboard: tidak ada teks Versi/Cek update/Auto-update; anggaran tampil sesuai bulan terpilih; toggle grafik 7 hari/6 bulan jalan; perbandingan bulan lalu tampil.
2. Tab Atur: ganti tema Terang/Gelap langsung berubah dan bertahan setelah app ditutup.
3. Hapus transaksi → dialog konfirmasi → snackbar "Urungkan" → tekan Urungkan → transaksi kembali dan struk masih ada. Hapus lagi dan biarkan snackbar habis → file struk terhapus.
4. Duplikat transaksi berstruk → transaksi baru tanpa struk, struk asli tetap ada.
5. Anggaran: atur limit, lihat progress bar & banner lewat anggaran.
6. Transaksi berulang: buat template tanggal sudah lewat (tidak langsung dibuat), tanggal akan datang, dan tanggal 31; buka ulang app → transaksi dibuat sekali, tidak dobel.
7. Kategori kustom: tambah, pakai di transaksi, coba hapus (ditolak), hapus kategori tak terpakai (berhasil), label tampil di Excel.
8. Backup → ubah data → restore → data & struk kembali; restore file rusak → pesan error dan data lama utuh.
9. Laporan tahunan: pilih tahun, ringkasan & grafik 12 bulan benar.
10. Cari transaksi dengan nominal (mis. "50000" dan "50.000").

- [ ] **Step 3: Bump versi ke 1.3.0**

Run: `powershell -ExecutionPolicy Bypass -File scripts\bump-version.ps1 -Part minor`
Expected: `Versi naik ke 1.3.0 (versionCode 10300)`. Bila script tidak mendukung `minor`, edit manual `app/build.gradle.kts` ke `versionCode = 10300`, `versionName = "1.3.0"`.

- [ ] **Step 4: Commit + push**

```bash
git add app/build.gradle.kts
git commit -m "chore: bump version to 1.3.0"
git push origin main
```

- [ ] **Step 5: Build release + buat rilis GitHub**

Run: `.\gradlew.bat assembleRelease`
Lalu salin `app\build\outputs\apk\release\app-release.apk` ke `Keuangan-Kantor-v1.3.0.apk`, buat release `v1.3.0` via GitHub API (token dari `git credential fill`), upload aset `Keuangan-Kantor-v1.3.0.apk` dengan `Content-Type: application/vnd.android.package-archive`, dan verifikasi `releases/latest` = `v1.3.0` dengan aset tersebut. Catatan rilis menyebut: tab Atur, mode gelap, undo hapus, duplikat, anggaran, transaksi berulang, backup/restore, laporan tahunan, kategori kustom.
