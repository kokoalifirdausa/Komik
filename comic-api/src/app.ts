import express from 'express';
import cors from 'cors';
import { env } from './config/env.js';
import { openApiDocument, swaggerUiHtml } from './docs/openapi.js';
import { HttpError } from './lib/errors.js';
import { rateLimit } from './lib/rateLimit.js';
import { comicsRouter } from './modules/comics.routes.js';
import { imageRouter } from './modules/image.routes.js';

export function createApp() {
  const app = express();
  app.disable('x-powered-by');
  if (env.trustProxy) app.set('trust proxy', true);

  const origins =
    env.corsOrigin === '*'
      ? true
      : env.corsOrigin
          .split(',')
          .map((origin) => origin.trim())
          .filter(Boolean);

  app.use(cors({ origin: origins }));
  app.use(express.json({ limit: '100kb' }));
  app.use(
    rateLimit({
      enabled: env.rateLimitEnabled,
      windowMs: env.rateLimitWindowMs,
      max: env.rateLimitMax,
      skipPaths: ['/health', '/openapi.json', '/docs'],
    }),
  );

  app.get('/health', (_req, res) => {
    res.json({ status: 'ok', uptime: process.uptime(), timestamp: new Date().toISOString() });
  });

  app.get('/openapi.json', (_req, res) => {
    res.json(openApiDocument);
  });

  app.get('/docs', (_req, res) => {
    res.type('html').send(swaggerUiHtml);
  });

  app.use('/api', comicsRouter);
  app.use('/api', imageRouter);

  app.use((_req, res) => {
    res.status(404).json({ error: { code: 'NOT_FOUND', message: 'Endpoint tidak ditemukan' } });
  });

  app.use((error: unknown, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
    if (res.headersSent) return;
    if (error instanceof HttpError) {
      res.status(error.status).json({ error: { code: error.code, message: error.message } });
      return;
    }
    console.error('[unhandled]', error);
    res.status(500).json({ error: { code: 'INTERNAL_ERROR', message: 'Terjadi kesalahan pada server' } });
  });

  return app;
}
