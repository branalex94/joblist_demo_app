import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Observable } from 'rxjs';
import { apiError, apiOk } from '../http/api-envelope.testing';
import { adminGuard } from './auth.guards';
import { SessionService } from './session.service';

describe('adminGuard', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    window.sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    controller.verify();
    window.sessionStorage.clear();
  });

  function signIn(): void {
    // El token es opaco a propósito: el guard no debe intentar decodificarlo.
    TestBed.inject(SessionService).login({ phone: '3001234567', password: 'secret' }).subscribe();
    controller.expectOne('http://localhost:8080/api/auth/login')
      .flush(apiOk({ accessToken: 'opaque-token', refreshToken: 'refresh' }));
  }

  function runGuard(): Observable<boolean | UrlTree> | boolean | UrlTree {
    return TestBed.runInInjectionContext(() =>
      adminGuard({} as ActivatedRouteSnapshot, { url: '/admin/offers' } as RouterStateSnapshot)) as
      Observable<boolean | UrlTree> | boolean | UrlTree;
  }

  function resolve(roles: string[]): boolean | UrlTree | undefined {
    signIn();
    let result: boolean | UrlTree | undefined;
    (runGuard() as Observable<boolean | UrlTree>).subscribe((value) => result = value);
    controller.expectOne('http://localhost:8080/api/me').flush(apiOk({
      id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
    }));
    return result;
  }

  it('sends a visitor without a session to login without calling the API', () => {
    const result = runGuard() as UrlTree;

    expect(result.toString()).toBe('/login');
    controller.expectNone('http://localhost:8080/api/me');
  });

  it('allows an administrator and a moderator, reading the roles from GET /me', () => {
    expect(resolve(['USER', 'ADMIN'])).toBeTrue();
    expect(resolve(['MODERATOR'])).toBeTrue();
  });

  it('sends an account without an administrative role to the home page', () => {
    const result = resolve(['USER', 'EMPLOYER']);

    expect(result instanceof UrlTree).toBeTrue();
    expect((result as UrlTree).toString()).toBe('/offers');
  });

  it('sends the visitor home when the account cannot be loaded', () => {
    signIn();
    let result: boolean | UrlTree | undefined;
    (runGuard() as Observable<boolean | UrlTree>).subscribe((value) => result = value);

    controller.expectOne('http://localhost:8080/api/me')
      .flush(apiError('UNAUTHENTICATED', 'Debes iniciar sesión para continuar.'), { status: 401, statusText: 'Unauthorized' });

    expect((result as UrlTree).toString()).toBe('/offers');
  });
});
