export type SourceId = 'shinigami' | 'komikindo';

export type SeriesType = 'Manga' | 'Manhwa' | 'Manhua' | string;

export interface ComicSummary {
  source: SourceId;
  id: string;
  slug: string | null;
  title: string;
  altTitle: string | null;
  type: SeriesType | null;
  status: string | null;
  cover: string | null;
  rating: number | null;
  totalChapters: number | null;
  latestChapter: number | null;
  latestChapterAt: string | null;
  url: string;
}

export interface ComicDetail extends ComicSummary {
  description: string | null;
  genres: string[];
  themes: string[];
  authors: string[];
  artists: string[];
  releaseYear: string | null;
  views: number | null;
  readerUrl: string | null;
  similar: ComicSummary[];
}

export interface ChapterItem {
  source: SourceId;
  id: string;
  number: number | null;
  title: string | null;
  releasedAt: string | null;
}

export interface ChapterPage {
  index: number;
  url: string;
  fallbackUrls: string[];
}

export interface ChapterDetail {
  source: SourceId;
  chapterId: string;
  comicId: string | null;
  comicTitle: string | null;
  number: number | null;
  title: string | null;
  pages: ChapterPage[];
  prevChapterId: string | null;
  nextChapterId: string | null;
}

export interface ComicListResult {
  source: SourceId;
  page: number;
  limit: number;
  hasNext: boolean;
  total: number | null;
  items: ComicSummary[];
}

export interface ChapterListResult {
  source: SourceId;
  comicId: string;
  page: number;
  limit: number;
  order: 'asc' | 'desc';
  hasNext: boolean;
  total: number;
  items: ChapterItem[];
}

export interface ComicQuery {
  q?: string;
  page: number;
  limit?: number | undefined;
  type?: string;
  status?: string;
  genre?: string;
  sort?: string;
}

export interface ChapterQuery {
  page: number;
  limit: number;
  order: 'asc' | 'desc';
}

export interface TaxonomyItem {
  slug: string;
  name: string;
}

export type RankingPeriod = 'daily' | 'weekly' | 'monthly' | 'all';

export interface HomeSection {
  key: string;
  title: string;
  items: ComicSummary[];
}

export interface HomeResult {
  source: SourceId;
  sections: HomeSection[];
}

export interface RankingQuery {
  period: RankingPeriod;
  page: number;
  limit: number;
  type?: string;
}

export interface GenreListResult {
  source: SourceId;
  genres: TaxonomyItem[];
  themes: TaxonomyItem[];
}
