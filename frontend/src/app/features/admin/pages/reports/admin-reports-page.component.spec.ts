import { ApplicationRef } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { AdminReport, ReportContact } from '../../../../core/admin/admin-api.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { OfferStatus } from '../../../../core/offers/offers-api.service';
import { AdminReportsPageComponent } from './admin-reports-page.component';

const OPEN_REPORTS = 'http://localhost:8080/api/admin/reports';

const report = (id: number, overrides: Partial<AdminReport> = {}): AdminReport => ({
  id, targetType: 'OFFER', targetId: 9, category: 'SPAM', explanation: null, status: 'OPEN', createdAt: '2026-11-18T10:00:00Z',
  target: { title: 'Limpieza de hogares', offerStatus: 'ACTIVE', accountId: 8, accountName: 'Dev Empresa', accountStatus: 'ACTIVE' },
  ...overrides,
});

const offerReport = (id: number, offerStatus: OfferStatus): AdminReport =>
  report(id, { target: { title: 'Oferta', offerStatus, accountId: 8, accountName: 'Dev Empresa', accountStatus: 'ACTIVE' } });

const userReport = (id: number): AdminReport =>
  report(id, {
    targetType: 'USER', targetId: 7, category: 'HARASSMENT',
    target: { title: null, offerStatus: null, accountId: 7, accountName: 'Dev Completo', accountStatus: 'ACTIVE' },
  });

const CONTACT: ReportContact = {
  accountId: 8, accountName: 'Dev Empresa', phone: '+573100000003', whatsappUrl: 'https://wa.me/573100000003?text=Hola',
};

