import { TestBed } from '@angular/core/testing';
import { ApplicationRef, signal } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { SessionService } from '../../../../core/auth/session.service';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { PublicOffer } from '../../../../core/offers/offers-api.service';
import { ApplicantApplication } from '../../../../core/applications/applications-api.service';
import { OfferDetailPageComponent } from './offer-detail-page.component';

/** El diálogo de reportar se crea fuera de la pantalla: se revisa la pantalla, la aplicación y otra vez la pantalla. */
function settle(fixture: { detectChanges(): void }) {
  fixture.detectChanges();
  TestBed.inject(ApplicationRef).tick();
  fixture.detectChanges();
}

/** Abre el diálogo de reportar, elige la categoría y confirma, como lo haría una persona. */
function reportThroughDialog(fixture: { detectChanges(): void }, trigger: HTMLButtonElement, category: string) {
  trigger.focus();
  trigger.click();
  settle(fixture);
  const select = document.querySelector('dialog select') as HTMLSelectElement;
  select.value = category;
  select.dispatchEvent(new Event('change'));
  settle(fixture);
  (document.querySelectorAll('dialog .buttons button')[1] as HTMLButtonElement).click();
  settle(fixture);
}

const OFFER: PublicOffer = {
  id: 7, authorId: 21, authorName: 'Comercial ABC', categoryId: 1, categoryName: 'Comercio', type: 'JOB', title: 'Auxiliar',
  description: 'Descripción', responsibilities: 'Atender', municipality: 'Puerto Asís', salaryMin: null, salaryMax: null,
  contactEmail: null, createdAt: '2026-11-19T12:00:00Z',
};
const SERVICE: PublicOffer = { ...OFFER, type: 'SERVICE', title: 'Plomería a domicilio' };
const CONTACT_URL = 'http://localhost:8080/api/offers/7/contact';
const APPLICATIONS = 'http://localhost:8080/api/applications';
const APPLICATION: ApplicantApplication = {
  id: 3, offerId: 7, offerTitle: 'Auxiliar', status: 'SUBMITTED', appliedAt: '2026-11-18T10:00:00Z',
};
const page = (content: ApplicantApplication[]) => apiOk({
  content, page: { size: 1, number: 0, totalElements: content.length, totalPages: content.length },
});

