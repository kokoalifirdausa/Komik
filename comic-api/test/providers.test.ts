import { afterAll, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest';
import { env } from '../src/config/env.js';
import { clearCache } from '../src/lib/cache.js';
import { komikindoProvider } from '../src/providers/komikindo.js';
import { shinigamiProvider } from '../src/providers/shinigami.js';

const originalIntervals = {
  shinigami: env.shinigamiMinIntervalMs,
  komikindo: env.komikindoMinIntervalMs,
};

beforeAll(() => {
  env.shinigamiMinIntervalMs = 0;
  env.komikindoMinIntervalMs = 0;
});

afterAll(() => {
  env.shinigamiMinIntervalMs = originalIntervals.shinigami;
  env.komikindoMinIntervalMs = originalIntervals.komikindo;
  vi.unstubAllGlobals();
});

beforeEach(() => {
  clearCache();
  vi.unstubAllGlobals();
});

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': 'application/json' },
  });
}

function htmlResponse(html: string, status = 200): Response {
  return new Response(html, { status, headers: { 'content-type': 'text/html; charset=utf-8' } });
}

function sgManga(id: string, title: string, overrides: Record<string, unknown> = {}) {
  return {
    manga_id: id,
    title,
    description: 'Deskripsi',
    alternative_title: 'Alt Title',
    release_year: '2024',
    status: 1,
    cover_portrait_url: 'https://cdn.shinigami.gg/cover.jpg',
    user_rate: 8.8,
    latest_chapter_number: 12,
    latest_chapter_time: '2026-01-01T00:00:00Z',
    country_id: 'KR',
    total_chapters: 12,
    view_count: 1000,
    taxonomy: {
      Genre: [{ slug: 'action', name: 'Action' }],
      Theme: [{ slug: 'fantasy', name: 'Fantasy' }],
      Author: [{ slug: 'author-a', name: 'Author A' }],
      Artist: [],
      Format: [{ slug: 'manhwa', name: 'Manhwa' }],
    },
    ...overrides,
  };
}

function envelope<T>(data: T, meta: Record<string, unknown> = {}) {
  return { retcode: 0, message: 'success', meta, data };
}

describe('shinigami provider', () => {
  it('getHome menyusun section rekomendasi, hero, populer, dan terbaru', async () => {
    const requests: string[] = [];
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: string | URL | Request) => {
        const url = new URL(typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url);
        requests.push(url.toString());
        if (url.pathname === '/v1/manga/recommendation/lists') {
          return jsonResponse(
            envelope([
              { slug: 'home', name: 'Home Recommendations' },
              { slug: 'home-hero', name: 'Hero Populer' },
            ]),
          );
        }
        if (url.pathname === '/v1/manga/recommendation/lists/home') {
          return jsonResponse(envelope({ list: { slug: 'home' }, mangas: [sgManga('id-home', 'Home Manga')] }));
        }
        if (url.pathname === '/v1/manga/recommendation/lists/home-hero') {
          return jsonResponse(envelope({ list: { slug: 'home-hero' }, mangas: [sgManga('id-hero', 'Hero Manga')] }));
        }
        if (url.pathname === '/v1/manga/top') {
          return jsonResponse(envelope([sgManga('id-top', 'Top Manga')], { has_next: false }));
        }
        if (url.pathname === '/v1/manga/list') {
          return jsonResponse(envelope([sgManga('id-latest', 'Latest Manga')], { has_next: false }));
        }
        throw new Error(`Unexpected URL: ${url}`);
      }),
    );

    const home = await shinigamiProvider.getHome();
    expect(home.source).toBe('shinigami');
    expect(home.sections.map((s) => s.key)).toEqual(['recommended', 'hero', 'popular', 'latest']);
    expect(home.sections.find((s) => s.key === 'hero')?.items[0]?.title).toBe('Hero Manga');
    expect(home.sections.find((s) => s.key === 'popular')?.items[0]?.type).toBe('Manhwa');
    expect(requests.some((u) => u.includes('/v1/manga/recommendation/lists/home-hero'))).toBe(true);
  });

  it('getRanking mengikuti cursor untuk halaman > 1 dan meneruskan period', async () => {
    const requests: string[] = [];
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: string | URL | Request) => {
        const url = new URL(typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url);
        requests.push(url.toString());
        const cursor = url.searchParams.get('cursor');
        if (!cursor) {
          return jsonResponse(envelope([sgManga('id-1', 'Top One')], { has_next: true, next_cursor: 'c1' }));
        }
        return jsonResponse(envelope([sgManga('id-2', 'Top Two')], { has_next: false }));
      }),
    );

    const page1 = await shinigamiProvider.getRanking({ period: 'weekly', page: 1, limit: 5 });
    expect(page1.items.map((i) => i.id)).toEqual(['id-1']);
    expect(page1.hasNext).toBe(true);
    expect(requests[0]).toContain('period=weekly');

    const page2 = await shinigamiProvider.getRanking({ period: 'weekly', page: 2, limit: 5 });
    expect(page2.items.map((i) => i.id)).toEqual(['id-2']);
    expect(page2.hasNext).toBe(false);
    expect(requests.at(-1)).toContain('cursor=c1');
  });

  it('getRanking memfilter type di sisi aplikasi', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () =>
        jsonResponse(
          envelope(
            [sgManga('id-1', 'Manhwa One'), sgManga('id-2', 'Manga One', { country_id: 'JP', taxonomy: { Format: [{ slug: 'manga', name: 'Manga' }] } })],
            { has_next: false },
          ),
        ),
      ),
    );
    const result = await shinigamiProvider.getRanking({ period: 'daily', page: 1, limit: 10, type: 'manga' });
    expect(result.items.map((i) => i.id)).toEqual(['id-2']);
  });

  it('getChapter menolak chapterId yang bukan UUID', async () => {
    await expect(shinigamiProvider.getChapter('bukan-uuid')).rejects.toMatchObject({ code: 'NOT_FOUND' });
  });

  it('listComics memetakan parameter sort dan query', async () => {
    let lastUrl = '';
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: string | URL | Request) => {
        lastUrl = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
        return jsonResponse(envelope([sgManga('id-x', 'X')], { has_next: true }));
      }),
    );
    const res = await shinigamiProvider.listComics({ page: 2, limit: 10, q: 'nano', sort: 'rating', type: 'manhwa' });
    expect(res.items).toHaveLength(1);
    expect(res.hasNext).toBe(true);
    const url = new URL(lastUrl);
    expect(url.searchParams.get('sort')).toBe('rating');
    expect(url.searchParams.get('offset')).toBe('10');
    expect(url.searchParams.get('q')).toBe('nano');
  });
});

