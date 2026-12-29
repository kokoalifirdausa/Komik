import { Readable } from 'node:stream';
import { pipeline } from 'node:stream/promises';
import { Router } from 'express';
import { env } from '../config/env.js';
import { BadRequestError, NotFoundError, UpstreamError } from '../lib/errors.js';
import { USER_AGENT } from '../lib/http.js';
import { getProvider, providerList } from '../providers/index.js';

export const imageRouter = Router();

function pickProvider(url: URL, source?: string) {
  if (source) {
    const provider = getProvider(source);
    if (!provider) throw new BadRequestError(`Source "${source}" tidak dikenal`, 'UNKNOWN_SOURCE');
    if (!provider.isAllowedImageHost(url.hostname)) {
      throw new BadRequestError(`Host gambar "${url.hostname}" tidak diizinkan untuk source ${source}`, 'HOST_NOT_ALLOWED');
    }
    return provider;
  }
  return providerList.find((provider) => provider.isAllowedImageHost(url.hostname));
}

imageRouter.get('/image', async (req, res) => {
  if (!env.imageProxyEnabled) throw new NotFoundError('Image proxy dinonaktifkan');

  const rawUrl = typeof req.query.url === 'string' ? req.query.url : '';
  if (!rawUrl) throw new BadRequestError('Parameter "url" wajib diisi');

  let target: URL;
  try {
    target = new URL(rawUrl);
  } catch {
    throw new BadRequestError('Parameter "url" bukan URL yang valid');
  }
  if (target.protocol !== 'http:' && target.protocol !== 'https:') {
    throw new BadRequestError('Hanya URL http/https yang didukung');
  }
  if (target.username || target.password) {
    throw new BadRequestError('URL dengan kredensial tidak didukung');
  }

  const source = typeof req.query.source === 'string' ? req.query.source : undefined;
  const provider = pickProvider(target, source);
  if (!provider) {
    throw new BadRequestError(`Host gambar "${target.hostname}" tidak ada di allowlist`, 'HOST_NOT_ALLOWED');
  }

  let upstream: Response;
  try {
    upstream = await fetch(target.toString(), {
      headers: {
        'User-Agent': USER_AGENT,
        Accept: 'image/avif,image/webp,image/apng,image/*,*/*;q=0.8',
        Referer: provider.imageReferer,
      },
      redirect: 'follow',
      signal: AbortSignal.timeout(30_000),
    });
  } catch (error) {
    throw new UpstreamError(`Gagal mengambil gambar: ${error instanceof Error ? error.message : String(error)}`);
  }

  if (!upstream.ok || !upstream.body) {
    throw new UpstreamError(`Upstream gambar merespons ${upstream.status}`, upstream.status);
  }

  const contentType = upstream.headers.get('content-type') ?? '';
  if (!contentType.toLowerCase().startsWith('image/')) {
    throw new UpstreamError('Upstream tidak mengembalikan gambar');
  }

  res.status(200);
  res.setHeader('Content-Type', contentType);
  res.setHeader('Cache-Control', 'public, max-age=86400, stale-while-revalidate=604800');
  const length = upstream.headers.get('content-length');
  if (length) res.setHeader('Content-Length', length);
  const etag = upstream.headers.get('etag');
  if (etag) res.setHeader('ETag', etag);

  await pipeline(Readable.fromWeb(upstream.body as any), res);
});
