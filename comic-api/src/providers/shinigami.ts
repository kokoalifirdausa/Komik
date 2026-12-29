import { env } from '../config/env.js';
import { cached } from '../lib/cache.js';
import { NotFoundError, UpstreamError } from '../lib/errors.js';
import { fetchJson } from '../lib/http.js';
import { slugify } from '../lib/util.js';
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
  HomeSection,
  RankingQuery,
  TaxonomyItem,
} from './types.js';

const API_BASE = 'https://api.shinigami.io/v1';
const SITE_BASE = 'https://s2.shinigami.mx';
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

const TTL = {
  list: env.cacheTtlMs,
  detail: Math.max(env.cacheTtlMs, 600_000),
  chapters: env.cacheTtlMs,
  chapter: Math.max(env.cacheTtlMs, 600_000),
  similar: 1_800_000,
  taxonomy: 86_400_000,
  home: Math.max(env.cacheTtlMs, 600_000),
};

interface Envelope<T> {
  retcode: number;
  message: string;
  meta?: Record<string, unknown>;
  data: T;
}

interface SgManga {
  manga_id: string;
  id?: number;
  title: string;
  description?: string;
  alternative_title?: string;
  release_year?: string;
  status?: number;
  cover_image_url?: string | null;
  cover_portrait_url?: string | null;
  view_count?: number;
  user_rate?: number | null;
  weighted_score?: number | null;
  latest_chapter_id?: string | null;
  latest_chapter_number?: number | null;
  latest_chapter_time?: string | null;
  country_id?: string | null;
  total_chapters?: number | null;
  taxonomy?: Record<string, TaxonomyItem[]>;
}

interface SgChapter {
  chapter_id: string;
  manga_id?: string;
  chapter_title?: string;
  chapter_number?: number;
  release_date?: string;
}

interface SgChapterDetail {
  chapter_id: string;
  manga_id?: string;
  chapter_number?: number;
  chapter_title?: string;
  base_url: string;
  base_url_low?: string;
  chapter: {
    path: string;
    data: string[];
  };
  prev_chapter_id?: string | null;
  next_chapter_id?: string | null;
}

const COUNTRY_TYPE: Record<string, string> = { JP: 'Manga', KR: 'Manhwa', CN: 'Manhua' };
const STATUS: Record<number, string> = { 1: 'Ongoing', 2: 'Completed', 3: 'Hiatus' };

interface SgRecommendationList {
  slug: string;
  name: string;
  description?: string;
  item_count?: number;
}

interface SgRecommendationDetail {
  list?: SgRecommendationList;
  mangas?: SgManga[];
}

const HOME_RECOMMENDED_SLUGS = new Set(['home', 'home-hero']);

const clamp = (value: number, min: number, max: number) => Math.min(Math.max(value, min), max);

async function sgGet<T>(path: string, params?: Record<string, string | number | undefined>): Promise<Envelope<T>> {
  const url = new URL(API_BASE + path);
  if (params) {
    for (const [key, value] of Object.entries(params)) {
      if (value !== undefined && value !== '') url.searchParams.set(key, String(value));
    }
  }
  const envelope = await fetchJson<Envelope<T>>(url.toString(), {
    headers: { Origin: SITE_BASE, Referer: `${SITE_BASE}/` },
    minIntervalMs: env.shinigamiMinIntervalMs,
    hostKey: 'shinigami',
  });
  if (envelope.retcode !== 0) {
    throw new UpstreamError(`Shinigami API error: ${envelope.message}`, 200);
  }
  return envelope;
}

function getType(manga: SgManga): string | null {
  const format = manga.taxonomy?.Format?.[0]?.name;
  if (format) return format;
  if (manga.country_id && COUNTRY_TYPE[manga.country_id.toUpperCase()]) {
    return COUNTRY_TYPE[manga.country_id.toUpperCase()];
  }
  return null;
}

