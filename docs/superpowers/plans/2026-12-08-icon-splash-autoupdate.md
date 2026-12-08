# Icon, Splash, dan Auto-Update Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Memberi aplikasi Keuangan Kantor ikon baru, loading screen Compose animatif, dan pembaruan otomatis dari GitHub Releases, lalu mempublikasikan repo private + APK rilis.

**Architecture:** Icon dan splash murni UI Compose. Auto-update memakai GitHub REST API lewat `HttpURLConnection` (tanpa dependensi baru), `DownloadManager` untuk unduh, `FileProvider` + `ACTION_VIEW` untuk install. Token baca-saja disuntikkan via `BuildConfig` dari `local.properties`; token admin hanya dipakai di sesi setup, tidak pernah disimpan.

**Tech Stack:** Kotlin 2.1.21, AGP 8.10.1, Compose BOM 2024.10.01, minSdk 26 / targetSdk 35, Room 2.7.1, JUnit 4, Apache POI 5.2.5.

**Spec:** `docs/superpowers/specs/2026-12-08-icon-splash-autoupdate-design.md`

## Global Constraints

- `versionName = "1.1.0"`, `versionCode = 10100` (`major*10000 + minor*100 + patch`).
- Nama aset rilis: `Keuangan-Kantor-v1.1.0.apk`; tag `v1.1.0`; repo `alphacasss/keuangan-kantor` (private).
- Token admin (classic, scope luas) hanya untuk API setup; **dilarang** disimpan di file proyek atau APK.
- Token aplikasi: fine-grained, `Contents: read`, satu repo, dari `local.properties` → `BuildConfig.GITHUB_TOKEN`. Jika kosong, update dinonaktifkan tanpa crash.
- `local.properties`, `keystore/`, `*.apk`, `build/`, `.gradle/` harus masuk `.gitignore`.
- Splash durasi total ~1,4 detik; update check tidak boleh menunggu splash dan tidak boleh menutupi splash.
- Semua teks UI berbahasa Indonesia, konsisten dengan file yang ada.

## Review Focus

- Token kosong / 401 / tanpa jaringan → tidak ada crash, update dilewati. Test: `UpdateCheckerTest` memakai token `""` dan respons 401 → `null`.
- Tag rilis tidak konvensional (`v1.1`, `release-1.1.0`) → `parseVersionCode` mengembalikan `-1`, tidak mengubah UI. Test: `VersionTest`.
- JSON rilis tanpa aset `Keuangan-Kantor-v*.apk` → `ReleaseParser.parse` mengembalikan `null`. Test: `ReleaseParserTest`.
- "Nanti" ditekan → tidak ada dialog lagi selama 24 jam walau cache 6 jam kedaluwarsa. Test: `UpdatePreferencesTest`.
- Izin install ditolak / `ACTION_VIEW` gagal → fallback membuka `releaseUrl` di browser. Verifikasi manual di perangkat.

---

### Task 1: Git init, .gitignore, dan repo GitHub

**Files:**
- Create: `.gitignore`
- Create: `docs/superpowers/specs/2026-12-08-icon-splash-autoupdate-design.md` (sudah ada)
- Create: `docs/superpowers/plans/2026-12-08-icon-splash-autoupdate.md` (sudah ada)

**Interfaces:**
- Produces: remote `origin` = `https://github.com/alphacasss/keuangan-kantor.git`, branch `main` ter-push.

- [ ] **Step 1: Buat `.gitignore`**

Isi minimal: `.gradle/`, `local.properties`, `.idea/`, `*.iml`, `app/build/`, `build/`, `keystore/`, `*.apk`, `captures/`, `.kotlin/`.

- [ ] **Step 2: Init & commit awal**

Run: `git init`, `git add .`, `git commit -m "Initial commit: Keuangan Kantor"`
Expected: commit dibuat, `local.properties` tidak ikut ter-add (`git status` bersih untuk file itu).

- [ ] **Step 3: Buat repo private via API**

Run dengan token admin di env (jangan print token):
`POST https://api.github.com/user/repos` body `{"name":"keuangan-kantor","private":true,"description":"Aplikasi keuangan kantor Android"}`, header `Authorization: Bearer $env:GH_TOKEN`.
Expected: HTTP 201, `full_name = alphacasss/keuangan-kantor`.

- [ ] **Step 4: Push**

