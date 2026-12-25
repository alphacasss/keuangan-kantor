# Desain: Upgrade UI/UX dan Fitur Baru (Paket Lengkap)

Tanggal: 2026-12-25
Proyek: Keuangan Kantor (Android, Kotlin, Jetpack Compose, Room)
Status: menunggu persetujuan pemilik

## Intent

Pemilik memilih paket lengkap: merapikan UI/UX yang ada, menambah pengaman (konfirmasi + urungkan hapus, duplikat), fitur produktivitas (anggaran bulanan, transaksi berulang, perbandingan bulan lalu), dan fitur data/laporan (backup & restore, tren 6 bulan + laporan tahunan, kategori kustom). Semua tetap lokal di perangkat, tanpa server dan tanpa dependency baru.

## Goals

1. Dashboard bersih dari teks teknis; pengaturan pindah ke tab **Atur**.
2. Mode gelap manual: Ikuti sistem / Terang / Gelap.
3. Hapus transaksi pakai konfirmasi + snackbar **Urungkan** (file struk baru dihapus setelah jendela undo habis).
4. Tombol **Duplikat** di edit transaksi.
5. Pencarian transaksi mencakup nominal.
6. Anggaran bulanan per kategori pengeluaran + progress bar + peringatan lewat anggaran.
7. Transaksi berulang bulanan (template) yang otomatis tercatat saat jatuh tempo dan aplikasi dibuka.
8. Perbandingan pemasukan/pengeluaran dengan bulan lalu di kartu saldo.
9. Backup & restore satu file `.zip` (data + foto struk).
10. Grafik tren 6 bulan (toggle dengan grafik 7 hari) + layar Laporan Tahunan.
11. Kategori kustom (tambah/edit/hapus) untuk pemasukan dan pengeluaran.
12. Versi naik ke `1.3.0` (`versionCode = 10300`).

## Non-goals / Anti-goals

- Tidak menambah dependency baru (tanpa WorkManager, DataStore, Gson, Hilt, dsb.).
- Tidak ada sinkronisasi cloud/akun/multi-pengguna.
- Tidak ada OCR struk, tidak ada impor dari Excel.
- Tidak mengubah format 3 sheet Excel yang sudah ada (hanya sumber daftar kategori yang dinamis).
- Tidak mengubah mekanisme auto-update, struk, keyboard, dan date picker yang sudah diperbaiki.
- Tidak menghapus atau mengubah kategori bawaan.

## Constraints

- `minSdk 26`, `targetSdk 35`, `compileSdk 36`, Kotlin 2.1.21, Compose BOM `2024.10.01`, `material-icons-core` saja (jangan pakai ikon di luar core; pakai emoji/teks bila ragu).
- Room `2.7.1`, DB `keuangan_kantor.db` saat ini **versi 2** (`exportSchema = false`). Semua tabel baru lewat `Migration(2, 3)`; skema SQL harus cocok persis dengan entity Room.
- Unit test JVM (`isReturnDefaultValues = true`): tidak bisa memakai Compose/Android runtime. Logika murni dipisah ke file tanpa import Android agar bisa dites. `org.json` tersedia di Android dan di test (`testImplementation("org.json:json:20240303")`).
- `java.util.zip`, `java.time`, `SharedPreferences` boleh dipakai (minSdk 26).
- Build Gradle lambat (10–16 menit); jalankan `.\gradlew.bat test assembleDebug` sekali di akhir, lalu `assembleRelease` saat rilis.
- Semua data lama (transaksi, struk) harus aman setelah migrasi dan setelah restore.

## Approaches yang dipertimbangkan

### Transaksi berulang
1. **Materialisasi saat aplikasi dibuka (dipilih)** — template disimpan di Room; saat `MainScreen` masuk komposisi, ViewModel mengecek bulan yang jatuh tempo dan membuat transaksi yang terlewat. Tanpa dependency baru, tahan aplikasi tidak dibuka berhari-hari.
2. WorkManager / AlarmManager — tepat waktu walau app tertutup, tapi butuh dependency + izin + notifikasi. Ditolak.

