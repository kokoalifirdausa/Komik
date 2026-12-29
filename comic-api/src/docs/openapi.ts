const errorResponse = {
  description: 'Error',
  content: {
    'application/json': {
      schema: { $ref: '#/components/schemas/ErrorResponse' },
    },
  },
};

const sourceParam = {
  name: 'source',
  in: 'path',
  required: true,
  schema: { type: 'string', enum: ['shinigami', 'komikindo'] },
  description: 'ID source komik',
};

const jsonContent = (schema: Record<string, unknown>) => ({
  'application/json': { schema },
});

export const openApiDocument = {
  openapi: '3.0.3',
  info: {
    title: 'comic-api',
    version: '1.1.0',
    description:
      'REST API scraper komik untuk sumber Shinigami (JSON API) dan KomikIndo (scraping HTML). ' +
      'Semua respons sukses berupa JSON data langsung; error memakai format { error: { code, message } }.',
  },
  servers: [{ url: 'http://localhost:4100', description: 'Lokal' }],
  tags: [
    { name: 'Meta', description: 'Health check, daftar source, dokumentasi' },
    { name: 'Discovery', description: 'Home, ranking, genre, pencarian komik' },
    { name: 'Comics', description: 'Detail komik dan chapter' },
    { name: 'Images', description: 'Proxy gambar' },
  ],
  paths: {
    '/health': {
      get: {
        tags: ['Meta'],
        summary: 'Health check',
        responses: {
          200: {
            description: 'Server sehat',
            content: jsonContent({
              type: 'object',
              properties: {
                status: { type: 'string', example: 'ok' },
                uptime: { type: 'number' },
                timestamp: { type: 'string', format: 'date-time' },
              },
            }),
          },
        },
      },
    },
    '/openapi.json': {
      get: {
        tags: ['Meta'],
        summary: 'Dokumen OpenAPI ini',
        responses: { 200: { description: 'OpenAPI 3.0.3 JSON' } },
      },
    },
    '/api/sources': {
      get: {
        tags: ['Meta'],
        summary: 'Daftar source yang tersedia',
        responses: {
          200: {
            description: 'Daftar source',
            content: jsonContent({
              type: 'object',
              properties: {
                sources: {
                  type: 'array',
                  items: {
                    type: 'object',
                    properties: {
                      id: { type: 'string', example: 'shinigami' },
                      name: { type: 'string', example: 'Shinigami' },
                      baseUrl: { type: 'string', format: 'uri' },
                    },
                  },
                },
              },
            }),
          },
        },
      },
    },
    '/api/{source}/home': {
      get: {
        tags: ['Discovery'],
        summary: 'Konten beranda (hero, rekomendasi, populer, terbaru)',
        parameters: [sourceParam],
        responses: {
          200: {
            description: 'Bagian-bagian beranda',
            content: jsonContent({ $ref: '#/components/schemas/HomeResult' }),
          },
          400: errorResponse,
          502: errorResponse,
        },
      },
    },
    '/api/{source}/ranking': {
      get: {
        tags: ['Discovery'],
        summary: 'Peringkat komik populer',
        description:
          'Shinigami memakai /manga/top (parameter period diteruskan ke upstream; saat ini upstream ' +
          'mengembalikan daftar yang sama untuk semua period). KomikIndo hanya punya ranking harian/mingguan; ' +
          'period monthly/all memakai ranking mingguan.',
        parameters: [
          sourceParam,
          {
            name: 'period',
            in: 'query',
            schema: { type: 'string', enum: ['daily', 'weekly', 'monthly', 'all'], default: 'daily' },
          },
          { name: 'page', in: 'query', schema: { type: 'integer', minimum: 1, default: 1 } },
          { name: 'limit', in: 'query', schema: { type: 'integer', minimum: 1, maximum: 50, default: 20 } },
          {
            name: 'type',
            in: 'query',
            schema: { type: 'string', enum: ['manga', 'manhwa', 'manhua', 'all'] },
            description: 'Filter tipe (Shinigami: filter setelah fetch; KomikIndo: path kategori)',
          },
        ],
        responses: {
          200: {
            description: 'Daftar peringkat',
            content: jsonContent({ $ref: '#/components/schemas/ComicListResult' }),
          },
          400: errorResponse,
          502: errorResponse,
        },
      },
    },
    '/api/{source}/genres': {
      get: {
        tags: ['Discovery'],
        summary: 'Daftar genre dan tema',
        parameters: [sourceParam],
        responses: {
          200: {
            description: 'Genre/tema',
            content: jsonContent({ $ref: '#/components/schemas/GenreListResult' }),
          },
          400: errorResponse,
          502: errorResponse,
        },
      },
    },
    '/api/{source}/comics': {
      get: {
        tags: ['Discovery'],
        summary: 'Cari / daftar komik',
        parameters: [
          sourceParam,
          { name: 'q', in: 'query', schema: { type: 'string', maxLength: 120 } },
          { name: 'page', in: 'query', schema: { type: 'integer', minimum: 1, default: 1 } },
          { name: 'limit', in: 'query', schema: { type: 'integer', minimum: 1, maximum: 50 } },
          { name: 'type', in: 'query', schema: { type: 'string' } },
          { name: 'status', in: 'query', schema: { type: 'string' } },
          { name: 'genre', in: 'query', schema: { type: 'string' } },
          {
            name: 'sort',
            in: 'query',
            schema: { type: 'string', enum: ['latest', 'new', 'popular', 'rating', 'title', 'weekly'] },
          },
        ],
        responses: {
          200: {
            description: 'Hasil daftar komik',
            content: jsonContent({ $ref: '#/components/schemas/ComicListResult' }),
          },
          400: errorResponse,
          502: errorResponse,
        },
      },
    },
    '/api/{source}/comics/{id}': {
      get: {
        tags: ['Comics'],
        summary: 'Detail komik',
        parameters: [
          sourceParam,
          {
            name: 'id',
            in: 'path',
            required: true,
            schema: { type: 'string' },
            description: 'Shinigami: manga_id (UUID) atau slug; KomikIndo: slug',
          },
        ],
        responses: {
          200: {
            description: 'Detail komik',
            content: jsonContent({ $ref: '#/components/schemas/ComicDetail' }),
          },
          400: errorResponse,
          404: errorResponse,
          502: errorResponse,
        },
      },
    },
    '/api/{source}/comics/{id}/chapters': {
      get: {
        tags: ['Comics'],
        summary: 'Daftar chapter komik (paginated)',
        parameters: [
          sourceParam,
          { name: 'id', in: 'path', required: true, schema: { type: 'string' } },
          { name: 'page', in: 'query', schema: { type: 'integer', minimum: 1, default: 1 } },
          { name: 'limit', in: 'query', schema: { type: 'integer', minimum: 1, maximum: 200, default: 50 } },
          { name: 'order', in: 'query', schema: { type: 'string', enum: ['asc', 'desc'], default: 'desc' } },
        ],
        responses: {
          200: {
            description: 'Daftar chapter',
            content: jsonContent({ $ref: '#/components/schemas/ChapterListResult' }),
          },
          400: errorResponse,
          404: errorResponse,
          502: errorResponse,
        },
      },
    },
    '/api/{source}/chapters/{chapterId}': {
      get: {
        tags: ['Comics'],
        summary: 'Detail chapter beserta URL halaman gambar',
        parameters: [
          sourceParam,
          {
            name: 'chapterId',
            in: 'path',
            required: true,
            schema: { type: 'string' },
            description: 'Shinigami: chapter_id (UUID); KomikIndo: slug chapter atau URL chapter',
          },
        ],
        responses: {
          200: {
            description: 'Detail chapter',
            content: jsonContent({ $ref: '#/components/schemas/ChapterDetail' }),
          },
          400: errorResponse,
          404: errorResponse,
          502: errorResponse,
        },
      },
    },
    '/api/image': {
      get: {
        tags: ['Images'],
        summary: 'Proxy gambar dari host yang di-allowlist',
        parameters: [
          { name: 'url', in: 'query', required: true, schema: { type: 'string', format: 'uri' } },
          {
            name: 'source',
            in: 'query',
            schema: { type: 'string', enum: ['shinigami', 'komikindo'] },
            description: 'Opsional; menentukan Referer yang dipakai saat mengambil gambar',
          },
        ],
        responses: {
          200: {
            description: 'Stream gambar',
            content: { 'image/*': { schema: { type: 'string', format: 'binary' } } },
          },
          400: errorResponse,
          404: errorResponse,
          502: errorResponse,
        },
      },
    },
  },
  components: {
    schemas: {
      ErrorResponse: {
        type: 'object',
        required: ['error'],
        properties: {
          error: {
            type: 'object',
            required: ['code', 'message'],
            properties: {
              code: {
                type: 'string',
                enum: [
                  'VALIDATION_ERROR',
                  'UNKNOWN_SOURCE',
                  'HOST_NOT_ALLOWED',
                  'NOT_FOUND',
                  'RATE_LIMITED',
                  'UPSTREAM_ERROR',
                  'INTERNAL_ERROR',
                ],
              },
              message: { type: 'string' },
            },
          },
        },
      },
      ComicSummary: {
        type: 'object',
        required: [
          'source',
          'id',
          'slug',
          'title',
          'altTitle',
          'type',
          'status',
          'cover',
          'rating',
          'totalChapters',
          'latestChapter',
          'latestChapterAt',
          'url',
        ],
        properties: {
          source: { type: 'string', enum: ['shinigami', 'komikindo'] },
          id: { type: 'string' },
          slug: { type: 'string', nullable: true },
          title: { type: 'string' },
          altTitle: { type: 'string', nullable: true },
          type: { type: 'string', nullable: true },
          status: { type: 'string', nullable: true },
          cover: { type: 'string', nullable: true },
          rating: { type: 'number', nullable: true },
          totalChapters: { type: 'integer', nullable: true },
          latestChapter: { type: 'number', nullable: true },
          latestChapterAt: { type: 'string', nullable: true },
          url: { type: 'string' },
        },
      },
      ComicDetail: {
        allOf: [
          { $ref: '#/components/schemas/ComicSummary' },
          {
            type: 'object',
            properties: {
              description: { type: 'string', nullable: true },
              genres: { type: 'array', items: { type: 'string' } },
              themes: { type: 'array', items: { type: 'string' } },
              authors: { type: 'array', items: { type: 'string' } },
              artists: { type: 'array', items: { type: 'string' } },
              releaseYear: { type: 'string', nullable: true },
              views: { type: 'integer', nullable: true },
              readerUrl: { type: 'string', nullable: true },
              similar: { type: 'array', items: { $ref: '#/components/schemas/ComicSummary' } },
            },
          },
        ],
      },
      ComicListResult: {
        type: 'object',
        required: ['source', 'page', 'limit', 'hasNext', 'total', 'items'],
        properties: {
          source: { type: 'string' },
          page: { type: 'integer' },
          limit: { type: 'integer' },
          hasNext: { type: 'boolean' },
          total: { type: 'integer', nullable: true },
          items: { type: 'array', items: { $ref: '#/components/schemas/ComicSummary' } },
        },
      },
      HomeSection: {
        type: 'object',
        required: ['key', 'title', 'items'],
        properties: {
          key: { type: 'string', example: 'popular' },
          title: { type: 'string', example: 'Peringkat Populer' },
          items: { type: 'array', items: { $ref: '#/components/schemas/ComicSummary' } },
        },
      },
      HomeResult: {
        type: 'object',
        required: ['source', 'sections'],
        properties: {
          source: { type: 'string' },
          sections: { type: 'array', items: { $ref: '#/components/schemas/HomeSection' } },
        },
      },
      ChapterItem: {
        type: 'object',
        required: ['source', 'id', 'number', 'title', 'releasedAt'],
        properties: {
          source: { type: 'string' },
          id: { type: 'string' },
          number: { type: 'number', nullable: true },
          title: { type: 'string', nullable: true },
          releasedAt: { type: 'string', nullable: true },
        },
      },
      ChapterListResult: {
        type: 'object',
        required: ['source', 'comicId', 'page', 'limit', 'order', 'hasNext', 'total', 'items'],
        properties: {
          source: { type: 'string' },
          comicId: { type: 'string' },
          page: { type: 'integer' },
          limit: { type: 'integer' },
          order: { type: 'string', enum: ['asc', 'desc'] },
          hasNext: { type: 'boolean' },
          total: { type: 'integer' },
          items: { type: 'array', items: { $ref: '#/components/schemas/ChapterItem' } },
        },
      },
      ChapterPage: {
        type: 'object',
        required: ['index', 'url', 'fallbackUrls'],
        properties: {
          index: { type: 'integer' },
          url: { type: 'string' },
          fallbackUrls: { type: 'array', items: { type: 'string' } },
        },
      },
      ChapterDetail: {
        type: 'object',
        required: ['source', 'chapterId', 'comicId', 'comicTitle', 'number', 'title', 'pages', 'prevChapterId', 'nextChapterId'],
        properties: {
          source: { type: 'string' },
          chapterId: { type: 'string' },
          comicId: { type: 'string', nullable: true },
          comicTitle: { type: 'string', nullable: true },
          number: { type: 'number', nullable: true },
          title: { type: 'string', nullable: true },
          pages: { type: 'array', items: { $ref: '#/components/schemas/ChapterPage' } },
          prevChapterId: { type: 'string', nullable: true },
          nextChapterId: { type: 'string', nullable: true },
        },
      },
      TaxonomyItem: {
        type: 'object',
        required: ['slug', 'name'],
        properties: {
          slug: { type: 'string' },
          name: { type: 'string' },
        },
      },
      GenreListResult: {
        type: 'object',
        required: ['source', 'genres', 'themes'],
        properties: {
          source: { type: 'string' },
          genres: { type: 'array', items: { $ref: '#/components/schemas/TaxonomyItem' } },
          themes: { type: 'array', items: { $ref: '#/components/schemas/TaxonomyItem' } },
        },
      },
    },
  },
} as const;

export const swaggerUiHtml = `<!doctype html>
<html lang="id">
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1" />
    <title>comic-api — Dokumentasi API</title>
    <link rel="stylesheet" href="https://unpkg.com/swagger-ui-dist@5/swagger-ui.css" />
    <style>body { margin: 0; background: #fafafa; }</style>
  </head>
  <body>
    <div id="swagger-ui"></div>
    <script src="https://unpkg.com/swagger-ui-dist@5/swagger-ui-bundle.js" crossorigin></script>
    <script>
      window.onload = function () {
        window.ui = SwaggerUIBundle({
          url: '/openapi.json',
          dom_id: '#swagger-ui',
          deepLinking: true,
          persistAuthorization: true,
        });
      };
    </script>
  </body>
</html>`;