function mapSummary(manga: SgManga): ComicSummary {
  return {
    source: 'shinigami',
    id: manga.manga_id,
    slug: slugify(manga.title) || null,
    title: manga.title,
    altTitle: manga.alternative_title ?? null,
    type: getType(manga),
    status: manga.status !== undefined ? STATUS[manga.status] ?? `status_${manga.status}` : null,
    cover: manga.cover_portrait_url || manga.cover_image_url || null,
    rating: manga.user_rate || null,
    totalChapters: manga.total_chapters ?? null,
    latestChapter: manga.latest_chapter_number ?? null,
    latestChapterAt: manga.latest_chapter_time ?? null,
    url: `${SITE_BASE}/series/${manga.manga_id}`,
  };
}

function mapTaxonomy(items: TaxonomyItem[] | undefined): TaxonomyItem[] {
  if (!Array.isArray(items)) return [];
  return items.map((item) => ({ slug: item.slug, name: item.name }));
}

const SORT_MAP: Record<string, { sort: string; sort_order: 'asc' | 'desc' }> = {
  latest: { sort: 'latest', sort_order: 'desc' },
  new: { sort: 'new_manga', sort_order: 'desc' },
  popular: { sort: 'popularity', sort_order: 'desc' },
  rating: { sort: 'rating', sort_order: 'desc' },
  title: { sort: 'title', sort_order: 'asc' },
  az: { sort: 'title', sort_order: 'asc' },
};

async function resolveMangaId(idOrSlug: string): Promise<string> {
  const trimmed = idOrSlug.trim();
  if (UUID_RE.test(trimmed)) return trimmed;

  const slug = slugify(trimmed);
  const query = trimmed.replace(/-/g, ' ');

  return cached(`shinigami:resolve:${slug}`, TTL.detail, async () => {
    const envelope = await sgGet<SgManga[]>('/manga/list', {
      q: query,
      limit: 24,
      offset: 0,
      sort: 'popularity',
      sort_order: 'desc',
    });
    const match = (envelope.data ?? []).find((manga) => slugify(manga.title) === slug);
    if (!match) throw new NotFoundError(`Komik "${idOrSlug}" tidak ditemukan di Shinigami`);
    return match.manga_id;
  });
}