Run: `git remote add origin https://github.com/alphacasss/keuangan-kantor.git`, `git branch -M main`, `git push -u origin main`.
Expected: push sukses (credential helper Windows/Git Credential Manager atau token di URL untuk sesi ini).

- [ ] **Step 5: Commit**

Task ini sudah menghasilkan commit di Step 2.

---

### Task 2: Ikon adaptive baru

**Files:**
- Create: `app/src/main/res/values/ic_launcher_background.xml`
- Create: `app/src/main/res/drawable/ic_launcher_foreground.xml`
- Create: `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- Modify: `app/src/main/AndroidManifest.xml` (tambah `android:icon`, `android:roundIcon` pada `<application>`)

**Interfaces:**
- Produces: `@mipmap/ic_launcher` yang dipakai launcher.

- [ ] **Step 1: Buat resource ikon**

Background: `@color/ic_launcher_background` = `#0F766E` didefinisikan di `ic_launcher_background.xml` sebagai `<color>`.
Foreground: `<vector>` 108×108 viewport, grafik batang putih naik + aksen koin `#5EEAD4`, tanpa teks.
`mipmap-anydpi-v26/ic_launcher.xml`: `<adaptive-icon>` dengan `<background android:drawable="@color/ic_launcher_background"/>` dan `<foreground android:drawable="@drawable/ic_launcher_foreground"/>`.

- [ ] **Step 2: Pasang di manifest**

Tambahkan `android:icon="@mipmap/ic_launcher"` dan `android:roundIcon="@mipmap/ic_launcher"` ke tag `<application>`.

- [ ] **Step 3: Verifikasi build**

Run: `.\gradlew.bat assembleDebug --console=plain`
Expected: BUILD SUCCESSFUL, tidak ada error resource.

- [ ] **Step 4: Commit**

`git add app/src/main/res app/src/main/AndroidManifest.xml && git commit -m "feat: add adaptive app icon"`

---

### Task 3: Splash Compose animatif

