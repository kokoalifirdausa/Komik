import { describe, expect, it } from 'vitest';
import { extractSlug, first, parseDecimalId, parseDotThousands, slugify, toIntOrNull } from '../src/lib/util.js';

describe('lib/util', () => {
  it('slugify membuat slug URL-friendly', () => {
    expect(slugify('Leveling With the Gods!')).toBe('leveling-with-the-gods');
    expect(slugify('Café  Déjà Vu')).toBe('cafe-deja-vu');
    expect(slugify("Don't Stop")).toBe('dont-stop');
  });

  it('toIntOrNull mengambil integer pertama', () => {
    expect(toIntOrNull('Chapter 171')).toBe(171);
    expect(toIntOrNull('1.234')).toBe(1234);
    expect(toIntOrNull('')).toBeNull();
    expect(toIntOrNull(null)).toBeNull();
    expect(toIntOrNull('abc')).toBeNull();
  });

  it('parseDecimalId mendukung koma dan titik desimal', () => {
    expect(parseDecimalId('8,93')).toBe(8.93);
    expect(parseDecimalId('★ 9.5')).toBe(9.5);
    expect(parseDecimalId('rating')).toBeNull();
  });

  it('parseDotThousands membuang pemisah ribuan', () => {
    expect(parseDotThousands('9.594.110')).toBe(9594110);
    expect(parseDotThousands('1,2 rb')).toBe(12);
    expect(parseDotThousands('')).toBeNull();
  });

  it('extractSlug menerima URL penuh, path relatif, dan slug biasa', () => {
    expect(extractSlug('https://komikindo.to/komik/leveling-with-the-gods/')).toBe('leveling-with-the-gods');
    expect(extractSlug('/komik/leveling-with-the-gods/?foo=1#bar')).toBe('leveling-with-the-gods');
    expect(extractSlug('leveling-with-the-gods')).toBe('leveling-with-the-gods');
    expect(extractSlug('https://example.com/komik/foo-chapter-1/')).toBe('foo-chapter-1');
  });

  it('first mengembalikan null untuk string kosong', () => {
    expect(first('  halo ')).toBe('halo');
    expect(first('   ')).toBeNull();
    expect(first(undefined)).toBeNull();
  });
});
