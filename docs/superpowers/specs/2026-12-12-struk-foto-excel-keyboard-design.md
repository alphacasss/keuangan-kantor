# Desain: Foto Struk per Transaksi, Ekspor Gambar ke Excel, dan Perbaikan Keyboard

Tanggal: 2026-12-12
Proyek: Keuangan Kantor (Android, Kotlin, Jetpack Compose, Room)

## Intent

Aplikasi sudah bisa mencatat transaksi dan mengekspor Excel, tetapi bukti transaksi berupa struk belum bisa disimpan. Pemilik ingin satu foto struk menempel pada setiap transaksi, foto itu ikut tertanam di file Excel saat diekspor, dan bug keyboard yang menutupi kolom ketikan **berapa** tombol Simpan di form transaksi diperbaiki. Semua tetap lokal di perangkat — tidak ada upload ke server.

## Goals

- Satu transaksi bisa ditempel **satu** foto struk; foto diambil dari kamera atau dipilih dari galeri, bisa diganti dan dihapus.
- Foto disimpan sebagai JPEG di penyimpanan privat aplikasi, sudah diperkecil supaya hemat tempat.
- File Excel hasil ekspor memuat gambar struk yang ditanam langsung di baris transaksi (sheet **Transaksi**, kolom **Struk**), sehingga file `.xlsx` berdiri sendiri.
- Form transaksi tidak lagi tertutup keyboard; kolom yang sedang difokus ikut tergulir ke area terlihat.
- Versi aplikasi dinaikkan ke `1.2.0` (`versionCode = 10200`) supaya mekanisme auto-update mengenali rilis baru.

## Non-goals / Anti-goals

- Tidak membuat galeri struk terpisah dan tidak mendukung banyak foto per transaksi (sudah diputuskan pemilik: ditempel ke transaksi, satu foto).
- Tidak membuat sheet Excel baru untuk foto; sheet **Rekap** dan **Kategori** tetap seperti sekarang.
- Tidak melakukan OCR / membaca nominal dari gambar struk.
- Tidak mengubah navigasi, dashboard, atau fitur auto-update yang sudah ada.

## Constraints

- `minSdk 26`, `targetSdk 35`, `compileSdk 36`, Kotlin 2.1.21, Compose BOM 2024.10.01, `activity-compose 1.9.3` (menyediakan `TakePicture` dan `PickVisualMedia`).
- Room `2.7.1`, database `keuangan_kantor.db` saat ini **versi 1** dengan `exportSchema = false`. Penambahan kolom wajib lewat `Migration(1, 2)`.
- Apache POI `poi-ooxml 5.2.5` sudah ada dan mendukung `XSSFDrawing.createPicture` + `Workbook.addPicture`.
- `MainActivity` memakai `enableEdgeToEdge()` dan manifest memakai `adjustResize`; keduanya dipertahankan. `Scaffold` saat ini hanya memakai inset system bar, bukan IME — ini akar bug keyboard.
- `FileProvider` sudah terdaftar dengan authority `${applicationId}.fileprovider`; `res/xml/file_paths.xml` belum punya entri untuk `filesDir`, jadi harus ditambah.
- Unit test berjalan di JVM dengan `isReturnDefaultValues = true`; `Bitmap` dan Compose tidak bisa dipakai di test, jadi hanya logika murni yang diuji.

## Approaches yang dipertimbangkan

### Penyimpanan foto
1. **File JPEG di `filesDir/receipts/`, DB menyimpan nama file (dipilih)** — DB tetap ringan, tidak butuh izin storage, file bisa dibaca langsung untuk thumbnail dan ekspor.
2. Foto sebagai kolom BLOB di Room — semua di satu tempat, tapi DB membengkak dan ekspor lebih lambat. Ditolak.

### Sumber foto
1. **Kamera + galeri via Android PhotoPicker (dipilih)** — mencakup struk yang baru difoto maupun yang sudah ada, tanpa izin akses storage.
2. Kamera saja — lebih sederhana, tapi struk lama tidak bisa dipakai. Ditolak.

