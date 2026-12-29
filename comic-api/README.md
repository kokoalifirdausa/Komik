# comic-api

REST API scraper untuk aplikasi baca komik. Saat ini mendukung dua sumber:

| Source | Situs | Metode |
| --- | --- | --- |
| `shinigami` | https://s2.shinigami.mx | JSON API publik (`https://api.shinigami.io/v1`, tanpa login) |
| `komikindo` | https://komikindo.to | Scraping HTML katalog + halaman baca `https://s1.komikindo.ceo` |

Stack: TypeScript, Express 5, Cheerio, Zod, cache in-memory, throttle per host.

> Catatan legal: kedua situs adalah agregator komik. API ini hanya melakukan scraping metadata dan URL gambar (tidak meng-host ulang gambar). Untuk aplikasi publik/moneterisasi, pertimbangkan memakai sumber resmi atau meminta izin.

## Menjalankan

```bash
npm install
cp .env.example .env   # opsional, sesuaikan PORT/CORS
npm run dev            # development (tsx watch)
npm run build && npm start   # production
```

Server default: `http://localhost:4100`.

Konfigurasi ada di `.env.example` (`PORT`, `CORS_ORIGIN`, `REQUEST_TIMEOUT_MS`, `CACHE_TTL_MS`, interval throttle per host, `IMAGE_PROXY_ENABLED`, `RATE_LIMIT_*`, `TRUST_PROXY`).

## Dokumentasi API

- Swagger UI: `http://localhost:4100/docs`
- Spesifikasi OpenAPI 3.0.3: `http://localhost:4100/openapi.json`

## Test

```bash
npm test          # vitest (unit + route + provider dengan fetch di-mock)
npm run typecheck
```

## Rate limit

Endpoint `/api/*` dibatasi per IP secara in-memory (fixed window): default 120 request per 60 detik
(`RATE_LIMIT_MAX`, `RATE_LIMIT_WINDOW_MS`, matikan dengan `RATE_LIMIT_ENABLED=false`). `/health`,
`/docs`, dan `/openapi.json` tidak dihitung. Respons menyertakan header `RateLimit-Limit`,
`RateLimit-Remaining`, `RateLimit-Reset`; saat melewati batas → HTTP 429 dengan kode `RATE_LIMITED`
dan header `Retry-After`. Jika di belakang reverse proxy, set `TRUST_PROXY=true` agar IP klien terbaca.

## Format respons

Sukses: JSON data langsung. Gagal:

```json
{ "error": { "code": "NOT_FOUND", "message": "..." } }
```

Kode error: `VALIDATION_ERROR` (400), `UNKNOWN_SOURCE` (400), `HOST_NOT_ALLOWED` (400), `NOT_FOUND` (404), `RATE_LIMITED` (429), `UPSTREAM_ERROR` (502), `INTERNAL_ERROR` (500).

## Endpoint

Base: `/api`.

| Method | Path | Keterangan |
| --- | --- | --- |
| GET | `/health` | Health check |
| GET | `/docs` | Swagger UI |
| GET | `/openapi.json` | Spesifikasi OpenAPI 3.0.3 |
| GET | `/api/sources` | Daftar source |
| GET | `/api/:source/genres` | Daftar genre (dan tema untuk Shinigami) |
| GET | `/api/:source/home` | Konten beranda (hero, rekomendasi, populer, terbaru) |
| GET | `/api/:source/ranking` | Peringkat populer (period: `daily` \| `weekly` \| `monthly` \| `all`) |
| GET | `/api/:source/comics` | Cari / daftar komik |
| GET | `/api/:source/comics/:idOrSlug` | Detail komik |
| GET | `/api/:source/comics/:idOrSlug/chapters` | Daftar chapter (paginated) |
| GET | `/api/:source/chapters/:chapterId` | Detail chapter + daftar halaman gambar |
| GET | `/api/image?url=...&source=...` | Proxy gambar (opsional, untuk menghindari hotlink/CORS) |

### `GET /api/:source/home`

Mengembalikan `{ source, sections: [{ key, title, items }] }`.