export const shinigamiProvider: Provider = {
  id: 'shinigami',
  name: 'Shinigami',
  baseUrl: SITE_BASE,
  imageReferer: `${SITE_BASE}/`,

  async listComics(query: ComicQuery): Promise<ComicListResult> {
    const limit = Math.min(Math.max(query.limit ?? 24, 1), 50);
    const page = Math.max(query.page, 1);
    const offset = (page - 1) * limit;
    const sortConfig = SORT_MAP[(query.sort ?? 'latest').toLowerCase()] ?? SORT_MAP.latest;

    const params: Record<string, string | number | undefined> = {
      limit,
      offset,
      sort: sortConfig.sort,
      sort_order: sortConfig.sort_order,
      q: query.q?.trim() || undefined,
      genre: query.genre?.trim() || undefined,
      format: query.type?.trim().toLowerCase() || undefined,
      status: query.status?.trim().toLowerCase() || undefined,
    };

    const key = `shinigami:list:${JSON.stringify(params)}`;
    return cached(key, TTL.list, async () => {
      const envelope = await sgGet<SgManga[]>('/manga/list', params);
      const items = (envelope.data ?? []).map(mapSummary);
      const hasNext = Boolean(envelope.meta?.has_next);
      return {
        source: 'shinigami',
        page,
        limit,
        hasNext,
        total: null,
        items,
      };
    });
  },

  async getHome(): Promise<HomeResult> {
    return cached('shinigami:home', TTL.home, async () => {
      const sections: HomeSection[] = [];

      // Daftar rekomendasi dari Shinigami (mis. "home" dan "home-hero").
      try {
        const listsEnvelope = await sgGet<SgRecommendationList[]>('/manga/recommendation/lists');
        const lists = (listsEnvelope.data ?? []).filter((list) => list && typeof list.slug === 'string');
        const details = await Promise.all(
          lists.map(async (list) => {
            try {
              const detail = await sgGet<SgRecommendationDetail>(
                `/manga/recommendation/lists/${encodeURIComponent(list.slug)}`,
              );
              return { list, mangas: detail.data?.mangas ?? [] };
            } catch {
              return { list, mangas: [] as SgManga[] };
            }
          }),
        );
        for (const { list, mangas } of details) {
          if (mangas.length === 0) continue;
          const key = list.slug === 'home' ? 'recommended' : list.slug === 'home-hero' ? 'hero' : list.slug;
          const title = list.name?.trim() || (HOME_RECOMMENDED_SLUGS.has(list.slug) ? 'Rekomendasi' : key);
          sections.push({ key, title, items: mangas.map(mapSummary) });
        }
      } catch {
        // Bagian rekomendasi opsional; tetap lanjut ke populer/terbaru.
      }

      try {
        const popularEnvelope = await sgGet<SgManga[]>('/manga/top', { limit: 10 });
        sections.push({
          key: 'popular',
          title: 'Peringkat Populer',
          items: (popularEnvelope.data ?? []).map(mapSummary),
        });
      } catch {
        // abaikan bila upstream top sedang gagal
      }

      try {
        const latestEnvelope = await sgGet<SgManga[]>('/manga/list', {
          limit: 12,
          sort: 'latest',
          sort_order: 'desc',
        });
        sections.push({
          key: 'latest',
          title: 'Update Terbaru',
          items: (latestEnvelope.data ?? []).map(mapSummary),
        });
      } catch {
        // abaikan bila upstream list sedang gagal
      }

      return { source: 'shinigami', sections };
    });
  },

  async getRanking(query: RankingQuery): Promise<ComicListResult> {
    const limit = clamp(query.limit, 1, 50);
    const page = Math.max(query.page, 1);
    const typeFilter = query.type?.trim().toLowerCase();
    const key = `shinigami:ranking:${query.period}:${limit}:${page}:${typeFilter ?? ''}`;

    return cached(key, TTL.list, async () => {
      let cursor: string | undefined;
      let items: ComicSummary[] = [];
      let hasNext = false;

      for (let current = 1; current <= page; current++) {
        const envelope = await sgGet<SgManga[]>('/manga/top', {
          limit,
          period: query.period,
          cursor,
        });
        const mapped = (envelope.data ?? []).map(mapSummary);
        const nextCursor = typeof envelope.meta?.next_cursor === 'string' ? envelope.meta.next_cursor : undefined;
        hasNext = Boolean(envelope.meta?.has_next);

        if (current === page) {
          items = mapped;
          break;
        }
        if (!hasNext || !nextCursor || nextCursor === cursor) {
          items = [];
          hasNext = false;
          break;
        }
        cursor = nextCursor;
      }

      if (typeFilter && typeFilter !== 'all') {
        items = items.filter((item) => item.type?.toLowerCase() === typeFilter);
      }

      return {
        source: 'shinigami',
        page,
        limit,
        hasNext,
        total: null,
        items,
      };
    });
  },

  async getComic(idOrSlug: string): Promise<ComicDetail> {
    const mangaId = await resolveMangaId(idOrSlug);
    return cached(`shinigami:comic:${mangaId}`, TTL.detail, async () => {
      const envelope = await sgGet<SgManga>(`/manga/detail/${encodeURIComponent(mangaId)}`);
      const manga = envelope.data;
      if (!manga) throw new NotFoundError(`Komik "${idOrSlug}" tidak ditemukan di Shinigami`);

      let similar: ComicSummary[] = [];
      try {
        const similarEnvelope = await sgGet<{ mangas?: SgManga[] }>(
          `/manga/${encodeURIComponent(mangaId)}/similar`,
          { limit: 12 },
        );
        similar = (similarEnvelope.data?.mangas ?? []).map(mapSummary);
      } catch {
        similar = [];
      }

      const summary = mapSummary(manga);
      return {
        ...summary,
        description: manga.description?.trim() || null,
        genres: (manga.taxonomy?.Genre ?? []).map((item) => item.name),
        themes: (manga.taxonomy?.Theme ?? []).map((item) => item.name),
        authors: (manga.taxonomy?.Author ?? []).map((item) => item.name),
        artists: (manga.taxonomy?.Artist ?? []).map((item) => item.name),
        releaseYear: manga.release_year ?? null,
        views: manga.view_count ?? null,
        readerUrl: `${SITE_BASE}/chapter/${manga.latest_chapter_id ?? ''}`,
        similar,
      };
    });
  },

  async getChapters(idOrSlug: string, query: ChapterQuery): Promise<ChapterListResult> {
    const mangaId = await resolveMangaId(idOrSlug);
    const all = await cached(`shinigami:chapters:${mangaId}`, TTL.chapters, async () => {
      const collected: ChapterItem[] = [];
      let cursor: string | undefined;
      for (let guard = 0; guard < 20; guard++) {
        const envelope = await sgGet<SgChapter[]>(`/chapter/${encodeURIComponent(mangaId)}/list`, {
          limit: 500,
          sort_by: 'chapter_number',
          sort_order: 'desc',
          cursor,
        });
        for (const chapter of envelope.data ?? []) {
          collected.push({
            source: 'shinigami',
            id: chapter.chapter_id,
            number: chapter.chapter_number ?? null,
            title: chapter.chapter_title?.trim() || null,
            releasedAt: chapter.release_date ?? null,
          });
        }
        const nextCursor = envelope.meta?.next_cursor;
        const hasNext = Boolean(envelope.meta?.has_next);
        if (!hasNext || typeof nextCursor !== 'string' || nextCursor === cursor) break;
        cursor = nextCursor;
      }
      return collected;
    });

    const ordered = query.order === 'asc' ? [...all].reverse() : all;
    const page = Math.max(query.page, 1);
    const limit = Math.min(Math.max(query.limit, 1), 200);
    const start = (page - 1) * limit;
    const items = ordered.slice(start, start + limit);

    return {
      source: 'shinigami',
      comicId: mangaId,
      page,
      limit,
      order: query.order,
      hasNext: start + items.length < ordered.length,
      total: ordered.length,
      items,
    };
  },

  async getChapter(chapterId: string): Promise<ChapterDetail> {
    const id = chapterId.trim();
    if (!UUID_RE.test(id)) {
      throw new NotFoundError(`Chapter "${chapterId}" tidak valid (butuh chapter_id UUID dari Shinigami)`);
    }
    return cached(`shinigami:chapter:${id}`, TTL.chapter, async () => {
      const envelope = await sgGet<SgChapterDetail>(`/chapter/detail/${encodeURIComponent(id)}`);
      const chapter = envelope.data;
      if (!chapter) throw new NotFoundError(`Chapter "${chapterId}" tidak ditemukan di Shinigami`);

      const pages = (chapter.chapter?.data ?? []).map((file, index) => ({
        index,
        url: `${chapter.base_url}${chapter.chapter.path}${file}`,
        fallbackUrls: [] as string[],
      }));

      return {
        source: 'shinigami',
        chapterId: chapter.chapter_id,
        comicId: chapter.manga_id ?? null,
        comicTitle: null,
        number: chapter.chapter_number ?? null,
        title: chapter.chapter_title?.trim() || null,
        pages,
        prevChapterId: chapter.prev_chapter_id ?? null,
        nextChapterId: chapter.next_chapter_id ?? null,
      };
    });
  },

  async getGenres(): Promise<GenreListResult> {
    return cached('shinigami:genres', TTL.taxonomy, async () => {
      const [genreEnvelope, themeEnvelope] = await Promise.all([
        sgGet<TaxonomyItem[]>('/taxonomy/list', { type: 'genre', limit: 100 }),
        sgGet<TaxonomyItem[]>('/taxonomy/list', { type: 'theme', limit: 100 }),
      ]);
      const map = (items: TaxonomyItem[] | undefined) =>
        (items ?? []).map((item) => ({ slug: item.slug, name: item.name }));
      return {
        source: 'shinigami',
        genres: map(genreEnvelope.data),
        themes: map(themeEnvelope.data),
      };
    });
  },

  isAllowedImageHost(hostname: string): boolean {
    return hostname === 'shinigami.gg' || hostname.endsWith('.shinigami.gg');
  },
};