/** Cómo se responde la consulta de la postulación propia: sin postulación, con una, con un error o sin responder. */
type Lookup = 'none' | 'error' | 'unanswered' | ApplicantApplication;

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

  afterEach(() => { pendingLookup.forEach((request) => request.flush(page([]))); pendingLookup = []; controller.verify(); });

  /** Abre el detalle; con sesión, el enlace «Moderar» pide `GET /me`, que se responde con los roles dados. */
  function open(offer: PublicOffer, roles: string[] = ['USER'], account: object = {}, lookup: Lookup = 'none') {
    const fixture = TestBed.createComponent(OfferDetailPageComponent);
    fixture.detectChanges();
    controller.expectOne(`http://localhost:8080/api/offers/7`).flush(apiOk(offer));
    fixture.detectChanges();
    if (sessionToken) {
      // El enlace «Moderar» y las acciones de reportar consultan la cuenta cada uno: todas las peticiones se responden igual.
      const requests = controller.match('http://localhost:8080/api/me');
      expect(requests.length).toBeGreaterThan(0);
      requests.forEach((request) => request.flush(apiOk({
        id: 1, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles, ...account,
      })));
    }
    // El estado de la cuenta se calcula en un efecto: hace falta otra revisión para que la vista lo muestre.
    fixture.detectChanges();
    answerLookup(fixture, lookup);
    return fixture;
  }

  /** La consulta de la postulación propia (`GET /applications/mine?offerId=`); solo existe si la persona podría postularse. */
  function lookupRequests() {
    return controller.match((request) => request.url === `${APPLICATIONS}/mine`);
  }

  function answerLookup(fixture: ReturnType<typeof TestBed.createComponent<OfferDetailPageComponent>>, lookup: Lookup) {
    const requests = lookupRequests();
    if (lookup === 'unanswered') { pendingLookup = requests; return; }
    requests.forEach((request) => {
      expect(request.request.params.get('offerId')).toBe('7');
      expect(request.request.params.get('size')).toBe('1');
      if (lookup === 'error') {
        request.flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      } else {
        request.flush(page(lookup === 'none' ? [] : [lookup]));
      }
    });
    fixture.detectChanges();
  }

  let pendingLookup: ReturnType<typeof lookupRequests> = [];
  const zone = (fixture: ReturnType<typeof open>): string => fixture.nativeElement.querySelector('.apply-action').textContent.replace(/\s+/g, ' ').trim();
  const applyButton = (fixture: ReturnType<typeof open>): HTMLElement | undefined =>
    (Array.from(fixture.nativeElement.querySelectorAll('.apply-action app-button')) as HTMLElement[])
      .find((button) => button.textContent?.includes('Postularme') || button.textContent?.includes('Enviando'));

  function moderateLink(fixture: ReturnType<typeof open>): HTMLAnchorElement | null {
    return fixture.nativeElement.querySelector('a.moderate-link');
  }

  describe('report actions', () => {
    const REPORTS = 'http://localhost:8080/api/reports';
    const CREATED = { id: 9, targetType: 'OFFER', targetId: 7, category: 'SCAM', status: 'OPEN', createdAt: '2026-11-23T10:00:00Z' };
    const triggers = (fixture: ReturnType<typeof open>): HTMLButtonElement[] =>
      Array.from(fixture.nativeElement.querySelectorAll('app-report-action .trigger'));

    /** Lo que hace una persona: abrir el diálogo, elegir la categoría y confirmar. */
    function report(fixture: ReturnType<typeof open>, trigger: HTMLButtonElement, category: string) {
      reportThroughDialog(fixture, trigger, category);
    }

    function settleAfterAnswer(fixture: ReturnType<typeof open>) {
      settle(fixture);
    }

    it('offers to report the offer and its author to a verified account', () => {
      configure('token');
      const fixture = open(OFFER);

      expect(triggers(fixture).map((button) => button.textContent?.trim())).toEqual(['Reportar oferta', 'Reportar al autor']);
    });

    it('reports the offer with its id', () => {
      configure('token');
      const fixture = open(OFFER);

      report(fixture, triggers(fixture)[0], 'SCAM');
      const request = controller.expectOne(REPORTS);
      expect(request.request.body).toEqual({ targetType: 'OFFER', targetId: 7, category: 'SCAM' });
      request.flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      settleAfterAnswer(fixture);
    });

    it('reports the author with the authorId of the offer', () => {
      configure('token');
      const fixture = open(OFFER);

      report(fixture, triggers(fixture)[1], 'HARASSMENT');
      const request = controller.expectOne(REPORTS);
      expect(request.request.body).toEqual({ targetType: 'USER', targetId: 21, category: 'HARASSMENT' });
      request.flush(apiOk({ ...CREATED, targetType: 'USER', targetId: 21, category: 'HARASSMENT' }), { status: 201, statusText: 'Created' });
      settleAfterAnswer(fixture);
    });

    it('offers neither action to the author of the offer', () => {
      configure('token');
      const fixture = open(OFFER, ['USER'], { id: 21 });

      expect(triggers(fixture)).toEqual([]);
      expect(fixture.nativeElement.querySelector('app-report-action')?.textContent?.trim() ?? '').toBe('');
    });

    it('shows a visitor a single way to log in and an unverified account a single notice', () => {
      configure(null);
      const visitor = open(OFFER);
      expect(visitor.nativeElement.querySelectorAll('app-report-action a.login').length).toBe(1);
      TestBed.resetTestingModule();

      configure('token');
      const unverified = open(OFFER, ['USER'], { phoneVerified: false, status: 'PENDING_VERIFICATION' });
      const notices = Array.from(unverified.nativeElement.querySelectorAll('app-report-action .notice'));
      expect(notices.length).toBe(1);
    });
  });

  describe('apply action', () => {
    it('offers the button to a person who has not applied', () => {
      configure('token');
      const fixture = open(OFFER);

      expect(applyButton(fixture)).toBeDefined();
      expect(zone(fixture)).not.toContain('Ya te postulaste');
    });

    it('shows the checking message and no button while the own application is being checked', () => {
      configure('token');
      const fixture = open(OFFER, ['USER'], {}, 'unanswered');

      expect(zone(fixture)).toContain('Revisando tu postulación…');
      expect(applyButton(fixture)).toBeUndefined();
    });

    it('shows the author "Esta es tu oferta" with the link to the received applications, and never asks for the application', () => {
      configure('token');
      const fixture = open(OFFER, ['USER', 'EMPLOYER'], { id: 21 });

      expect(zone(fixture)).toContain('Esta es tu oferta.');
      const link: HTMLAnchorElement = fixture.nativeElement.querySelector('.apply-action a');
      expect(link.getAttribute('href')).toBe('/offers/7/applications');
      expect(applyButton(fixture)).toBeUndefined();
      expect(lookupRequests()).toEqual([]);
    });

    it('shows a company account the employer message with a link to look for workers, without button or lookup', () => {
      configure('token');
      const fixture = open(OFFER, ['USER', 'EMPLOYER']);

      expect(zone(fixture)).toContain('Con una cuenta de empresa no puedes postularte. Las empresas publican ofertas y buscan trabajadores.');
      expect(fixture.nativeElement.querySelector('.apply-action a').getAttribute('href')).toBe('/workers');
      expect(zone(fixture)).toContain('Buscar trabajadores');
      expect(applyButton(fixture)).toBeUndefined();
      expect(lookupRequests()).toEqual([]);
    });

    it('does not show a service offer any application action', () => {
      configure('token');
      const fixture = open(SERVICE);

      expect(applyButton(fixture)).toBeUndefined();
      expect(zone(fixture)).toBe('');
      expect(lookupRequests()).toEqual([]);
    });

    it('invites a visitor to sign in and asks for nothing', () => {
      configure(null);
      const fixture = open(OFFER);

      expect(zone(fixture)).toContain('Inicia sesión para postularte');
      expect(applyButton(fixture)).toBeUndefined();
      expect(lookupRequests()).toEqual([]);
    });

    it('shows the status of an accepted application, with a link to "Mis postulaciones", and no button', () => {
      configure('token');
      const fixture = open(OFFER, ['USER'], {}, { ...APPLICATION, status: 'ACCEPTED' });

      expect(zone(fixture)).toContain('Ya te postulaste · Estado: Aceptada');
      expect(fixture.nativeElement.querySelector('.apply-action a').getAttribute('href')).toBe('/my-applications');
      expect(applyButton(fixture)).toBeUndefined();
    });

    it('keeps the offer visible and lets the person retry when checking the application fails', () => {
      configure('token');
      const fixture = open(OFFER, ['USER'], {}, 'error');

      expect(fixture.nativeElement.querySelector('h1').textContent).toContain('Auxiliar');
      expect(zone(fixture)).toContain('No pudimos revisar si ya te postulaste');
      expect(zone(fixture)).not.toContain('Revisando tu postulación…');
      expect(applyButton(fixture)).toBeUndefined();

      const retry = (Array.from(fixture.nativeElement.querySelectorAll('.apply-action app-button')) as HTMLElement[])
        .find((button) => button.textContent?.includes('Reintentar'));
      retry?.click();
      answerLookup(fixture, APPLICATION);

      expect(zone(fixture)).toContain('Ya te postulaste · Estado: Enviada');
    });

    it('offers the button when the account cannot be read, since the server decides', () => {
      configure('token');
      const fixture = TestBed.createComponent(OfferDetailPageComponent);
      fixture.detectChanges();
      controller.expectOne('http://localhost:8080/api/offers/7').flush(apiOk(OFFER));
      fixture.detectChanges();
      controller.match('http://localhost:8080/api/me').forEach((request) =>
        request.flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' }));
      fixture.detectChanges();

      expect(applyButton(fixture)).toBeDefined();
      expect(lookupRequests()).toEqual([]);
    });

    it('moves to "Ya te postulaste" with the application returned by the POST, without asking again', () => {
      configure('token');
      const fixture = open(OFFER);

      applyButton(fixture)?.click();
      const request = controller.expectOne(APPLICATIONS);
      expect(request.request.body).toEqual({ offerId: 7 });
      request.flush(apiOk(APPLICATION), { status: 201, statusText: 'Created' });
      fixture.detectChanges();

      expect(zone(fixture)).toContain('Ya te postulaste · Estado: Enviada');
      expect(applyButton(fixture)).toBeUndefined();
      expect(lookupRequests()).toEqual([]);
    });

    it('disables the button while sending and turns the indicator off after an error', () => {
      configure('token');
      const fixture = open(OFFER);

      applyButton(fixture)?.click();
      fixture.detectChanges();
      expect(zone(fixture)).toContain('Enviando…');
      expect(fixture.componentInstance.applying()).toBeTrue();

      controller.expectOne(APPLICATIONS).flush(
        apiError('ACCOUNT_NOT_ELIGIBLE_TO_APPLY', 'Necesitas una cuenta activa con teléfono verificado para postularte.'),
        { status: 403, statusText: 'Forbidden' });
      fixture.detectChanges();

      expect(fixture.componentInstance.applying()).toBeFalse();
      expect(fixture.nativeElement.textContent).toContain('Necesitas una cuenta activa con teléfono verificado para postularte.');
      expect(applyButton(fixture)).toBeDefined();
    });

    it('shows the real status when the server says the person already applied', () => {
      configure('token');
      const fixture = open(OFFER);

      applyButton(fixture)?.click();
      controller.expectOne(APPLICATIONS).flush(apiError('ALREADY_APPLIED', 'Ya te postulaste a esta oferta.'),
        { status: 409, statusText: 'Conflict' });
      answerLookup(fixture, { ...APPLICATION, status: 'IN_REVIEW' });

      expect(zone(fixture)).toContain('Ya te postulaste · Estado: En revisión');
      expect(applyButton(fixture)).toBeUndefined();
    });

    it('moves to the employer message when the server rejects the application of a company account', () => {
      configure('token');
      const fixture = open(OFFER);

      applyButton(fixture)?.click();
      controller.expectOne(APPLICATIONS).flush(
        apiError('EMPLOYER_CANNOT_APPLY', 'Una cuenta de empresa no puede postularse a ofertas.'),
        { status: 403, statusText: 'Forbidden' });
      fixture.detectChanges();

      expect(zone(fixture)).toContain('Con una cuenta de empresa no puedes postularte');
      expect(applyButton(fixture)).toBeUndefined();
    });
  });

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
