import { Router } from 'express';
import { z } from 'zod';
import { BadRequestError } from '../lib/errors.js';
import { providerList, getProvider } from '../providers/index.js';

export const comicsRouter = Router();

const listQuerySchema = z.object({
  q: z.string().trim().max(120).optional(),
  page: z.coerce.number().int().min(1).default(1),
  limit: z.coerce.number().int().min(1).max(50).optional(),
  type: z.string().trim().max(20).optional(),
  status: z.string().trim().max(30).optional(),
  genre: z.string().trim().max(60).optional(),
  sort: z.string().trim().max(20).optional(),
});

const chapterQuerySchema = z.object({
  page: z.coerce.number().int().min(1).default(1),
  limit: z.coerce.number().int().min(1).max(200).default(50),
  order: z.enum(['asc', 'desc']).default('desc'),
});

const rankingQuerySchema = z.object({
  period: z.enum(['daily', 'weekly', 'monthly', 'all']).default('daily'),
  page: z.coerce.number().int().min(1).default(1),
  limit: z.coerce.number().int().min(1).max(50).default(20),
  type: z.string().trim().max(20).optional(),
});

function parse<T>(schema: z.ZodType<T>, input: unknown): T {
  const result = schema.safeParse(input);
  if (!result.success) {
    const issue = result.error.issues[0];
    const path = issue?.path?.join('.') || 'query';
    throw new BadRequestError(`Parameter tidak valid (${path}): ${issue?.message ?? 'invalid'}`, 'VALIDATION_ERROR');
  }
  return result.data;
}

function requireProvider(source: string) {
  const provider = getProvider(source);
  if (!provider) {
    throw new BadRequestError(
      `Source "${source}" tidak dikenal. Gunakan salah satu: ${providerList.map((p) => p.id).join(', ')}`,
      'UNKNOWN_SOURCE',
    );
  }
  return provider;
}

comicsRouter.get('/sources', (_req, res) => {
  res.json({
    sources: providerList.map((provider) => ({
      id: provider.id,
      name: provider.name,
      baseUrl: provider.baseUrl,
    })),
  });
});

comicsRouter.get('/:source/genres', async (req, res) => {
  const provider = requireProvider(req.params.source);
  res.json(await provider.getGenres());
});

comicsRouter.get('/:source/home', async (req, res) => {
  const provider = requireProvider(req.params.source);
  res.json(await provider.getHome());
});

comicsRouter.get('/:source/ranking', async (req, res) => {
  const provider = requireProvider(req.params.source);
  const query = parse(rankingQuerySchema, req.query);
  res.json(await provider.getRanking(query));
});

comicsRouter.get('/:source/comics', async (req, res) => {
  const provider = requireProvider(req.params.source);
  const query = parse(listQuerySchema, req.query);
  res.json(await provider.listComics(query));
});

comicsRouter.get('/:source/comics/:id/chapters', async (req, res) => {
  const provider = requireProvider(req.params.source);
  const query = parse(chapterQuerySchema, req.query);
  res.json(await provider.getChapters(req.params.id, query));
});

comicsRouter.get('/:source/comics/:id', async (req, res) => {
  const provider = requireProvider(req.params.source);
  const comic = await provider.getComic(req.params.id);
  res.json(comic);
});

comicsRouter.get('/:source/chapters/:chapterId', async (req, res) => {
  const provider = requireProvider(req.params.source);
  const chapter = await provider.getChapter(req.params.chapterId);
  res.json(chapter);
});
