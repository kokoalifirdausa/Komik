import * as cheerio from 'cheerio';
import { env } from '../config/env.js';
import { cached } from '../lib/cache.js';
import { NotFoundError } from '../lib/errors.js';
import { fetchText } from '../lib/http.js';
import {
  extractSlug,
  first,
  parseDecimalId,
  parseDotThousands,
  slugify,
  toIntOrNull,
} from '../lib/util.js';
import type { Provider } from './provider.js';
import type {
  ChapterDetail,
  ChapterItem,
  ChapterListResult,
  ChapterQuery,
  ComicDetail,
  ComicListResult,
  ComicQuery,
  ComicSummary,
  GenreListResult,
  HomeResult,
  RankingQuery,
  TaxonomyItem,
} from './types.js';

const CATALOG_BASE = 'https://komikindo.to';
const READER_BASE = 'https://s1.komikindo.ceo';
const SLUG_RE = /^[a-z0-9][a-z0-9._-]*$/i;

const TTL = {
  list: env.cacheTtlMs,
  detail: Math.max(env.cacheTtlMs, 600_000),
  chapters: env.cacheTtlMs,
  chapter: Math.max(env.cacheTtlMs, 600_000),
  genres: 86_400_000,
};

type CheerioApi = cheerio.CheerioAPI;

function kiFetch(pathOrUrl: string, referer = `${CATALOG_BASE}/`): Promise<string> {
  const url = /^https?:\/\//i.test(pathOrUrl) ? pathOrUrl : `${CATALOG_BASE}${pathOrUrl}`;
  return fetchText(url, {
    headers: { Referer: referer },
    minIntervalMs: env.komikindoMinIntervalMs,
    hostKey: 'komikindo',
  });
}

function normalizeStatus(value: string | null | undefined): string | null {
  if (!value) return null;
  const v = value.trim().toLowerCase();
  if (['ongoing', 'berjalan'].includes(v)) return 'Ongoing';
  if (['completed', 'tamat', 'complete', 'end'].includes(v)) return 'Completed';
  if (['hiatus'].includes(v)) return 'Hiatus';
  return value.trim();
}

function statusQuery(value: string | undefined): string | undefined {
  if (!value) return undefined;
  const normalized = normalizeStatus(value);
  if (normalized === 'Completed') return 'Completed';
  return value.trim();
}

function absUrl(href: string | undefined | null): string | null {
  if (!href) return null;
  try {
    return new URL(href, `${CATALOG_BASE}/`).toString();
  } catch {
    return null;
  }
}

