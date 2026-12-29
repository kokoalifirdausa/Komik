export class HttpError extends Error {
  status: number;
  code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export class UpstreamError extends HttpError {
  upstreamStatus: number | undefined;

  constructor(message: string, upstreamStatus?: number) {
    super(502, 'UPSTREAM_ERROR', message);
    this.upstreamStatus = upstreamStatus;
  }
}

export class NotFoundError extends HttpError {
  constructor(message = 'Resource not found') {
    super(404, 'NOT_FOUND', message);
  }
}

export class BadRequestError extends HttpError {
  constructor(message: string, code = 'BAD_REQUEST') {
    super(400, code, message);
  }
}
