import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { AdminReport, ReportContact } from '../../../../core/admin/admin-api.service';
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

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminReportsPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
      ],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function open(reports: AdminReport[]) {
    const fixture = TestBed.createComponent(AdminReportsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === OPEN_REPORTS).flush(apiPage(reports));
    fixture.detectChanges();
    return fixture;
  }

  it('removes a resolved report from the open list using the returned report', () => {
    const fixture = open([report(1), report(2)]);
    const page = fixture.componentInstance;

    page.reason.set('Confirmado');
    page.resolve(report(1), 'RESOLVE');
    const resolution = controller.expectOne(`${OPEN_REPORTS}/1/resolution`);
    expect(resolution.request.body).toEqual({ decision: 'RESOLVE', reason: 'Confirmado' });
    resolution.flush(apiOk({ ...report(1), status: 'RESOLVED' }));

    expect(page.reports().map((item) => item.id)).toEqual([2]);
    expect(page.message()).toBe('Reporte actualizado.');
  });

  it('shows the target and category in Spanish instead of the technical identifiers', () => {
    const fixture = open([
      report(1, { targetType: 'OFFER', targetId: 12, category: 'FALSE_INFORMATION' }),
      { ...userReport(2), targetId: 7, category: 'IMPERSONATION' },
    ]);

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Oferta #12 · Información falsa');
    expect(text).toContain('Usuario #7 · Suplantación');
    expect(text).not.toContain('FALSE_INFORMATION');
    expect(text).not.toContain('IMPERSONATION');
  });

  it('shows the offer title, its state and its author, and the account of a user report', () => {
    const fixture = open([report(1), userReport(2)]);

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('«Limpieza de hogares»');
    expect(text).toContain('Activa');
    expect(text).toContain('Autor: Dev Empresa');
    expect(text).toContain('Dev Completo');
  });

  it('links to the offer in the moderation panel with its state, except for states the panel cannot filter', () => {
    const fixture = open([offerReport(1, 'ACTIVE'), offerReport(2, 'WITHDRAWN'), userReport(3)]);
    const page = fixture.componentInstance;

    expect(page.moderationQuery(offerReport(1, 'HIDDEN'))).toEqual({ offerId: 9, status: 'HIDDEN' });
    expect(page.moderationQuery(offerReport(2, 'WITHDRAWN'))).toBeNull();
    expect(page.moderationQuery(userReport(3))).toBeNull();
    const links = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('a')).filter(
      (link) => link.textContent?.trim() === 'Ver oferta',
    );
    expect(links.length).toBe(1);
    expect(links[0].getAttribute('href')).toContain('/admin/offers');
    expect(links[0].getAttribute('href')).toContain('offerId=9');
    expect(links[0].getAttribute('href')).toContain('status=ACTIVE');
  });

  it('offers only the actions that the state of the target admits', () => {
    const page = open([]).componentInstance;
    const actionsOf = (target: AdminReport) => page.actionsFor(target).map((option) => option.action);

    expect(actionsOf(offerReport(1, 'ACTIVE'))).toEqual(['HIDE', 'CLOSE']);
    expect(actionsOf(offerReport(2, 'PENDING_REVIEW'))).toEqual(['REJECT']);
    expect(actionsOf(offerReport(3, 'HIDDEN'))).toEqual(['CLOSE']);
    expect(actionsOf(offerReport(4, 'CLOSED'))).toEqual([]);
    expect(actionsOf(userReport(5))).toEqual(['SUSPEND']);
    expect(page.actionsFor(offerReport(1, 'ACTIVE')).map((option) => option.label)).toEqual([
      'Ocultar la oferta',
      'Cerrar la oferta',
    ]);
  });

  it('sends the chosen action with the resolution and never sends one with a dismissal', () => {
    const fixture = open([report(1), report(2)]);
    const page = fixture.componentInstance;
    page.reason.set('Información falsa confirmada');

    page.selectAction(report(1), 'HIDE');
    page.resolve(report(1), 'RESOLVE');
    const hide = controller.expectOne(`${OPEN_REPORTS}/1/resolution`);
    expect(hide.request.body).toEqual({ decision: 'RESOLVE', reason: 'Información falsa confirmada', action: 'HIDE' });
    hide.flush(apiOk({ ...report(1), status: 'RESOLVED' }));

    page.reason.set('Sin evidencia');
    page.selectAction(report(2), 'CLOSE');
    page.resolve(report(2), 'DISMISS');
    const dismissal = controller.expectOne(`${OPEN_REPORTS}/2/resolution`);
    expect(dismissal.request.body).toEqual({ decision: 'DISMISS', reason: 'Sin evidencia' });
    dismissal.flush(apiOk({ ...report(2), status: 'DISMISSED' }));
  });

  it('ignores an action that the target does not admit', () => {
    const page = open([report(1)]).componentInstance;

    page.selectAction(report(1), 'SUSPEND');

    expect(page.selectedAction(report(1))).toBe('');
  });

  it('suspends an account until the chosen date, or permanently without one', () => {
    const page = open([userReport(1), userReport(2)]).componentInstance;
    page.reason.set('Acoso confirmado');

    page.selectAction(userReport(1), 'SUSPEND');
    page.setSuspensionEnd(userReport(1), '2099-01-02T10:00');
    page.resolve(userReport(1), 'RESOLVE');
    const temporary = controller.expectOne(`${OPEN_REPORTS}/1/resolution`);
    expect(temporary.request.body).toEqual({
      decision: 'RESOLVE', reason: 'Acoso confirmado', action: 'SUSPEND',
      suspendedUntil: new Date('2099-01-02T10:00').toISOString(),
    });
    temporary.flush(apiOk({ ...userReport(1), status: 'RESOLVED' }));

    page.reason.set('Reincidente');
    page.selectAction(userReport(2), 'SUSPEND');
    page.resolve(userReport(2), 'RESOLVE');
    const permanent = controller.expectOne(`${OPEN_REPORTS}/2/resolution`);
    expect(permanent.request.body).toEqual({
      decision: 'RESOLVE', reason: 'Reincidente', action: 'SUSPEND', suspendedUntil: null,
    });
    permanent.flush(apiOk({ ...userReport(2), status: 'RESOLVED' }));
  });

  it('asks for the reason under its field and does not call the server without it', () => {
    const fixture = open([report(1)]);
    const page = fixture.componentInstance;

    page.resolve(report(1), 'RESOLVE');
    fixture.detectChanges();

    expect(page.reasonError()).toBe('Escribe el motivo de resolución.');
    expect((fixture.nativeElement as HTMLElement).querySelector('.field-error')?.textContent).toContain('motivo');
  });

  it('keeps the report in the list and shows the server error on its row when the action fails', () => {
    const fixture = open([report(1)]);
    const page = fixture.componentInstance;
    page.reason.set('Información falsa');
    page.selectAction(report(1), 'HIDE');

    page.resolve(report(1), 'RESOLVE');
    expect(page.resolvingReportId()).toBe(1);
    controller.expectOne(`${OPEN_REPORTS}/1/resolution`).flush(
      apiError('OFFER_STATE_INVALID', 'El estado de la oferta no permite esta acción.'),
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(page.resolvingReportId()).toBeNull();
    expect(page.reports().map((item) => item.id)).toEqual([1]);
    expect(page.rowErrors()[1]).toBe('El estado de la oferta no permite esta acción.');
    expect((fixture.nativeElement as HTMLElement).querySelector('.row-error')?.textContent).toContain(
      'no permite esta acción',
    );
  });

  it('turns the loading indicator off when loading the reports fails', () => {
    const fixture = TestBed.createComponent(AdminReportsPageComponent);
    const page = fixture.componentInstance;
    fixture.detectChanges();
    expect(page.loading()).toBe(true);

    controller
      .expectOne((r) => r.url === OPEN_REPORTS)
      .flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });

    expect(page.loading()).toBe(false);
    expect(page.message()).toBe('No fue posible cargar los reportes.');
  });

  it('makes the actions available again when resolving a report fails without a readable error', () => {
    const page = open([report(1)]).componentInstance;

    page.reason.set('Confirmado');
    page.resolve(report(1), 'DISMISS');
    expect(page.resolvingReportId()).toBe(1);
    controller
      .expectOne(`${OPEN_REPORTS}/1/resolution`)
      .flush(apiError('REPORT_NOT_OPEN', 'Cerrado'), { status: 409, statusText: 'Conflict' });

    expect(page.resolvingReportId()).toBeNull();
    expect(page.busy()).toBe(false);
    expect(page.rowErrors()[1]).toBe('Cerrado');
    expect(page.reports().map((item) => item.id)).toEqual([1]);
  });

  it('opens the contact, shows the phone with the notice that it was recorded and opens WhatsApp', () => {
    const fixture = open([report(1)]);
    const page = fixture.componentInstance;
    const opened = spyOn(window, 'open');

    page.openContact(report(1));
    expect(page.contactingReportId()).toBe(1);
    controller.expectOne(`${OPEN_REPORTS}/1/contact`).flush(apiOk(CONTACT));
    fixture.detectChanges();

    expect(page.contactingReportId()).toBeNull();
    expect(page.contacts()[1]).toEqual(CONTACT);
    expect(opened).toHaveBeenCalledWith(CONTACT.whatsappUrl, '_blank', 'noopener,noreferrer');
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('+573100000003');
    expect(text).toContain('Este acceso quedó registrado');
  });

  it('leaves the contact button available and shows the error on the row when opening it fails', () => {
    const fixture = open([report(1)]);
    const page = fixture.componentInstance;
    const opened = spyOn(window, 'open');

    page.openContact(report(1));
    controller.expectOne(`${OPEN_REPORTS}/1/contact`).flush(
      apiError('REPORTED_OFFER_NOT_FOUND', 'La oferta reportada no existe.'), { status: 404, statusText: 'Not Found' },
    );
    fixture.detectChanges();

    expect(page.contactingReportId()).toBeNull();
    expect(page.busy()).toBe(false);
    expect(page.rowErrors()[1]).toBe('La oferta reportada no existe.');
    expect(page.contacts()[1]).toBeUndefined();
    expect(opened).not.toHaveBeenCalled();
  });
});