function parseCard($: CheerioApi, el: cheerio.Cheerio<any>): ComicSummary {
  const href = $(el).attr('href') ?? '';
  const slug = extractSlug(href) || null;
  const img = $(el).find('img').first();
  const coverRaw = img.attr('src') || img.attr('data-src');
  const meta = $(el).find('h3').first().next('div').text().trim();
  let status: string | null = null;
  let rating: number | null = null;
  for (const part of meta.split(/[·•]/).map((s) => s.trim()).filter(Boolean)) {
    const normalized = normalizeStatus(part);
    if (normalized === 'Ongoing' || normalized === 'Completed' || normalized === 'Hiatus') {
      status = normalized;
      continue;
    }
    if (/^[★⭐]/.test(part)) {
      rating = parseDecimalId(part.replace(/^[★⭐]\s*/, ''));
      continue;
    }
    if (/dibaca|^#\d+|\d/.test(part)) continue;
    // sisa bagian tanpa angka dianggap genre (tidak disimpan di ringkasan)
  }
  return {
    source: 'komikindo',
    id: $(el).attr('data-series') || slug || href,
    slug,
    title: $(el).find('h3').first().text().replace(/\s+/g, ' ').trim(),
    altTitle: null,
    type: first($(el).find('.cover-frame span').first().text()) ?? null,
    status,
    cover: absUrl(coverRaw),
    rating,
    totalChapters: null,
    latestChapter: null,
    latestChapterAt: null,
    url: href ? new URL(href, `${CATALOG_BASE}/`).toString() : `${CATALOG_BASE}/komik/${slug}/`,
  };
}

function getComicSeriesLd($: CheerioApi): Record<string, any> | null {
  let result: Record<string, any> | null = null;
  $('script[type="application/ld+json"]').each((_, el) => {
    if (result) return;
    try {
      const parsed = JSON.parse($(el).text());
      const graph: any[] = Array.isArray(parsed?.['@graph']) ? parsed['@graph'] : [parsed];
      const found = graph.find((node) => node && node['@type'] === 'ComicSeries');
      if (found) result = found;
    } catch {
      // abaikan JSON-LD yang tidak valid
    }
  });
  return result;
}

function ldNames(value: unknown): string[] {
  if (!value) return [];
  const list = Array.isArray(value) ? value : [value];
  return list
    .flatMap((item) => {
      if (typeof item === 'string') return item.split(/,\s*/);
      if (item && typeof item === 'object' && typeof (item as any).name === 'string') {
        return ((item as any).name as string).split(/,\s*/);
      }
      return [];
    })
    .map((s) => s.trim())
    .filter(Boolean);
}

function cleanSlug(input: string): string {
  const slug = extractSlug(input);
  if (!slug || !SLUG_RE.test(slug)) {
    throw new NotFoundError(`Slug "${input}" tidak valid`);
  }
  return slug;
}

async function fetchComicPage(slug: string): Promise<{ html: string; finalSlug: string }> {
  return cached(`komikindo:page:${slug}`, TTL.detail, async () => {
    const html = await kiFetch(`/komik/${encodeURIComponent(slug)}/`);
    return { html, finalSlug: slug };
  });
}

async function fetchList(query: ComicQuery): Promise<ComicListResult> {
  const page = Math.max(query.page, 1);
  const limit = Math.min(Math.max(query.limit ?? 30, 1), 50);
  const type = query.type?.trim().toLowerCase();
  const path = type && ['manga', 'manhwa', 'manhua'].includes(type) ? `/${type}/` : '/komik/';

  const params = new URLSearchParams();
  if (query.q?.trim()) params.set('s', query.q.trim());
  if (query.genre?.trim()) params.set('genre', query.genre.trim());
  const status = statusQuery(query.status);
  if (status) params.set('status', status);

  const sortMap: Record<string, string> = {
    new: 'baru',
    latest: 'terbaru',
    popular: 'harian',
    weekly: 'mingguan',
  };
  const sort = sortMap[(query.sort ?? 'new').toLowerCase()] ?? 'baru';
  params.set('urut', sort);
  if (page > 1) params.set('hal', String(page));

  const key = `komikindo:list:${path}?${params.toString()}|${limit}`;
  return cached(key, TTL.list, async () => {
    const html = await kiFetch(`${path}?${params.toString()}`);
    const $ = cheerio.load(html);

    let cards = $('.kl-grid a.bookcard');
    if (cards.length === 0) cards = $('a.bookcard');

    const items: ComicSummary[] = [];
    cards.each((_, el) => {
      items.push(parseCard($, $(el)));
    });

    const rangeText = $('.kl-line span').first().text();
    const totalMatch = rangeText.match(/dari\s+([\d.,]+)/i);
    const total = totalMatch ? parseDotThousands(totalMatch[1]) : null;
    const hasNext =
      $('.kl-pages a[rel="next"]').length > 0 || $('.kl-pages a[aria-label="Halaman berikutnya"]').length > 0;

    return {
      source: 'komikindo' as const,
      page,
      limit,
      hasNext,
      total,
      items: items.slice(0, limit),
    };
  });
}

export const komikindoProvider: Provider = {
  id: 'komikindo',
  name: 'KomikIndo',
  baseUrl: CATALOG_BASE,
  imageReferer: `${READER_BASE}/`,

  async listComics(query: ComicQuery): Promise<ComicListResult> {
    return fetchList(query);
  },

  async getHome(): Promise<HomeResult> {
    return cached('komikindo:home', TTL.list, async () => {
      // KomikIndo hanya punya urutan harian & mingguan (plus terbaru/baru).
      const [daily, weekly, latest, fresh] = await Promise.all([
        fetchList({ page: 1, limit: 30, sort: 'popular' }),
        fetchList({ page: 1, limit: 30, sort: 'weekly' }),
        fetchList({ page: 1, limit: 30, sort: 'latest' }),
        fetchList({ page: 1, limit: 30, sort: 'new' }),
      ]);
      return {
        source: 'komikindo' as const,
        sections: [
          { key: 'hero', title: 'Populer Minggu Ini', items: weekly.items.slice(0, 10) },
          { key: 'popular', title: 'Populer Hari Ini', items: daily.items },
          { key: 'weekly', title: 'Populer Minggu Ini', items: weekly.items },
          { key: 'latest', title: 'Chapter Terbaru', items: latest.items },
          { key: 'new', title: 'Seri Terbaru', items: fresh.items },
        ],
      };
    });
  },

  async getRanking(query: RankingQuery): Promise<ComicListResult> {
    // KomikIndo hanya menyediakan ranking harian & mingguan; monthly/all memakai mingguan.
    const sort = query.period === 'daily' ? 'popular' : 'weekly';
    return fetchList({
      page: query.page,
      limit: query.limit ?? 30,
      type: query.type,
      sort,
    });
  },

  async getComic(idOrSlug: string): Promise<ComicDetail> {
    const slug = cleanSlug(idOrSlug);
    return cached(`komikindo:comic:${slug}`, TTL.detail, async () => {
      const { html } = await fetchComicPage(slug);
      const $ = cheerio.load(html);
      const ld = getComicSeriesLd($);

      const title =
        first($('#judul').text().replace(/\s+/g, ' ').replace(/^Komik\s+/i, '')) ??
        first(ld?.name) ??
        '';
      if (!title) throw new NotFoundError(`Komik "${idOrSlug}" tidak ditemukan di KomikIndo`);

      const coverRaw = $('.poster img').first().attr('src') || (ld?.image as string | undefined);
      const readerHref = $('#mulai').attr('href') ?? null;
      const readerUrl = readerHref ? readerHref.split('#')[0] : null;

      let rating: number | null = null;
      let totalChapters: number | null = toIntOrNull($('.stats a[href="#chapter"] strong').first().text());
      let views: number | null = null;

      $('.stats strong').each((_, el) => {
        const strong = $(el);
        const label = strong.next('span').text().trim().toLowerCase();
        const value = strong.text();
        if (label.includes('rating')) rating = parseDecimalId(value);
        else if (label.includes('chapter')) totalChapters = toIntOrNull(value);
        else if (label.includes('dilihat')) views = parseDotThousands(value);
      });

      const statusPill = $('.facts .status dd').first().text().trim();
      const typeText = first($('.facts .type dd').first().text()) ?? null;
      const genres = $('.facts .genre dd a')
        .map((_, el) => $(el).text().trim())
        .get()
        .filter(Boolean);

      const prose = $('#sinopsis .prose').clone();
      prose.find('h2').remove();
      const paragraphs = prose
        .find('p')
        .map((_, el) => $(el).text().replace(/\s+/g, ' ').trim())
        .get()
        .filter(Boolean);
      const description =
        paragraphs.length > 0 ? paragraphs.join('\n\n') : first(ld?.description as string | undefined);

      const similar: ComicSummary[] = [];
      $('#similar a.similar').each((_, el) => {
        const href = $(el).attr('href') ?? '';
        const similarSlug = extractSlug(href) || null;
        similar.push({
          source: 'komikindo',
          id: similarSlug ?? href,
          slug: similarSlug,
          title: $(el).find('h3').first().text().replace(/\s+/g, ' ').trim(),
          altTitle: null,
          type: first($(el).find('span').first().text()) ?? null,
          status: null,
          cover: absUrl($(el).find('img').first().attr('src')),
          rating: null,
          totalChapters: null,
          latestChapter: null,
          latestChapterAt: null,
          url: href ? new URL(href, `${CATALOG_BASE}/`).toString() : '',
        });
      });

      const authors = ldNames(ld?.author);

      return {
        source: 'komikindo',
        id: $('.bookmark').attr('data-save') || slug,
        slug,
        title,
        altTitle: first($('.indo').first().text()) ?? first(ld?.alternateName as string | undefined),
        type: typeText,
        status: normalizeStatus(statusPill),
        cover: absUrl(coverRaw),
        rating,
        totalChapters,
        latestChapter: null,
        latestChapterAt: null,
        url: `${CATALOG_BASE}/komik/${slug}/`,
        description: description || null,
        genres,
        themes: [],
        authors,
        artists: [],
        releaseYear: null,
        views,
        readerUrl,
        similar: similar.filter((item) => item.slug !== slug),
      };
    });
  },

  async getChapters(idOrSlug: string, query: ChapterQuery): Promise<ChapterListResult> {
    const slug = cleanSlug(idOrSlug);
    const detail = await komikindoProvider.getComic(slug);
    if (!detail.readerUrl) throw new NotFoundError(`Halaman baca untuk "${slug}" tidak ditemukan`);

    const all = await cached(`komikindo:chapters:${slug}`, TTL.chapters, async () => {
      const html = await kiFetch(detail.readerUrl as string, `${CATALOG_BASE}/`);
      const $ = cheerio.load(html);
      const list: ChapterItem[] = [];
      $('#chapter_list li').each((_, li) => {
        const link = $(li).find('a[itemprop="url"]').first();
        const href = link.attr('href');
        if (!href) return;
        const title = link.attr('title')?.trim() || $(li).text().replace(/\s+/g, ' ').trim();
        const rawNumber = $(li).find('chapter').first().text().trim();
        const number = toIntOrNull(rawNumber) ?? toIntOrNull(title.match(/chapter\s*([\d.]+)/i)?.[1]);
        list.push({
          source: 'komikindo',
          id: extractSlug(href),
          number,
          title: title || null,
          releasedAt: null,
        });
      });
      return list;
    });

    const ordered = query.order === 'asc' ? [...all].reverse() : all;
    const page = Math.max(query.page, 1);
    const limit = Math.min(Math.max(query.limit, 1), 200);
    const start = (page - 1) * limit;
    const items = ordered.slice(start, start + limit);

    return {
      source: 'komikindo',
      comicId: slug,
      page,
      limit,
      order: query.order,
      hasNext: start + items.length < ordered.length,
      total: ordered.length,
      items,
    };
  },

  async getChapter(chapterId: string): Promise<ChapterDetail> {
    const slug = cleanSlug(chapterId);
    return cached(`komikindo:chapter:${slug}`, TTL.chapter, async () => {
      const html = await kiFetch(`${READER_BASE}/${encodeURIComponent(slug)}/`, `${CATALOG_BASE}/`);
      const $ = cheerio.load(html);

      let imageEls = $('#chimg-auh img');
      if (imageEls.length === 0) imageEls = $('.img-landmine img');
      if (imageEls.length === 0) imageEls = $('img[alt*="halaman"]');

      const pages: { index: number; url: string; fallbackUrls: string[] }[] = [];
      imageEls.each((_, el) => {
        const src = $(el).attr('src')?.trim();
        if (!src || src.startsWith('data:')) return;
        let fallbacks: string[] = [];
        const rawFallbacks = $(el).attr('data-fallbacks');
        if (rawFallbacks) {
          try {
            const parsed = JSON.parse(rawFallbacks);
            if (Array.isArray(parsed)) fallbacks = parsed.filter((x): x is string => typeof x === 'string');
          } catch {
            fallbacks = [];
          }
        }
        pages.push({ index: pages.length, url: src, fallbackUrls: fallbacks });
      });

      if (pages.length === 0) throw new NotFoundError(`Chapter "${slug}" tidak ditemukan di KomikIndo`);

      const heading = $('h1.entry-title').first().text().replace(/\s+/g, ' ').trim();
      const numberText = $('h1.entry-title .kr-number').first().text() || heading;
      const number = toIntOrNull(numberText.match(/chapter\s*([\d.]+)/i)?.[1]);
      const comicTitle =
        first(
          heading
            .replace(/\s*chapter\s*[\d.]+.*$/i, '')
            .replace(/^Komik\s+/i, '')
            .trim(),
        ) ?? null;

      const prevHref = $('a[rel="prev"]').first().attr('href');
      const nextHref = $('a[rel="next"]').first().attr('href');

      return {
        source: 'komikindo',
        chapterId: slug,
        comicId: null,
        comicTitle,
        number,
        title: number !== null ? `Chapter ${number}` : first(numberText) ?? null,
        pages,
        prevChapterId: prevHref ? extractSlug(prevHref) : null,
        nextChapterId: nextHref ? extractSlug(nextHref) : null,
      };
    });
  },

  async getGenres(): Promise<GenreListResult> {
    return cached('komikindo:genres', TTL.genres, async () => {
      const html = await kiFetch('/komik/');
      const $ = cheerio.load(html);
      const genres: TaxonomyItem[] = [];
      $('nav[aria-label="Genre komik"] a.pill, details#genre a.pill').each((_, el) => {
        const name = $(el).text().trim();
        const href = $(el).attr('href') ?? '';
        if (!name || /semua genre/i.test(name)) return;
        let slug = '';
        try {
          slug = new URL(href, `${CATALOG_BASE}/`).searchParams.get('genre') ?? '';
        } catch {
          slug = '';
        }
        if (name && !genres.some((g) => g.name === name)) {
          genres.push({ slug: slug || slugify(name), name });
        }
      });
      return { source: 'komikindo', genres, themes: [] };
    });
  },

  isAllowedImageHost(hostname: string): boolean {
    return (
      hostname === 'komikindo.to' ||
      hostname.endsWith('.komikindo.to') ||
      hostname === 'komikindo.ceo' ||
      hostname.endsWith('.komikindo.ceo') ||
      hostname.endsWith('.lol') ||
      hostname.endsWith('.asia') ||
      hostname.endsWith('.googleusercontent.com')
    );
  },
};
