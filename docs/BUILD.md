# Build dan rilis scndoc

## Build lokal

Gunakan JDK 17, Gradle 8.9, dan Android SDK 35.

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

APK debug tersedia di `app/build/outputs/apk/debug/`. Kunci debug berbeda dari kunci rilis. Ekspor dokumen ke penyimpanan umum sebelum mencopot aplikasi.

## Rilis stabil

1. Naikkan `versionCode` dan `versionName` di `app/build.gradle`.
2. Tulis catatan perubahan di `app/src/main/assets/changes/<versionName>.txt`.
3. Push ke `main` dan periksa [GitHub Actions](https://github.com/yohandeku32/scndoc/actions).

Workflow memeriksa sertifikat APK sebelum menerbitkan `scndoc.apk` dengan tag `v<versionName>-<versionCode>`. Aplikasi membaca tag, nama berkas, dan catatan dari rilis terbaru.

## Pemulihan kunci rilis di Windows

Khusus pemilik repositori. Gunakan keystore asli dengan alias `scndoc`. Instal GitHub CLI dan Android Studio atau JDK 17. Jalankan dari folder proyek di PowerShell.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\setup-release.ps1
```

Lokasi bawaan keystore adalah `$HOME\key\key`. Gunakan `-KeyPath` untuk lokasi lain. Skrip memeriksa sertifikat, mengganti `SCNDOC_SIGNING` dengan salinan yang dilindungi kata sandi acak, lalu memulai workflow.

Simpan cadangan terenkripsi di luar repositori. Batasi akses tulis ke workflow. Kunci baru yang dibuat oleh skrip Linux tidak cocok dengan sertifikat rilis yang sudah terpasang.