### Foto di Excel
1. **Gambar ditanam di kolom "Struk" pada sheet Transaksi (dipilih)** — sesuai keputusan pemilik; file `.xlsx` membawa gambarnya sendiri.
2. Sheet terpisah berisi semua foto — ditolak pemilik.

### Bug keyboard
1. **`imePadding()` pada Scaffold form + `BringIntoViewRequester` pada kolom input (dipilih)** — memperbaiki akar masalah (IME inset tidak Diproses) tanpa mengubah tampilan aplikasi lain.
2. Mematikan `enableEdgeToEdge()` — cepat, tapi mengubah tampilan seluruh aplikasi. Ditolak.

## Design yang disetujui

### 1. Data & penyimpanan

- `data/Transaction.kt`: tambahkan `val receiptFile: String? = null` — nama file relatif di folder `receipts/`.
- `data/AppDatabase.kt`: `version = 2`, daftarkan
  `object : Migration(1, 2) { override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE transactions ADD COLUMN receiptFile TEXT") } }`
  lewat `.addMigrations(...)`. Kolom nullable sehingga data lama aman.
- Kelas baru `util/ReceiptStore.kt` (menerima `Context.applicationContext`) sebagai satu-satunya tempat I/O file:
  - `createFile(): File` → `filesDir/receipts/receipt_<UUID>.jpg`
  - `saveFromUri(uri: Uri): String?` → decode, perbaiki orientasi, perkecil, compress JPEG (quality 80), kembalikan nama file
  - `normalizeInPlace(file: File): Boolean` → decode ulang hasil kamera, perbaiki orientasi, perkecil, timpa file yang sama; gagal → file dihapus dan dianggap gagal ambil foto
  - `delete(name: String?)` → hapus file, aman jika null / sudah hilang
  - `get(name: String): File?` → file ada atau null
  - `thumbnailBytes(name: String, maxDimension: Int = 120): ByteArray?` → untuk Excel
  - Fungsi murni `scaledSize(srcW: Int, srcH: Int, maxDimension: Int): Pair<Int, Int>` diekspos untuk dites.
- **Keputusan saya:** batas 1200 px + perbaikan EXIF + kompresi JPEG berlaku untuk **semua** foto, baik dari kamera maupun galeri — kamera memang menulis JPEG resolusi penuh langsung ke file, jadi hasil `TakePicture` wajib lewat `normalizeInPlace` sebelum dipakai. Ini menjaga ukuran file dan ekspor tetap ringan.
- `FinanceViewModel.delete(transaction)` menghapus file struk lewat `ReceiptStore` setelah baris DB terhapus.

### 2. Form transaksi (`ui/AddEdit.kt`)

- State `receiptFile` mengikuti `editTx.receiptFile` di `LaunchedEffect` yang sudah ada; perlu `remember(transactionId)`.
- Bagian baru **"Struk (opsional)"** setelah Keterangan: kartu preview thumbnail bila ada, tombol **Ambil Foto**, **Pilih dari Galeri**, dan **Hapus Struk**.
- `rememberLauncherForActivityResult(ActivityResultContracts.TakePicture())` memakai Uri `FileProvider.getUriForFile(...)` dari file sementara `pending_<UUID>.jpg`; `PickVisualMedia()` untuk galeri. Hasil kamera dinormalisasi lewat `normalizeInPlace`, hasil galeri disalin lewat `saveFromUri`. Keduanya menghasilkan **file pending**, belum mengubah transaksi yang tersimpan.
- **Keputusan saya — perubahan file baru di-commit saat tombol Simpan (staging), bukan saat tombol ditekan:** pilih/ganti struk hanya menulis file `pending_*.jpg` dan mengubah state; hapus struk hanya menandai state, file lama belum dihapus. Di `performSave()`, setelah `vm.add/update` selesai, file pending dipakai sebagai nama final di `Transaction`, file lama dihapus, dan state direset. Jika pengguna kembali tanpa menyimpan, file pending dihapus dan file lama dipertahankan. Alasannya: mencegah DB merujuk ke file yang sudah dihapus. Untuk itu `FinanceViewModel.add/update/delete` diubah mengembalikan `Job` supaya `performSave()` bisa `join()` sebelum membersihkan file.
- `performSave()` mengirim `receiptFile` (nama final, bukan `pending_`) di dalam `Transaction` yang disimpan/diupdate.