function cardHtml(slug: string, title: string): string {
  return `
    <a class="bookcard" href="https://komikindo.to/komik/${slug}/">
      <div class="cover-frame"><span>Manhwa</span><img src="/covers/${slug}.jpg"></div>
      <h3>${title}</h3>
      <div>Manhwa · Ongoing · ★ 8,5</div>
    </a>`;
}

function listHtml(items: Array<[string, string]>, total = '1.234'): string {
  return `
    <div class="kl-grid">${items.map(([slug, title]) => cardHtml(slug, title)).join('')}</div>
    <div class="kl-line"><span>Menampilkan 1–30 dari ${total} komik</span></div>
    <div class="kl-pages"><a rel="next" href="?hal=2">Berikutnya</a></div>`;
}

const detailHtml = `
  <h1 id="judul">Komik Leveling With the Gods</h1>
  <div class="poster"><img src="https://komikindo.to/cover.jpg"></div>
  <a id="mulai" href="https://komikindo.to/leveling-with-the-gods/#mulai">Mulai</a>
  <div class="stats">
    <a href="#chapter"><strong>171</strong><span>Chapter</span></a>
    <strong>9.594.110</strong><span>Dilihat</span>
    <strong>8,9</strong><span>Rating</span>
  </div>
  <div class="facts">
    <div class="status"><dd>Ongoing</dd></div>
    <div class="type"><dd>Manhwa</dd></div>
    <div class="genre"><dd><a href="/genre/action/">Action</a></dd></div>
  </div>
  <div id="sinopsis"><div class="prose"><h2>Sinopsis</h2><p>Sinopsis komik.</p></div></div>
  <div id="similar">
    <a class="similar" href="/komik/similar-one/"><img src="/s.jpg"><h3>Similar One</h3><span>Manhwa</span></a>
  </div>
  <script type="application/ld+json">{"@type":"ComicSeries","name":"Leveling With the Gods","author":{"name":"Author A"}}</script>`;

const chapterHtml = `
  <h1 class="entry-title">Leveling With the Gods Chapter 171</h1>
  <div id="chimg-auh">
    <img src="https://img.example/001.webp" data-fallbacks='["https://img2.example/001.webp"]'>
    <img src="https://img.example/002.webp">
  </div>
  <a rel="prev" href="https://s1.komikindo.ceo/leveling-with-the-gods-chapter-170/">Prev</a>`;

