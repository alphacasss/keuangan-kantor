# Desain: Icon Baru, Loading Screen, dan Auto-Update via GitHub Releases

Tanggal: 2026-12-08
Proyek: Keuangan Kantor (Android, Kotlin, Jetpack Compose, Room)

## Intent

Aplikasi sudah berfungsi (dashboard, transaksi, ekspor Excel) dan build hijau. Pemilik ingin tiga hal sebelum kode dipublikasikan: identitas visual baru (icon), layar loading animatif saat buka aplikasi, dan mekanisme pembaruan mandiri lewat GitHub Releases sehingga tidak perlu install ulang manual setiap ada versi baru. Kode juga akan dipush ke repo GitHub private baru bernama `keuangan-kantor`, lengkap dengan rilis APK perdana.

## Goals

- Ikon launcher baru berbasis vector dengan identitas teal yang konsisten dengan tema aplikasi, terpasang benar di manifest (sekarang aset lama ada tetapi tidak direferensikan).
- Loading screen Compose animatif yang muncul saat aplikasi dibuka, lalu masuk ke dashboard.
- Auto-update: cek rilis terbaru saat aplikasi dibuka, unduh APK, dan ajukan install; dengan fallback membuka halaman rilis di browser.
- Repo GitHub private `keuangan-kantor` berisi source + rilis APK dengan nama sesuai aplikasi.
- Versi aplikasi dinaikkan ke `1.1.0` dengan `versionCode = 10100` (skema `major*10000 + minor*100 + patch`, sama dengan hasil parser tag) sebagai rilis perdana yang memuat fitur ini.

## Non-goals / Anti-goals

- Tidak mengubah fitur keuangan yang sudah ada (CRUD transaksi, grafik, ekspor Excel).
- Tidak mempublish ke Play Store; distribusi tetap sideload APK.
- Tidak menyimpan token dengan izin tulis repo. Token hanya untuk baca rilis.
- Auto-update tidak boleh memaksa update setiap kali aplikasi dibuka; tombol "Nanti" harus benar-benar menunda.
- Tidak menambah dependensi jaringan pihak ketiga.

## Constraints

- `minSdk 26`, `targetSdk 35`, Kotlin 2.1.21, AGP 8.10.1, Compose BOM 2024.10.01.
- Belum ada `INTERNET` / `REQUEST_INSTALL_PACKAGES` di manifest; belum ada `FileProvider`.
- `gh` CLI tidak terpasang; satu-satunya jalan otomatis adalah GitHub REST API memakai PAT.
- Repo bersifat private, jadi endpoint API harus mengirim header `Authorization: Bearer <token>`.
- Token di APK bersifat dapat diekstrak: harus fine-grained, scope `Contents: read`, dibatasi satu repo, dan mudah di-rotate.
- Perlu dua kredensial berbeda: token istimewa (scope repo write) hanya dipakai sekali di sesi ini untuk membuat repo, push, dan upload aset rilis — tidak pernah disimpan di file proyek; dan token baca-saja khusus aplikasi yang dibuat setelah repo ada.

## Approaches yang dipertimbangkan

### Icon
1. **Vector adaptive icon baru (dipilih)** — `mipmap-anydpi-v26/ic_launcher.xml` dengan layer background teal dan foreground grafik batang + koin, plus drawable fallback. Ringan, tajam di semua density, tidak butuh aset gambar.
2. Generate bitmap/icon dengan tool AI — butuh aset biner dan kurang konsisten dengan tema vector yang sudah ada. Ditolak.
3. Pakai aset lama — ditolak pemilik karena ingin identitas baru.

### Loading screen
1. **Composable splash di NavHost (dipilih)** — `splash` sebagai `startDestination`, animasi fade+scale logo dan teks selama ~1,4 detik, lalu `navigate("dashboard")` dengan `popUpTo("splash") { inclusive = true }`. Kontrol penuh, lintas API, tidak perlu dependensi `core-splashscreen`.
2. Splash native Android 12+ — lebih "benar" secara platform, tapi pemilik memilih splash Compose animatif dan tidak memberi ruang untuk animasi logo. Ditolak.

### Auto-update
1. **Cek otomatis + unduh + install dengan fallback browser (dipilih)** — cek saat aplikasi dibuka, dialog saat ada versi lebih baru, `DownloadManager` untuk unduh, `FileProvider` + `ACTION_VIEW` untuk install. Jika izin install ditolak / gagal, buka `html_url` rilis di browser. Paling sesuai dengan permintaan "auto update".
2. Cek otomatis + buka halaman rilis saja — lebih aman, tapi tidak benar-benar mengunduh otomatis. Ditolak pemilik.
3. Tombol cek manual — tidak memenuhi kata "auto". Ditolak.

## Design yang disetujui

### 1. Ikon
- File baru: `res/mipmap-anydpi-v26/ic_launcher.xml` (`<adaptive-icon>` dengan `background` `@drawable/ic_launcher_background` dan `foreground` `@drawable/ic_launcher_foreground`), plus `res/values/ic_launcher_background.xml`, `res/drawable/ic_launcher_foreground.xml`.
- Motif: kotak background teal `#0F766E`; foreground grafik batang putih naik dengan satu koin/lingkaran aksen `#5EEAD4`. Tanpa teks kecil agar terbaca di ukuran launcher.
- Manifest: `android:icon="@mipmap/ic_launcher"` dan `android:roundIcon="@mipmap/ic_launcher"` pada `<application>`.
- Aset lama di `mipmap-anydpi/ic_launcher.xml` dipertahankan sebagai fallback drawable statis.