### Penyimpanan anggaran, template, kategori kustom
1. **Tabel Room baru + `Migration(2, 3)` (dipilih)** — queryable, ikut backup, aman untuk data besar.
2. SharedPreferences JSON — tanpa migrasi, tapi rawan korup dan tidak reaktif. Ditolak.

### Kategori kustom
1. **Tabel `custom_categories` digabung dengan daftar bawaan di kode (dipilih)** — kategori bawaan tetap stabil, kategori kustom bisa diedit/dihapus, kunci transaksi lama tidak berubah.
2. Menyimpan semua kategori (termasuk bawaan) di DB — butuh seeding dan migrasi data lama. Ditolak.

### Backup
1. **Zip berisi `backup.json` + folder `receipts/` (dipilih)** — bisa dipulihkan penuh termasuk foto struk.
2. Hanya Excel — tidak bisa restore. Ditolak.

### Lokasi pengaturan
1. **Tab ke-4 "Atur" di bottom nav (dipilih)** — mudah ditemukan, muat semua menu baru.
2. Ikon gear di dashboard — lebih tersembunyi. Ditolak.

### Undo hapus
1. **Snackbar global di `MainScreen` + state `pendingUndo` di ViewModel (dipilih)** — tetap muncul setelah layar edit ditutup.
2. Snackbar lokal di layar edit — hilang saat pop. Ditolak.

### Tema
1. **SharedPreferences + `StateFlow` di `SettingsViewModel` (dipilih)** — tanpa dependency baru.
2. DataStore — butuh dependency baru. Ditolak.

## Design

### 1. Data & migrasi (DB versi 3)

Entity baru di `data/`:

```kotlin
@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val category: String,
    val monthlyLimit: Long
)

@Entity(tableName = "recurring")
data class RecurringTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: Int,              // 1 = pemasukan, -1 = pengeluaran
    val amount: Long,           // selalu positif
    val category: String,
    val note: String,
    val dayOfMonth: Int,        // 1..31, di-clamp ke akhir bulan
    val lastRunMonth: String?,  // "YYYY-MM"; null = belum pernah
    val active: Boolean = true,
    val createdAt: Long = 0L
)

@Entity(tableName = "custom_categories")
data class CustomCategory(
    @PrimaryKey val categoryKey: String, // "custom_<uuid>"
    val label: String,
    val emoji: String,
    val colorArgb: Int,
    val type: Int,              // 1 = pemasukan, -1 = pengeluaran
    val createdAt: Long = 0L
)
```

`AppDatabase`: `version = 3`, `entities = [Transaction::class, Budget::class, RecurringTransaction::class, CustomCategory::class]`, daftarkan `MIGRATION_2_3` dengan konstanta SQL yang bisa dites:

```sql
CREATE TABLE IF NOT EXISTS budgets (category TEXT NOT NULL, monthlyLimit INTEGER NOT NULL, PRIMARY KEY(category))
CREATE TABLE IF NOT EXISTS recurring (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, type INTEGER NOT NULL, amount INTEGER NOT NULL, category TEXT NOT NULL, note TEXT NOT NULL, dayOfMonth INTEGER NOT NULL, lastRunMonth TEXT, active INTEGER NOT NULL, createdAt INTEGER NOT NULL)
CREATE TABLE IF NOT EXISTS custom_categories (categoryKey TEXT NOT NULL, label TEXT NOT NULL, emoji TEXT NOT NULL, colorArgb INTEGER NOT NULL, type INTEGER NOT NULL, createdAt INTEGER NOT NULL, PRIMARY KEY(categoryKey))
```

`FinanceDao` tambahan:
- Budget: `observeBudgets(): Flow<List<Budget>>`, `@Upsert suspend fun upsertBudget(budget: Budget)`, `@Query("DELETE FROM budgets WHERE category = :category") suspend fun deleteBudget(category: String)`.
- Recurring: `observeRecurring(): Flow<List<RecurringTransaction>>`, `@Query("SELECT * FROM recurring WHERE active = 1") suspend fun activeRecurring(): List<RecurringTransaction>`, `@Insert suspend fun insertRecurring(...): Long`, `@Update suspend fun updateRecurring(...)`, `@Delete suspend fun deleteRecurring(...)`.
- Custom category: `observeCustomCategories(): Flow<List<CustomCategory>>`, `@Insert suspend fun insertCustomCategory(...)`, `@Update suspend fun updateCustomCategory(...)`, `@Delete suspend fun deleteCustomCategory(...)`, `@Query("SELECT COUNT(*) FROM transactions WHERE category = :key") suspend fun countTransactionsForCategory(key: String): Int`.
- Backup: `getAllTransactionsOnce()`, `deleteAllTransactions()`, `insertAllTransactions(list)` (id dipertahankan), `deleteAllBudgets()`, `insertAllBudgets(list)`, `deleteAllRecurring()`, `insertAllRecurring(list)` (id dipertahankan), `deleteAllCustomCategories()`, `insertAllCustomCategories(list)`.

