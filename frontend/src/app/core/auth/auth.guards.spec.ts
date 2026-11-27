import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { routes } from '../../app.routes';
import { LoginPageComponent } from '../../features/auth/pages/login/login-page.component';
import { apiError, apiOk } from '../http/api-envelope.testing';
import { SessionService } from './session.service';

describe('authentication route guards', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    window.sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()] });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    controller.verify();
    window.sessionStorage.clear();
  });

  it('sends unauthenticated visitors to login and preserves the requested route', async () => {
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/account', LoginPageComponent);

    expect(TestBed.inject(Router).url).toContain('/login?returnUrl=');
  });

  it('allows an authenticated session to visit a protected route', async () => {
    TestBed.inject(SessionService).login({ phone: '3001234567', password: 'secret' }).subscribe();
    controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({
      accessToken: 'access', refreshToken: 'refresh',
    }));
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/account');
    // La página de cuenta lee el perfil; el enlace «Moderación» y la cabecera (para «Mis postulaciones») lo consultan también.
    const profileRequests = controller.match('http://localhost:8080/api/me');
    expect(profileRequests.length).toBe(3);
    for (const call of profileRequests) {
      call.flush(apiOk({
        id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
      }));
    }

    // La cabecera global pide cuántos avisos hay sin leer para su indicador.
    controller.expectOne('http://localhost:8080/api/notifications/mine/unread-count').flush(apiOk({ count: 0 }));

    expect(TestBed.inject(Router).url).toBe('/account');
    expect(harness.routeNativeElement?.textContent).toContain('Mi perfil');
  });

  describe('notEmployerGuard on «Mis postulaciones»', () => {
    const ME = 'http://localhost:8080/api/me';
    const account = (roles: string[]) => apiOk({
      id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
    });

    function signIn() {
      TestBed.inject(SessionService).login({ phone: '3001234567', password: 'secret' }).subscribe();
      controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({ accessToken: 'access', refreshToken: 'refresh' }));
    }

    /** Responde lo que piden la cabecera y las pantallas al abrirse con una sesión (se ignoran las peticiones canceladas). */
    function answerShell(roles: string[] | 'fails') {
      const open = (matcher: string | ((request: { url: string }) => boolean)) =>
        controller.match(matcher as never).filter((request) => !request.cancelled);
      for (const request of open(ME)) {
        if (roles === 'fails') {
          request.flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
        } else {
          request.flush(account(roles));
        }
      }
      open('http://localhost:8080/api/notifications/mine/unread-count').forEach((request) => request.flush(apiOk({ count: 0 })));
      const emptyPage = apiOk({ content: [], page: { size: 100, number: 0, totalElements: 0, totalPages: 0 } });
      open((request) => /\/api\/(applications\/mine|offers\/mine|notifications\/mine)(\?|$)/.test(request.url))
        .forEach((request) => request.flush(emptyPage));
      open('http://localhost:8080/api/profiles/me').forEach((request) => request.flush(apiOk(null)));
    }

    it('sends a company account to the start page', async () => {
      signIn();
      const harness = await RouterTestingHarness.create();

      const navigation = harness.navigateByUrl('/my-applications');
      await Promise.resolve();
      answerShell(['USER', 'EMPLOYER']);
      await navigation;
      answerShell(['USER', 'EMPLOYER']);

      expect(TestBed.inject(Router).url).toBe('/');
    });

    it('lets an account without the employer role in', async () => {
      signIn();
      const harness = await RouterTestingHarness.create();

      const navigation = harness.navigateByUrl('/my-applications');
      await Promise.resolve();
      answerShell(['USER', 'MODERATOR']);
      await navigation;
      answerShell(['USER', 'MODERATOR']);

      expect(TestBed.inject(Router).url).toBe('/my-applications');
    });

    it('lets the person in when the account cannot be read', async () => {
      signIn();
      const harness = await RouterTestingHarness.create();

      const navigation = harness.navigateByUrl('/my-applications');
      await Promise.resolve();
      answerShell('fails');
      await navigation;
      answerShell('fails');

      expect(TestBed.inject(Router).url).toBe('/my-applications');
    });

    it('still sends a visitor to login before asking for the account', async () => {
      const harness = await RouterTestingHarness.create();

      await harness.navigateByUrl('/my-applications', LoginPageComponent);

      expect(TestBed.inject(Router).url).toContain('/login?returnUrl=');
      controller.expectNone(ME);
    });
  });

});
