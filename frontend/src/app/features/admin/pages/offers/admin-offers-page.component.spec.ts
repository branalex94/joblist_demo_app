import { ApplicationRef } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { ToastService } from '../../../../core/feedback/toast.service';
import { AdminOffer } from '../../../../core/admin/admin-api.service';
import { OfferStatus } from '../../../../core/offers/offers-api.service';
import { AdminOffersPageComponent } from './admin-offers-page.component';

const OFFERS_URL = 'http://localhost:8080/api/admin/offers';

const offer = (id: number, status: OfferStatus = 'PENDING_REVIEW'): AdminOffer => ({
  id, title: `Oferta ${id}`, authorName: 'Ana', categoryName: 'Comercio', status, municipality: 'Puerto Asís',
  type: 'SERVICE', description: `Descripción de la oferta ${id}`, responsibilities: 'Servicios ofrecidos',
  reviewReason: null, createdAt: '2026-11-19T12:00:00Z', updatedAt: '2026-11-19T12:00:00Z',
  salaryMin: null, salaryMax: null, address: null, contactEmail: null, reportedForReview: false,
});

describe('AdminOffersPageComponent', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;
  let current: ComponentFixture<AdminOffersPageComponent> | undefined;

  function configure(queryParams: Record<string, string> = {}) {
    TestBed.configureTestingModule({
      imports: [AdminOffersPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(queryParams) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
  }

  afterEach(() => {
    // Un diálogo que el caso deja abierto se cierra aquí, y no debe quedar ninguno.
    (document.querySelector('dialog .buttons button') as HTMLButtonElement | null)?.click();
    settle();
    expect(document.querySelectorAll('dialog').length).toBe(0);
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
    controller.verify();
    current = undefined;
  });

  /**
   * El diálogo se crea fuera de la pantalla: hay que revisar la aplicación y la pantalla. Se reproduce el orden de la
   * aplicación real: la pantalla, luego la aplicación (que ejecuta lo que espera «el siguiente render») y otra vez la pantalla.
   */
  function settle() {
    current?.detectChanges();
    TestBed.inject(ApplicationRef).tick();
    current?.detectChanges();
  }

  const dialog = () => document.querySelector('dialog') as HTMLDialogElement | null;
  const dialogButtons = () => Array.from(document.querySelectorAll('dialog .buttons button')) as HTMLButtonElement[];
  const reasonField = () => document.querySelector('dialog textarea') as HTMLTextAreaElement;
  const fieldError = () => document.querySelector('dialog .field-error')?.textContent?.trim() ?? null;
  const operationError = () => document.querySelector('dialog .operation-error')?.textContent?.trim() ?? null;

  /** Una persona enfoca el botón y lo pulsa; `click()` solo no mueve el foco. */
  function press(target: HTMLButtonElement) {
    target.focus();
    target.click();
    settle();
  }

  function type(text: string) {
    reasonField().value = text;
    reasonField().dispatchEvent(new Event('input'));
    settle();
  }

  function confirm() {
    dialogButtons()[1].click();
    settle();
  }

  /** Abre la pantalla y responde a la primera carga con las ofertas dadas. */
  function open(items: AdminOffer[], queryParams: Record<string, string> = {}, status = 'PENDING_REVIEW') {
    configure(queryParams);
    const fixture = TestBed.createComponent(AdminOffersPageComponent);
    current = fixture;
    fixture.detectChanges();
    const request = controller.expectOne((r) => r.url === OFFERS_URL);
    expect(request.request.params.get('status')).toBe(status);
    request.flush(apiPage(items));
    fixture.detectChanges();
    return fixture;
  }

  function buttons(fixture: ReturnType<typeof open>): HTMLButtonElement[] {
    return Array.from(fixture.nativeElement.querySelectorAll('article button'));
  }

  function button(fixture: ReturnType<typeof open>, text: string): HTMLButtonElement | undefined {
    return buttons(fixture).find((item) => item.textContent?.trim() === text);
  }

  it('starts on the pending queue, oldest first, and says so when there is none', () => {
    configure();
    const fixture = TestBed.createComponent(AdminOffersPageComponent);
    fixture.detectChanges();
    const request = controller.expectOne((r) => r.url === OFFERS_URL);
    expect(request.request.params.get('status')).toBe('PENDING_REVIEW');
    expect(request.request.params.has('sort')).toBeFalse();
    request.flush(apiPage([]));
    fixture.detectChanges();

    expect(fixture.componentInstance.status()).toBe('PENDING_REVIEW');
    expect(fixture.nativeElement.querySelector('select').selectedOptions[0].textContent.trim())
      .toBe('Pendientes de revisión');
    expect(fixture.nativeElement.textContent).toContain('No hay ofertas pendientes de revisión.');
  });

  it('loads the offers of another status when the filter changes, keeping the list while it loads', () => {
    const fixture = open([offer(1), offer(2)]);

    fixture.componentInstance.changeStatus('ACTIVE');
    fixture.detectChanges();

    expect(fixture.componentInstance.offers().map((item) => item.id)).toEqual([1, 2]);
    expect(fixture.nativeElement.textContent).toContain('Cargando ofertas…');
    const request = controller.expectOne((r) => r.url === OFFERS_URL);
    expect(request.request.params.get('status')).toBe('ACTIVE');
    expect(request.request.params.get('sort')).toBe('createdAt,desc');
    request.flush(apiPage([offer(3, 'ACTIVE')]));
    fixture.detectChanges();

    expect(fixture.componentInstance.offers().map((item) => item.id)).toEqual([3]);
    expect(fixture.nativeElement.textContent).not.toContain('Cargando ofertas…');
  });

  it('ignores the answer of a status that is no longer selected', () => {
    const fixture = open([]);

    fixture.componentInstance.changeStatus('ACTIVE');
    const stale = controller.expectOne((r) => r.url === OFFERS_URL && r.params.get('status') === 'ACTIVE');
    fixture.componentInstance.changeStatus('HIDDEN');
    const current = controller.expectOne((r) => r.url === OFFERS_URL && r.params.get('status') === 'HIDDEN');
    current.flush(apiPage([offer(8, 'HIDDEN')]));
    stale.flush(apiPage([offer(9, 'ACTIVE')]));

    expect(fixture.componentInstance.offers().map((item) => item.id)).toEqual([8]);
  });

  it('offers on each offer only the actions its status admits', () => {
    const expected: [OfferStatus, string[]][] = [
      ['PENDING_REVIEW', ['Aprobar', 'Rechazar']],
      ['ACTIVE', ['Ocultar', 'Cerrar']],
      ['INACTIVE', ['Ocultar', 'Cerrar']],
      ['HIDDEN', ['Restaurar', 'Cerrar']],
      ['REJECTED', ['Restaurar']],
      ['CLOSED', []],
    ];
    const fixture = open(expected.map(([status], index) => offer(index + 1, status)));

    const articles: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('article'));
    expect(articles.length).toBe(expected.length);
    articles.forEach((article, index) => {
      const labels = Array.from<HTMLButtonElement>(article.querySelectorAll('button')).map((item) => item.textContent?.trim());
      expect(labels).toEqual(expected[index][1]);
    });
  });

  it('shows the content of the offer so the moderator can judge it', () => {
    const fixture = open([{ ...offer(1), reviewReason: 'Falta información' }]);

    const details: HTMLElement = fixture.nativeElement.querySelector('article details');
    expect(details.textContent).toContain('Descripción de la oferta 1');
    expect(details.textContent).toContain('Servicios ofrecidos');
    expect(fixture.nativeElement.querySelector('article').textContent).toContain('Última decisión: Falta información');
    expect(fixture.nativeElement.querySelector('article').textContent).toContain('Pendiente de revisión');
  });

  it('shows the salary, address, contact email and dates without opening the content', () => {
    const fixture = open([
      {
        ...offer(1), salaryMin: 1800000, salaryMax: 2200000, address: 'Calle 5 # 4-12',
        contactEmail: 'rrhh@comercial.example', createdAt: '2026-11-10T12:00:00Z', updatedAt: '2026-11-19T12:00:00Z',
      },
    ]);

    const facts: HTMLElement = fixture.nativeElement.querySelector('article .facts');
    const text = (facts.textContent ?? '').replace(/\s+/g, ' ');
    expect(text).toContain('Salario');
    expect(text).toContain('1.800.000');
    expect(text).toContain('2.200.000');
    expect(text).toContain('Calle 5 # 4-12');
    expect(text).toContain('rrhh@comercial.example');
    expect(text).toContain('Publicada');
    expect(text).toContain('Actualizada');
    expect(fixture.nativeElement.querySelector('article details').contains(facts)).toBeFalse();
  });

  it('omits the rows of the data the offer does not have and never shows the author phone', () => {
    const fixture = open([{ ...offer(1), authorPhone: '+573100000003' } as AdminOffer]);

    const text = (fixture.nativeElement.querySelector('article .facts').textContent ?? '').replace(/\s+/g, ' ');
    expect(text).not.toContain('Salario');
    expect(text).not.toContain('Dirección');
    expect(text).not.toContain('Correo de contacto');
    expect(text).not.toContain('—');
    expect(text).toContain('Publicada');
    expect(fixture.nativeElement.textContent).not.toContain('+573100000003');
  });

  it('shows "Desde" or "Hasta" when the offer only has one end of the range', () => {
    const fixture = open([{ ...offer(1), salaryMin: 1800000 }, { ...offer(2), salaryMax: 2200000 }]);

    const articles: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('article'));
    expect(articles[0].querySelector('.facts')?.textContent).toContain('Desde');
    expect(articles[1].querySelector('.facts')?.textContent).toContain('Hasta');
  });

  it('opens the content of the offer it was linked to and keeps it closed in the plain list', () => {
    const linked = open([offer(27, 'ACTIVE')], { offerId: '27', status: 'ACTIVE' }, 'ACTIVE');
    expect((linked.nativeElement.querySelector('article details') as HTMLDetailsElement).open).toBeTrue();
    TestBed.resetTestingModule();

    const list = open([offer(1), offer(2)]);
    const details: HTMLDetailsElement[] = Array.from(list.nativeElement.querySelectorAll('article details'));
    expect(details.length).toBe(2);
    expect(details.every((item) => !item.open)).toBeTrue();
  });

  describe('deciding in the dialog', () => {
    it('opens a dialog that names the action and the offer, says what will happen and asks for the reason', () => {
      const fixture = open([offer(1, 'ACTIVE')]);

      press(button(fixture, 'Ocultar')!);

      expect(dialog()!.open).toBeTrue();
      expect(dialog()!.querySelector('h2')!.textContent).toBe('Ocultar la oferta «Oferta 1»');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('dejará de ser pública');
      expect(dialog()!.querySelector('label')!.textContent).toContain('Motivo de la decisión');
      expect(dialogButtons().map((item) => item.textContent!.trim())).toEqual(['Cancelar', 'Ocultar']);
      expect(fixture.nativeElement.querySelector('textarea')).toBeNull();
    });

    it('uses a destructive dialog to reject and to close, and a plain one for the rest', () => {
      const cases: [OfferStatus, string, string][] = [
        ['PENDING_REVIEW', 'Aprobar', 'primary'], ['PENDING_REVIEW', 'Rechazar', 'danger'],
        ['ACTIVE', 'Ocultar', 'primary'], ['ACTIVE', 'Cerrar', 'danger'], ['HIDDEN', 'Restaurar', 'primary'],
      ];
      for (const [status, label, variant] of cases) {
        const fixture = open([offer(1, status)]);
        press(button(fixture, label)!);
        expect(dialogButtons()[1].getAttribute('data-variant')).withContext(label).toBe(variant);
        dialogButtons()[0].click();
        settle();
        TestBed.resetTestingModule();
      }
    });

    it('asks for a reason and sends nothing without one, not even with only spaces', () => {
      const fixture = open([offer(1, 'ACTIVE')]);
      press(button(fixture, 'Ocultar')!);

      confirm();
      expect(fieldError()).toBe('Escribe el motivo de la decisión.');
      expect(reasonField().getAttribute('aria-invalid')).toBe('true');

      type('   ');
      confirm();
      expect(fieldError()).toBe('Escribe el motivo de la decisión.');
      controller.expectNone((r) => r.url.includes('/moderation'));
    });

    it('cancels without sending anything, shows no toast and keeps the actions', () => {
      const fixture = open([offer(1, 'ACTIVE')]);
      press(button(fixture, 'Ocultar')!);
      type('Un motivo que se descarta');

      dialogButtons()[0].click();
      settle();

      controller.expectNone((r) => r.url.includes('/moderation'));
      expect(toasts.toasts()).toEqual([]);
      expect(dialog()).toBeNull();
      expect(button(fixture, 'Ocultar')).toBeDefined();
    });

    it('does not carry a reason from one offer to the next', () => {
      const fixture = open([offer(1, 'ACTIVE'), offer(2, 'ACTIVE')]);
      press(buttons(fixture)[0]);
      type('Motivo de la primera');
      dialogButtons()[0].click();
      settle();

      press(buttons(fixture)[2]);

      expect(reasonField().value).toBe('');
    });

    it('warns in the dialog that closing an offer closes its open applications and cannot be undone', () => {
      const fixture = open([offer(1, 'ACTIVE')]);

      press(button(fixture, 'Cerrar')!);

      expect(dialog()!.querySelector('.description')!.textContent).toContain('Las postulaciones abiertas pasarán a «Oferta cerrada»');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('no se puede deshacer');
    });

    it('does not show that warning for the other actions', () => {
      const fixture = open([offer(1, 'ACTIVE')]);

      press(button(fixture, 'Ocultar')!);

      expect(dialog()!.textContent).not.toContain('Oferta cerrada');
    });

    it('applies the action with its trimmed reason, takes the offer off a list it no longer belongs to and tells it with a toast', () => {
      const fixture = open([offer(1), offer(2)]);
      press(button(fixture, 'Aprobar')!);
      type('  Cumple las reglas  ');

      confirm();
      const request = controller.expectOne(`${OFFERS_URL}/1/moderation?action=APPROVE`);
      expect(request.request.method).toBe('PATCH');
      expect(request.request.body).toEqual({ reason: 'Cumple las reglas' });
      request.flush(apiOk(offer(1, 'ACTIVE')));
      settle();

      expect(fixture.componentInstance.offers().map((item) => item.id)).toEqual([2]);
      expect(dialog()).toBeNull();
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Se aprobó la oferta «Oferta 1».']]);
    });

    it('words the toast of each decision', () => {
      const cases: [OfferStatus, string, OfferStatus, string][] = [
        ['PENDING_REVIEW', 'Rechazar', 'REJECTED', 'Se rechazó la oferta «Oferta 1».'],
        ['ACTIVE', 'Ocultar', 'HIDDEN', 'Se ocultó la oferta «Oferta 1».'],
        ['HIDDEN', 'Restaurar', 'ACTIVE', 'Se restauró la oferta «Oferta 1».'],
        ['ACTIVE', 'Cerrar', 'CLOSED', 'Se cerró la oferta «Oferta 1».'],
      ];
      for (const [from, label, to, text] of cases) {
        const fixture = open([offer(1, from)]);
        press(button(fixture, label)!);
        type('Motivo');
        confirm();
        controller.expectOne((r) => r.url.includes('/moderation')).flush(apiOk(offer(1, to)));
        settle();
        expect(toasts.toasts().map((toast) => toast.text)).withContext(label).toEqual([text]);
        toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
        TestBed.resetTestingModule();
      }
    });

    it('moves the focus to the row when the button that opened the dialog is gone', () => {
      const fixture = open([offer(1, 'ACTIVE')]);
      press(button(fixture, 'Ocultar')!);
      type('Motivo');

      confirm();
      controller.expectOne(`${OFFERS_URL}/1/moderation?action=HIDE`).flush(apiOk(offer(1, 'HIDDEN')));
      settle();

      expect(fixture.componentInstance.offers().length).toBe(0);
      expect(document.activeElement).toBe(document.querySelector('h1'));
    });

    it('has no fixed result message and no reason field in the page', () => {
      const fixture = open([offer(1, 'ACTIVE')]);
      press(button(fixture, 'Ocultar')!);
      type('Motivo');
      confirm();
      controller.expectOne(`${OFFERS_URL}/1/moderation?action=HIDE`).flush(apiOk(offer(1, 'HIDDEN')));
      settle();

      expect(fixture.nativeElement.querySelector('.message')).toBeNull();
      expect(fixture.nativeElement.textContent).not.toContain('Decisión registrada');
      expect(fixture.nativeElement.querySelector('textarea')).toBeNull();
    });
  });

  describe('reported offers', () => {
    const reported = { ...offer(1), reportedForReview: true, reviewReason: 'La oferta recibió 3 reportes de personas distintas y está en revisión.' };

    it('marks an offer sent to review by reports and links to the open reports', () => {
      const fixture = open([reported, offer(2)]);

      const cards: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('article'));
      expect(cards[0].querySelector('.reported')?.textContent?.trim()).toBe('Reportada');
      const link = cards[0].querySelector('a.reports-link') as HTMLAnchorElement;
      expect(link.textContent?.trim()).toBe('Ver reportes');
      expect(link.getAttribute('href')).toBe('/admin/reports');
    });

    it('shows neither the mark nor the link on an offer that was never reported', () => {
      const fixture = open([offer(2)]);

      expect(fixture.nativeElement.querySelector('.reported')).toBeNull();
      expect(fixture.nativeElement.querySelector('a.reports-link')).toBeNull();
    });

    it('drops the mark once the moderator decides, because the answer says the offer is no longer reported', () => {
      const fixture = open([reported]);
      fixture.componentInstance.status.set('REJECTED');
      press(button(fixture, 'Rechazar')!);
      type('Información falsa');

      confirm();
      controller.expectOne(`${OFFERS_URL}/1/moderation?action=REJECT`)
        .flush(apiOk({ ...reported, status: 'REJECTED', reviewReason: 'Información falsa', reportedForReview: false }));
      settle();

      expect(fixture.componentInstance.offers()[0].reportedForReview).toBeFalse();
      expect(fixture.nativeElement.querySelector('.reported')).toBeNull();
    });
  });

  it('keeps the offer in the list, updated, when its new status still matches the filter', () => {
    const fixture = open([offer(1, 'ACTIVE')], {}, 'PENDING_REVIEW');
    fixture.componentInstance.status.set('ACTIVE');
    press(button(fixture, 'Ocultar')!);
    type('Motivo');

    confirm();
    controller.expectOne(`${OFFERS_URL}/1/moderation?action=HIDE`)
      .flush(apiOk({ ...offer(1, 'ACTIVE'), reviewReason: 'Motivo' }));
    settle();

    expect(fixture.componentInstance.offers().map((item) => item.reviewReason)).toEqual(['Motivo']);
  });

  it('blocks the dialog while the decision is being saved and does not send a second request', () => {
    const fixture = open([offer(1, 'ACTIVE'), offer(2, 'ACTIVE')]);
    press(button(fixture, 'Ocultar')!);
    type('Contenido dudoso');

    confirm();

    expect(dialogButtons()[1].textContent).toContain('Enviando…');
    expect(dialogButtons().every((item) => item.disabled)).toBeTrue();
    confirm();
    controller.expectOne(`${OFFERS_URL}/1/moderation?action=HIDE`).flush(apiOk(offer(1, 'HIDDEN')));
    settle();
    controller.expectNone((r) => r.url.includes('/moderation'));
  });

  describe('when the server rejects the decision', () => {
    it('keeps the dialog open with the server message and the reason, and leaves the offer as it was', () => {
      const fixture = open([offer(1, 'ACTIVE')]);
      press(button(fixture, 'Cerrar')!);
      type('Vacante cubierta');

      confirm();
      controller.expectOne(`${OFFERS_URL}/1/moderation?action=CLOSE`).flush(
        apiError('OFFER_STATE_INVALID', 'El estado actual de la oferta no permite esta acción.'),
        { status: 409, statusText: 'Conflict' });
      settle();

      expect(dialog()!.open).toBeTrue();
      expect(operationError()).toBe('El estado actual de la oferta no permite esta acción.');
      expect(reasonField().value).toBe('Vacante cubierta');
      expect(dialogButtons()[1].disabled).toBeFalse();
      expect(fixture.componentInstance.offers().map((item) => item.status)).toEqual(['ACTIVE']);
      expect(toasts.toasts()).toEqual([]);
    });

    it('turns «Enviando…» off after a failure with no answer from the server and lets the person retry', () => {
      const fixture = open([offer(1, 'ACTIVE')]);
      press(button(fixture, 'Ocultar')!);
      type('Motivo');
      confirm();
      controller.expectOne(`${OFFERS_URL}/1/moderation?action=HIDE`).error(new ProgressEvent('error'));
      settle();

      expect(operationError()).not.toBeNull();
      expect(dialogButtons()[1].textContent!.trim()).toBe('Ocultar');

      confirm();
      controller.expectOne(`${OFFERS_URL}/1/moderation?action=HIDE`).flush(apiOk(offer(1, 'HIDDEN')));
      settle();

      expect(dialog()).toBeNull();
    });
  });

  describe('decision of a rejected, hidden or closed offer', () => {
    const decided = (id: number, status: OfferStatus, reviewReason: string | null): AdminOffer =>
      ({ ...offer(id, status), reviewReason, updatedAt: '2026-11-18T15:30:00Z' });

    function notes(fixture: ReturnType<typeof open>): HTMLElement[] {
      return Array.from(fixture.nativeElement.querySelectorAll('article .decision-note'));
    }

    it('shows the reason with its own label, the date and a tone for each kind of decision', () => {
      const fixture = open([
        decided(1, 'REJECTED', 'Falta información'),
        decided(2, 'HIDDEN', 'Contenido dudoso'),
        decided(3, 'CLOSED', 'Vacante cubierta'),
      ]);

      const [rejected, hidden, closed] = notes(fixture);
      expect(rejected.getAttribute('data-tone')).toBe('rejected');
      expect(rejected.textContent).toContain('Rechazada el');
      expect(rejected.textContent).toContain('2026');
      expect(rejected.textContent).toContain('Motivo del rechazo: Falta información');
      expect(hidden.getAttribute('data-tone')).toBe('hidden');
      expect(hidden.textContent).toContain('Ocultada el');
      expect(hidden.textContent).toContain('Motivo de la ocultación: Contenido dudoso');
      expect(closed.getAttribute('data-tone')).toBe('closed');
      expect(closed.textContent).toContain('Cerrada el');
      expect(closed.textContent).toContain('Motivo del cierre: Vacante cubierta');
    });

    it('says a closed offer without a reason was closed by its author', () => {
      const fixture = open([decided(1, 'CLOSED', null)]);

      const [note] = notes(fixture);
      expect(note.getAttribute('data-tone')).toBe('closed');
      expect(note.textContent).toContain('Cerrada por su autor');
      expect(note.textContent).toContain('2026');
      expect(note.textContent).not.toContain('Motivo del cierre');
    });

    it('does not show the block on a pending or active offer without a reason', () => {
      const fixture = open([decided(1, 'PENDING_REVIEW', null), decided(2, 'ACTIVE', null)]);

      expect(notes(fixture).length).toBe(0);
    });

    it('uses a different tone for each decision, so they stand out from each other', () => {
      const fixture = open([
        decided(1, 'REJECTED', 'Motivo'), decided(2, 'HIDDEN', 'Motivo'), decided(3, 'CLOSED', 'Motivo'),
      ]);

      const tones = notes(fixture).map((note) => note.getAttribute('data-tone'));
      expect(new Set(tones).size).toBe(3);
    });
  });

  it('shows the error when the list cannot be loaded', () => {
    configure();
    const fixture = TestBed.createComponent(AdminOffersPageComponent);
    current = fixture;
    fixture.detectChanges();

    controller.expectOne((r) => r.url === OFFERS_URL).flush(
      apiError('INTERNAL_ERROR', 'Ocurrió un error inesperado. Intenta de nuevo más tarde.'),
      { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Ocurrió un error inesperado.');
    expect(fixture.componentInstance.loading()).toBeFalse();
  });

  describe('opened from the "Moderar" link of an offer', () => {
    it('shows only that offer, with a notice, under the active filter', () => {
      const fixture = open([offer(7, 'ACTIVE'), offer(8, 'ACTIVE')], { status: 'ACTIVE', offerId: '7' }, 'ACTIVE');

      expect(fixture.componentInstance.status()).toBe('ACTIVE');
      expect(fixture.nativeElement.querySelectorAll('article').length).toBe(1);
      expect(fixture.nativeElement.querySelector('article h2').textContent).toBe('Oferta 7');
      expect(fixture.nativeElement.querySelector('.focus-banner').textContent).toContain('Mostrando solo la oferta #7');
    });

    it('shows every offer again when the moderator asks to see them all', () => {
      const fixture = open([offer(7, 'ACTIVE'), offer(8, 'ACTIVE')], { status: 'ACTIVE', offerId: '7' }, 'ACTIVE');
      const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

      const all = Array.from<HTMLButtonElement>(fixture.nativeElement.querySelectorAll('.focus-banner button'))[0];
      expect(all.textContent?.trim()).toBe('Ver todas las ofertas activas');
      all.click();
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelectorAll('article').length).toBe(2);
      expect(fixture.nativeElement.querySelector('.focus-banner')).toBeNull();
      expect(navigate).toHaveBeenCalled();
    });

    it('ignores an unknown status and a non-numeric offer id', () => {
      const fixture = open([offer(1), offer(2)], { status: 'ZZZ', offerId: 'abc' });

      expect(fixture.componentInstance.status()).toBe('PENDING_REVIEW');
      expect(fixture.componentInstance.focusedOfferId()).toBeNull();
      expect(fixture.nativeElement.querySelectorAll('article').length).toBe(2);
      expect(fixture.nativeElement.querySelector('.focus-banner')).toBeNull();
    });

    it('ignores a zero or negative offer id', () => {
      for (const offerId of ['0', '-3']) {
        TestBed.resetTestingModule();
        const fixture = open([offer(1)], { offerId });

        expect(fixture.componentInstance.focusedOfferId()).toBeNull();
      }
    });
  });
});
