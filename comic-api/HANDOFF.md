# Handoff — comic-api

Update terakhir: 2026-12-29 (v1.1.0)

## Ringkasan
- **Lokasi:** `C:\Users\acer\comic-api` (belum `git init`, `node_modules` terinstal)
- **Stack:** TypeScript + Express 5 + Cheerio + Zod + cors + dotenv, ESM (`"type": "module"`, import relatif pakai `.js`)
- **Tooling:** Node 24, npm 12, vitest 5, supertest, tsx, TypeScript 6
- **Status:** build (`npm run build`) dan test (`npm test`, 35 test) lulus. Server dihentikan setelah verifikasi → jalankan `npm run dev` (port 4100) atau `npm run build && npm start`
- **Integrasi klien:** aplikasi Android `D:\Website Koko\Apk Komik` (KomikReader) sudah punya tab **Jelajah** yang memanggil API ini (lihat bagian Integrasi Android).

## Endpoint (semua terverifikasi 200)
- `GET /health`
- `GET /docs` — Swagger UI (CDN)
- `GET /openapi.json` — spesifikasi OpenAPI 3.0.3
- `GET /api/sources`
- `GET /api/:source/genres`
- `GET /api/:source/home` — **baru**: `{ source, sections: [{ key, title, items }] }`
  - shinigami: `recommended`, `hero`, `popular`, `latest`
  - komikindo: `hero`, `popular`, `weekly`, `latest`, `new`
- `GET /api/:source/ranking?period=daily|weekly|monthly|all&page=&limit=&type=` — **baru** (bentuk respons = `ComicListResult`, limit max 50)
- `GET /api/:source/comics?q=&page=&limit=&type=&status=&genre=&sort=` (`sort`: `latest|new|popular|rating|title|weekly`; limit max 50)
- `GET /api/:source/comics/:idOrSlug`
- `GET /api/:source/comics/:idOrSlug/chapters?page=&limit=&order=` (limit max 200)
- `GET /api/:source/chapters/:chapterId`
- `GET /api/image?url=<encoded>&source=<source>`

## Rate limit
- Middleware in-memory per IP (`src/lib/rateLimit.ts`), fixed window.
- Default: 120 request / 60 detik; env `RATE_LIMIT_ENABLED`, `RATE_LIMIT_WINDOW_MS`, `RATE_LIMIT_MAX`, `TRUST_PROXY`.
- `/health`, `/docs`, `/openapi.json` dikecualikan.
- Header: `RateLimit-Limit`, `RateLimit-Remaining`, `RateLimit-Reset`; saat lewat batas → 429 `{ error: { code: "RATE_LIMITED", message } }` + `Retry-After`.

## Test
- `test/util.test.ts`, `test/cache.test.ts`, `test/routes.test.ts`, `test/providers.test.ts`.
- Provider test me-mock `globalThis.fetch` (tidak memanggil jaringan).
- Route test memakai `supertest` + `vi.spyOn` pada provider.
- Perintah: `npm test`, `npm run typecheck`, `npm run build`.

## Detail sumber
- **shinigami:** `id` = `manga_id` (UUID), slug juga diterima via fallback pencarian judul. Chapter ID = UUID. Chapter detail berisi `base_url + chapter.path + chapter.data[]`. Image host: `*.shinigami.gg`.
  - `/manga/recommendation/lists` → daftar `[{ slug, name, item_count }]`; detail item di `/manga/recommendation/lists/:slug` (`data.mangas`).
  - `/manga/top` menerima `limit`, `period`, `cursor` (paginasi cursor dari `meta.next_cursor`); `period`, `offset`, `page` diabaikan upstream (data sama untuk semua period). `type` di `/manga/top` error validasi → filter `type` dilakukan di API setelah fetch.
