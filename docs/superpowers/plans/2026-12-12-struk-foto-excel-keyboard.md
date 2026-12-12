# Struk Foto, Ekspor Excel, dan Perbaikan Keyboard Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Menempelkan satu foto struk per transaksi, menanam gambarnya di kolom "Struk" sheet Excel "Transaksi", dan memperbaiki form yang tertutup keyboard.

**Architecture:** `Transaction` mendapat kolom nullable `receiptFile` lewat migrasi Room 1→2; semua I/O foto terpusat di `ReceiptStore` (file JPEG di `filesDir/receipts/`). Form menyimpan foto sebagai file pending dan meng-commit-nya hanya saat tombol Simpan. `ExcelExporter` membaca file struk dan menanam thumbnail memakai Apache POI. Bug keyboard diperbaiki dengan `imePadding()` pada `Scaffold` form plus `BringIntoViewRequester` pada kolom input.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Room 2.7.1, Apache POI 5.2.5, `ActivityResultContracts.TakePicture` / `PickVisualMedia`, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-12-struk-foto-excel-keyboard-design.md`

## Global Constraints

- `minSdk 26`, `targetSdk 35`, `compileSdk 36`; Kotlin 2.1.21; AGP 8.10.1; Compose BOM 2024.10.01; `activity-compose 1.9.3`.
- Room `2.7.1`, database `keuangan_kantor.db` versi 1 → **2**, `exportSchema = false`.
- Apache POI `poi-ooxml 5.2.5` (sudah terpasang). Tidak menambah dependensi baru.
- `enableEdgeToEdge()` di `MainActivity` dan `android:windowSoftInputMode="adjustResize"` di manifest **tidak diubah**.
- Satu transaksi = satu foto struk. Semua foto (kamera dan galeri) diperkecil ke sisi terpanjang maksimal 1200 px, orientasi EXIF dibetulkan, JPEG quality 80.
- Thumbnail Excel: sisi terpanjang maksimal 120 px, kolom indeks 7 berheader **"Struk"**, tinggi baris 84 pt.
- File berada di `filesDir/receipts/` lewat `FileProvider` authority `${applicationId}.fileprovider`. Tidak ada upload ke server.
- Versi akhir: `versionName = "1.2.0"`, `versionCode = 10200`.
- Unit test berjalan di JVM; `Bitmap`, `Context`, dan Compose tidak bisa dipakai di test. Uji hanya logika murni dan I/O file JVM.

## Review Focus

- **Keluar tanpa menyimpan setelah pilih/hapus struk** → DB tidak boleh merujuk ke file yang dihapus dan struk lama tidak boleh hilang. Test: `resolveFinalName` di Task 2.
- **Foto kamera resolusi penuh / berorientasi miring** → tetap diperkecil dan diluruskan sebelum disimpan. Verifikasi manual di perangkat (tidak bisa diunit-test); dicatat di Task 5.
- **File struk hilang atau rusak saat ekspor** → ekspor tetap berhasil dan sel struk kosong. Test: Task 3.
- **Transaksi lama sebelum migrasi** → kolom baru nullable, data lama tetap terbaca. Test: Task 1 + test lama yang tetap lulus.
- **Keyboard muncul saat mengetik Keterangan/Nominal** → kolom dan tombol Simpan tetap terlihat. Verifikasi manual di perangkat; dicatat di Task 4.

---

### Task 1: Skema data struk dan izin file

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/data/Transaction.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/data/AppDatabase.kt`
- Modify: `app/src/main/res/xml/file_paths.xml`
- Test: `app/src/test/java/id/zoldy/kantorkeuangan/data/AppDatabaseMigrationTest.kt`

**Interfaces:**
- Consumes: tabel `transactions` versi 1 (kolom `id, type, amount, category, note, dateEpochDay, createdAt`).
- Produces: `Transaction.receiptFile: String? = null`; `AppDatabase.MIGRATION_1_2`; `AppDatabase.ADD_RECEIPT_COLUMN_SQL`; versi DB 2; `FileProvider` path bernama `receipts` pointing ke `filesDir/receipts/`.

- [ ] **Step 1: Tulis test yang gagal**