### 3. Daftar transaksi (`ui/Transactions.kt`)

- `TransactionRow` menampilkan penanda kecil "🧾" saat `tx.receiptFile != null`, di samping label kategori atau di kolom kanan. Karena file di-commit hanya saat Simpan, field DB selalu menunjuk ke file yang ada. Tinggi baris tidak diubah secara signifikan.
- Tidak ada aksi khusus saat mengetuk penanda — cukup sebagai indikator; untuk melihat foto, buka transaksi lalu lihat di form.

### 4. Ekspor Excel (`export/ExcelExporter.kt`)

- Tanda tangan baru: `write(out: OutputStream, month: YearMonth, all: List<Transaction>, receiptsDir: File)`. Tanda tangan lama dihapus; semua pemanggil disesuaikan.
- `writeDetail`: header kolom ke-8 (indeks 7) = **"Struk"**, lebar kolom `24 * 256`. Untuk setiap transaksi dengan `receiptFile`:
  - baca file dari `receiptsDir`, buat thumbnail maksimal 120 px, compress JPEG quality 80;
  - `val idx = wb.addPicture(bytes, XSSFWorkbook.PICTURE_TYPE_JPEG)`;
  - `sheet.createDrawingPatriarch().createPicture(XSSFClientAnchor(0, 0, 0, 0, 7, rowIndex, 8, rowIndex + 1), idx)`;
  - `row.heightInPoints = 84f` agar gambar terlihat.
  - Jika file hilang/rusak, sel dibiarkan kosong dan ekspor tetap berhasil.
- Sheet **Rekap** dan **Kategori** tidak diubah. `ui/ExportScreen.kt` hanya menambah kalimat bahwa sheet Transaksi punya kolom Struk berisi foto.

### 5. Bug keyboard (`ui/AddEdit.kt`)

- Akar masalah: `enableEdgeToEdge()` membuat keyboard tidak meresize konten; `Scaffold` hanya memakai `WindowInsets.systemBars`, jadi IME menutupi isi form dan `bottomBar` (tombol Simpan).
- Perbaikan:
  - `Scaffold(modifier = Modifier.imePadding(), ...)` pada `AddEditScreen` — seluruh form naik di atas keyboard, termasuk tombol Simpan.
  - `BringIntoViewRequester` + `MutableInteractionSource` pada kolom **Nominal** dan **Keterangan**. `LaunchedEffect(isFocused)` → `delay(100)` → `bringIntoView()` supaya kolom yang difokus ikut tergulir ke terlihat.
- Manifest `adjustResize`, `MainActivity`, dan theme tidak diubah.

### 6. Versi & pengujian

- `app/build.gradle.kts`: `versionName = "1.2.0"`, `versionCode = 10200`.
- `ExcelExporterTest`: memanggil `write(..., tempDir)`, menambah assertion header "Struk", memastikan workbook tetap valid untuk data tanpa foto.
- Test baru `util/ReceiptStoreTest.kt` untuk fungsi murni `scaledSize` (misalnya gambar 2400×1200 → 1200×600; gambar kecil tidak dibesarkan).
- Perbaikan keyboard tidak punya unit test; verifikasi dilakukan dengan `gradlew test` + build, lalu pengecekan manual di perangkat oleh pemilik.

## Yang diserahkan ke builder

- Layout final kartu "Struk" dan warna tombol, selama tetap berada di form transaksi.
- Ukuran thumbnail akhir di kisaran 100–160 px dan quality JPEG 75–85.
- Detail `XSSFClientAnchor` dan tinggi baris, selama gambar terlihat di Excel.
- Copy teks di `ExportScreen` dan bentuk penanda "🧾" di `TransactionRow`.
