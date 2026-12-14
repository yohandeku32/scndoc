# scndoc

Prototipe Android 9+ untuk memotret, mengimpor PDF/JPG/PNG, memutar dan menghapus halaman, serta menyimpan PDF gabungan atau JPG halaman aktif. Pilihan Asli, Abu-abu, Fotokopi dan Kontras berlaku per halaman.

Simpan sebelum keluar. Halaman kerja ada di cache lokal. PDF dirasterisasi hingga sisi panjang 2200 piksel sehingga teks asli tidak dapat dicari. PDF besar dapat membutuhkan banyak memori. Gunakan PDF lokal tanpa sandi.

## Build

Gunakan Android Studio dengan JDK 17, Android SDK 35 dan Gradle 8.9. Jalankan `gradle wrapper --gradle-version 8.9` dengan Gradle 8.9 terpasang, kemudian `./gradlew assembleDebug`. APK ada di app/build/outputs/apk/debug/.

## Uji manual

Foto surat, impor PDF dua halaman dan satu JPG. Periksa empat halaman, putar JPG dan pilih Fotokopi hanya pada halaman pertama. Ekspor PDF dan buka ulang di pembaca lain. Pastikan urutan, warna dan rotasi benar. Uji juga pembatalan kamera, penghapusan terakhir dan ekspor JPG.