```kotlin
class AppDatabaseMigrationTest {
    @Test fun `migrasi 1 ke 2 menambah kolom receiptFile`() {
        assertEquals(1, AppDatabase.MIGRATION_1_2.fromVersion)
        assertEquals(2, AppDatabase.MIGRATION_1_2.toVersion)
        assertEquals(
            "ALTER TABLE transactions ADD COLUMN receiptFile TEXT",
            AppDatabase.ADD_RECEIPT_COLUMN_SQL
        )
    }

    @Test fun `transaksi baru tidak punya struk secara default`() {
        val tx = Transaction(type = 1, amount = 1000, category = "pendapatan", note = "", dateEpochDay = 0)
        assertNull(tx.receiptFile)
    }
}
```

- [ ] **Step 2: Jalankan test, pastikan gagal**

Run: `.\gradlew.bat test --tests "id.zoldy.kantorkeuangan.data.AppDatabaseMigrationTest"`
Expected: FAIL (simbol `receiptFile`, `MIGRATION_1_2`, `ADD_RECEIPT_COLUMN_SQL` belum ada).

- [ ] **Step 3: Implementasi skema**

Tambahkan `val receiptFile: String? = null` sebagai field terakhir `Transaction`. Di `AppDatabase`: ubah `@Database(... version = 2 ...)`, tambahkan di `companion object` konstanta `const val ADD_RECEIPT_COLUMN_SQL = "ALTER TABLE transactions ADD COLUMN receiptFile TEXT"` dan `val MIGRATION_1_2 = object : Migration(1, 2) { override fun migrate(db: SupportSQLiteDatabase) { db.execSQL(ADD_RECEIPT_COLUMN_SQL) } }`, lalu `.addMigrations(MIGRATION_1_2)` pada builder. Di `file_paths.xml` tambahkan `<files-path name="receipts" path="receipts/" />`.

- [ ] **Step 4: Jalankan test, pastikan lulus**

Run: `.\gradlew.bat test`
Expected: PASS (test baru + seluruh test lama tetap lulus).

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/java/id/zoldy/kantorkeuangan/data/Transaction.kt app/src/main/java/id/zoldy/kantorkeuangan/data/AppDatabase.kt app/src/main/res/xml/file_paths.xml app/src/test/java/id/zoldy/kantorkeuangan/data/AppDatabaseMigrationTest.kt
git commit -m "feat: add nullable receiptFile column and Room migration"
```

---

### Task 2: ReceiptStore dan helper murni

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/util/ReceiptStore.kt`
- Test: `app/src/test/java/id/zoldy/kantorkeuangan/util/ReceiptStoreTest.kt`

**Interfaces:**
- Consumes: `Context.applicationContext`, `Uri`, `File`, `BitmapFactory`, `ExifInterface` (`android.media.ExifInterface`, tersedia sejak API 5).
- Produces: `class ReceiptStore(appContext: Context)` dengan `createPendingFile(): File`, `saveFromUri(uri: Uri): String?`, `normalizeInPlace(file: File): Boolean`, `promotePending(pendingName: String): String?`, `delete(name: String?)`, `get(name: String): File?`; companion `scaledSize(srcW: Int, srcH: Int, maxDimension: Int): Pair<Int, Int>`, `resolveFinalName(current: String?, pendingName: String?, removed: Boolean): String?`, `thumbnailBytes(file: File, maxDimension: Int = 120): ByteArray?`.
- Nama file: pending `pending_<UUID>.jpg`, final `receipt_<UUID>.jpg`, semuanya di `filesDir/receipts/`.

- [ ] **Step 1: Tulis test yang gagal**

```kotlin
class ReceiptStoreTest {
    @Test fun `gambar besar diperkecil proporsional`() {
        assertEquals(1200 to 600, ReceiptStore.scaledSize(2400, 1200, 1200))
    }
    @Test fun `gambar kecil tidak dibesarkan`() {
        assertEquals(800 to 600, ReceiptStore.scaledSize(800, 600, 1200))
    }
    @Test fun `sisi pendek membatasi ukuran`() {
        assertEquals(30 to 120, ReceiptStore.scaledSize(100, 400, 120))
    }
    @Test fun `ukuran nol aman`() {
        assertEquals(0 to 0, ReceiptStore.scaledSize(0, 0, 120))
    }
    @Test fun `pending menang atas struk lama`() {
        assertEquals("pending_x.jpg", ReceiptStore.resolveFinalName("old.jpg", "pending_x.jpg", false))
    }
    @Test fun `hapus menang saat tidak ada pending`() {
        assertNull(ReceiptStore.resolveFinalName("old.jpg", null, true))
    }
    @Test fun `pending menang atas hapus`() {
        assertEquals("pending_x.jpg", ReceiptStore.resolveFinalName("old.jpg", "pending_x.jpg", true))
    }
    @Test fun `tanpa perubahan memakai struk lama`() {
        assertEquals("old.jpg", ReceiptStore.resolveFinalName("old.jpg", null, false))
    }
}
```

