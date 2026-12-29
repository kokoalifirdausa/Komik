import { env } from '../config/env.js';
import { UpstreamError } from './errors.js';

export const USER_AGENT =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36';

interface RetryOptions {
  retries?: number;
  retryDelayMs?: number;
}

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

/**
 * Throttle per host: memastikan jeda minimum antar request ke host yang sama.
 */
const hostChains = new Map<string, Promise<void>>();

function scheduleHost(host: string, minIntervalMs: number): Promise<void> {
  if (minIntervalMs <= 0) return Promise.resolve();
  const previous = hostChains.get(host) ?? Promise.resolve();
  const next: Promise<void> = previous
    .catch(() => undefined)
    .then(async () => {
      await sleep(minIntervalMs);
    });
  hostChains.set(host, next);
  return next;
}

export interface RequestOptions extends RetryOptions {
  headers?: Record<string, string>;
  timeoutMs?: number;
  minIntervalMs?: number;
  hostKey?: string;
}

async function request(url: string, options: RequestOptions = {}): Promise<Response> {
  const { retries = 2, retryDelayMs = 400, timeoutMs = env.requestTimeoutMs } = options;
  const parsed = new URL(url);
  const hostKey = options.hostKey ?? parsed.host;

  let lastError: unknown;

  for (let attempt = 0; attempt <= retries; attempt++) {
    try {
      await scheduleHost(hostKey, options.minIntervalMs ?? 0);
      const response = await fetch(url, {
        headers: {
          'User-Agent': USER_AGENT,
          Accept: 'text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8',
          'Accept-Language': 'id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7',
          ...options.headers,
        },
        redirect: 'follow',
        signal: AbortSignal.timeout(timeoutMs),
      });

      if (response.status === 429 || response.status >= 500) {
        lastError = new UpstreamError(`Upstream ${parsed.host} merespons ${response.status}`, response.status);
        if (attempt < retries) {
          await sleep(retryDelayMs * (attempt + 1));
          continue;
        }
        throw lastError;
      }

      if (!response.ok) {
        throw new UpstreamError(`Upstream ${parsed.host} merespons ${response.status}`, response.status);
      }

      return response;
    } catch (error) {
      lastError = error;
      if (error instanceof UpstreamError) throw error;
      if (attempt < retries) {
        await sleep(retryDelayMs * (attempt + 1));
        continue;
      }
    }
  }

  const detail = lastError instanceof Error ? lastError.message : String(lastError);
  throw new UpstreamError(`Gagal menghubungi ${parsed.host}: ${detail}`);
}

export async function fetchText(url: string, options: RequestOptions = {}): Promise<string> {
  const response = await request(url, options);
  return response.text();
}

export async function fetchJson<T>(url: string, options: RequestOptions = {}): Promise<T> {
  const response = await request(url, {
    ...options,
    headers: { Accept: 'application/json', ...options.headers },
  });
  return (await response.json()) as T;
}
