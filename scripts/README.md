# Bump versi aplikasi

`bump-version.ps1` menaikkan `versionName` dan `versionCode` di `app/build.gradle.kts`
memakai skema yang sama dengan parser auto-update: `versionCode = major*10000 + minor*100 + patch`.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\bump-version.ps1 -Part patch
powershell -ExecutionPolicy Bypass -File scripts\bump-version.ps1 -Part minor
powershell -ExecutionPolicy Bypass -File scripts\bump-version.ps1 -Part major
```

Tambahkan `-Commit` untuk membuat commit dan tag `vX.Y.Z` sekaligus:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\bump-version.ps1 -Part patch -Commit
git push origin main --tags
```

Setelah itu build `assembleRelease`, lalu upload APK ke rilis GitHub dengan nama
`Keuangan-Kantor-v<versi>.apk`. Auto-update hanya akan menawarkan pembaruan jika
`versionCode` rilis lebih besar dari versi yang terpasang.

Pengujian script:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\test-bump-version.ps1
```

Keystore rilis dan password ada di `local.properties` + folder `keystore/` (keduanya
gitignored). Back up keduanya; tanpa itu rilis berikutnya tidak bisa ditandatangani
dengan kunci yang sama.