- `shinigami`: `recommended` (list rekomendasi `home`), `hero` (`home-hero`), `popular` (top 10), `latest` (12 update terbaru).
- `komikindo`: `hero` (top 10 mingguan), `popular` (harian 30), `weekly` (mingguan 30), `latest` (chapter terbaru 30), `new` (seri terbaru 30).

### `GET /api/:source/ranking`

Query: `period` (`daily` default | `weekly` | `monthly` | `all`), `page` (default 1), `limit` (1–50, default 20), `type` (`manga` | `manhwa` | `manhua` | `all`, opsional). Bentuk respons sama dengan `GET /api/:source/comics` (`ComicListResult`).

- `shinigami`: memakai `/manga/top` dengan paginasi `cursor`. Catatan: upstream saat ini mengabaikan `period` dan mengembalikan daftar yang sama untuk semua period; `type` difilter di sisi API.
- `komikindo`: `daily` → `urut=harian`, `weekly` → `urut=mingguan`; `monthly`/`all` memakai `urut=mingguan` (situs hanya punya dua urutan itu). `page` memakai parameter `hal`.

### `GET /api/:source/comics`

Query:

- `q` — kata kunci judul
- `page` — halaman (mulai 1, default 1)
- `limit` — jumlah item (1–50; default 24 untuk `shinigami`, 30 untuk `komikindo`)
- `type` — `manga` | `manhwa` | `manhua` | `all`
- `status` — `ongoing` | `completed`
- `genre` — nama/slug genre (contoh `Action`, `Romance`)
- `sort` — `latest` (default) | `new` | `popular` | `rating` | `title` | `weekly`

Pemetaan `sort`:

| sort | shinigami | komikindo (`urut`) |
| --- | --- | --- |
| `latest` | update terbaru | `terbaru` |
| `new` | seri terbaru | `baru` |
| `popular` | paling populer | `harian` |
| `weekly` | paling populer | `mingguan` |
| `rating` | rating tertinggi | fallback `baru` |
| `title` | A–Z | fallback `baru` |

Catatan `komikindo`: situs menampilkan 30 kartu per halaman; `limit` memotong hasil pada halaman tersebut. Pada urutan populer, `status` di ringkasan bisa `null` (detail tetap lengkap).

Respons:

```json
{
  "source": "shinigami",
  "page": 1,
  "limit": 24,
  "hasNext": true,
  "total": null,
  "items": [
    {
      "source": "shinigami",
      "id": "uuid-manga",
      "slug": "judul-komik",
      "title": "Judul Komik",
      "altTitle": null,
      "type": "Manhwa",
      "status": "Ongoing",
      "cover": "https://cdn.shinigami.gg/...",
      "rating": 8.6,
      "totalChapters": 100,
      "latestChapter": 100,
      "latestChapterAt": "2026-12-27T00:40:11Z",
      "url": "https://s2.shinigami.mx/series/<id>"
    }
  ]
}
```

Identifier per source:

- `shinigami`: `id` adalah `manga_id` (UUID) — pakai ini untuk detail/chapters. Slug juga diterima sebagai fallback (dicari lewat pencarian judul).
- `komikindo`: `id` = slug (mis. `leveling-with-the-gods`), sama dengan `slug`.

### `GET /api/:source/comics/:idOrSlug`

Mengembalikan ringkasan + `description`, `genres`, `themes`, `authors`, `artists`, `releaseYear`, `views`, `readerUrl`, `similar`.

### `GET /api/:source/comics/:idOrSlug/chapters`

Query: `page` (default 1), `limit` (1–200, default 50), `order` (`desc` default | `asc` berdasarkan nomor chapter).

```json
{
  "source": "shinigami",
  "comicId": "uuid-manga",
  "page": 1,
  "limit": 50,
  "order": "desc",
  "hasNext": true,
  "total": 173,
  "items": [
    { "source": "shinigami", "id": "uuid-chapter", "number": 173, "title": null, "releasedAt": "2026-12-20T19:54:37Z" }
  ]
}
```