`FinanceRepository` menerima `AppDatabase` (atau `db: AppDatabase`) agar restore bisa memakai `db.withTransaction { ... }` (room-ktx).

### 2. Logika murni (wajib dites JVM)

- `model/CategoryMerge.kt`:
  - `fun mergeCategories(custom: List<CustomCategory>): List<Category>` → bawaan + kustom per tipe, kustom diurutkan `createdAt`.
  - `fun categoryByKey(key: String, categories: List<Category>): Category` (fallback key/emoji "•" seperti sekarang). `categoryByKey(key)` lama tetap ada untuk kompatibilitas.
- `util/BudgetMath.kt`:
  - `enum class BudgetStatus { SAFE, WARNING, OVER }`
  - `fun budgetStatus(spent: Long, limit: Long): BudgetStatus` → `spent > limit` = OVER, `spent >= 75% limit` = WARNING, lainnya SAFE. `limit <= 0` dianggap OVER bila `spent > 0`, SAFE bila 0.
  - `fun budgetProgress(spent: Long, limit: Long): Float` → `(spent / limit).coerceIn(0f, 1f)`, limit <= 0 → 0f.
  - `fun budgetRemaining(spent: Long, limit: Long): Long` → `limit - spent` (boleh negatif).
- `util/MonthComparison.kt`:
  - `fun percentChange(current: Long, previous: Long): Double?` → null bila `previous == 0`; selain itu `(current - previous) * 100.0 / previous`.
  - `fun formatChange(percent: Double?): String` → null → "—", positif → "+8%", negatif → "-12%" (dibulatkan ke integer terdekat).
- `recurring/RecurringSchedule.kt`:
  - `fun scheduledDate(month: YearMonth, dayOfMonth: Int): LocalDate` → `month.atDay(dayOfMonth.coerceIn(1, month.lengthOfMonth()))`.
  - `fun initialLastRunMonth(dayOfMonth: Int, today: LocalDate): YearMonth` → bila `scheduledDate(today.yearMonth, dayOfMonth) <= today` maka `today.yearMonth`, selain itu `today.yearMonth.minusMonths(1)`.
  - `fun dueMonths(dayOfMonth: Int, lastRunMonth: YearMonth?, today: LocalDate): List<YearMonth>` → mulai dari `lastRunMonth?.plusMonths(1) ?: today.yearMonth` sampai `today.yearMonth`; sertakan bulan yang `scheduledDate(month, dayOfMonth) <= today`. Urut naik.
- `report/ReportMath.kt`:
  - `data class MonthPoint(val month: YearMonth, val income: Long, val expense: Long)`
  - `fun monthlyPoints(all: List<Transaction>, endMonth: YearMonth, count: Int = 6): List<MonthPoint>` (urut naik, bulan tanpa transaksi tetap ada dengan 0).
  - `fun yearMonths(all: List<Transaction>, year: Int): List<MonthPoint>` (12 bulan Jan–Des).
  - `fun yearSummary(all: List<Transaction>, year: Int): Summary` (pakai `Summary` yang sudah ada).
- `backup/BackupCodec.kt`:
  - `data class BackupData(val schema: Int = 1, val exportedAt: Long, val transactions: List<Transaction>, val budgets: List<Budget>, val recurring: List<RecurringTransaction>, val customCategories: List<CustomCategory>)`
  - `fun encode(data: BackupData): String` dan `fun decode(json: String): BackupData?` (null bila JSON tidak valid / `schema != 1` / field wajib hilang). Pakai `org.json`.
