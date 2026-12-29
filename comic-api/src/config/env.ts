import 'dotenv/config';

function int(name: string, fallback: number): number {
  const raw = process.env[name];
  if (!raw) return fallback;
  const parsed = Number.parseInt(raw, 10);
  return Number.isFinite(parsed) && parsed >= 0 ? parsed : fallback;
}

function bool(name: string, fallback: boolean): boolean {
  const raw = process.env[name];
  if (raw === undefined) return fallback;
  return !['false', '0', 'no', 'off'].includes(raw.trim().toLowerCase());
}

export const env = {
  port: int('PORT', 4100),
  corsOrigin: process.env.CORS_ORIGIN?.trim() || '*',
  requestTimeoutMs: int('REQUEST_TIMEOUT_MS', 15000),
  cacheTtlMs: int('CACHE_TTL_MS', 300000),
  komikindoMinIntervalMs: int('KOMIKINDO_MIN_INTERVAL_MS', 400),
  shinigamiMinIntervalMs: int('SHINIGAMI_MIN_INTERVAL_MS', 100),
  imageProxyEnabled: bool('IMAGE_PROXY_ENABLED', true),
  rateLimitEnabled: bool('RATE_LIMIT_ENABLED', true),
  rateLimitWindowMs: int('RATE_LIMIT_WINDOW_MS', 60_000),
  rateLimitMax: int('RATE_LIMIT_MAX', 120),
  trustProxy: bool('TRUST_PROXY', false),
};
