import { beforeEach, describe, expect, it, vi } from 'vitest';
import { cached, clearCache } from '../src/lib/cache.js';

describe('lib/cache', () => {
  beforeEach(() => {
    clearCache();
  });

  it('menyimpan hasil dan memakai cache sampai TTL habis', async () => {
    const fetcher = vi.fn(async () => ({ value: 1 }));
    expect(await cached('key', 10_000, fetcher)).toEqual({ value: 1 });
    expect(await cached('key', 10_000, fetcher)).toEqual({ value: 1 });
    expect(fetcher).toHaveBeenCalledTimes(1);
  });

  it('ttl <= 0 tidak memakai cache', async () => {
    const fetcher = vi.fn(async () => 'x');
    await cached('nokey', 0, fetcher);
    await cached('nokey', 0, fetcher);
    expect(fetcher).toHaveBeenCalledTimes(2);
  });

  it('mendedupe request in-flight ke key yang sama', async () => {
    let resolve!: (value: string) => void;
    const fetcher = vi.fn(() => new Promise<string>((r) => (resolve = r)));
    const p1 = cached('inflight', 10_000, fetcher);
    const p2 = cached('inflight', 10_000, fetcher);
    expect(fetcher).toHaveBeenCalledTimes(1);
    resolve('ok');
    expect(await Promise.all([p1, p2])).toEqual(['ok', 'ok']);
  });

  it('tidak menyimpan promise yang gagal', async () => {
    const fetcher = vi
      .fn<() => Promise<string>>()
      .mockRejectedValueOnce(new Error('boom'))
      .mockResolvedValueOnce('ok');
    await expect(cached('fail', 10_000, fetcher)).rejects.toThrow('boom');
    expect(await cached('fail', 10_000, fetcher)).toBe('ok');
    expect(fetcher).toHaveBeenCalledTimes(2);
  });

  it('menghormati TTL yang sudah kedaluwarsa', async () => {
    vi.useFakeTimers();
    try {
      const fetcher = vi.fn(async () => Math.random());
      await cached('expire', 1_000, fetcher);
      vi.advanceTimersByTime(1_001);
      await cached('expire', 1_000, fetcher);
      expect(fetcher).toHaveBeenCalledTimes(2);
    } finally {
      vi.useRealTimers();
    }
  });
});