- [ ] **Step 2: Jalankan test, pastikan gagal**

Run: `.\gradlew.bat test --tests "id.zoldy.kantorkeuangan.util.ReceiptStoreTest"`
Expected: FAIL (class `ReceiptStore` belum ada).

- [ ] **Step 3: Implementasi `ReceiptStore`**

Buat folder sekali saat instantiate. `createPendingFile()` memakai `UUID.randomUUID()`. `saveFromUri` dan `normalizeInPlace`: decode dengan `BitmapFactory.decodeStream`/`decodeFile`, baca orientasi `ExifInterface`, putar via `Matrix`, skala memakai `scaledSize(..., 1200)`, lalu `compress(Bitmap.CompressFormat.JPEG, 80, out)`; kembalikan `null`/`false` bila decode gagal dan hapus file yang cacat. `promotePending` mengganti nama `pending_<uuid>.jpg` menjadi `receipt_<uuid>.jpg` (`renameTo`), mengembalikan nama final atau `null` jika gagal. `delete` mengabaikan null/file tidak ada. `thumbnailBytes` memakai `scaledSize(..., maxDimension)` lalu compress JPEG quality 80.

- [ ] **Step 4: Jalankan test, pastikan lulus**

Run: `.\gradlew.bat test --tests "id.zoldy.kantorkeuangan.util.ReceiptStoreTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/java/id/zoldy/kantorkeuangan/util/ReceiptStore.kt app/src/test/java/id/zoldy/kantorkeuangan/util/ReceiptStoreTest.kt
git commit -m "feat: add ReceiptStore with image normalization helpers"
```

---

### Task 3: Kolom Struk dan gambar di Excel

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/export/ExcelExporter.kt`
- Test: `app/src/test/java/id/zoldy/kantorkeuangan/export/ExcelExporterTest.kt`

**Interfaces:**
- Consumes: `Transaction.receiptFile` (Task 1), `ReceiptStore.thumbnailBytes(File, Int)` (Task 2), parameter baru `receiptsDir: File`.
- Produces: `ExcelExporter.write(out: OutputStream, month: YearMonth, all: List<Transaction>, receiptsDir: File)`; sheet "Transaksi" kolom 7 = "Struk" berisi gambar.

- [ ] **Step 1: Perbarui test lama dan tambah test yang gagal**

Ubah helper `write` di test menjadi `ExcelExporter.write(out, month, data, tempDir)` (buat `tempDir` dengan `Files.createTempDirectory("struk-test")`). Tambah assertion `assertEquals("Struk", detail.getRow(3).getCell(7).stringCellValue)` di test pertama. Tambah test:

```kotlin
@Test fun `foto struk ditanam di baris transaksi`() {
    val dir = Files.createTempDirectory("struk-img").toFile()
    val img = java.awt.image.BufferedImage(40, 30, java.awt.image.BufferedImage.TYPE_INT_RGB)
    javax.imageio.ImageIO.write(img, "jpg", File(dir, "receipt_test.jpg"))
    val data = listOf(tx(1, 1, 10_000, "pendapatan", "Struk", LocalDate.of(2026, 12, 1).toEpochDay())
        .copy(receiptFile = "receipt_test.jpg"))
    val out = ByteArrayOutputStream()
    ExcelExporter.write(out, YearMonth.of(2026, 12), data, dir)
    val wb = XSSFWorkbook(ByteArrayInputStream(out.toByteArray()))
    try {
        assertEquals(1, wb.getSheetAt(2).drawingPatriarch.shapes.size)
        assertEquals(84f, wb.getSheetAt(2).getRow(4).heightInPoints, 0.001f)
    } finally { wb.close() }
}

@Test fun `file struk hilang tidak menggagalkan ekspor`() {
    val dir = Files.createTempDirectory("struk-missing").toFile()
    val data = listOf(tx(1, 1, 10_000, "pendapatan", "Struk", LocalDate.of(2026, 12, 1).toEpochDay())
        .copy(receiptFile = "tidak_ada.jpg"))
    val out = ByteArrayOutputStream()
    ExcelExporter.write(out, YearMonth.of(2026, 12), data, dir)
    XSSFWorkbook(ByteArrayInputStream(out.toByteArray())).use { wb ->
        assertEquals(3, wb.numberOfSheets)
    }
}
```

- [ ] **Step 2: Jalankan test, pastikan gagal**

Run: `.\gradlew.bat test --tests "id.zoldy.kantorkeuangan.export.ExcelExporterTest"`
Expected: FAIL (tanda tangan `write` belum menerima `receiptsDir`, header "Struk" belum ada).

- [ ] **Step 3: Implementasi`

