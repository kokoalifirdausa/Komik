# KomikReader (Mirip Mihon)

Aplikasi Android pembaca komik berbasis **Kotlin + Jetpack Compose** dengan arsitektur **MVVM**, **Room**, dan **Coil**.

## Status: Lengkap (Tahap 1–4 Selesai — v1.0.0)

### Tahap 1 — Pembaca File CBZ Lokal
- **Pembaca CBZ lokal** melalui Android Storage Access Framework (`Buka CBZ`) dengan izin URI persisten.
- **Natural sort halaman** (`page_2.jpg` tampil sebelum `page_10.jpg`) dan filter file non-gambar / `__MACOSX`.
- **Coil custom `CbzPageFetcher`** agar gambar dibaca langsung dari dalam arsip `.cbz` tanpa mengekstrak seluruh file ke disk.
- **Interface `ComicSource`** siap diperluas untuk sumber legal lain (server pribadi OPDS/REST, domain publik, dll.).
- **Mode baca**: Kiri-ke-Kanan (`LTR`), Kanan-ke-Kiri (`RTL`), dan Gulir Vertikal (`Webtoon`), lengkap dengan pinch-to-zoom, double-tap zoom, slider halaman, dan penanda halaman terakhir otomatis.

### Tahap 2 — Perpustakaan, Kategori, Pencarian, Filter & Tema
- **Pencarian real-time** berdasarkan judul atau kategori dari `TopAppBar`.
- **Chip kategori** dinamis (`Semua`, `Lokal`, `Manga`, `Manhwa`, `Manhua`, `Komik Barat`, + kategori buatan sendiri).
- **Filter status & urutkan** lewat Bottom Sheet:
  - Status: `Semua`, `Belum Dibaca`, `Sedang Dibaca`, `Selesai`, `Favorit`.
  - Urutkan: `Terakhir Dibaca`, `Terbaru Ditambahkan`, `Judul (A–Z)`, `Halaman Terbanyak`.
- **Opsi komik (tekan lama / tombol `⋮`)**: edit judul, atur kategori, toggle favorit, pilih mode baca default, lanjut baca, atau hapus dari perpustakaan.
- **Toggle mode gelap/terang** yang tersimpan permanen.

### Tahap 3 — Riwayat Baca, Server Pribadi & Unduhan Offline
- **Navigasi bawah** (`Perpustakaan`, `Riwayat`, `Server`).
- **Riwayat baca** (Room DB v3 `MIGRATION_2_3`) otomatis mencatat komik terakhir dibaca, halaman, dan waktu relatif.
- **`PersonalServerSource`** (implementasi `ComicSource`) untuk mengambil katalog komik dari server pribadi berbasis JSON (`catalog.json`).
- **`OfflineDownloader`** mengunduh file `.cbz` ke penyimpanan internal aplikasi dan otomatis memasukkannya ke perpustakaan agar bisa dibaca offline.

Contoh format `catalog.json` di server pribadi (bisa dijalankan cepat dengan `python -m http.server 8080`):
```json
{
  "comics": [
    {
      "id": "komik-01",
      "title": "Contoh Komik Legal",
      "downloadUrl": "komik-01.cbz",
      "coverUrl": "covers/komik-01.jpg",
      "category": "Manga",
      "pageCount": 24
    }
  ]
}
```

## Cara Build & Menjalankan (Tanpa Android Studio — GitHub Actions)

Proyek ini sudah dilengkapi workflow [build-apk.yml](.github/workflows/build-apk.yml) sehingga kamu tidak perlu menginstall Android Studio di laptop.

1. Buat repository baru di GitHub.
2. Push seluruh isi folder `d:\Website Koko\Apk Komik` ke branch `main`.
3. Buka tab **Actions** di repository GitHub kamu, lalu tunggu workflow **Build Android APK** selesai (ikon centang hijau).
4. Buka hasil run tersebut, lalu unduh artifact **`KomikReader-debug-apk`** di bagian bawah.
5. Ekstrak file ZIP-nya, salin `app-debug.apk` ke HP Android, dan install.
6. Di dalam aplikasi, ketuk tombol **Buka CBZ**, lalu pilih file `.cbz` (atau `.zip` berisi gambar) dari penyimpanan perangkat.

> Tips: Workflow juga bisa dijalankan manual kapan saja lewat tombol **Run workflow** di tab **Actions**.

### Tahap 4 — Pengaturan, Backup & Restore
- **Tab Pengaturan** di navigasi bawah (`Perpustakaan`, `Riwayat`, `Server`, `Pengaturan`).
- **Backup & Restore JSON** melalui Android SAF (`CreateDocument` / `OpenDocument`) yang menyimpan & memulihkan daftar perpustakaan, kategori, favorit, mode baca, penanda halaman terakhir, riwayat baca, tema gelap/terang, dan URL server pribadi.

### Tahap 5 — Integrasi comic-api (Jelajah Online)
- **Tab Jelajah** di navigasi bawah (`Perpustakaan`, `Jelajah`, `Riwayat`, `Server`, `Pengaturan`) untuk menjelajah katalog online dari backend `comic-api` (`C:\Users\acer\comic-api`): beranda (`/home`), peringkat harian/mingguan/bulanan (`/ranking`), pencarian (`/comics`), detail komik, dan daftar chapter.
- **Klien `ComicApiSource`** (`data/source/remote/ComicApiSource.kt`) memakai `HttpURLConnection` + `org.json`. URL server diatur dari kolom **URL server comic-api** di tab Jelajah (default emulator `http://10.0.2.2:4100`; untuk HP fisik ganti ke IP LAN komputer, mis. `http://192.168.1.10:4100`). Source bisa diganti antara **Shinigami** dan **KomikIndo**.
- **Baca chapter online**: chapter diimpor sebagai entri perpustakaan dengan `sourceId = "comic_api"` (`uriString = "<source>|<comicId>|<chapterId>"`), halaman diambil saat dibuka lewat `LocalComicRepository.loadPages`, dan gambar di-proxy lewat `GET /api/image`. Chapter yang sudah dibuka muncul di Perpustakaan & Riwayat seperti komik lokal, sehingga bisa dilanjutkan dengan Reader yang sama.
- **Room v4** (`MIGRATION_3_4`) menambah kolom `coverUrl` di `comics` dan `read_history` agar cover online tampil di Perpustakaan/Riwayat; backup JSON versi 2 ikut menyimpan `coverUrl` (backup versi 1 tetap bisa direstore).
- Jalankan backend lebih dulu: `cd C:\Users\acer\comic-api && npm run dev` (port 4100), lalu buka tab **Jelajah** di aplikasi.

## Semua Tahap Selesai
Semua fitur utama sudah terimplementasi. Untuk pengembangan lanjutan, sumber legal baru cukup dibuat dengan mengimplementasikan interface `ComicSource`.