describe('AdminReportsPageComponent', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;
  let fixture: ComponentFixture<AdminReportsPageComponent> | undefined;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminReportsPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
  });

  afterEach(() => {
    // Un diálogo que el caso deja abierto se cierra aquí, y no debe quedar ninguno.
    (document.querySelector('dialog .buttons button') as HTMLButtonElement | null)?.click();
    settle();
    expect(document.querySelectorAll('dialog').length).toBe(0);
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
    controller.verify();
    fixture = undefined;
  });

  /** El diálogo se crea fuera de la pantalla: se revisa la pantalla, la aplicación y otra vez la pantalla. */
  function settle() {
    fixture?.detectChanges();
    TestBed.inject(ApplicationRef).tick();
    fixture?.detectChanges();
  }

  function open(reports: AdminReport[]) {
    fixture = TestBed.createComponent(AdminReportsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === OPEN_REPORTS).flush(apiPage(reports));
    fixture.detectChanges();
    return fixture;
  }

  const page = () => fixture!.nativeElement as HTMLElement;
  const row = (id: number) => page().querySelector(`article[data-report-id="${id}"]`) as HTMLElement;
  const rowButton = (id: number, label: string) =>
    (Array.from(row(id).querySelectorAll('button')) as HTMLButtonElement[]).find((item) => item.textContent!.trim() === label)!;
  const dialog = () => document.querySelector('dialog') as HTMLDialogElement | null;
  const dialogButtons = () => Array.from(document.querySelectorAll('dialog .buttons button')) as HTMLButtonElement[];
  const reasonField = () => document.querySelector('dialog textarea') as HTMLTextAreaElement;
  const actionSelect = () => document.querySelector('dialog select') as HTMLSelectElement | null;
  const endField = () => document.querySelector('dialog input[type="datetime-local"]') as HTMLInputElement | null;
  const fieldError = () => document.querySelector('dialog .field-error')?.textContent?.trim() ?? null;
  const operationError = () => document.querySelector('dialog .operation-error')?.textContent?.trim() ?? null;

  /** Una persona enfoca el botón y lo pulsa; `click()` solo no mueve el foco. */
  function press(button: HTMLButtonElement) {
    button.focus();
    button.click();
    settle();
  }

  function type(text: string) {
    reasonField().value = text;
    reasonField().dispatchEvent(new Event('input'));
    settle();
  }

  function choose(action: string) {
    actionSelect()!.value = action;
    actionSelect()!.dispatchEvent(new Event('change'));
    settle();
  }

  function pickEnd(value: string) {
    endField()!.value = value;
    endField()!.dispatchEvent(new Event('input'));
    settle();
  }

  function confirm() {
    dialogButtons()[1].click();
    settle();
  }

  describe('resolving', () => {
    it('opens a dialog that names the report and its target, and asks for the reason', () => {
      open([report(1)]);

      press(rowButton(1, 'Resolver'));

      expect(dialog()!.open).toBeTrue();
      expect(dialog()!.querySelector('h2')!.textContent).toBe('Resolver el reporte de «Limpieza de hogares»');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('Quien reportó leerá este motivo');
      expect(dialog()!.querySelector('label')!.textContent).toContain('Acción al resolver');
      expect(dialogButtons().map((item) => item.textContent!.trim())).toEqual(['Cancelar', 'Resolver']);
    });

    it('names the account of a user report and falls back to the number when there is no summary', () => {
      open([userReport(2), report(3, { target: null })]);

      press(rowButton(2, 'Resolver'));
      expect(dialog()!.querySelector('h2')!.textContent).toBe('Resolver el reporte de Dev Completo');
      dialogButtons()[0].click();
      settle();

      press(rowButton(3, 'Resolver'));
      expect(dialog()!.querySelector('h2')!.textContent).toBe('Resolver el reporte #3');
    });

    it('resolves without an action on the target, with the trimmed reason, and tells it with a toast', () => {
      open([report(1), report(2)]);
      press(rowButton(1, 'Resolver'));
      type('  Confirmado  ');

      confirm();
      const resolution = controller.expectOne(`${OPEN_REPORTS}/1/resolution`);
      expect(resolution.request.body).toEqual({ decision: 'RESOLVE', reason: 'Confirmado' });
      resolution.flush(apiOk({ ...report(1), status: 'RESOLVED' }));
      settle();

      expect(fixture!.componentInstance.reports().map((item) => item.id)).toEqual([2]);
      expect(dialog()).toBeNull();
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Reporte resuelto.']]);
    });

    it('offers in the dialog only the actions the target admits', () => {
      open([offerReport(1, 'ACTIVE'), offerReport(2, 'PENDING_REVIEW'), userReport(3)]);
      const options = () => Array.from(actionSelect()!.options).map((option) => option.textContent!.trim());

      press(rowButton(1, 'Resolver'));
      expect(options()).toEqual(['Solo resolver', 'Ocultar la oferta', 'Cerrar la oferta']);
      dialogButtons()[0].click();
      settle();

      press(rowButton(2, 'Resolver'));
      expect(options()).toEqual(['Solo resolver', 'Rechazar la oferta']);
      dialogButtons()[0].click();
      settle();

      press(rowButton(3, 'Resolver'));
      expect(options()).toEqual(['Solo resolver', 'Suspender la cuenta']);
    });

    it('sends the chosen action on the offer with the resolution', () => {
      open([report(1)]);
      press(rowButton(1, 'Resolver'));
      choose('HIDE');
      type('Información falsa confirmada');

      confirm();
      const hide = controller.expectOne(`${OPEN_REPORTS}/1/resolution`);
      expect(hide.request.body).toEqual({ decision: 'RESOLVE', reason: 'Información falsa confirmada', action: 'HIDE' });
      hide.flush(apiOk({ ...report(1), status: 'RESOLVED' }));
      settle();

      expect(toasts.toasts().length).toBe(1);
    });

    it('suspends an account until the chosen date, or permanently without one', () => {
      open([userReport(1), userReport(2)]);

      press(rowButton(1, 'Resolver'));
      choose('SUSPEND');
      pickEnd('2099-01-02T10:00');
      type('Acoso confirmado');
      confirm();
      const temporary = controller.expectOne(`${OPEN_REPORTS}/1/resolution`);
      expect(temporary.request.body).toEqual({
        decision: 'RESOLVE', reason: 'Acoso confirmado', action: 'SUSPEND',
        suspendedUntil: new Date('2099-01-02T10:00').toISOString(),
      });
      temporary.flush(apiOk({ ...userReport(1), status: 'RESOLVED' }));
      settle();

      press(rowButton(2, 'Resolver'));
      choose('SUSPEND');
      type('Reincidente');
      confirm();
      const permanent = controller.expectOne(`${OPEN_REPORTS}/2/resolution`);
      expect(permanent.request.body).toEqual({
        decision: 'RESOLVE', reason: 'Reincidente', action: 'SUSPEND', suspendedUntil: null,
      });
      permanent.flush(apiOk({ ...userReport(2), status: 'RESOLVED' }));
      settle();
    });

    it('only shows the end date once the suspension is chosen', () => {
      open([userReport(1)]);
      press(rowButton(1, 'Resolver'));
      expect(endField()).toBeNull();

      choose('SUSPEND');
      expect(endField()).not.toBeNull();

      choose('');
      expect(endField()).toBeNull();
    });

    it('disables «Resolver» while the end date has already passed', () => {
      open([userReport(1)]);
      press(rowButton(1, 'Resolver'));
      choose('SUSPEND');
      type('Motivo');

      pickEnd('2000-01-01T10:00');
      expect(dialogButtons()[1].disabled).toBeTrue();
      expect(document.querySelector('dialog')!.textContent).toContain('La fecha de fin ya pasó.');

      pickEnd('2099-01-01T10:00');
      expect(dialogButtons()[1].disabled).toBeFalse();
    });

    it('starts every dialog with no action, no date and no reason, so nothing carries over to another report', () => {
      open([userReport(1), userReport(2)]);
      press(rowButton(1, 'Resolver'));
      choose('SUSPEND');
      pickEnd('2099-01-02T10:00');
      type('Motivo de la primera');
      dialogButtons()[0].click();
      settle();

      press(rowButton(2, 'Resolver'));

      expect(actionSelect()!.value).toBe('');
      expect(endField()).toBeNull();
      expect(reasonField().value).toBe('');
    });

    it('ignores an action that the target does not admit', () => {
      open([report(1)]);
      press(rowButton(1, 'Resolver'));

      fixture!.componentInstance.selectAction('SUSPEND');

      expect(fixture!.componentInstance.resolveAction()).toBe('');
    });
  });

  describe('dismissing', () => {
    it('sends no action, with the trimmed reason, and tells it with a toast', () => {
      open([report(1), report(2)]);
      press(rowButton(2, 'Descartar'));
      expect(dialog()!.querySelector('h2')!.textContent).toBe('Descartar el reporte de «Limpieza de hogares»');
      expect(actionSelect()).toBeNull();
      type(' Sin evidencia ');

      confirm();
      const dismissal = controller.expectOne(`${OPEN_REPORTS}/2/resolution`);
      expect(dismissal.request.body).toEqual({ decision: 'DISMISS', reason: 'Sin evidencia' });
      dismissal.flush(apiOk({ ...report(2), status: 'DISMISSED' }));
      settle();

      expect(fixture!.componentInstance.reports().map((item) => item.id)).toEqual([1]);
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Reporte descartado.']);
    });
  });

  describe('the reason', () => {
    it('is required: shows the message under the field and sends nothing', () => {
      open([report(1)]);

      for (const label of ['Resolver', 'Descartar']) {
        press(rowButton(1, label));
        confirm();
        expect(fieldError()).withContext(label).toBe('Escribe el motivo de la resolución.');
        expect(reasonField().getAttribute('aria-invalid')).toBe('true');
        type('    ');
        confirm();
        expect(fieldError()).withContext(label).toBe('Escribe el motivo de la resolución.');
        dialogButtons()[0].click();
        settle();
      }

      controller.expectNone((r) => r.method !== 'GET');
    });

    it('lives in the dialog: the page has no reason field of its own', () => {
      open([report(1)]);
      expect(page().querySelector('textarea')).toBeNull();

      press(rowButton(1, 'Resolver'));

      expect(page().querySelector('textarea')).toBeNull();
      expect(reasonField()).not.toBeNull();
    });

    it('is not carried to another report after cancelling', () => {
      open([report(1), report(2)]);
      press(rowButton(1, 'Descartar'));
      type('Motivo de la primera');
      dialogButtons()[0].click();
      settle();

      press(rowButton(2, 'Descartar'));

      expect(reasonField().value).toBe('');
      controller.expectNone((r) => r.method !== 'GET');
      expect(toasts.toasts()).toEqual([]);
    });
  });

  describe('when the server rejects the resolution', () => {
    it('keeps the dialog open with the server message, the reason and the chosen fields, and the report in the list', () => {
      open([report(1)]);
      press(rowButton(1, 'Resolver'));
      choose('HIDE');
      type('Información falsa');

      confirm();
      controller.expectOne(`${OPEN_REPORTS}/1/resolution`).flush(
        apiError('OFFER_STATE_INVALID', 'El estado de la oferta no permite esta acción.'),
        { status: 409, statusText: 'Conflict' },
      );
      settle();

      expect(dialog()!.open).toBeTrue();
      expect(operationError()).toBe('El estado de la oferta no permite esta acción.');
      expect(reasonField().value).toBe('Información falsa');
      expect(actionSelect()!.value).toBe('HIDE');
      expect(dialogButtons()[1].disabled).toBeFalse();
      expect(fixture!.componentInstance.reports().map((item) => item.id)).toEqual([1]);
      expect(toasts.toasts()).toEqual([]);
    });

    it('turns «Enviando…» off after a failure with no answer and lets the person retry', () => {
      open([report(1)]);
      press(rowButton(1, 'Descartar'));
      type('Motivo');
      confirm();
      expect(dialogButtons()[1].textContent).toContain('Enviando…');
      controller.expectOne(`${OPEN_REPORTS}/1/resolution`).error(new ProgressEvent('error'));
      settle();

      expect(operationError()).not.toBeNull();
      expect(dialogButtons()[1].textContent!.trim()).toBe('Descartar');

      confirm();
      controller.expectOne(`${OPEN_REPORTS}/1/resolution`).flush(apiOk({ ...report(1), status: 'DISMISSED' }));
      settle();

      expect(dialog()).toBeNull();
    });
  });

  it('moves the focus to the heading when the resolved report was the last one', () => {
    open([report(1)]);
    press(rowButton(1, 'Resolver'));
    type('Motivo');

    confirm();
    controller.expectOne(`${OPEN_REPORTS}/1/resolution`).flush(apiOk({ ...report(1), status: 'RESOLVED' }));
    settle();

    expect(document.activeElement).toBe(page().querySelector('h1'));
  });

  it('leaves no fixed result message on the page after an action', () => {
    open([report(1), report(2)]);
    press(rowButton(1, 'Resolver'));
    type('Motivo');
    confirm();
    controller.expectOne(`${OPEN_REPORTS}/1/resolution`).flush(apiOk({ ...report(1), status: 'RESOLVED' }));
    settle();

    expect(page().querySelector('.message')).toBeNull();
    expect(page().textContent).not.toContain('Reporte actualizado');
  });

  it('shows the target and category in Spanish instead of the technical identifiers', () => {
    open([
      report(1, { targetType: 'OFFER', targetId: 12, category: 'FALSE_INFORMATION' }),
      { ...userReport(2), targetId: 7, category: 'IMPERSONATION' },
    ]);

    const text = page().textContent ?? '';
    expect(text).toContain('Oferta #12 · Información falsa');
    expect(text).toContain('Usuario #7 · Suplantación');
    expect(text).not.toContain('FALSE_INFORMATION');
    expect(text).not.toContain('IMPERSONATION');
  });

  it('shows the offer title, its state and its author, and the account of a user report', () => {
    open([report(1), userReport(2)]);

    const text = page().textContent ?? '';
    expect(text).toContain('«Limpieza de hogares»');
    expect(text).toContain('Activa');
    expect(text).toContain('Autor: Dev Empresa');
    expect(text).toContain('Dev Completo');
  });

  it('links to the offer in the moderation panel with its state, except for states the panel cannot filter', () => {
    open([offerReport(1, 'ACTIVE'), offerReport(2, 'WITHDRAWN'), userReport(3)]);
    const component = fixture!.componentInstance;

    expect(component.moderationQuery(offerReport(1, 'HIDDEN'))).toEqual({ offerId: 9, status: 'HIDDEN' });
    expect(component.moderationQuery(offerReport(2, 'WITHDRAWN'))).toBeNull();
    expect(component.moderationQuery(userReport(3))).toBeNull();
    const links = Array.from(page().querySelectorAll('a')).filter((link) => link.textContent?.trim() === 'Ver oferta');
    expect(links.length).toBe(1);
    expect(links[0].getAttribute('href')).toContain('/admin/offers');
    expect(links[0].getAttribute('href')).toContain('offerId=9');
    expect(links[0].getAttribute('href')).toContain('status=ACTIVE');
  });

  it('offers only the actions that the state of the target admits', () => {
    const component = open([]).componentInstance;
    const actionsOf = (target: AdminReport) => component.actionsFor(target).map((option) => option.action);

    expect(actionsOf(offerReport(1, 'ACTIVE'))).toEqual(['HIDE', 'CLOSE']);
    expect(actionsOf(offerReport(2, 'PENDING_REVIEW'))).toEqual(['REJECT']);
    expect(actionsOf(offerReport(3, 'HIDDEN'))).toEqual(['CLOSE']);
    expect(actionsOf(offerReport(4, 'CLOSED'))).toEqual([]);
    expect(actionsOf(userReport(5))).toEqual(['SUSPEND']);
  });

  describe('loading', () => {
    it('shows a load failure on the page, not in a toast, and turns the loading off', () => {
      fixture = TestBed.createComponent(AdminReportsPageComponent);
      fixture.detectChanges();
      expect(fixture.componentInstance.loading()).toBe(true);

      controller
        .expectOne((r) => r.url === OPEN_REPORTS)
        .flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      fixture.detectChanges();

      expect(fixture.componentInstance.loading()).toBe(false);
      expect(page().querySelector('app-error-state')!.textContent).toContain('No fue posible cargar los reportes.');
      expect(toasts.toasts()).toEqual([]);
      expect(page().textContent).not.toContain('No hay reportes abiertos.');
    });

    it('reloads from the retry button after a failure', () => {
      fixture = TestBed.createComponent(AdminReportsPageComponent);
      fixture.detectChanges();
      controller
        .expectOne((r) => r.url === OPEN_REPORTS)
        .flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      fixture.detectChanges();

      (Array.from(page().querySelectorAll('button')).find((b) => b.textContent!.trim() === 'Reintentar') as HTMLButtonElement).click();
      controller.expectOne((r) => r.url === OPEN_REPORTS).flush(apiPage([report(1)]));
      fixture.detectChanges();

      expect(page().querySelector('app-error-state')).toBeNull();
      expect(fixture.componentInstance.reports().length).toBe(1);
    });
  });

  describe('the contact', () => {
    it('opens the contact, shows the phone with the notice that it was recorded and opens WhatsApp', () => {
      open([report(1)]);
      const component = fixture!.componentInstance;
      const opened = spyOn(window, 'open');

      component.openContact(report(1));
      expect(component.contactingReportId()).toBe(1);
      controller.expectOne(`${OPEN_REPORTS}/1/contact`).flush(apiOk(CONTACT));
      fixture!.detectChanges();

      expect(component.contactingReportId()).toBeNull();
      expect(component.contacts()[1]).toEqual(CONTACT);
      expect(opened).toHaveBeenCalledWith(CONTACT.whatsappUrl, '_blank', 'noopener,noreferrer');
      const text = page().textContent ?? '';
      expect(text).toContain('+573100000003');
      expect(text).toContain('Este acceso quedó registrado');
      expect(toasts.toasts()).toEqual([]);
    });

    it('leaves the contact button available and shows the error on the row when opening it fails', () => {
      open([report(1)]);
      const component = fixture!.componentInstance;
      const opened = spyOn(window, 'open');

      component.openContact(report(1));
      controller.expectOne(`${OPEN_REPORTS}/1/contact`).flush(
        apiError('REPORTED_OFFER_NOT_FOUND', 'La oferta reportada no existe.'), { status: 404, statusText: 'Not Found' },
      );
      fixture!.detectChanges();

      expect(component.contactingReportId()).toBeNull();
      expect(component.busy()).toBe(false);
      expect(component.contactErrors()[1]).toBe('La oferta reportada no existe.');
      expect(page().querySelector('.row-error')!.textContent).toContain('La oferta reportada no existe.');
      expect(component.contacts()[1]).toBeUndefined();
      expect(opened).not.toHaveBeenCalled();
    });
  });
});
