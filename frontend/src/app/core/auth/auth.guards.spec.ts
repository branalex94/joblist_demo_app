import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { routes } from '../../app.routes';
import { LoginPageComponent } from '../../features/auth/pages/login/login-page.component';
import { apiOk } from '../http/api-envelope.testing';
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
    // La página de cuenta lee el perfil y el enlace «Moderación» lo consulta para decidir si se muestra.
    const profileRequests = controller.match('http://localhost:8080/api/me');
    expect(profileRequests.length).toBe(2);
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
});
