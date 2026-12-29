import type {
  ChapterDetail,
  ChapterListResult,
  ChapterQuery,
  ComicDetail,
  ComicListResult,
  ComicQuery,
  GenreListResult,
  HomeResult,
  RankingQuery,
  SourceId,
} from './types.js';

export interface Provider {
  readonly id: SourceId;
  readonly name: string;
  readonly baseUrl: string;
  listComics(query: ComicQuery): Promise<ComicListResult>;
  getHome(): Promise<HomeResult>;
  getRanking(query: RankingQuery): Promise<ComicListResult>;
  getComic(idOrSlug: string): Promise<ComicDetail>;
  getChapters(idOrSlug: string, query: ChapterQuery): Promise<ChapterListResult>;
  getChapter(chapterId: string): Promise<ChapterDetail>;
  getGenres(): Promise<GenreListResult>;
  isAllowedImageHost(hostname: string): boolean;
  /** Nilai header Referer yang dipakai saat mem-proxy gambar dari sumber ini. */
  readonly imageReferer: string;
}