- `ui/TransactionFilter.kt` (atau di `util/`): `fun matchesQuery(tx: Transaction, query: String, categoryLabel: String): Boolean` → cocok label kategori, catatan, atau digit nominal (query yang mengandung angka dicocokkan dengan `tx.amount.toString()` setelah membuang non-digit).

### 3. Navigasi & tema

- Bottom nav 4 item: **Ringkasan** (`dashboard`), **Transaksi** (`transactions`), **Ekspor** (`export`), **Atur** (`settings`). Ikon: `Icons.Default.Home`, `Icons.Default.List`, `Icons.Default.Share`, `Icons.Default.Settings` (verifikasi ada di material-icons-core; jika tidak, pakai emoji/teks).
- Route baru: `settings`, `budgets`, `recurring`, `recurring/edit?id={id}` (id opsional, 0 = baru), `categories`, `backup`, `report`, dan `add?duplicateId={id}` (arg `Long`, default 0).
- `ThemeMode { SYSTEM, LIGHT, DARK }` di `ui/theme/ThemeMode.kt` + `AppPreferences` (SharedPreferences `"app_prefs"`, key `"theme_mode"`, default `SYSTEM`).
- `SettingsViewModel(application)` menyimpan `themeMode: StateFlow<ThemeMode>` + `setThemeMode(...)`.
- `MainActivity`: ambil `SettingsViewModel` via `viewModel()`, kumpulkan `themeMode`, panggil `KantorKeuanganTheme(darkTheme = when(mode) { SYSTEM -> isSystemInDarkTheme(); LIGHT -> false; DARK -> true })`.
- `MainScreen`: `Scaffold` punya `snackbarHost` global (untuk undo hapus + notifikasi transaksi berulang). Pindahkan dialog update + Toast pesan update dari `DashboardScreen` ke `MainScreen` (updateVm sudah dibuat di sana); `DashboardScreen` tidak lagi menerima `updateVm`. `LaunchedEffect(Unit)` di `MainScreen` memanggil `vm.runDueRecurring()` dan `updateVm.checkIfNeeded()`.

### 4. Dashboard (`ui/Dashboard.kt`)

- Hapus baris "Versi", "Cek update", "Auto-update", "Diperbarui" dari dashboard (pindah ke tab Atur).
- `MonthSelector` di `UiComponents.kt`: ganti teks `‹`/`›` dengan `IconButton` (ikon panah kiri/kanan dari core, ukuran sentuh 48dp), bulan di tengah.
- Kartu saldo: tambah baris perbandingan bulan lalu memakai `allTransactions` (bulan terpilih vs bulan sebelumnya): "Pemasukan +8% · Pengeluaran -12% dari bulan lalu" (pakai `percentChange`/`formatChange`; bila data bulan lalu kosong tampil "Belum ada data bulan lalu").
- **Anggaran** (tampil hanya bila ada budget): mengikuti bulan yang dipilih di `MonthSelector` (sama seperti grafik dan perbandingan), memakai transaksi bulan itu. Judul "Anggaran" + subtitle `bulan(month)`. Banner peringatan bila ada kategori OVER ("⚠️ N kategori melewati anggaran"); daftar kategori ber-anggaran dengan progress bar berwarna (SAFE = hijau/primary, WARNING = amber, OVER = error), teks "Rp terpakai dari Rp limit" dan "Sisa Rp X" / "Lewat Rp X".
- **Grafik**: satu kartu dengan toggle chip "7 hari" / "6 bulan". Mode 7 hari = `MiniBarChart` yang sudah ada; mode 6 bulan = `MonthlyBarChart` baru (Canvas gaya sama, 6 bulan berakhir di bulan terpilih, label `bulanPendek`, data dari `monthlyPoints`).
- Ringkasan kategori & transaksi terakhir memakai daftar kategori dinamis (`vm.categories`).
- Kartu ringkasan lebih lega (padding 20dp, jarak antar bagian konsisten).

### 5. Transaksi (`ui/Transactions.kt`)

- Pencarian memakai `matchesQuery` (kategori, catatan, nominal).
- `TransactionRow` menerima `category: Category` (dari daftar dinamis) atau lookup via daftar dinamis.
- Filter chip tetap; `MonthSelector` baru otomatis terpakai.