**Files:**
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/SplashScreen.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/MainScreen.kt`

**Interfaces:**
- Consumes: `KantorKeuanganTheme`, `Teal700`, `Teal100` dari `ui/theme/Theme.kt`.
- Produces: composable `SplashScreen(onFinished: () -> Unit)`; route `"splash"` sebagai start destination.

- [ ] **Step 1: Buat `SplashScreen`**

Signature: `@Composable fun SplashScreen(onFinished: () -> Unit)`.
Background `Teal700` penuh layar; ikon aplikasi di tengah (pakai `Image(painterResource(R.drawable.ic_launcher_foreground), ...)`), judul "Keuangan Kantor", subtitle "Catat pemasukan dan pengeluaran kantor dalam sekali tap".
Animasi: `Animatable(0f)` untuk alpha dan `Animatable(0.85f)` untuk scale; `animateTo(1f, tween(600, FastOutSlowInEasing))` di `LaunchedEffect(Unit)`; teks delayed 200ms; `delay(1400)` lalu `onFinished()`.

- [ ] **Step 2: Pasang ke navigasi**

Di `MainScreen`: `startDestination = "splash"`, tambah `composable("splash") { SplashScreen(onFinished = { nav.navigate("dashboard") { popUpTo("splash") { inclusive = true }; launchSingleTop = true } }) }`. Biarkan `showBar` tetap hanya untuk `NAV_ITEMS`.

- [ ] **Step 3: Verifikasi manual**

Run: `.\gradlew.bat assembleDebug`, install ke perangkat, buka aplikasi.
Expected: splash teal ~1,4 detik dengan ikon + teks, lalu dashboard; tombol back tidak kembali ke splash.

- [ ] **Step 4: Commit**

`git commit -am "feat: add animated compose splash screen"`

---

### Task 4: Version, signing, dan konfigurasi token

**Files:**
- Modify: `app/build.gradle.kts`
- Create: `keystore/` (di luar VCS, berisi `.jks` yang di-generate)
- Modify: `local.properties` (lokal, tidak ter-commit)

**Interfaces:**
- Produces: `BuildConfig.GITHUB_TOKEN`, `BuildConfig.VERSION_CODE = 10100`, signingConfig `release`.

- [ ] **Step 1: Naikkan versi & aktifkan BuildConfig**

Di `defaultConfig`: `versionCode = 10100`, `versionName = "1.1.0"`. Tambah `buildFeatures { compose = true; buildConfig = true }`. Tambah `buildConfigField("String", "GITHUB_TOKEN", "\"${token}\"")` dengan `token` dibaca dari `local.properties` key `github.token` (default `""`).

- [ ] **Step 2: Generate keystore**

Run `keytool -genkeypair -v -keystore keystore/keuangan-kantor.jks -alias keuangan-kantor -keyalg RSA -keysize 2048 -validity 36500 -storepass <dari local> -keypass <dari local> -dname "CN=Keuangan Kantor"`.
Simpan `keystore.password`, `keystore.alias`, `keystore.alias.password` di `local.properties`.

- [ ] **Step 3: Tambah signingConfigs**

`signingConfigs { create("release") { storeFile = file("../keystore/keuangan-kantor.jks"); storePassword = <dari local>; keyAlias = <dari local>; keyPassword = <dari local> } }`, lalu `buildTypes.release.signingConfig = signingConfigs.getByName("release")`.

- [ ] **Step 4: Verifikasi**

Run: `.\gradlew.bat assembleRelease --console=plain`
Expected: `app-release.apk` di `app/build/outputs/apk/release/`, ter-sign (cek `apksigner verify --print-certs`).

- [ ] **Step 5: Commit**

`git commit -am "build: bump version, add release signing and token config"` (file `local.properties` dan keystore tidak ikut).

---

### Task 5: Parser versi dan rilis (TDD)

**Files:**
- Create: `app/src/test/java/id/zoldy/kantorkeuangan/updater/VersionTest.kt`
- Create: `app/src/test/java/id/zoldy/kantorkeuangan/updater/ReleaseParserTest.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/updater/Version.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/updater/ReleaseInfo.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/updater/ReleaseParser.kt`

**Interfaces:**
- Consumes: `org.json` (bawaan Android).
- Produces: `Version.parseVersionCode(tag: String): Int`, `Version.isNewer(latest: Int, current: Int): Boolean`; `data class ReleaseInfo(val tagName: String, val versionCode: Int, val apkUrl: String, val releaseUrl: String, val notes: String)`; `ReleaseParser.parse(json: String): ReleaseInfo?`.

- [ ] **Step 1: Tulis test gagal `VersionTest`**

Assertions: `parseVersionCode("v1.1.0") == 10100`, `parseVersionCode("v10.20.30") == 102030`, `parseVersionCode("v1.1") == -1`, `parseVersionCode("release-1.1.0") == -1`, `isNewer(10100, 10000) == true`, `isNewer(10100, 10100) == false`.

- [ ] **Step 2: Jalankan, pastikan gagal**

Run: `.\gradlew.bat testDebugUnitTest --tests "*VersionTest" --console=plain`
Expected: FAIL (`Version` belum ada).

- [ ] **Step 3: Implementasi `Version` & `ReleaseInfo`**

`parseVersionCode`: regex `^v?(\d+)\.(\d+)\.(\d+)$`, hasil `major*10000 + minor*100 + patch`, invalid → `-1`. `isNewer`: `latest > current && latest > 0`.

- [ ] **Step 4: Tulis test gagal `ReleaseParserTest`**

JSON contoh memuat `tag_name: "v1.1.0"`, `html_url`, `body`, dan `assets` dengan `name: "Keuangan-Kantor-v1.1.0.apk"` + `browser_download_url`. Assertion: field `ReleaseInfo` sesuai. Test kedua: assets hanya berisi `notes.txt` → `null`.

- [ ] **Step 5: Jalankan, pastikan gagal**

Run: `.\gradlew.bat testDebugUnitTest --tests "*ReleaseParserTest" --console=plain`
Expected: FAIL (`ReleaseParser` belum ada).

- [ ] **Step 6: Implementasi `ReleaseParser`**

Parsing `JSONObject`; cari aset dengan regex `^Keuangan-Kantor-v.*\.apk$`; kembalikan `null` bila tag/asset/URL tidak ada atau `parseVersionCode == -1`.

- [ ] **Step 7: Jalankan semua test, pastikan hijau**

Run: `.\gradlew.bat testDebugUnitTest --console=plain`
Expected: PASS (termasuk `FormatTest`, `ExcelExporterTest` yang sudah ada).

- [ ] **Step 8: Commit**

`git commit -am "feat: parse GitHub release metadata"`

---

### Task 6: UpdateChecker dan preferensi snooze/cache (TDD)

**Files:**
- Create: `app/src/test/java/id/zoldy/kantorkeuangan/updater/UpdateCheckerTest.kt`
- Create: `app/src/test/java/id/zoldy/kantorkeuangan/updater/UpdatePreferencesTest.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/updater/UpdateChecker.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/updater/UpdatePreferences.kt`

**Interfaces:**
- Consumes: `BuildConfig.GITHUB_TOKEN`, `ReleaseParser.parse`.
- Produces: `class UpdateChecker(private val token: String, private val urlFactory: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection }) { fun checkLatest(): ReleaseInfo? }` (blocking IO); `class UpdatePreferences(context: Context)` dengan `shouldCheck(now: Long): Boolean`, `saveChecked(now: Long)`, `isSnoozed(versionCode: Int, now: Long): Boolean`, `snooze(versionCode: Int, now: Long)`.

- [ ] **Step 1: Tulis test gagal `UpdatePreferencesTest`**

Assertions dengan waktu buatan: `shouldCheck(0) == true`; setelah `saveChecked(0)`, `shouldCheck(5h) == false` dan `shouldCheck(7h) == true`; `snooze(10100, 0)` → `isSnoozed(10100, 23h) == true`, `isSnoozed(10100, 25h) == false`, `isSnoozed(10200, 23h) == false` (per-versi).

- [ ] **Step 2: Implementasi `UpdatePreferences`**

`SharedPreferences` "update_prefs": key `last_check`, `snooze_until_<versionCode>`. Konstanta `CACHE_MS = 6 * 60 * 60 * 1000`, `SNOOZE_MS = 24 * 60 * 60 * 1000`.

- [ ] **Step 3: Tulis test gagal `UpdateCheckerTest`**

Dua assertion: `UpdateChecker("").checkLatest() == null` (token kosong → skip tanpa request); `UpdateChecker("bad").checkLatest() == null` bila server mengembalikan 401. Gunakan `HttpURLConnection` yang di-inject lewat constructor opsional `(token: String, urlFactory: (String) -> HttpURLConnection)` agar test tanpa jaringan.

- [ ] **Step 4: Implementasi `UpdateChecker`**

GET `https://api.github.com/repos/alphacasss/keuangan-kantor/releases/latest`, timeout 10 detik, header `Accept: application/vnd.github+json`, `X-GitHub-Api-Version: 2022-11-28`, `Authorization: Bearer <token>`. Status 200 → body → `ReleaseParser.parse`; selain itu → `null`. Token kosong → langsung `null`.

