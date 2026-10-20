import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { HttpContextToken } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { SessionService } from './session.service';

const AUTH_RETRIED = new HttpContextToken<boolean>(() => false);
const AUTH_ENDPOINT = /\/auth\/(login|refresh|logout)(\?|$)/;

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const session = inject(SessionService);
  const accessToken = session.getAccessToken();
  const authenticatedRequest = accessToken
    ? request.clone({ setHeaders: { Authorization: `Bearer ${accessToken}` } })
    : request;

  return next(authenticatedRequest).pipe(catchError((error: unknown) => {
    if (!(error instanceof HttpErrorResponse)
      || error.status !== 401
      || request.context.get(AUTH_RETRIED)
      || AUTH_ENDPOINT.test(request.url)) {
      return throwError(() => error);
    }

    return session.refreshAccessToken().pipe(
      switchMap((token) => next(request.clone({
        setHeaders: { Authorization: `Bearer ${token}` },
        context: request.context.set(AUTH_RETRIED, true),
      }))),
    );
  }));
};