### 6. Form transaksi (`ui/AddEdit.kt`)

- **Hapus**: tombol "Hapus" membuka `AlertDialog` konfirmasi ("Hapus transaksi ini?" / Batal / Hapus). Saat dikonfirmasi: `vm.deleteWithUndo(tx)` lalu `onSaved()` (pop). ViewModel menghapus baris DB, menyimpan `pendingUndo: StateFlow<Transaction?>`, dan **belum** menghapus file struk. `MainScreen` menampilkan snackbar "Transaksi dihapus" + aksi "Urungkan" (`SnackbarDuration.Long`): aksi → `vm.undoDelete()` (insert ulang dengan id yang sama, struk tetap); selesai/timeout → `vm.commitDelete()` (hapus file struk, bersihkan state). Bila delete baru datang saat masih ada pending, commit yang lama dulu.
- **Duplikat**: di mode edit, tombol teks "Duplikat" di `TopAppBar.actions` → navigasi ke `add?duplicateId=<id>`. `AddEditScreen` menerima `duplicateId: Long? = null`. Bila `duplicateId != null`: muat transaksi sumber, prefill `type`, `amountText`, `categoryKey`, `note`; `dateDay` = hari ini; `receiptFile`/`pendingName` = null; judul "Duplikat Transaksi"; simpan sebagai transaksi baru (`id = 0`). `isEdit` tetap `transactionId != null`.
- Kategori memakai daftar dinamis dari `vm.categories`.
- Date picker & keyboard fix tidak diubah.

### 7. Tab Atur (`ui/SettingsScreen.kt`)

- Judul "Pengaturan".
- **Tampilan**: pilihan tema (3 `FilterChip` atau baris radio): Ikuti sistem / Terang / Gelap.
- **Keuangan**: baris navigasi ke Anggaran, Transaksi Berulang, Kategori, Laporan Tahunan (emoji + label + chevron).
- **Data**: baris ke Backup & Restore.
- **Aplikasi**: tombol "Cek update" (`updateVm.checkIfNeeded(force = true)`), teks "Versi X", `AutoUpdatePill`.

### 8. Anggaran (`ui/BudgetsScreen.kt`)

- Judul "Anggaran Bulanan", penjelasan singkat: batas pengeluaran per kategori tiap bulan (berlaku untuk semua bulan).
- Daftar kategori pengeluaran (bawaan + kustom): emoji, label, limit saat ini atau "Belum diatur". Ketuk baris → `AlertDialog` berisi `OutlinedTextField` angka (prefill limit), tombol Batal, Hapus (bila sudah ada), Simpan. Simpan → `upsertBudget` (validasi > 0); Hapus → `deleteBudget`.
- Data dari `vm.budgets` dan `vm.categories`.

### 9. Transaksi Berulang (`ui/RecurringScreen.kt` + `ui/RecurringEditScreen.kt`)

- Daftar template: emoji/label kategori, nominal, catatan, "Setiap tanggal X", `Switch` aktif/nonaktif (langsung update). FAB tambah.
- Form edit (route `recurring/edit?id={id}`): Jenis (Pemasukan/Pengeluaran), Nominal, Kategori (dinamis), Keterangan, Tanggal (angka 1–31, validasi), Switch "Aktif", tombol Simpan, dan Hapus (dengan konfirmasi) di mode edit.
- Saat membuat template baru: `lastRunMonth = initialLastRunMonth(dayOfMonth, LocalDate.now())` sehingga tidak ada transaksi mundur yang tiba-tiba dibuat; mulai berjalan bulan ini (bila tanggal belum lewat) atau bulan depan.
- `FinanceViewModel.runDueRecurring()`: di `Dispatchers.IO`, ambil template aktif, untuk tiap template hitung `dueMonths(...)`; dalam `db.withTransaction` insert transaksi untuk tiap bulan jatuh tempo (tanggal = `scheduledDate`, `createdAt = now`, `receiptFile = null`) dan update `lastRunMonth` ke bulan terakhir yang dibuat. Kembalikan jumlah transaksi yang dibuat; bila > 0 set pesan sekali tampil "N transaksi berulang dicatat" (ditampilkan sebagai snackbar di `MainScreen`).
- Menghapus template tidak menghapus transaksi yang sudah dibuat.
- **Jeda (nonaktif) melewati bulan yang terlewat:** saat template dinonaktifkan lalu diaktifkan lagi, `lastRunMonth` di-reset dengan `initialLastRunMonth(dayOfMonth, today)` sehingga bulan-bulan saat jeda tidak dibuat susulan; template lanjut ke jadwal berikutnya.
- **Mengubah tanggal template** tidak mengubah `lastRunMonth`. Bila tanggal baru sudah lewat di bulan ini dan template belum berjalan bulan ini, transaksi bulan ini dibuat saat pengecekan berikutnya; bila sudah berjalan bulan ini, perubahan berlaku bulan depan.