Ubah tanda tangan `write` menjadi 4 parameter. Di `writeDetail`: header index 7 = "Struk", `setColumnWidth(7, 24 * 256)`; untuk tiap `tx.receiptFile`, baca `File(receiptsDir, name)`, panggil `ReceiptStore.thumbnailBytes(file)`, `wb.addPicture(bytes, org.apache.poi.ss.usermodel.PictureType.JPEG)`, `sheet.createDrawingPatriarch().createPicture(XSSFClientAnchor(0, 0, 0, 0, 7, rowIndex, 8, rowIndex + 1), idx)`, `row.heightInPoints = 84f`. Bungkus dengan `runCatching` sehingga file hilang/rusak diabaikan. Sheet Rekap dan Kategori tidak diubah.

- [ ] **Step 4: Jalankan test, pastikan lulus**

Run: `.\gradlew.bat test`
Expected: PASS (semua test lama + test baru).

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/java/id/zoldy/kantorkeuangan/export/ExcelExporter.kt app/src/test/java/id/zoldy/kantorkeuangan/export/ExcelExporterTest.kt
git commit -m "feat: embed receipt photos in Excel transaction rows"
```

---

### Task 4: Perbaikan keyboard di form transaksi

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/AddEdit.kt`

**Interfaces:**
- Consumes: `Scaffold` yang sudah ada, kolom Nominal (baris ~258) dan Keterangan (baris ~306).
- Produces: form yang naik di atas keyboard dan menggulir kolom fokus ke terlihat. Tidak mengubah API publik.

- [ ] **Step 1: Terapkan perbaikan**

Tambahkan `import androidx.compose.foundation.layout.imePadding`, `androidx.compose.foundation.layout.BringIntoViewRequester`, `androidx.compose.foundation.layout.bringIntoView`, `androidx.compose.foundation.interaction.MutableInteractionSource`, `androidx.compose.foundation.interaction.collectIsFocusedAsState`. Beri `Modifier.imePadding()` pada `Scaffold` di `AddEditScreen`. Untuk kolom Nominal dan Keterangan: buat `BringIntoViewRequester` + `MutableInteractionSource` dengan `remember`, pasang ke `Modifier` field, dan `LaunchedEffect(isFocused) { if (isFocused) { delay(100); requester.bringIntoView() } }`.

- [ ] **Step 2: Verifikasi kompilasi dan test**

Run: `.\gradlew.bat test` lalu `.\gradlew.bat assembleDebug`
Expected: PASS. Tidak ada unit test Compose; verifikasi visual dilakukan di perangkat: buka form, ketik Keterangan, pastikan kolom dan tombol Simpan tetap terlihat.

- [ ] **Step 3: Commit**

```powershell
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/AddEdit.kt
git commit -m "fix: keep transaction form above keyboard"
```

---

