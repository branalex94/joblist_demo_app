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

  /** La cabecera consulta la cuenta una sola vez para conocer sus roles. */
  function answerAccount(fixture: { detectChanges(): void }, roles: string[]) {
    controller.expectOne(ME).flush(account(roles));
    fixture.detectChanges();
  }

  const links = (fixture: { nativeElement: unknown }) =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('nav a')).map((a) => a.textContent?.trim());
  const hrefs = (fixture: { nativeElement: unknown }) =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('nav a')).map((a) => a.getAttribute('href'));
  const text = (fixture: { nativeElement: unknown }) => (fixture.nativeElement as HTMLElement).textContent ?? '';

  afterEach(() => controller.verify());

  describe('visitor', () => {
    it('offers the brand, the public list and the sign-in links, and nothing that needs a session', () => {
      const fixture = setup(null);
      const element = fixture.nativeElement as HTMLElement;

      expect(element.querySelector('a.brand')?.getAttribute('href')).toBe('/');
      expect(links(fixture)).toEqual(['Oportunidades', 'Iniciar sesión', 'Crear cuenta']);
      expect(hrefs(fixture)).toEqual(['/offers', '/login', '/register']);
      expect(text(fixture)).not.toContain('Cerrar sesión');
      expect(text(fixture)).not.toContain('Moderación');
      expect(links(fixture)).not.toContain('Avisos');
    });

    it('does not ask for the account', () => {
      setup(null);

      controller.expectNone(ME);
    });
  });

  describe('profiles', () => {
    it('offers a person with only the user role the complete navigation and the logout action', () => {
      const fixture = setup('token');
      answerAccount(fixture, ['USER']);

      expect(links(fixture)).toEqual([
        'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Mis postulaciones', 'Mi perfil laboral', 'Buscar trabajadores', 'Avisos', 'Mi cuenta',
      ]);
      expect(hrefs(fixture)).toEqual([
        '/offers', '/publish-offer', '/my-offers', '/my-applications', '/job-profile', '/workers', '/notices', '/account',
      ]);
      expect(text(fixture)).toContain('Cerrar sesión');
      expect(text(fixture)).not.toContain('Iniciar sesión');
    });

    it('offers a company account its own navigation, without «Mis postulaciones» nor «Mi perfil laboral»', () => {
      const fixture = setup('token');
      answerAccount(fixture, ['USER', 'EMPLOYER']);

      expect(links(fixture)).toEqual([
        'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Buscar trabajadores', 'Avisos', 'Mi cuenta',
      ]);
      expect(hrefs(fixture)).toEqual(['/offers', '/publish-offer', '/my-offers', '/workers', '/notices', '/account']);
      expect(text(fixture)).toContain('Cerrar sesión');
    });

    for (const role of ['ADMIN', 'MODERATOR']) {
      it(`offers ${role} only moderation, notices and the account`, () => {
        const fixture = setup('token');
        answerAccount(fixture, ['USER', role]);

        expect(links(fixture)).toEqual(['Oportunidades', 'Moderación', 'Avisos', 'Mi cuenta']);
        expect(hrefs(fixture)).toEqual(['/offers', '/admin/offers', '/notices', '/account']);
        expect(text(fixture)).toContain('Cerrar sesión');
      });
    }

    it('uses the moderation profile for an account that is both a company and a moderator', () => {
      const fixture = setup('token');
      answerAccount(fixture, ['USER', 'EMPLOYER', 'MODERATOR']);

      expect(links(fixture)).toEqual(['Oportunidades', 'Moderación', 'Avisos', 'Mi cuenta']);
    });

    it('does not offer «Publicar oferta» to moderation staff, but does not block the address either', () => {
      const fixture = setup('token');
      answerAccount(fixture, ['USER', 'MODERATOR']);

      expect(links(fixture)).not.toContain('Publicar oferta');
      expect(hrefs(fixture)).not.toContain('/publish-offer');
    });
  });

  describe('while the roles load and when they cannot be read', () => {
    it('offers only the common links while the roles load, and then those of the profile', () => {
      const fixture = setup('token');

      expect(links(fixture)).toEqual(['Oportunidades', 'Avisos', 'Mi cuenta']);
      expect(text(fixture)).toContain('Cerrar sesión');

      answerAccount(fixture, ['USER', 'EMPLOYER']);
      expect(links(fixture)).toEqual([
        'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Buscar trabajadores', 'Avisos', 'Mi cuenta',
      ]);
    });

    it('offers the links of a common person, without an error, when the account cannot be read', () => {
      const fixture = setup('token');
      controller.expectOne(ME).flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      fixture.detectChanges();

      expect(links(fixture)).toEqual([
        'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Mis postulaciones', 'Mi perfil laboral', 'Buscar trabajadores', 'Avisos', 'Mi cuenta',
      ]);
      expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')).toBeNull();
    });
  });

  describe('unread notices', () => {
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

    it('keeps the indicator on Avisos in every profile that has it', () => {
      for (const roles of [['USER'], ['USER', 'EMPLOYER'], ['USER', 'MODERATOR']]) {
        TestBed.resetTestingModule();
        const fixture = setup('token', 2);
        answerAccount(fixture, roles);

        expect((fixture.nativeElement as HTMLElement).querySelector('a[href="/notices"] .unread-count')?.textContent?.trim())
          .withContext(roles.join(',')).toBe('2');
      }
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
  });
});