### 10. Backup & Restore (`ui/BackupScreen.kt`, `backup/BackupManager.kt`)

- Penjelasan singkat isi backup dan bahwa restore mengganti seluruh data.
- **Buat Backup**: `CreateDocument("application/zip")`, nama saran `KeuanganKantor_backup_yyyyMMdd_HHmm.zip`. `BackupManager.export(uri)` di IO: kumpulkan data via DAO, encode `backup.json` (`BackupCodec.encode`), tambahkan file struk dari `filesDir/receipts/` (semua file yang direferensikan transaksi; abaikan `pending_*`), tulis zip ke `contentResolver.openOutputStream(uri)`.
- **Restore**: `OpenDocument(arrayOf("application/zip", "application/octet-stream", "*/*"))` → `AlertDialog` konfirmasi ("Ganti semua data sekarang?") → `BackupManager.import(uri)` di IO: baca zip, ambil `backup.json`, `BackupCodec.decode` (gagal → pesan error, data lama tidak disentuh), lalu dalam `db.withTransaction`: hapus semua isi 4 tabel dan insert data backup (id dipertahankan). Untuk struk: hapus semua file di `receipts/` lalu ekstrak entri `receipts/<nama>` (hanya nama file valid tanpa separator path). Setelah sukses: `vm.clearPendingUndo()`; tampilkan snackbar "Data dipulihkan: N transaksi". Bila gagal di tengah, transaksi DB di-rollback; file struk sebaiknya diekstrak ke folder sementara lalu ditukar setelah DB sukses (atau minimal: validasi zip & JSON dulu sebelum menghapus apa pun).
- `BackupManager` menerima `Context`, `AppDatabase`/DAO, dan `ReceiptStore`; `ReceiptStore` dapat helper `allFiles()`, `clearAll()`, `writeBytes(name, bytes)`.
- **Template berulang setelah restore tidak mengejar bulan yang terlewat:** setelah data backup dimasukkan, setiap template di-set `lastRunMonth = initialLastRunMonth(dayOfMonth, LocalDate.now())` (dihitung ulang, bukan disalin dari backup), sehingga tidak ada ledakan transaksi susulan dan jadwal lanjut ke jatuh tempo berikutnya.
- **Struk yang hilang tidak menggagalkan restore:** saat backup, file struk yang tidak ada di disk dilewati. Saat restore, bila `backup.json` merujuk nama struk yang tidak ada di zip, transaksi tetap dipulihkan dengan `receiptFile = null`; hasil restore menyertakan peringatan "N struk tidak ditemukan di backup". Data keuangan tidak pernah ditolak hanya karena foto hilang.

### 11. Kategori Kustom (`ui/CategoriesScreen.kt`)

- Judul "Kategori", dua bagian/tab: Pemasukan dan Pengeluaran.
- Kategori bawaan tampil dengan label "Bawaan" (tidak bisa diedit/dihapus).
- Kategori kustom: bisa diedit (nama, emoji, warna) dan dihapus. Hapus ditolak bila kategori dipakai transaksi (`countTransactionsForCategory(key) > 0`, pesan "Kategori masih dipakai N transaksi") atau dipakai template transaksi berulang (pesan "Kategori masih dipakai transaksi berulang"). Bila hanya dipakai anggaran, anggaran kategori itu ikut dihapus saat kategori dihapus (tanpa konfirmasi tambahan).
- Tambah/edit lewat dialog: Jenis (hanya saat tambah), Nama (wajib, maks 30), Emoji (pilih dari daftar preset ~16 emoji), Warna (palet preset ~8 warna). Key baru = `"custom_" + UUID.randomUUID()`.
- `FinanceViewModel.categories: StateFlow<List<Category>>` = `mergeCategories(custom)` dari `observeCustomCategories()`.
- Semua layar (Dashboard, Transactions, AddEdit, Budgets, Recurring, Report, Export) memakai daftar dinamis. `ExcelExporter.write` mendapat parameter `categories: List<Category>` (ganti pemakaian `categoryByKey(tx.category)` di dalamnya); `ExportScreen` mengirim `vm.categories.value`; test exporter disesuaikan.