### Task 5: UI Tambah Struk dan staging di form

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/FinanceViewModel.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/AddEdit.kt`

**Interfaces:**
- Consumes: `ReceiptStore` (Task 2), `Transaction.receiptFile` (Task 1), `resolveFinalName` (Task 2).
- Produces: `FinanceViewModel.add/update/delete` mengembalikan `kotlinx.coroutines.Job`; `AddEditScreen` memiliki bagian UI "Struk (opsional)" dengan tombol Ambil Foto / Pilih dari Galeri / Hapus Struk.

- [ ] **Step 1: Ubah `FinanceViewModel`**

Tambahkan `private val receiptStore = ReceiptStore(application.applicationContext)`. Ubah `fun add`, `fun update`, `fun delete` menjadi `fun ...: Job = viewModelScope.launch { ... }`. Pada `delete`, setelah `repo.delete(transaction)` panggil `receiptStore.delete(transaction.receiptFile)`.

- [ ] **Step 2: Tambah state dan launcher di `AddEditScreen`**

`val receiptStore = remember { ReceiptStore(LocalContext.current.applicationContext) }`. State dengan `remember(transactionId)`: `receiptFile`, `pendingName`, `receiptRemoved`. Isi `receiptFile` dari `tx.receiptFile` di `LaunchedEffect` yang sudah ada (bareng field lain), reset `pendingName`/`receiptRemoved`. Tambah `DisposableEffect(pendingName)` yang pada `onDispose` memanggil `receiptStore.delete(pendingName)` bila bukan null — ini membersihkan file saat pengguna kembali tanpa menyimpan.

- [ ] **Step 3: Tambah launcher dan UI**

`rememberLauncherForActivityResult(ActivityResultContracts.TakePicture())`: buat file dari `receiptStore.createPendingFile()`, Uri dari `FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)`, setelah `success` panggil `receiptStore.normalizeInPlace(file)` di `withContext(Dispatchers.IO)`; sukses → `pendingName = file.name`, `receiptRemoved = false`; gagal → hapus file dan tampilkan error. `rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia())`: `saveFromUri(uri)` di IO, lalu set `pendingName`. Tampilkan kartu "Struk (opsional)" setelah Keterangan: thumbnail bila `!receiptRemoved` dan (`pendingName ?: receiptFile`) tidak null (decode file dari `receiptStore.get(pendingName ?: receiptFile)`), tombol Ambil Foto, Pilih dari Galeri, dan Hapus Struk: hapus `pendingName` bila ada lewat `receiptStore.delete`, set `pendingName = null` dan `receiptRemoved = true`. Setiap kali berhasil memilih/mengambil foto, set `receiptRemoved = false`.

- [ ] **Step 4: Sesuaikan `performSave()`**

Tentukan `val chosen = ReceiptStore.resolveFinalName(receiptFile, pendingName, receiptRemoved)`. Jika `chosen == pendingName && pendingName != null`, panggil `receiptStore.promotePending(pendingName!!)` — bila mengembalikan null, set `error = "Gagal menyimpan struk"` dan return. Jika `chosen == null`, `finalName = null`. Selain itu `finalName = chosen`. Masukkan `receiptFile = finalName` ke `Transaction`. Di dalam `scope.launch`: `vm.add/update(toSave).join()`, lalu `if (finalName != original?.receiptFile) receiptStore.delete(original?.receiptFile)`, reset `pendingName = null`, `receiptFile = finalName`, `receiptRemoved = false`, lalu `onSaved()`. Pastikan `saving = false` juga di jalur error.

- [ ] **Step 5: Verifikasi**

Run: `.\gradlew.bat test` lalu `.\gradlew.bat assembleDebug`
Expected: PASS. Verifikasi manual di perangkat: ambil/pilih struk → Simpan → buka lagi transaksi, foto tetap ada; ambil struk lalu back tanpa simpan → file pending terhapus dan struk lama utuh; hasil kamera tidak miring dan ukuran wajar; hapus struk → Simpan → penanda hilang.

- [ ] **Step 6: Commit**

```powershell
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/FinanceViewModel.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/AddEdit.kt
git commit -m "feat: attach receipt photo to transaction with staged save"
```

---

### Task 6: Penanda daftar, teks ekspor, dan bump versi

**Files:**
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/Transactions.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/ExportScreen.kt`
- Modify: `app/build.gradle.kts`

**Interfaces:**
- Consumes: `Transaction.receiptFile`; `ExportScreen` memiliki `context` dan `ExcelExporter.write` 4-parameter.
- Produces: penanda "🧾" di `TransactionRow`, teks ekspor yang menyebut kolom Struk, `versionName 1.2.0` / `versionCode 10200`.

- [ ] **Step 1: Implementasi**

Di `TransactionRow`, tampilkan `Text("🧾")` kecil di samping label kategori hanya jika `tx.receiptFile != null`. Di `ExportScreen`, ubah kalimat menjadi "File punya 3 lembar: Rekap, Kategori, Transaksi. Sheet Transaksi punya kolom Struk berisi foto struk yang ditanam di baris." dan saat ekspor panggil `ExcelExporter.write(it, monthSnapshot, allSnapshot, File(context.filesDir, "receipts"))`. Di `app/build.gradle.kts`: `versionCode = 10200`, `versionName = "1.2.0"`.

- [ ] **Step 2: Verifikasi**

Run: `.\gradlew.bat test` lalu `.\gradlew.bat assembleDebug`
Expected: PASS. (Versi baru dari `assembleRelease` dapat dipakai untuk rilis auto-update.)

- [ ] **Step 3: Commit**

```powershell
git add app/src/main/java/id/zoldy/kantorkeuangan/ui/Transactions.kt app/src/main/java/id/zoldy/kantorkeuangan/ui/ExportScreen.kt app/build.gradle.kts
git commit -m "feat: show receipt badge, update export copy and bump version"
```