- [ ] **Step 5: Verifikasi**

Run: `.\gradlew.bat testDebugUnitTest --tests "*Update*Test" --console=plain`
Expected: PASS.

- [ ] **Step 6: Commit**

`git commit -am "feat: GitHub update checker and snooze preferences"`

---

### Task 7: UI dialog update + wiring

**Files:**
- Modify: `app/src/main/AndroidManifest.xml` (INTERNET, REQUEST_INSTALL_PACKAGES, provider)
- Create: `app/src/main/res/xml/file_paths.xml`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/updater/ApkInstaller.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/UpdateDialog.kt`
- Create: `app/src/main/java/id/zoldy/kantorkeuangan/ui/UpdateViewModel.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/Dashboard.kt`
- Modify: `app/src/main/java/id/zoldy/kantorkeuangan/ui/MainScreen.kt`

**Interfaces:**
- Consumes: `ReleaseInfo`, `UpdateChecker`, `UpdatePreferences`, `ApkInstaller` dari Task 5–6.
- Produces: `UpdateViewModel` dengan `available: StateFlow<ReleaseInfo?>`, `checkIfNeeded()`, `snooze()`, `download()`, `openInBrowser()`; composable `UpdateDialog(info, onDownload, onSnooze, onOpenBrowser, onDismiss)`.

- [ ] **Step 1: Izin & FileProvider**

Manifest: `<uses-permission android:name="android.permission.INTERNET"/>`, `<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES"/>`, provider `androidx.core.content.FileProvider` authority `${applicationId}.fileprovider`, `exported=false`, `grantUriPermissions=true`, meta-data `@xml/file_paths`. `file_paths.xml`: `<paths><external-path name="downloads" path="Download/" /></paths>`.

- [ ] **Step 2: Implementasi `ApkInstaller`**

