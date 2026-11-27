import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';
import { authGuard, notEmployerGuard } from './core/auth/auth.guards';
import { AppShellComponent } from './core/layout/app-shell/app-shell.component';
import { DEFAULT_DESTINATION } from './core/navigation/default-destination';
import { apiOk } from './core/http/api-envelope.testing';
import { SessionService } from './core/auth/session.service';

const shell = routes.find((route) => route.component === AppShellComponent)!;
const children = shell.children ?? [];
const child = (path: string) => children.find((route) => route.path === path);

describe('application routes', () => {
  it('uses the home page as the default destination', () => {
    expect(DEFAULT_DESTINATION).toBe('/');
  });

  it('serves the home page at the root, inside the layout and without a guard', () => {
    const home = child('')!;

    expect(home.title).toBe('Bolsa de trabajo | Puerto Asís');
    expect(home.canActivate).toBeUndefined();
    expect(home.loadComponent).toBeDefined();
  });

  it('keeps the person screens inside the layout with their paths, titles and guards', () => {
    const expected: [string, string, boolean][] = [
      ['offers', 'Oportunidades', false],
      ['offers/:id', 'Detalle de oferta', false],
      ['offers/:offerId/applications', 'Postulaciones recibidas', true],
      ['publish-offer', 'Publicar oferta', true],
      ['offers/edit/:id', 'Editar oferta', true],
      ['my-offers', 'Mis ofertas', true],
      ['notices', 'Mis avisos', true],
      ['workers', 'Buscar trabajadores', true],
      ['job-profile', 'Perfil laboral', true],
      ['my-applications', 'Mis postulaciones', true],
      ['account', 'Mi perfil', true],
      ['company-verification', 'Verificación de empresa', true],
    ];
    for (const [path, title, guarded] of expected) {
      const route = child(path);
      expect(route).withContext(path).toBeDefined();
      expect(route!.title).withContext(path).toBe(title);
      expect(route!.canActivate?.includes(authGuard) ?? false).withContext(path).toBe(guarded);
    }
  });

  it('guards «Mis postulaciones» with the session first and then with the not-employer check, and no other route with the latter', () => {
    expect(child('my-applications')!.canActivate).toEqual([authGuard, notEmployerGuard]);
    for (const route of children.filter((item) => item.path !== 'my-applications')) {
      expect(route.canActivate?.includes(notEmployerGuard) ?? false).withContext(String(route.path)).toBeFalse();
    }
  });

  it('keeps the authentication and administration screens outside the layout', () => {
    const topLevel = routes.map((route) => route.path);
    for (const path of ['login', 'register', 'recovery', 'recovery/confirm', 'admin/offers', 'admin/reports', 'admin/users']) {
      expect(topLevel).withContext(path).toContain(path);
      expect(children.some((route) => route.path === path)).withContext(path).toBeFalse();
    }
  });

  it('registers the design guide in development builds, outside the layout', () => {
    const guide = routes.find((route) => route.path === 'design-guide');

    expect(guide?.loadComponent).toBeDefined();
    expect(guide?.redirectTo).toBeUndefined();
  });

  it('redirects unknown routes to the root', () => {
    const fallback = routes.find((route) => route.path === '**');

    expect(fallback?.redirectTo).toBe('');
  });
});

describe('application routing behaviour', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    window.sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()] });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    controller.match(() => true);
    window.sessionStorage.clear();
  });

  it('sends an unknown route to the root', async () => {
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/ruta-que-no-existe');

    expect(TestBed.inject(Router).url).toBe('/');
  });

  it('sends a signed-in person who opens the sign-in screen to the root', async () => {
    TestBed.inject(SessionService).login({ phone: '3001234567', password: 'secret' }).subscribe();
    controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({ accessToken: 'access', refreshToken: 'refresh' }));
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/login');

    expect(TestBed.inject(Router).url).toBe('/');
  });

  it('renders a single header on a person screen', async () => {
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/offers');

    expect(harness.routeNativeElement?.querySelectorAll('header').length).toBe(1);
  });

  it('does not wrap the sign-in screen in the layout', async () => {
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/login');

    expect(harness.routeNativeElement?.querySelector('app-header')).toBeNull();
  });
});