- **komikindo:** `id` = slug (mis. `leveling-with-the-gods`); chapter ID = slug chapter atau URL chapter. Gambar di `#chimg-auh img`, `fallbackUrls` dari `data-fallbacks`. Image host allowlist: `komikindo.to`, `*.komikindo.ceo`, `*.lol`, `*.asia`, `*.googleusercontent.com`. Referer gambar wajib `https://s1.komikindo.ceo/`. Batas situs 30 kartu/halaman; paginasi pakai `hal`, urutan `urut=terbaru|baru|harian|mingguan`. `monthly`/`all` pada ranking memakai `mingguan`.

## Kondisi & catatan
- Proxy gambar kedua sumber (termasuk fallback KomikIndo) sudah terverifikasi 200 `image/*`.
- `komikindo`: `status` di list populer bisa `null`; `releasedAt` chapter `null`; `themes`, `artists`, `releaseYear` detail `null`/kosong; `comicId` di chapter detail `null`.
- Respons sukses = JSON langsung; error = `{ error: { code, message } }` dengan kode `VALIDATION_ERROR`, `UNKNOWN_SOURCE`, `HOST_NOT_ALLOWED`, `NOT_FOUND`, `RATE_LIMITED`, `UPSTREAM_ERROR`, `INTERNAL_ERROR`.
- Cache in-memory, hilang saat restart (list 5 mnt, detail/chapter 10 mnt, genre 24 jam, home 10 mnt).
- Belum ada: autentikasi, bookmark/histori, ranking/home terpisah per period, database, Docker, CI.
- `npm audit` melaporkan 9 vulnerability (1 moderate, 8 high) di dependency dev/transitif — belum ditindaklanjuti.

## Integrasi Android (KomikReader)
- Klien: `D:\Website Koko\Apk Komik\app\src\main\java\com\komikreader\app\data\source\remote\ComicApiSource.kt`
- Preferensi: `ApiPreferences.kt` (URL API default `http://10.0.2.2:4100` untuk emulator; ganti ke IP LAN untuk perangkat fisik).
- UI: tab **Jelajah** (`ui/explore/`) — pilih source, beranda, ranking, pencarian, detail komik, daftar chapter, baca chapter via `GET /api/:source/chapters/:id` (gambar lewat `/api/image`).
- Chapter online disimpan sebagai entri perpustakaan dengan `sourceId = "comic_api"` agar bisa dibaca/dilanjutkan lewat Reader yang sama; `coverUrl` disimpan di DB (Room v4 + migrasi 3→4).

## Deploy di HP bekas (AndroidVPS + Tailscale)
- Paket siap-salin: `deploy/comic-api-androidvps.zip` (isi: `dist/`, `package.json`, `package-lock.json`, `.env.example`, `start.sh`). Sumber skrip: `deploy/androidvps/start.sh`.
- Di Linux container Android (Ubuntu/Debian, rootfs arm64): ekstrak zip, lalu `bash start.sh`. Skrip mengunduh Node.js 22 LTS arm64 ke `~/.local` bila belum ada, menjalankan `npm install --omit=dev`, lalu `npm start`. Untuk rootfs Alpine memakai `apk add nodejs npm`.
- Tailscale di HP bekas dan HP pembaca (akun/tailnet sama): isi URL tab Jelajah dengan `http://<IP-Tailscale-100.x>:4100` atau nama MagicDNS. Tidak perlu port forwarding/firewall/DHCP reservation.
- Server sudah listen di semua interface (`app.listen(env.port)`), jadi bisa diakses lewat antarmuka Tailscale. Jika HP bekas dipakai untuk server + APK sekaligus, pakai `http://127.0.0.1:4100`.
- Jaga proses tetap hidup: matikan optimasi baterai untuk AndroidVPS & Tailscale, aktifkan wake lock/foreground service, dan di Android 12+ pertimbangkan menaikkan batas phantom process killer via ADB.

## Next step yang mungkin
- Tolak/dokumentasikan `period` Shinigami dengan lebih jelas atau pakai `/manga/list?sort=popularity` jika upstream memperbaiki top.
- Konfirmasi ketersediaan `views` KomikIndo.
- Ganti rate limit/cache in-memory ke Redis jika multi-instance; tambah auth API key bila publik.
- Tambah test integrasi live (opsional, di-skip saat offline), Docker, CI.
