# scndoc 0.6

Efek → pilih filter → geser intensitas 0–100% → Terapkan. Nilai disimpan per halaman. Asli menonaktifkan slider. Pratinjau menggunakan resolusi lebih kecil untuk respons cepat. Potong dan Paraf menyatukan efek yang sudah diterapkan dengan gambar.

Menu tiga titik → Pengaturan tersedia di beranda dan editor. Resolusi serta efek awal berlaku untuk pindai dan impor berikutnya. Kualitas JPG dan ukuran kertas PDF dipakai saat ekspor. Jika target KB diisi, kompresi dapat mengurangi kualitas lebih lanjut.

## Pembaruan di aplikasi

Rilis stabil diterbitkan sebagai scndoc.apk pada GitHub Releases setelah tes dan build sukses di main, hanya bila rahasia SCNDOC_SIGNING tersedia dan tag versi baru. Naikkan versionCode serta versionName untuk setiap pembaruan. Aplikasi mengecek rilis publik ketika dibuka, maksimal sekali per menit selama proses berjalan. Menu lainnya menyediakan pemeriksaan manual. Tidak ada foto atau dokumen yang dikirim dalam pemeriksaan ini.

### Penyiapan satu kali di Windows

Gunakan GitHub CLI dan Android Studio atau JDK 17. Dari PowerShell di folder proyek, jalankan `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\setup-release.ps1`. Lokasi bawaan keystore adalah `$HOME\key\key`. Gunakan -KeyPath jika berbeda. Masukkan password asli hanya pada prompt keytool. Skrip memeriksa sertifikat, membuat salinan sementara dengan password acak, mengganti SCNDOC_SIGNING pada yohandeku32/scndoc, lalu menjalankan workflow. File asli tetap di komputer. Simpan cadangan terenkripsi. Jangan unggah keystore ke repo. Pemilik akses tulis workflow dapat menggunakan kunci rilis, jadi batasi akses tersebut.

### Penyiapan satu kali di Linux

Pemilik repo menjalankan `bash setup-release.sh` dari checkout main dengan JDK, openssl dan GitHub CLI yang sudah login. Skrip membuat kunci di ~/.local/share/scndoc-signing, memasukkannya ke GitHub Actions Secrets dan memulai workflow. Simpan cadangan aman. Jangan commit atau bagikan kunci maupun kata sandi. Jangan izinkan kode tidak tepercaya masuk ke main.

Pasang APK stabil pertama dari Releases. Build debug memakai kunci sementara yang berbeda. Ekspor dokumen ke penyimpanan umum sebelum mencopot debug jika Android menolak pemasangan. Versi lama sampai 0.3 belum memiliki pemeriksa pembaruan. Instalasi tetap memerlukan izin pengguna.

## Pemindaian

Android 9+ · Java · SDK 35 · Gradle 8.9 · JDK 17

Pindai membuka pemindai Google Play Services dengan deteksi batas kertas, koreksi perspektif, impor dari galeri dan alat pembersih. Modul dapat memerlukan unduhan pertama. Kamera biasa tersedia dari menu opsi. Impor menerima PDF lokal tanpa sandi, JPG dan PNG. Potong memperkirakan sudut kertas terang di atas meja gelap. Geser sudut sebelum menerapkan.

Efek Bersih meratakan cahaya lokal. Fotokopi menggunakan ambang adaptif. OCR Latin diproses di perangkat. Tanda tangan berupa tinta visual. Potong dan tanda tangan meratakan hasil edit saat ini ke gambar baru. Ekspor PDF memakai rasio asli, A4 atau F4 (210 × 330 mm). JPG mengekspor halaman aktif. Target KB bersifat perkiraan. Impor merasterisasi halaman dengan pilihan sisi panjang 1600, 2200 atau 3000 piksel, tanpa lapisan teks PDF.

Folder menyimpan salinan PDF dalam data pribadi aplikasi. Membuka PDF menambahkan halaman ke editor. Simpan juga ke penyimpanan umum lewat Ekspor sebelum menghapus aplikasi. Editor menggunakan cache sementara.

## Build
Gunakan Gradle 8.9 dengan JDK 17 dan Android SDK 35. Jalankan `gradle :app:testDebugUnitTest :app:assembleDebug`. GitHub Actions menyediakan arsip scndoc-debug. Kunci debug pada runner sementara bisa berubah antarbuild.

## Pemeriksaan perangkat
Uji pemindaian surat miring di meja gelap, periksa stempel pada efek Bersih, salin teks, tambahkan tanda tangan, ekspor PDF F4 dan JPG. Buka kembali salinan folder dan periksa urutan halaman.