Signature: `class ApkInstaller(private val context: Context) { fun download(info: ReleaseInfo, onResult: (Boolean) -> Unit) }`.
Gunakan `DownloadManager` ke `Environment.DIRECTORY_DOWNLOADS` dengan nama `Keuangan-Kantor-v<versi>.apk`. Daftarkan `BroadcastReceiver` dinamis untuk `ACTION_DOWNLOAD_COMPLETE`; saat selesai, `FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))` → `ACTION_VIEW` + `FLAG_GRANT_READ_URI_PERMISSION` + `FLAG_ACTIVITY_NEW_TASK`. Jika gagal/izin ditolak, `onResult(false)` dan ViewModel membuka `releaseUrl` di browser.

- [ ] **Step 3: Implementasi `UpdateDialog`**

`AlertDialog` dengan judul "Versi baru tersedia", teks `info.tagName` + `info.notes`, tiga tombol: "Unduh & pasang", "Nanti", "Buka di GitHub", plus dismiss.

- [ ] **Step 4: Implementasi `UpdateViewModel`**

`checkIfNeeded()`: jika `token.isBlank()` atau `!prefs.shouldCheck(now)` → return; `viewModelScope.launch(Dispatchers.IO)` → `checker.checkLatest()`; simpan `saveChecked`; bila `Version.isNewer(info.versionCode, BuildConfig.VERSION_CODE)` dan `!prefs.isSnoozed(...)` → `available.value = info`. `snooze()` → `prefs.snooze(info.versionCode, now)` + clear state. `download()` → `ApkInstaller.download` + fallback browser.

- [ ] **Step 5: Wiring UI**

Di `DashboardScreen`: `LaunchedEffect(Unit) { updateVm.checkIfNeeded() }` (hanya sekali setelah splash), tombol "Cek update" di baris versi, dan `updateVm.available` → `UpdateDialog`. Di `MainScreen`: buat `UpdateViewModel` satu kali dan teruskan ke `DashboardScreen`.

- [ ] **Step 6: Verifikasi manual**

Run build + install; buka aplikasi; pastikan splash tetap ~1,4 detik dan dashboard tampil. Matikan jaringan → tidak ada crash. Tekan "Cek update" → tidak ada error.

- [ ] **Step 7: Commit**

`git commit -am "feat: in-app update dialog and APK installer"`

---

### Task 8: Rilis GitHub + APK + push akhir

**Files:**
- Modify: `app/build.gradle.kts` (jika perlu)
- Create (lokal): `Keuangan-Kantor-v1.1.0.apk`

**Interfaces:**
- Consumes: `app/build/outputs/apk/release/app-release.apk` dari Task 4.
- Produces: release `v1.1.0` di `alphacasss/keuangan-kantor` dengan aset `Keuangan-Kantor-v1.1.0.apk`.

- [ ] **Step 1: Build & salin APK**

Run: `.\gradlew.bat assembleRelease --console=plain`; copy `app-release.apk` → `Keuangan-Kantor-v1.1.0.apk` (file ini gitignored).

- [ ] **Step 2: Buat release via API (token admin, jangan print)**

`POST https://api.github.com/repos/alphacasss/keuangan-kantor/releases` body `{"tag_name":"v1.1.0","name":"Keuangan Kantor v1.1.0","body":"Ikon baru, splash animatif, auto-update via GitHub Releases.","draft":false,"prerelease":false}`.
Expected: HTTP 201, ada `upload_url`.

- [ ] **Step 3: Upload aset**

`POST <upload_url>?name=Keuangan-Kantor-v1.1.0.apk` dengan `Content-Type: application/vnd.android.package-archive` dan binary APK.
Expected: HTTP 201, `browser_download_url` terisi.

- [ ] **Step 4: Push commit terakhir**

Run: `git add docs app && git commit -m "docs: record implementation plan" && git push origin main`
Expected: push sukses.

- [ ] **Step 5: Verifikasi akhir**

Run: `GET https://api.github.com/repos/alphacasss/keuangan-kantor/releases/latest` (dengan token admin).
Expected: `tag_name = v1.1.0`, aset `Keuangan-Kantor-v1.1.0.apk` ada. Run `.\gradlew.bat assembleDebug testDebugUnitTest --console=plain` → BUILD SUCCESSFUL.

- [ ] **Step 6: Serahkan token baca-saja**

Minta pemilik membuat fine-grained PAT `Contents: read` untuk repo `keuangan-kantor`, lalu isi `github.token` di `local.properties` dan build ulang. Sampai itu, fitur update otomatis tidak aktif (sesuai desain, tanpa crash).
