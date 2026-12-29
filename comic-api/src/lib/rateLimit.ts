import type { NextFunction, Request, Response } from 'express';

export interface RateLimitOptions {
  enabled: boolean;
  windowMs: number;
  max: number;
  /** Path yang tidak dihitung/dibatasi (default: /health). */
  skipPaths?: string[];
}

interface Bucket {
  count: number;
  resetAt: number;
}

const MAX_BUCKETS = 10_000;

/**
 * Rate limiter in-memory berbasis IP dengan fixed window.
 * Mengirim header RateLimit-* dan Retry-After saat limit terlampaui.
 */
export function rateLimit(options: RateLimitOptions) {
  const buckets = new Map<string, Bucket>();
  const skipPaths = new Set(options.skipPaths ?? ['/health']);
  const windowMs = Math.max(options.windowMs, 1_000);
  const max = Math.max(options.max, 1);

  const cleanupTimer = setInterval(() => {
    const now = Date.now();
    for (const [key, bucket] of buckets) {
      if (bucket.resetAt <= now) buckets.delete(key);
    }
  }, Math.max(windowMs, 60_000));
  cleanupTimer.unref?.();

  return function rateLimitMiddleware(req: Request, res: Response, next: NextFunction): void {
    if (!options.enabled || skipPaths.has(req.path)) {
      next();
      return;
    }

    const key = req.ip ?? req.socket.remoteAddress ?? 'unknown';
    const now = Date.now();
    let bucket = buckets.get(key);

    if (!bucket || bucket.resetAt <= now) {
      if (buckets.size >= MAX_BUCKETS) {
        // Buang bucket kedaluwarsa; kalau masih penuh, buang yang tertua.
        for (const [entryKey, entry] of buckets) {
          if (entry.resetAt <= now) buckets.delete(entryKey);
        }
        if (buckets.size >= MAX_BUCKETS) {
          const oldestKey = buckets.keys().next().value;
          if (oldestKey !== undefined) buckets.delete(oldestKey);
        }
      }
      bucket = { count: 0, resetAt: now + windowMs };
      buckets.set(key, bucket);
    }

    bucket.count += 1;
    const resetSeconds = Math.max(1, Math.ceil((bucket.resetAt - now) / 1000));
    const remaining = Math.max(0, max - bucket.count);

    res.setHeader('RateLimit-Limit', String(max));
    res.setHeader('RateLimit-Remaining', String(remaining));
    res.setHeader('RateLimit-Reset', String(resetSeconds));

    if (bucket.count > max) {
      res.setHeader('Retry-After', String(resetSeconds));
      res.status(429).json({
        error: {
          code: 'RATE_LIMITED',
          message: `Terlalu banyak permintaan. Coba lagi dalam ${resetSeconds} detik.`,
        },
      });
      return;
    }

    next();
  };
}
