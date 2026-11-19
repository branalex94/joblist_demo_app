import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { apiOk } from '../http/api-envelope.testing';
import { authInterceptor } from './auth.interceptor';
import { SessionService } from './session.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let session: SessionService;
  let controller: HttpTestingController;

  beforeEach(() => {
    window.sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    session = TestBed.inject(SessionService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('renews a rejected access token and retries the original request once', () => {
    session.login({ phone: '3001234567', password: 'secret' }).subscribe();
    controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({
      accessToken: 'expired-access', refreshToken: 'refresh-1',
    }));

    let response: { ok: boolean } | undefined;
    http.get<{ ok: boolean }>('/api/private').subscribe((value) => response = value);
    const rejected = controller.expectOne('/api/private');
    expect(rejected.request.headers.get('Authorization')).toBe('Bearer expired-access');
    rejected.flush({}, { status: 401, statusText: 'Unauthorized' });

    const refresh = controller.expectOne('http://localhost:8080/api/auth/refresh');
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-1' });
    refresh.flush(apiOk({ accessToken: 'fresh-access', refreshToken: 'refresh-2' }));

    const retried = controller.expectOne('/api/private');
    expect(retried.request.headers.get('Authorization')).toBe('Bearer fresh-access');
    retried.flush({ ok: true });
    expect(response).toEqual({ ok: true });
  });

  describe('when the server rejects the renewal of the session', () => {
    let router: Router;

    function startSession(): void {
      session.login({ phone: '3001234567', password: 'secret' }).subscribe();
      controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({
        accessToken: 'expired-access', refreshToken: 'stale-refresh',
      }));
    }

    function requestRejectedAndRenewalRefused(): { failure?: unknown } {
      const outcome: { failure?: unknown } = {};
      http.get('/api/private').subscribe({ error: (failure: unknown) => outcome.failure = failure });
      controller.expectOne('/api/private').flush({}, { status: 401, statusText: 'Unauthorized' });
      controller.expectOne('http://localhost:8080/api/auth/refresh')
        .flush({}, { status: 401, statusText: 'Unauthorized' });
      return outcome;
    }

    beforeEach(() => {
      router = TestBed.inject(Router);
      spyOn(router, 'navigate').and.resolveTo(true);
    });

    it('goes to the login keeping the current route and still fails the original request', () => {
      spyOnProperty(router, 'url', 'get').and.returnValue('/my-applications');
      startSession();

      const outcome = requestRejectedAndRenewalRefused();

      expect(router.navigate).toHaveBeenCalledOnceWith(['/login'], { queryParams: { returnUrl: '/my-applications' } });
      expect(outcome.failure).toBeDefined();
      expect(session.getAccessToken()).toBeNull();
    });

    for (const screen of ['/login', '/login?returnUrl=%2Foffers', '/register', '/recovery', '/recovery/confirm']) {
      it(`does not navigate when the person is already on ${screen}`, () => {
        spyOnProperty(router, 'url', 'get').and.returnValue(screen);
        startSession();

        requestRejectedAndRenewalRefused();

        expect(router.navigate).not.toHaveBeenCalled();
      });
    }

    it('does not navigate for a visitor without a session who receives a 401', () => {
      spyOnProperty(router, 'url', 'get').and.returnValue('/offers');
      let failed = false;

      http.get('/api/private').subscribe({ error: () => failed = true });
      controller.expectOne('/api/private').flush({}, { status: 401, statusText: 'Unauthorized' });

      controller.expectNone('http://localhost:8080/api/auth/refresh');
      expect(failed).toBeTrue();
      expect(router.navigate).not.toHaveBeenCalled();
    });

    it('does not navigate when the renewal succeeds but the retried request fails', () => {
      spyOnProperty(router, 'url', 'get').and.returnValue('/my-applications');
      startSession();
      let status: number | undefined;

      http.get('/api/private').subscribe({ error: (failure: { status: number }) => status = failure.status });
      controller.expectOne('/api/private').flush({}, { status: 401, statusText: 'Unauthorized' });
      controller.expectOne('http://localhost:8080/api/auth/refresh')
        .flush(apiOk({ accessToken: 'fresh-access', refreshToken: 'refresh-2' }));
      controller.expectOne('/api/private').flush({}, { status: 403, statusText: 'Forbidden' });

      expect(status).toBe(403);
      expect(router.navigate).not.toHaveBeenCalled();
      expect(session.sessionExpired()).toBeFalse();
    });
  });
});
