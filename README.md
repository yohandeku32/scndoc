# scndoc 0.2

Android 9+ · Java · SDK 35 · Gradle 8.9 · JDK 17

Pindai membuka pemindai Google Play Services dengan deteksi batas kertas, koreksi perspektif, impor dari galeri dan alat pembersih. Modul dapat memerlukan unduhan pertama. Kamera biasa tersedia dari menu opsi. Impor menerima PDF lokal tanpa sandi, JPG dan PNG. Potong memperkirakan sudut kertas terang di atas meja gelap. Geser sudut sebelum menerapkan.

Efek Bersih meratakan cahaya lokal. Fotokopi menggunakan ambang adaptif. OCR Latin diproses di perangkat. Tanda tangan berupa tinta visual. Potong dan tanda tangan meratakan hasil edit saat ini ke gambar baru. Ekspor PDF memakai rasio asli, A4 atau F4 (210 × 330 mm). JPG mengekspor halaman aktif. Target KB bersifat perkiraan. Impor merasterisasi halaman hingga sisi panjang 2200 piksel, tanpa lapisan teks PDF.

Folder menyimpan salinan PDF dalam data pribadi aplikasi. Membuka PDF menambahkan halaman ke editor. Simpan juga ke penyimpanan umum lewat Ekspor sebelum menghapus aplikasi. Editor menggunakan cache sementara.

## Build
Gunakan Gradle 8.9 dengan JDK 17 dan Android SDK 35. Jalankan `gradle :app:testDebugUnitTest :app:assembleDebug`. GitHub Actions menyediakan arsip scndoc-debug. Kunci debug pada runner sementara bisa berubah antarbuild.

## Pemeriksaan perangkat
Uji pemindaian surat miring di meja gelap, periksa stempel pada efek Bersih, salin teks, tambahkan tanda tangan, ekspor PDF F4 dan JPG. Buka kembali salinan folder dan periksa urutan halaman.
