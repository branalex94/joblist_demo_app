import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { HttpContextToken } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { SessionService } from './session.service';

const AUTH_RETRIED = new HttpContextToken<boolean>(() => false);
const AUTH_ENDPOINT = /\/auth\/(login|refresh|logout)(\?|$)/;
/** Pantallas de acceso: no se redirige desde ellas, para no crear un bucle hacia el inicio de sesión. */
const ACCESS_SCREEN = /^\/(login|register|recovery)(\/|\?|#|$)/;

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const session = inject(SessionService);
  const router = inject(Router);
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

    // Solo los fallos de la renovación llevan al inicio de sesión: un error de la petición reintentada no.
    const renewed = session.refreshAccessToken().pipe(catchError((refreshError: unknown) => {
      if (session.sessionExpired() && !ACCESS_SCREEN.test(router.url)) {
        void router.navigate(['/login'], { queryParams: { returnUrl: router.url } });
      }
      return throwError(() => refreshError);
    }));

    return renewed.pipe(
      switchMap((token) => next(request.clone({
        setHeaders: { Authorization: `Bearer ${token}` },
        context: request.context.set(AUTH_RETRIED, true),
      }))),
    );
  }));
};
