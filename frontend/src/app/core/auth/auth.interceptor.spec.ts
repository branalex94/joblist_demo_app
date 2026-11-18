import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk } from '../http/api-envelope.testing';
import { authInterceptor } from './auth.interceptor';
import { SessionService } from './session.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let session: SessionService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([authInterceptor])), provideHttpClientTesting()],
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
});
