import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk } from '../../http/api-envelope.testing';
import { SessionService } from '../../auth/session.service';
import { AppHeaderComponent } from './app-header.component';

const ME = 'http://localhost:8080/api/me';
const UNREAD = 'http://localhost:8080/api/notifications/mine/unread-count';
const account = (roles: string[]) => apiOk({
  id: 1, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
});

describe('AppHeaderComponent', () => {
  let controller: HttpTestingController;

  function setup(token: string | null, unread: number | 'fails' = 0) {
    TestBed.configureTestingModule({
      imports: [AppHeaderComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: signal(token) } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(AppHeaderComponent);
    fixture.detectChanges();
    TestBed.flushEffects();
    if (token) {
      const request = controller.expectOne(UNREAD);
      if (unread === 'fails') {
        request.flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      } else {
        request.flush(apiOk({ count: unread }));
      }
      fixture.detectChanges();
    } else {
      controller.expectNone(UNREAD);
    }
    return fixture;
  }

  const links = (fixture: { nativeElement: unknown }) =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('nav a')).map((a) => a.textContent?.trim());
  const hrefs = (fixture: { nativeElement: unknown }) =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('nav a')).map((a) => a.getAttribute('href'));

  /** «Moderación» y «Mis postulaciones» consultan la cuenta cada uno: todas las peticiones se responden igual. */
  function answerAccount(fixture: { detectChanges(): void }, roles: string[]) {
    const requests = controller.match(ME);
    expect(requests.length).toBeGreaterThan(0);
    requests.forEach((request) => request.flush(account(roles)));
    fixture.detectChanges();
  }

  afterEach(() => controller.verify());

  it('offers the brand, the public list and the sign-in links to a visitor, and nothing that needs a session', () => {
    const fixture = setup(null);
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('a.brand')?.getAttribute('href')).toBe('/');
    expect(links(fixture)).toEqual(['Oportunidades', 'Iniciar sesión', 'Crear cuenta']);
    expect(hrefs(fixture)).toEqual(['/offers', '/login', '/register']);
    expect(element.textContent).not.toContain('Cerrar sesión');
    expect(element.textContent).not.toContain('Moderación');
  });

  it('does not ask for the account of a visitor', () => {
    setup(null);

    controller.expectNone(ME);
  });

  it('offers the member links and the logout action to a signed-in person', () => {
    const fixture = setup('token');
    answerAccount(fixture, ['USER']);

    expect(links(fixture)).toEqual([
      'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Mis postulaciones', 'Mi perfil laboral', 'Buscar trabajadores', 'Avisos', 'Mi cuenta',
    ]);
    expect(hrefs(fixture)).toEqual([
      '/offers', '/publish-offer', '/my-offers', '/my-applications', '/job-profile', '/workers', '/notices', '/account',
    ]);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Cerrar sesión');
    expect((fixture.nativeElement as HTMLElement).textContent).not.toContain('Iniciar sesión');
  });

  it('shows the unread count next to Avisos with an accessible text', () => {
    const fixture = setup('token', 3);
    answerAccount(fixture, ['USER']);

    const link = (fixture.nativeElement as HTMLElement).querySelector('a[href="/notices"]') as HTMLElement;
    expect(link.querySelector('.unread-count')?.textContent?.trim()).toBe('3');
    expect(link.querySelector('.visually-hidden')?.textContent).toBe('3 avisos sin leer');
  });

  it('names a single unread notice in the singular', () => {
    const fixture = setup('token', 1);
    answerAccount(fixture, ['USER']);

    expect((fixture.nativeElement as HTMLElement).querySelector('a[href="/notices"] .visually-hidden')?.textContent)
      .toBe('1 aviso sin leer');
  });

  it('shows Avisos without an indicator when nothing is unread', () => {
    const fixture = setup('token', 0);
    answerAccount(fixture, ['USER']);

    const link = (fixture.nativeElement as HTMLElement).querySelector('a[href="/notices"]') as HTMLElement;
    expect(link.textContent?.trim()).toBe('Avisos');
    expect(link.querySelector('.unread-count')).toBeNull();
  });

  it('shows Avisos without an indicator or an error when the count fails, and keeps the rest of the navigation', () => {
    const fixture = setup('token', 'fails');
    answerAccount(fixture, ['USER']);

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('a[href="/notices"] .unread-count')).toBeNull();
    expect(element.querySelector('[role="alert"]')).toBeNull();
    expect(links(fixture)).toContain('Mi cuenta');
  });

  it('has no Avisos link for a visitor', () => {
    const fixture = setup(null);

    expect(links(fixture)).not.toContain('Avisos');
  });

  for (const role of ['ADMIN', 'MODERATOR']) {
    it(`shows Moderación to ${role}`, () => {
      const fixture = setup('token');
      answerAccount(fixture, ['USER', role]);

      expect(links(fixture)).toContain('Moderación');
      expect(hrefs(fixture)).toContain('/admin/offers');
    });
  }

  describe('Mis postulaciones', () => {
    it('is not offered to a company account, and the rest of the navigation stays', () => {
      const fixture = setup('token');
      answerAccount(fixture, ['USER', 'EMPLOYER']);

      expect(links(fixture)).not.toContain('Mis postulaciones');
      expect(hrefs(fixture)).not.toContain('/my-applications');
      expect(links(fixture)).toEqual([
        'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Mi perfil laboral', 'Buscar trabajadores', 'Avisos', 'Mi cuenta',
      ]);
    });

    it('is offered to an ordinary account and to one with administrative roles but not EMPLOYER', () => {
      const ordinary = setup('token');
      answerAccount(ordinary, ['USER']);
      expect(links(ordinary)).toContain('Mis postulaciones');
      TestBed.resetTestingModule();

      const staff = setup('token');
      answerAccount(staff, ['USER', 'MODERATOR']);
      expect(links(staff)).toContain('Mis postulaciones');
    });

    it('is not shown while the account is still loading', () => {
      const fixture = setup('token');

      expect(links(fixture)).not.toContain('Mis postulaciones');
      expect(links(fixture)).toContain('Mi cuenta');
      controller.match(ME).forEach((request) => request.flush(account(['USER'])));
    });

    it('is shown when the account cannot be read, as to any person', () => {
      const fixture = setup('token');
      controller.match(ME).forEach((request) =>
        request.flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' }));
      fixture.detectChanges();

      expect(links(fixture)).toContain('Mis postulaciones');
    });

    it('has no session links for a visitor', () => {
      const fixture = setup(null);

      expect(links(fixture)).not.toContain('Mis postulaciones');
    });
  });

  it('does not show Moderación to an employer', () => {
    const fixture = setup('token');
    answerAccount(fixture, ['USER', 'EMPLOYER']);

    expect(links(fixture)).not.toContain('Moderación');
  });
});
