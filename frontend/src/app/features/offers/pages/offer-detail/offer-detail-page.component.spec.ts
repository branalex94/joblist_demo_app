import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { SessionService } from '../../../../core/auth/session.service';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { PublicOffer } from '../../../../core/offers/offers-api.service';
import { OfferDetailPageComponent } from './offer-detail-page.component';

const OFFER: PublicOffer = {
  id: 7, authorId: 21, authorName: 'Comercial ABC', categoryId: 1, categoryName: 'Comercio', type: 'JOB', title: 'Auxiliar',
  description: 'Descripción', responsibilities: 'Atender', municipality: 'Puerto Asís', salaryMin: null, salaryMax: null,
  contactEmail: null, createdAt: '2026-11-19T12:00:00Z',
};
const SERVICE: PublicOffer = { ...OFFER, type: 'SERVICE', title: 'Plomería a domicilio' };
const CONTACT_URL = 'http://localhost:8080/api/offers/7/contact';

describe('OfferDetailPageComponent', () => {
  let controller: HttpTestingController;
  let sessionToken: string | null = null;

  function configure(token: string | null) {
    sessionToken = token;
    TestBed.configureTestingModule({
      imports: [OfferDetailPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: signal(token) } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
  }

  afterEach(() => controller.verify());

  /** Abre el detalle; con sesión, el enlace «Moderar» pide `GET /me`, que se responde con los roles dados. */
  function open(offer: PublicOffer, roles: string[] = ['USER']) {
    const fixture = TestBed.createComponent(OfferDetailPageComponent);
    fixture.detectChanges();
    controller.expectOne(`http://localhost:8080/api/offers/7`).flush(apiOk(offer));
    fixture.detectChanges();
    if (sessionToken) {
      controller.expectOne('http://localhost:8080/api/me').flush(apiOk({
        id: 1, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
      }));
      fixture.detectChanges();
    }
    return fixture;
  }

  function moderateLink(fixture: ReturnType<typeof open>): HTMLAnchorElement | null {
    return fixture.nativeElement.querySelector('a.moderate-link');
  }

  describe('moderation link', () => {
    it('shows "Moderar" to a moderator and opens that offer in the moderation panel', () => {
      configure('token');
      const link = moderateLink(open(SERVICE, ['USER', 'MODERATOR']));

      expect(link?.textContent?.trim()).toBe('Moderar');
      expect(link?.getAttribute('href')).toBe('/admin/offers?status=ACTIVE&offerId=7');
    });

    it('shows "Moderar" to an administrator on a job offer too', () => {
      configure('token');

      expect(moderateLink(open(OFFER, ['USER', 'ADMIN']))).not.toBeNull();
    });

    it('does not show it to an ordinary account', () => {
      configure('token');

      expect(moderateLink(open(SERVICE, ['USER']))).toBeNull();
    });

    it('does not show it to a visitor nor ask for a profile', () => {
      configure(null);

      expect(moderateLink(open(SERVICE))).toBeNull();
      controller.expectNone('http://localhost:8080/api/me');
    });
  });

  function contactButton(fixture: ReturnType<typeof open>): HTMLElement | undefined {
    const buttons: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('app-button'));
    return buttons.find((button) => button.textContent?.includes('Ver contacto'));
  }

  describe('company contact email', () => {
    beforeEach(() => configure(null));

    it('shows the company contact email as a mailto link when the offer has one', () => {
      const link: HTMLAnchorElement = open({ ...OFFER, contactEmail: 'rrhh@empresa.co' }).nativeElement
        .querySelector('a[href^="mailto:"]');

      expect(link.getAttribute('href')).toBe('mailto:rrhh@empresa.co');
      expect(link.textContent).toContain('rrhh@empresa.co');
    });

    it('shows no contact section when the offer has no email', () => {
      const fixture = open(OFFER);

      expect(fixture.nativeElement.querySelector('a[href^="mailto:"]')).toBeNull();
      expect(fixture.nativeElement.textContent).not.toContain('Correo de contacto');
    });
  });

  describe('contact of a service offer', () => {
    it('invites a visitor to sign in and never asks for the contact', () => {
      configure(null);
      const fixture = open(SERVICE);

      expect(fixture.nativeElement.textContent).toContain('Inicia sesión y verifica tu cuenta para ver el contacto');
      expect(fixture.nativeElement.querySelector('a[href="/login"]')).not.toBeNull();
      expect(contactButton(fixture)).toBeUndefined();
      expect(fixture.nativeElement.textContent).not.toContain('Inicia sesión para postularte');
      controller.expectNone(CONTACT_URL);
    });

    it('keeps the application prompt for a visitor on a job offer', () => {
      configure(null);
      const fixture = open(OFFER);

      expect(fixture.nativeElement.textContent).toContain('Inicia sesión para postularte');
      expect(fixture.nativeElement.textContent).not.toContain('para ver el contacto');
    });

    it('does not offer the contact on a job offer', () => {
      configure('token');
      const fixture = open(OFFER);

      expect(contactButton(fixture)).toBeUndefined();
      expect(fixture.nativeElement.textContent).not.toContain('Inicia sesión y verifica tu cuenta');
      controller.expectNone(CONTACT_URL);
    });

    it('does not ask for the contact until the person activates the action', () => {
      configure('token');
      const fixture = open(SERVICE);

      expect(contactButton(fixture)).toBeDefined();
      controller.expectNone(CONTACT_URL);
    });

    it('shows the phone and a safe WhatsApp link once the contact is obtained', () => {
      configure('token');
      const fixture = open(SERVICE);

      contactButton(fixture)?.click();
      const request = controller.expectOne(CONTACT_URL);
      expect(request.request.method).toBe('GET');
      request.flush(apiOk({ phone: '+573001234567', whatsappUrl: 'https://wa.me/573001234567?text=Hola' }));
      fixture.detectChanges();

      const link: HTMLAnchorElement = fixture.nativeElement.querySelector('a.whatsapp-link');
      expect(link.getAttribute('href')).toBe('https://wa.me/573001234567?text=Hola');
      expect(link.getAttribute('target')).toBe('_blank');
      expect(link.getAttribute('rel')).toBe('noopener noreferrer');
      expect(link.textContent).toContain('Contactar por WhatsApp');
      expect(fixture.nativeElement.textContent).toContain('+573001234567');
      expect(contactButton(fixture)).toBeUndefined();
    });

    it('shows the backend message and no phone or link when the contact is rejected', () => {
      configure('token');
      const fixture = open(SERVICE);

      contactButton(fixture)?.click();
      controller.expectOne(CONTACT_URL).flush(
        apiError('CONTACT_REVEAL_LIMIT', 'Alcanzaste el límite diario de contactos consultados. Intenta de nuevo más tarde.'),
        { status: 429, statusText: 'Too Many Requests' });
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('Alcanzaste el límite diario de contactos consultados');
      expect(fixture.nativeElement.querySelector('a.whatsapp-link')).toBeNull();
      expect(contactButton(fixture)).toBeDefined();
    });

    it('shows the verification message when the account is not verified', () => {
      configure('token');
      const fixture = open(SERVICE);

      contactButton(fixture)?.click();
      controller.expectOne(CONTACT_URL).flush(
        apiError('VERIFIED_ACCOUNT_REQUIRED', 'Se requiere una cuenta activa y verificada.'),
        { status: 403, statusText: 'Forbidden' });
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('Se requiere una cuenta activa y verificada.');
      expect(fixture.nativeElement.querySelector('a.whatsapp-link')).toBeNull();
    });

    it('disables the action while the contact is being requested', () => {
      configure('token');
      const fixture = open(SERVICE);

      contactButton(fixture)?.click();
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('Consultando el contacto');
      controller.expectOne(CONTACT_URL).flush(apiOk({ phone: '+573001234567', whatsappUrl: 'https://wa.me/573001234567' }));
    });
  });
});
