import request from 'supertest';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { createApp } from '../src/app.js';
import { env } from '../src/config/env.js';
import type { ComicDetail, ComicListResult, HomeResult } from '../src/providers/types.js';
import { komikindoProvider } from '../src/providers/komikindo.js';
import { shinigamiProvider } from '../src/providers/shinigami.js';

const originalLimit = env.rateLimitMax;

afterEach(() => {
  env.rateLimitMax = originalLimit;
});

const sampleSummary = {
  source: 'shinigami' as const,
  id: '11111111-1111-4111-8111-111111111111',
  slug: 'contoh',
  title: 'Contoh',
  altTitle: null,
  type: 'Manhwa',
  status: 'Ongoing',
  cover: null,
  rating: 8.5,
  totalChapters: 10,
  latestChapter: 10,
  latestChapterAt: null,
  url: 'https://s2.shinigami.mx/series/x',
};

describe('routes meta & error', () => {
  it('GET /health mengembalikan status ok', async () => {
    const res = await request(createApp()).get('/health');
    expect(res.status).toBe(200);
    expect(res.body.status).toBe('ok');
  });

  it('GET /api/sources mendaftarkan semua provider', async () => {
    const res = await request(createApp()).get('/api/sources');
    expect(res.status).toBe(200);
    expect(res.body.sources.map((s: { id: string }) => s.id)).toEqual(['shinigami', 'komikindo']);
  });

  it('source tidak dikenal menghasilkan UNKNOWN_SOURCE', async () => {
    const res = await request(createApp()).get('/api/unknown/comics');
    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('UNKNOWN_SOURCE');
  });

  it('parameter tidak valid menghasilkan VALIDATION_ERROR', async () => {
    const res = await request(createApp()).get('/api/shinigami/ranking?period=yearly');
    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');
  });

  it('endpoint tak dikenal menghasilkan 404 NOT_FOUND', async () => {
    const res = await request(createApp()).get('/tidak-ada');
    expect(res.status).toBe(404);
    expect(res.body.error.code).toBe('NOT_FOUND');
  });

  it('error tak terduga dari provider menjadi UPSTREAM_ERROR/500 yang konsisten', async () => {
    vi.spyOn(shinigamiProvider, 'getGenres').mockRejectedValue(new Error('boom'));
    const res = await request(createApp()).get('/api/shinigami/genres');
    expect(res.status).toBe(500);
    expect(res.body.error.code).toBe('INTERNAL_ERROR');
  });
});

describe('route home & ranking', () => {
  it('GET /api/:source/home mengembalikan data provider', async () => {
    const home: HomeResult = {
      source: 'shinigami',
      sections: [{ key: 'popular', title: 'Populer', items: [sampleSummary] }],
    };
    vi.spyOn(shinigamiProvider, 'getHome').mockResolvedValue(home);
    const res = await request(createApp()).get('/api/shinigami/home');
    expect(res.status).toBe(200);
    expect(res.body).toEqual(home);
  });

  it('GET /api/:source/ranking meneruskan query yang sudah diparse', async () => {
    const ranking: ComicListResult = {
      source: 'komikindo',
      page: 2,
      limit: 10,
      hasNext: false,
      total: null,
      items: [],
    };
    const spy = vi.spyOn(komikindoProvider, 'getRanking').mockResolvedValue(ranking);
    const res = await request(createApp()).get('/api/komikindo/ranking?period=weekly&page=2&limit=10&type=manhwa');
    expect(res.status).toBe(200);
    expect(res.body).toEqual(ranking);
    expect(spy).toHaveBeenCalledWith({ period: 'weekly', page: 2, limit: 10, type: 'manhwa' });
  });

  it('ranking limit > 50 ditolak validasi', async () => {
    const res = await request(createApp()).get('/api/shinigami/ranking?limit=51');
    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');
  });

  it('GET /api/:source/comics/:id meneruskan id ke provider', async () => {
    const detail = { ...sampleSummary, description: null } as unknown as ComicDetail;
    const spy = vi.spyOn(shinigamiProvider, 'getComic').mockResolvedValue(detail);
    const res = await request(createApp()).get('/api/shinigami/comics/11111111-1111-4111-8111-111111111111');
    expect(res.status).toBe(200);
    expect(spy).toHaveBeenCalledWith('11111111-1111-4111-8111-111111111111');
  });
});

describe('rate limit', () => {
  it('mengembalikan 429 RATE_LIMITED setelah melewati batas, tanpa menghitung /health', async () => {
    env.rateLimitMax = 2;
    const app = createApp();

    for (let i = 0; i < 3; i++) {
      const health = await request(app).get('/health');
      expect(health.status).toBe(200);
    }

    const first = await request(app).get('/api/sources');
    expect(first.status).toBe(200);
    expect(first.headers['ratelimit-limit']).toBe('2');

    const second = await request(app).get('/api/sources');
    expect(second.status).toBe(200);
    expect(second.headers['ratelimit-remaining']).toBe('0');

    const third = await request(app).get('/api/sources');
    expect(third.status).toBe(429);
    expect(third.body.error.code).toBe('RATE_LIMITED');
    expect(third.headers['retry-after']).toBeDefined();
  });
});

describe('openapi & docs', () => {
  it('GET /openapi.json menyajikan dokumen OpenAPI', async () => {
    const res = await request(createApp()).get('/openapi.json');
    expect(res.status).toBe(200);
    expect(res.body.openapi).toBe('3.0.3');
    expect(res.body.paths['/api/{source}/home']).toBeDefined();
    expect(res.body.paths['/api/{source}/ranking']).toBeDefined();
  });

  it('GET /docs menyajikan halaman Swagger UI', async () => {
    const res = await request(createApp()).get('/docs');
    expect(res.status).toBe(200);
    expect(res.headers['content-type']).toContain('text/html');
    expect(res.text).toContain('swagger-ui');
  });
});
