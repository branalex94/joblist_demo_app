import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { DEFAULT_DESTINATION } from '../navigation/default-destination';
import { AccountApiService } from './account-api.service';
import { hasAdministrativeRole } from './roles';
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
  return session.isAuthenticated() !== null ? router.createUrlTree([DEFAULT_DESTINATION]) : true;
};

/**
 * «Mis postulaciones» no es para las cuentas de empresa: se decide con el rol de `GET /me` y no con el token, que
 * conserva los roles de cuando se emitió. Es solo comodidad de interfaz (el servidor no bloquea la consulta) y, si la
 * cuenta no se puede leer, deja pasar. Va después de `authGuard`.
 */
export const notEmployerGuard: CanActivateFn = () => {
  const router = inject(Router);
  return inject(AccountApiService).getProfile().pipe(
    map((account) => account.roles.includes('EMPLOYER') ? router.createUrlTree([DEFAULT_DESTINATION]) : true),
    catchError(() => of(true)),
  );
};

/** El rol administrativo se lee de `GET /me` (el servidor es la fuente de verdad), sin decodificar el token. */
export const adminGuard: CanActivateFn = () => {
  const session = inject(SessionService);
  const router = inject(Router);
  if (!session.getAccessToken()) return router.createUrlTree(['/login']);

  return inject(AccountApiService).getProfile().pipe(
    map((account) => hasAdministrativeRole(account.roles)
      ? true
      : router.createUrlTree([DEFAULT_DESTINATION])),
    catchError(() => of(router.createUrlTree([DEFAULT_DESTINATION]))),
  );
};