describe('komikindo provider', () => {
  function installFetch() {
    const requested: Array<{ host: string; url: URL }> = [];
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: string | URL | Request) => {
        const raw = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
        const url = new URL(raw);
        requested.push({ host: url.hostname, url });
        if (url.hostname === 's1.komikindo.ceo') return htmlResponse(chapterHtml);
        if (url.pathname.startsWith('/komik/')) {
          if (url.pathname === '/komik/leveling-with-the-gods/') return htmlResponse(detailHtml);
          return htmlResponse(listHtml([['list-slug', 'List Manga']]));
        }
        return htmlResponse(listHtml([['root-slug', 'Root Manga']]));
      }),
    );
    return requested;
  }

  it('listComics mem-parse kartu, total, hasNext, dan memakai urut=harian untuk sort popular', async () => {
    const requested = installFetch();
    const res = await komikindoProvider.listComics({ page: 1, limit: 10, sort: 'popular' });
    expect(res.source).toBe('komikindo');
    expect(res.total).toBe(1234);
    expect(res.hasNext).toBe(true);
    expect(res.items).toHaveLength(1);
    expect(res.items[0]).toMatchObject({
      id: 'list-slug',
      slug: 'list-slug',
      title: 'List Manga',
      type: 'Manhwa',
      status: 'Ongoing',
      rating: 8.5,
    });
    expect(requested[0]?.url.searchParams.get('urut')).toBe('harian');
  });

  it('getHome mengambil section harian, mingguan, terbaru, dan baru', async () => {
    const requested = installFetch();
    const home = await komikindoProvider.getHome();
    expect(home.source).toBe('komikindo');
    expect(home.sections.map((s) => s.key)).toEqual(['hero', 'popular', 'weekly', 'latest', 'new']);
    const uruts = requested.map((r) => r.url.searchParams.get('urut'));
    expect(uruts).toEqual(expect.arrayContaining(['harian', 'mingguan', 'terbaru', 'baru']));
  });

  it('getRanking memetakan period ke urutan yang didukung dan mendukung paginasi hal', async () => {
    const requested = installFetch();
    await komikindoProvider.getRanking({ period: 'daily', page: 1, limit: 30 });
    expect(requested.at(-1)?.url.searchParams.get('urut')).toBe('harian');

    await komikindoProvider.getRanking({ period: 'weekly', page: 2, limit: 30 });
    expect(requested.at(-1)?.url.searchParams.get('urut')).toBe('mingguan');
    expect(requested.at(-1)?.url.searchParams.get('hal')).toBe('2');

    await komikindoProvider.getRanking({ period: 'monthly', page: 1, limit: 30 });
    expect(requested.at(-1)?.url.searchParams.get('urut')).toBe('mingguan');

    await komikindoProvider.getRanking({ period: 'daily', page: 1, limit: 30, type: 'manhwa' });
    expect(requested.at(-1)?.url.pathname).toBe('/manhwa/');
    expect(requested.at(-1)?.url.searchParams.get('urut')).toBe('harian');
  });

  it('getComic mem-parse detail komik', async () => {
    installFetch();
    const detail = await komikindoProvider.getComic('leveling-with-the-gods');
    expect(detail).toMatchObject({
      id: 'leveling-with-the-gods',
      slug: 'leveling-with-the-gods',
      title: 'Leveling With the Gods',
      status: 'Ongoing',
      type: 'Manhwa',
      totalChapters: 171,
      views: 9594110,
      rating: 8.9,
      description: 'Sinopsis komik.',
      genres: ['Action'],
      authors: ['Author A'],
    });
    expect(detail.similar.map((s) => s.slug)).toEqual(['similar-one']);
  });

  it('getChapter mem-parse halaman, fallbackUrls, judul, dan navigasi', async () => {
    installFetch();
    const chapter = await komikindoProvider.getChapter('leveling-with-the-gods-chapter-171');
    expect(chapter).toMatchObject({
      chapterId: 'leveling-with-the-gods-chapter-171',
      comicTitle: 'Leveling With the Gods',
      number: 171,
      prevChapterId: 'leveling-with-the-gods-chapter-170',
      nextChapterId: null,
    });
    expect(chapter.pages).toHaveLength(2);
    expect(chapter.pages[0]).toEqual({
      index: 0,
      url: 'https://img.example/001.webp',
      fallbackUrls: ['https://img2.example/001.webp'],
    });
  });

  it('getComic menolak slug tidak valid', async () => {
    await expect(komikindoProvider.getComic('bad slug!')).rejects.toMatchObject({ code: 'NOT_FOUND' });
  });
});
