import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';
import { ApiErrorDetail, ApiFailure } from './api-failure';

/** Lo que el interceptor lee de un error del backend: el sobre `ApiResponse` con `data` nulo. */
interface ApiErrorBody {
  code?: unknown;
  msg?: unknown;
  path?: unknown;
  details?: unknown;
}

const NETWORK_MESSAGE = 'No fue posible conectar con el servidor.';
const GENERIC_MESSAGE = 'Ocurrió un error al procesar la solicitud.';

function toDetails(value: unknown): ApiErrorDetail[] {
  if (!Array.isArray(value)) {
    return [];
  }

  return value
    .filter((item): item is Record<string, unknown> => typeof item === 'object' && item !== null)
    .filter((item) => typeof item['field'] === 'string' && typeof item['msg'] === 'string')
    .map((item) => ({
      field: item['field'] as string,
      code: typeof item['code'] === 'string' ? item['code'] : '',
      message: item['msg'] as string,
    }));
}

export const apiErrorInterceptor: HttpInterceptorFn = (request, next) => next(request).pipe(
  catchError((error: unknown) => {
    if (!(error instanceof HttpErrorResponse)) {
      return throwError(() => error);
    }

    const body = typeof error.error === 'object' ? error.error as ApiErrorBody | null : null;
    const message = typeof body?.msg === 'string' && body.msg
      ? body.msg
      : error.status === 0
        ? NETWORK_MESSAGE
        : GENERIC_MESSAGE;
    const path = typeof body?.path === 'string' ? body.path : request.url;
    const code = typeof body?.code === 'string' ? body.code : undefined;

    return throwError(() => new ApiFailure(message, error.status, path, code, toDetails(body?.details)));
  }),
);
