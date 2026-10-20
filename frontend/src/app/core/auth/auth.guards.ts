import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { SessionService } from './session.service';

export const authGuard: CanActivateFn = (_route, state) => {
  const session = inject(SessionService);
  const router = inject(Router);
  return session.isAuthenticated() !== null
    ? true
    : router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
};

export const guestGuard: CanActivateFn = () => {
  const session = inject(SessionService);
  const router = inject(Router);
  return session.isAuthenticated() !== null ? router.createUrlTree(['/']) : true;
};

export const adminGuard: CanActivateFn = () => {
  const session = inject(SessionService);
  const router = inject(Router);
  const token = session.getAccessToken();
  if (!token) return router.createUrlTree(['/login']);
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))) as { roles?: string[] };
    return payload.roles?.some((role) => role === 'ADMIN' || role === 'MODERATOR')
      ? true
      : router.createUrlTree(['/']);
  } catch {
    return router.createUrlTree(['/']);
  }
};
