import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk } from '../../http/api-envelope.testing';
import { SessionService } from '../../auth/session.service';
import { AppHeaderComponent } from './app-header.component';

const ME = 'http://localhost:8080/api/me';
const account = (roles: string[]) => apiOk({
  id: 1, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
});

describe('AppHeaderComponent', () => {
  let controller: HttpTestingController;

  function setup(token: string | null) {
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
    return fixture;
  }

  const links = (fixture: { nativeElement: unknown }) =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('nav a')).map((a) => a.textContent?.trim());
  const hrefs = (fixture: { nativeElement: unknown }) =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('nav a')).map((a) => a.getAttribute('href'));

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
    controller.expectOne(ME).flush(account(['USER']));
    fixture.detectChanges();

    expect(links(fixture)).toEqual([
      'Oportunidades', 'Publicar oferta', 'Mis ofertas', 'Mis postulaciones', 'Mi perfil laboral', 'Buscar trabajadores', 'Mi cuenta',
    ]);
    expect(hrefs(fixture)).toEqual([
      '/offers', '/publish-offer', '/my-offers', '/my-applications', '/job-profile', '/workers', '/account',
    ]);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Cerrar sesión');
    expect((fixture.nativeElement as HTMLElement).textContent).not.toContain('Iniciar sesión');
  });

  for (const role of ['ADMIN', 'MODERATOR']) {
    it(`shows Moderación to ${role}`, () => {
      const fixture = setup('token');
      controller.expectOne(ME).flush(account(['USER', role]));
      fixture.detectChanges();

      expect(links(fixture)).toContain('Moderación');
      expect(hrefs(fixture)).toContain('/admin/offers');
    });
  }

  it('does not show Moderación to an employer', () => {
    const fixture = setup('token');
    controller.expectOne(ME).flush(account(['USER', 'EMPLOYER']));
    fixture.detectChanges();

    expect(links(fixture)).not.toContain('Moderación');
  });
});
