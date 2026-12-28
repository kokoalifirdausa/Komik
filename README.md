# KomikReader (Mirip Mihon)

Aplikasi Android pembaca komik berbasis **Kotlin + Jetpack Compose** dengan arsitektur **MVVM**, **Room**, dan **Coil**.

## Status: Tahap 1 — Pembaca File CBZ Lokal

Fitur yang sudah dibuat di Tahap 1:
- **Pembaca CBZ lokal** melalui Android Storage Access Framework (`Buka CBZ`) dengan izin URI persisten.
- **Natural sort halaman** (`page_2.jpg` tampil sebelum `page_10.jpg`) dan filter file non-gambar / `__MACOSX`.
- **Coil custom `CbzPageFetcher`** agar gambar dibaca langsung dari dalam arsip `.cbz` tanpa mengekstrak seluruh file ke disk.
- **Room Database** untuk menyimpan daftar komik yang diimpor, mode baca, dan **penanda halaman terakhir**.
- **Interface `ComicSource`** siap diperluas untuk sumber legal lain (server pribadi OPDS/REST, domain publik, dll.).
- **Mode baca dasar**: Kiri-ke-Kanan (`LTR`), Kanan-ke-Kiri (`RTL`), dan Gulir Vertikal (`Webtoon`), lengkap dengan pinch-to-zoom, double-tap zoom, slider halaman, dan mode gelap.

## Cara Build & Menjalankan (Tanpa Android Studio — GitHub Actions)

Proyek ini sudah dilengkapi workflow [build-apk.yml](.github/workflows/build-apk.yml) sehingga kamu tidak perlu menginstall Android Studio di laptop.

1. Buat repository baru di GitHub.
2. Push seluruh isi folder `d:\Website Koko\Apk Komik` ke branch `main`.
3. Buka tab **Actions** di repository GitHub kamu, lalu tunggu workflow **Build Android APK** selesai (ikon centang hijau).
4. Buka hasil run tersebut, lalu unduh artifact **`KomikReader-debug-apk`** di bagian bawah.
5. Ekstrak file ZIP-nya, salin `app-debug.apk` ke HP Android, dan install.
6. Di dalam aplikasi, ketuk tombol **Buka CBZ**, lalu pilih file `.cbz` (atau `.zip` berisi gambar) dari penyimpanan perangkat.

> Tips: Workflow juga bisa dijalankan manual kapan saja lewat tombol **Run workflow** di tab **Actions**.

## Rencana Tahap Berikutnya
- **Tahap 2**: Perpustakaan lengkap (kategori, pencarian, filter status/progres, pengaturan tema gelap/terang, kelola chapter).
- **Tahap 3**: Riwayat baca & integrasi **server pribadi** (`PersonalServerSource`) + **unduhan offline**.
- **Tahap 4**: **Backup & restore** data perpustakaan (JSON).
