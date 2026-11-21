import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { OwnOffer } from '../../../../core/offers/offers-api.service';
import { MyOffersPageComponent } from './my-offers-page.component';

const API = 'http://localhost:8080/api';
const OFFER = {
  id: 7, title: 'Auxiliar de bodega', type: 'JOB', municipality: 'Puerto Asís', status: 'ACTIVE', reviewReason: null,
} as OwnOffer;

describe('MyOffersPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [MyOffersPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function openWith(offers: OwnOffer[]) {
    const fixture = TestBed.createComponent(MyOffersPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/offers/mine`).flush(apiPage(offers));
    fixture.detectChanges();
    return fixture;
  }
  type Fixture = ReturnType<typeof openWith>;

  function button(fixture: Fixture, text: string): HTMLElement | undefined {
    const buttons: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('app-button'));
    return buttons.find((item) => item.textContent?.includes(text));
  }
  function links(fixture: Fixture, text: string): HTMLAnchorElement[] {
    return Array.from<HTMLAnchorElement>(fixture.nativeElement.querySelectorAll('.item a')).filter((item) => item.textContent?.includes(text));
  }
  const titles = (fixture: Fixture) =>
    Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('.item h2')).map((item) => item.textContent?.trim());
  const filter = (fixture: Fixture) => fixture.nativeElement.querySelector('.filter select') as HTMLSelectElement;
  function choose(fixture: Fixture, value: string) {
    const select = filter(fixture);
    select.value = value;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  describe('list', () => {
    it('lists every offer in the order received, with its title, type, status and municipality', () => {
      const fixture = openWith([OFFER, { ...OFFER, id: 8, title: 'Plomería', type: 'SERVICE', status: 'CLOSED', municipality: 'Mocoa' }]);
      const cards = Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('.item'));

      expect(titles(fixture)).toEqual(['Auxiliar de bodega', 'Plomería']);
      expect(cards[0].textContent).toContain('Empleo');
      expect(cards[0].textContent).toContain('ACTIVE');
      expect(cards[0].textContent).toContain('Puerto Asís');
      expect(cards[1].textContent).toContain('Servicio');
      expect(cards[1].textContent).toContain('Vacante cerrada');
      expect(cards[1].textContent).toContain('Mocoa');
    });

    it('shows an empty state with a link to publish an offer', () => {
      const fixture = openWith([]);

      expect(fixture.nativeElement.textContent).toContain('Aún no has publicado ofertas.');
      expect(fixture.nativeElement.querySelector('a[href="/publish-offer"]')).not.toBeNull();
      expect(filter(fixture)).toBeNull();
    });

    it('shows a contextual loading state while the offers load', () => {
      const fixture = TestBed.createComponent(MyOffersPageComponent);
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('Cargando tus ofertas…');
      expect(fixture.nativeElement.querySelector('.list').getAttribute('aria-busy')).toBe('true');
      controller.expectOne((r) => r.url === `${API}/offers/mine`).flush(apiPage([]));
    });

    it('stops loading and shows the error when the offers fail to load', () => {
      const fixture = TestBed.createComponent(MyOffersPageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === `${API}/offers/mine`)
        .flush(apiError('INTERNAL_ERROR', 'Ocurrió un error inesperado.'), { status: 500, statusText: 'Error' });
      fixture.detectChanges();

      expect(fixture.componentInstance.loading()).toBeFalse();
      expect(fixture.nativeElement.textContent).not.toContain('Cargando tus ofertas…');
      expect(fixture.nativeElement.querySelector('app-error-state')?.textContent).toContain('Ocurrió un error inesperado.');
    });

    it('offers "Editar" on every offer that is not closed', () => {
      const statuses = ['PENDING_REVIEW', 'ACTIVE', 'INACTIVE', 'REJECTED', 'HIDDEN', 'CLOSED'] as const;
      const fixture = openWith(statuses.map((status, index) => ({ ...OFFER, id: 20 + index, status })));

      expect(links(fixture, 'Editar').map((link) => link.getAttribute('href')))
        .toEqual(['/offers/edit/20', '/offers/edit/21', '/offers/edit/22', '/offers/edit/23', '/offers/edit/24']);
    });

    it('offers "Postulaciones" only on active and closed offers', () => {
      const statuses = ['PENDING_REVIEW', 'ACTIVE', 'REJECTED', 'HIDDEN', 'CLOSED'] as const;
      const fixture = openWith(statuses.map((status, index) => ({ ...OFFER, id: 30 + index, status })));

      expect(links(fixture, 'Postulaciones').map((link) => link.getAttribute('href')))
        .toEqual(['/offers/31/applications', '/offers/34/applications']);
    });

    it('keeps showing the review reason of an offer', () => {
      const fixture = openWith([{ ...OFFER, status: 'REJECTED', reviewReason: 'Falta información del cargo' }]);

      expect(fixture.nativeElement.querySelector('.review-reason')?.textContent).toContain('Motivo: Falta información del cargo');
    });
  });

  describe('closing an own offer', () => {
    it('offers to close an active offer and asks for confirmation before sending anything', () => {
      const fixture = openWith([OFFER]);

      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeDefined();
      expect(fixture.nativeElement.textContent).not.toContain('Confirmar cierre');

      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('Las postulaciones abiertas pasarán a «Oferta cerrada»');
      expect(button(fixture, 'Confirmar cierre')).toBeDefined();
      expect(button(fixture, 'Cancelar')).toBeDefined();
      controller.expectNone(`${API}/offers/7/close`);
    });

    it('sends nothing and keeps the offer active when the confirmation is cancelled', () => {
      const fixture = openWith([OFFER]);
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      button(fixture, 'Cancelar')?.click();
      fixture.detectChanges();

      controller.expectNone(`${API}/offers/7/close`);
      expect(fixture.nativeElement.textContent).not.toContain('Confirmar cierre');
      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeDefined();
      expect(fixture.componentInstance.offers()[0].status).toBe('ACTIVE');
    });

    it('closes the offer on confirmation and shows it as "Vacante cerrada" without edit or close actions', () => {
      const fixture = openWith([OFFER]);
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      button(fixture, 'Confirmar cierre')?.click();
      const request = controller.expectOne(`${API}/offers/7/close`);
      expect(request.request.method).toBe('POST');
      request.flush(apiOk({ ...OFFER, status: 'CLOSED' }));
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('.item').textContent).toContain('Vacante cerrada');
      expect(links(fixture, 'Editar').length).toBe(0);
      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeUndefined();
      expect(button(fixture, 'Confirmar cierre')).toBeUndefined();
      expect(links(fixture, 'Postulaciones').length).toBe(1);
    });

    it('disables the actions and shows a contextual loading state while the offer is being closed', () => {
      const fixture = openWith([OFFER]);
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      button(fixture, 'Confirmar cierre')?.click();
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('Cerrando la oferta…');
      expect(button(fixture, 'Confirmar cierre')?.querySelector('button')?.disabled).toBeTrue();
      expect(button(fixture, 'Cancelar')?.querySelector('button')?.disabled).toBeTrue();
      button(fixture, 'Confirmar cierre')?.click();
      controller.expectOne(`${API}/offers/7/close`).flush(apiOk({ ...OFFER, status: 'CLOSED' }));
    });

    it('shows the server message next to the offer and keeps it as it was when the close is rejected', () => {
      const fixture = openWith([OFFER]);
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      button(fixture, 'Confirmar cierre')?.click();
      controller.expectOne(`${API}/offers/7/close`).flush(
        apiError('OFFER_STATE_INVALID', 'El estado actual de la oferta no permite esta acción.'),
        { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('app-card app-error-state')?.textContent)
        .toContain('El estado actual de la oferta no permite esta acción.');
      expect(fixture.componentInstance.offers()[0].status).toBe('ACTIVE');
      expect(fixture.componentInstance.closingId()).toBeNull();
      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeDefined();
    });

    it('does not offer to close an offer that is not active', () => {
      const statuses = ['PENDING_REVIEW', 'INACTIVE', 'REJECTED', 'HIDDEN', 'CLOSED'] as const;
      const fixture = openWith(statuses.map((status, index) => ({ ...OFFER, id: 20 + index, status })));

      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeUndefined();
    });

    it('keeps the applications link and hides the edit link on an offer that is already closed', () => {
      const fixture = openWith([{ ...OFFER, status: 'CLOSED' }]);

      expect(fixture.nativeElement.querySelector('.item').textContent).toContain('Vacante cerrada');
      expect(links(fixture, 'Postulaciones').length).toBe(1);
      expect(links(fixture, 'Editar').length).toBe(0);
    });
  });

  describe('status filter', () => {
    const MIXED = [
      OFFER,
      { ...OFFER, id: 8, title: 'Electricista', status: 'PENDING_REVIEW' },
      { ...OFFER, id: 9, title: 'Pintor', status: 'ACTIVE' },
      { ...OFFER, id: 10, title: 'Cocinero', status: 'CLOSED' },
    ] as OwnOffer[];

    it('offers "Todas" and only the statuses present, in order of first appearance', () => {
      const fixture = openWith(MIXED);
      const options = Array.from<HTMLOptionElement>(filter(fixture).options).map((option) => option.textContent?.trim());

      expect(options).toEqual(['Todas', 'ACTIVE', 'PENDING_REVIEW', 'Vacante cerrada']);
    });

    it('shows only the offers with the chosen status without sending any request', () => {
      const fixture = openWith(MIXED);

      choose(fixture, 'ACTIVE');

      expect(titles(fixture)).toEqual(['Auxiliar de bodega', 'Pintor']);
      controller.expectNone((r) => r.url.startsWith(`${API}/offers`));
    });

    it('shows every offer again when "Todas" is chosen', () => {
      const fixture = openWith(MIXED);
      choose(fixture, 'CLOSED');

      choose(fixture, 'ALL');

      expect(titles(fixture)).toEqual(['Auxiliar de bodega', 'Electricista', 'Pintor', 'Cocinero']);
    });

    it('explains that no offer has the chosen status after closing the last active one, and "Ver todas" goes back', () => {
      const fixture = openWith([OFFER, { ...OFFER, id: 8, title: 'Electricista', status: 'PENDING_REVIEW' }]);
      choose(fixture, 'ACTIVE');
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();
      button(fixture, 'Confirmar cierre')?.click();
      controller.expectOne(`${API}/offers/7/close`).flush(apiOk({ ...OFFER, status: 'CLOSED' }));
      fixture.detectChanges();

      expect(titles(fixture)).toEqual([]);
      expect(fixture.nativeElement.textContent).toContain('No tienes ofertas con este estado.');

      button(fixture, 'Ver todas')?.querySelector('button')?.click();
      fixture.detectChanges();

      expect(titles(fixture)).toEqual(['Auxiliar de bodega', 'Electricista']);
    });
  });
});
