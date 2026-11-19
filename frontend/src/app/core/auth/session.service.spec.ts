import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { apiOk } from '../http/api-envelope.testing';
import { SessionService } from './session.service';

describe('SessionService', () => {
  let session: SessionService;
  let controller: HttpTestingController;

  beforeEach(() => {
    window.sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    session = TestBed.inject(SessionService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    controller.verify();
    window.sessionStorage.clear();
  });

  it('logs in, rotates the refresh token, and revokes it on logout', () => {
    session.login({ phone: '3001234567', password: 'secret' }).subscribe();
    controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({
      accessToken: 'access-1', refreshToken: 'refresh-1',
    }));
    expect(session.getAccessToken()).toBe('access-1');
    expect(session.isAuthenticated()).toBe('access-1');
    expect(window.sessionStorage.getItem('bolsa-trabajo.refresh-token')).toBe('refresh-1');

    let renewedToken: string | undefined;
    session.refreshAccessToken().subscribe((token) => renewedToken = token);
    const refresh = controller.expectOne('http://localhost:8080/api/auth/refresh');
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-1' });
    refresh.flush(apiOk({ accessToken: 'access-2', refreshToken: 'refresh-2' }));
    expect(renewedToken).toBe('access-2');
    expect(window.sessionStorage.getItem('bolsa-trabajo.refresh-token')).toBe('refresh-2');

    session.logout().subscribe();
    const logout = controller.expectOne('http://localhost:8080/api/auth/logout');
    expect(logout.request.body).toEqual({ refreshToken: 'refresh-2' });
    logout.flush(apiOk(null));
    expect(session.getAccessToken()).toBeNull();
    expect(window.sessionStorage.getItem('bolsa-trabajo.refresh-token')).toBeNull();
  });

  it('restores an existing browser session through token renewal', () => {
    window.sessionStorage.setItem('bolsa-trabajo.refresh-token', 'refresh-before-reload');
    session.restore().subscribe();

    const refresh = controller.expectOne('http://localhost:8080/api/auth/refresh');
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-before-reload' });
    refresh.flush(apiOk({ accessToken: 'restored-access', refreshToken: 'rotated-refresh' }));

    expect(session.getAccessToken()).toBe('restored-access');
    expect(window.sessionStorage.getItem('bolsa-trabajo.refresh-token')).toBe('rotated-refresh');
  });

  describe('session expiry', () => {
    const REFRESH_URL = 'http://localhost:8080/api/auth/refresh';

    function reject(status: number): void {
      controller.expectOne(REFRESH_URL).flush(
        { data: null, code: 'INVALID_REFRESH_TOKEN', msg: 'La sesión no es válida o ya venció.', details: [] },
        { status, statusText: 'Rejected' });
    }

    it('flags the session as expired when the server rejects the renewal of an existing session', () => {
      window.sessionStorage.setItem('bolsa-trabajo.refresh-token', 'stale-refresh');
      let failed = false;

      session.refreshAccessToken().subscribe({ error: () => failed = true });
      reject(401);

      expect(failed).toBeTrue();
      expect(session.sessionExpired()).toBeTrue();
      expect(session.getAccessToken()).toBeNull();
      expect(window.sessionStorage.getItem('bolsa-trabajo.refresh-token')).toBeNull();
    });

    it('flags the expiry when restoring a stored session after a reload is rejected', () => {
      window.sessionStorage.setItem('bolsa-trabajo.refresh-token', 'stale-refresh');

      session.restore().subscribe();
      reject(401);

      expect(session.sessionExpired()).toBeTrue();
      expect(session.getAccessToken()).toBeNull();
    });

    it('does not flag an expiry when there was no session to renew', () => {
      session.refreshAccessToken().subscribe({ error: () => undefined });

      controller.expectNone(REFRESH_URL);
      expect(session.sessionExpired()).toBeFalse();
    });

    it('does not flag an expiry when the renewal fails without a server rejection', () => {
      window.sessionStorage.setItem('bolsa-trabajo.refresh-token', 'refresh');
      session.refreshAccessToken().subscribe({ error: () => undefined });

      controller.expectOne(REFRESH_URL).error(new ProgressEvent('error'), { status: 0 });

      expect(session.sessionExpired()).toBeFalse();
    });

    it('does not flag an expiry on a voluntary logout', () => {
      window.sessionStorage.setItem('bolsa-trabajo.refresh-token', 'refresh');

      session.logout().subscribe();
      controller.expectOne('http://localhost:8080/api/auth/logout').flush(apiOk(null));

      expect(session.sessionExpired()).toBeFalse();
    });

    it('reports the expiry once and clears it, and clears it on a new login', () => {
      window.sessionStorage.setItem('bolsa-trabajo.refresh-token', 'stale-refresh');
      session.refreshAccessToken().subscribe({ error: () => undefined });
      reject(401);

      expect(session.consumeSessionExpired()).toBeTrue();
      expect(session.consumeSessionExpired()).toBeFalse();

      window.sessionStorage.setItem('bolsa-trabajo.refresh-token', 'stale-refresh');
      session.refreshAccessToken().subscribe({ error: () => undefined });
      reject(401);
      session.login({ phone: '3001234567', password: 'secret' }).subscribe();
      controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({
        accessToken: 'access', refreshToken: 'refresh',
      }));

      expect(session.sessionExpired()).toBeFalse();
    });
  });
});