### 12. Laporan Tahunan (`ui/ReportScreen.kt`)

- Judul "Laporan Tahunan", pemilih tahun `‹ 2026 ›` (IconButton).
- Kartu ringkasan tahun: pemasukan, pengeluaran, saldo.
- Grafik batang 12 bulan (Canvas, gaya sama dengan grafik dashboard, label Jan–Des).
- Daftar 12 bulan: nama bulan, pemasukan, pengeluaran, saldo (baris ringkas).
- Ringkasan per kategori setahun (emoji, label, total, jumlah transaksi, progress bar).
- Data dari `vm.allTransactions` + `vm.categories`; perhitungan lewat `ReportMath`.

### 13. UI polish umum

- Semua kartu memakai `RoundedCornerShape(20–24.dp)`, jarak horizontal 16dp, tombol utama tinggi 48–52dp.
- Warna baru selalu dari `MaterialTheme.colorScheme` (aman untuk mode gelap); warna khusus hanya di kartu saldo (tetap seperti sekarang).
- Empty state konsisten memakai `EmptyState` yang sudah ada.
- Tidak ada teks teknis/developer di layar utama.

### 14. Versi, test, rilis

- `app/build.gradle.kts`: `versionName = "1.3.0"`, `versionCode = 10300` (pakai `scripts/bump-version.ps1 -Part minor`; verifikasi hasilnya).
- Test baru: `BudgetMathTest`, `MonthComparisonTest`, `RecurringScheduleTest`, `ReportMathTest`, `BackupCodecTest`, `CategoryMergeTest`, `TransactionFilterTest`, perluasan `AppDatabaseMigrationTest` (SQL migrasi 2→3), update `ExcelExporterTest` untuk parameter kategori.
- Verifikasi: `.\gradlew.bat test assembleDebug`, lalu `assembleRelease` saat rilis.
- Rilis: commit + push `main`, buat GitHub release `v1.3.0` + upload `Keuangan-Kantor-v1.3.0.apk` (pola yang sama dengan rilis sebelumnya).

## Keputusan yang saya ambil (hasil builder check)

1. Anggaran di dashboard mengikuti bulan yang dipilih di `MonthSelector`.
2. Jeda template berulang melewati bulan yang terlewat; mengaktifkan lagi menjadwalkan dari jatuh tempo berikutnya.
3. Mengubah tanggal template tidak memundurkan jadwal; bila tanggal baru sudah lewat dan belum berjalan bulan ini, langsung dibuat bulan ini.
4. Restore backup tidak mengejar bulan terlewat untuk template berulang; `lastRunMonth` dihitung ulang dari hari ini.
5. Hapus kategori kustom ditolak bila dipakai transaksi atau template berulang; anggaran kategori ikut terhapus bila hanya dipakai anggaran.
6. Struk yang hilang saat backup/restore tidak menggagalkan proses; transaksi dipulihkan dengan `receiptFile = null` dan peringatan jumlah struk hilang.

## Yang diserahkan ke builder

- Detail visual: layout kartu, ukuran ikon, palet warna preset kategori, daftar emoji preset, copy teks kecil (selama berbahasa Indonesia dan konsisten dengan gaya aplikasi).
- Cara menukar file struk saat restore (folder sementara lalu tukar) selama data lama tidak rusak bila restore gagal.
- Apakah `runDueRecurring` dipanggil juga saat app kembali dari background (boleh ditambah `LifecycleResumeEffect`/observer bila mudah) selama tidak membuat transaksi ganda.
- Struktur file helper/komponen kecil dan penamaan internal, selama mengikuti pola proyek dan logika murni tetap terpisah untuk dites.
