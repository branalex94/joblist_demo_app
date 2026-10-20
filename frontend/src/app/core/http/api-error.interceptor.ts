import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';
import { ApiFailure } from './api-failure';

interface ApiErrorBody {
  message?: unknown;
  path?: unknown;
}

export const apiErrorInterceptor: HttpInterceptorFn = (request, next) => next(request).pipe(
  catchError((error: unknown) => {
    if (!(error instanceof HttpErrorResponse)) {
      return throwError(() => error);
    }

    const body = error.error as ApiErrorBody | null;
    const message = typeof body?.message === 'string'
      ? body.message
      : error.status === 0
        ? 'No fue posible conectar con el servidor.'
        : 'Ocurrió un error al procesar la solicitud.';
    const path = typeof body?.path === 'string' ? body.path : request.url;

    return throwError(() => new ApiFailure(message, error.status, path));
  }),
);