### 2. Splash Compose
- File baru `ui/SplashScreen.kt`: background `Teal700`, ikon di tengah, judul "Keuangan Kantor", subtitle "Catat pemasukan dan pengeluaran kantor".
- Animasi: `Animatable` untuk alpha (0f→1f) dan scale (0.85f→1f), `tween(600, FastOutSlowInEasing)`; teks fade-in dengan delay 200ms; total tampil ~1,4 detik.
- `MainScreen`: `startDestination = "splash"`; splash memanggil `onFinished` → `nav.navigate("dashboard") { popUpTo("splash") { inclusive = true }; launchSingleTop = true }`.
- Bottom navigation tetap tersembunyi di splash (syarat `showBar` sudah hanya untuk tiga route utama).
- Tombol back tidak menampilkan splash lagi setelah selesai.

### 3. Auto-update
- Izin baru di manifest: `android.permission.INTERNET`, `android.permission.REQUEST_INSTALL_PACKAGES`.
- File baru:
  - `updater/ReleaseInfo.kt` — data class (`tagName`, `apkUrl`, `releaseUrl`, `versionCode`, `notes`).
  - `updater/UpdateChecker.kt` — `HttpURLConnection` GET ke `https://api.github.com/repos/zoldy/keuangan-kantor/releases/latest`, header `Accept: application/vnd.github+json` dan `Authorization: Bearer <BuildConfig.GITHUB_TOKEN>`; parse JSON via `org.json`; pilih aset dengan nama `Keuangan-Kantor-v*.apk`; parsing `versionCode` dari tag `vX.Y.Z`.
  - `updater/Version.kt` — `parseVersionCode(tag: String): Int` murni untuk dites.
  - `ui/UpdateDialog.kt` — dialog Compose dengan versi terbaru, catatan rilis, tombol "Unduh & pasang" / "Nanti" / "Buka di GitHub".
  - `updater/ApkInstaller.kt` — `DownloadManager` ke Downloads, `BroadcastReceiver` saat selesai, `FileProvider.getUriForFile` + `ACTION_VIEW` + `FLAG_GRANT_READ_URI_PERMISSION`; fallback `ACTION_VIEW` ke `releaseUrl` bila install gagal.
- Provider: `res/xml/file_paths.xml` (`<external-path name="downloads" path="Download/" />`) dan `<provider android:name="androidx.core.content.FileProvider" ... android:authorities="${applicationId}.fileprovider" android:exported="false" android:grantUriPermissions="true">`.
- Token: `local.properties` → `github.token=<PAT>`; `app/build.gradle.kts` membacanya dan menulis `buildConfigField("String", "GITHUB_TOKEN", "\"...\"")`; `buildFeatures.buildConfig = true`. `local.properties` masuk `.gitignore`. Jika token kosong, fitur update dinonaktifkan dengan anggun (tanpa crash).
- Penempatan UI: cek otomatis sekali pada **cold start**, dimulai setelah splash selesai dan route `dashboard` aktif (splash tidak menunggu jaringan, dialog tidak bisa menutupi splash), plus baris "Versi aplikasi 1.1.0 · Cek update" di bawah dashboard.
- `SharedPreferences` menyimpan dua hal terpisah: hasil cek terakhir + waktunya (cache 6 jam) dan timestamp snooze **per versi** (24 jam) yang ditulis tombol "Nanti". Snooze diperiksa lebih dulu sebelum cache, sehingga tidak ada dialog yang muncul lagi di dalam jendela 24 jam meski cache kedaluwarsa.
- Membandingkan versi: `latestVersionCode > BuildConfig.VERSION_CODE`, dengan `versionCode = 10100` untuk `1.1.0`.
- Unit test murni: `VersionTest` (parse `v1.1.0` → 10100? gunakan skema `major*10000 + minor*100 + patch`) dan parser JSON release dengan response contoh.

### 4. Signing
- Generate keystore release baru dengan `keytool` (alias `keuangan-kantor`, RSA 2048, berlaku 100+ tahun), disimpan di `keystore/keuangan-kantor.jks` yang masuk `.gitignore`.
- Password keystore dan key disimpan di `local.properties` (`keystore.password`, `keystore.alias`, `keystore.alias.password`), dibaca oleh `signingConfigs["release"]` di `app/build.gradle.kts`.
- APK rilis (`assembleRelease`) ditandatangani kunci ini. Dependensi `coreLibraryDesugaring` sudah ada; tidak ada perubahan dex khusus.
- Karena APK debug saat ini memakai kunci debug, pemasangan rilis pertama di perangkat uji harus uninstall aplikasi lama sekali. Pembaruan berikutnya antar-rilis akan otomatis karena kunci sama.
- Pemilik bertugas membackup file keystore dan password; tanpa itu rilis berikutnya tidak bisa ditandatangani.

### 5. Repo & rilis GitHub
- `git init` di root proyek, `.gitignore` (build/, .gradle/, local.properties, .idea/, `*.apk`, `captures/`), commit awal "Initial commit: Keuangan Kantor".
- Buat repo private `keuangan-kantor` milik `zoldy` via `POST /user/repos` dengan PAT.
- Push branch `main`.
- Build APK rilis `versionName 1.1.0`, `versionCode 2`; salin ke `Keuangan-Kantor-v1.1.0.apk`.
- Buat release/tag `v1.1.0` via API, upload aset APK dengan `Content-Type: application/vnd.android.package-archive`.
- Catatan rilis berisi daftar fitur icon baru, splash, dan auto-update.

## Yang diserahkan ke builder

- Detail path vector ikon (bentuk batang/koin) dan warna akhir selama tetap dalam palet teal.
- Durasi animasi final di kisaran 1,2–1,6 detik.
- Copy dialog dan penanganan error jaringan (retry sekali, lalu diam).
- Nama file aset rilis tetap `Keuangan-Kantor-v<versi>.apk`.