`komikindo` memakai slug chapter sebagai `id` (mis. `leveling-with-the-gods-chapter-171`); `releasedAt` tidak tersedia (situs hanya menampilkan waktu relatif).

### `GET /api/:source/chapters/:chapterId`

```json
{
  "source": "komikindo",
  "chapterId": "leveling-with-the-gods-chapter-171",
  "comicId": null,
  "comicTitle": "Leveling With the Gods",
  "number": 171,
  "title": "Chapter 171",
  "pages": [
    {
      "index": 0,
      "url": "https://.../001.webp?...",
      "fallbackUrls": ["https://.../001.webp?..."]
    }
  ],
  "prevChapterId": "leveling-with-the-gods-chapter-170",
  "nextChapterId": null
}
```

- `shinigami`: `chapterId` = `chapter_id` (UUID). URL gambar = `base_url + chapter.path + file`.
- `komikindo`: `chapterId` = slug chapter (bisa juga URL halaman chapter). `fallbackUrls` diambil dari atribut `data-fallbacks` — pakai jika gambar utama gagal dimuat.

### `GET /api/image?url=<encoded>&source=<source>`

Mem-proxy gambar dari host yang ada di allowlist:

- `shinigami`: `*.shinigami.gg`
- `komikindo`: `komikindo.to`, `*.komikindo.ceo`, `*.lol`, `*.asia`, `*.googleusercontent.com`

`source` opsional (tapi disarankan) untuk memilih Referer yang benar. Contoh:

```
/api/image?url=https%3A%2F%2Fcdn.shinigami.gg%2F...&source=shinigami
```

## Struktur project

```
src/
  server.ts / app.ts
  config/env.ts
  docs/openapi.ts    # dokumen OpenAPI + halaman Swagger UI
  lib/http.ts        # fetch + retry + timeout + throttle per host
  lib/cache.ts       # TTL cache + in-flight dedupe
  lib/rateLimit.ts   # rate limiter in-memory per IP
  lib/errors.ts      # HttpError, UpstreamError, NotFoundError
  lib/util.ts        # slugify, parser angka, extractSlug
  providers/
    provider.ts      # interface Provider
    types.ts         # DTO bersama
    shinigami.ts     # API Shinigami
    komikindo.ts     # scraper KomikIndo
    index.ts         # registry
  modules/
    comics.routes.ts # route /api/:source/...
    image.routes.ts  # proxy gambar
test/                # vitest: util, cache, routes, providers (fetch di-mock)
```

Menambah source baru: implementasikan `Provider` di `src/providers/<nama>.ts`, daftarkan di `src/providers/index.ts` dan tipe `SourceId`.

## Contoh cepat

```bash
curl "http://localhost:4100/api/shinigami/home"
curl "http://localhost:4100/api/komikindo/home"
curl "http://localhost:4100/api/shinigami/ranking?period=weekly&limit=5"
curl "http://localhost:4100/api/komikindo/ranking?period=daily&limit=5"
curl "http://localhost:4100/api/shinigami/comics?q=nano&limit=5"
curl "http://localhost:4100/api/komikindo/comics?type=manhwa&sort=popular&limit=10"
curl "http://localhost:4100/api/komikindo/comics/leveling-with-the-gods"
curl "http://localhost:4100/api/komikindo/comics/leveling-with-the-gods/chapters?limit=20"
curl "http://localhost:4100/api/komikindo/chapters/leveling-with-the-gods-chapter-171"
```

## Batasan

- Cache in-memory (hilang saat restart); TTL list/detail 5–10 menit, genre/home 10 menit–24 jam.
- Ranking Shinigami (`/manga/top`) belum membedakan `period` di upstream; semua period mengembalikan daftar yang sama.
- Rate limit & cache bersifat per-proses (tidak dibagi antar instance).
- Scraping `komikindo` bergantung pada struktur HTML; jika situs berubah, selector di `src/providers/komikindo.ts` perlu disesuaikan.
- Tidak ada autentikasi/bookmark/histori (itu urusan aplikasi klien).
- Gambar tidak di-cache ke disk; proxy hanya meneruskan stream dengan header cache 1 hari.
