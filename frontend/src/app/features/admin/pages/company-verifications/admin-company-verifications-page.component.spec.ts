import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { CompanyVerificationResponse } from '../../../../core/auth/auth-api.service';
import { AdminCompanyVerificationsPageComponent } from './admin-company-verifications-page.component';

const BASE = 'http://localhost:8080/api/admin/company-verifications';
const request = (id: number): CompanyVerificationResponse => ({
  id, accountId: 40 + id, requesterName: `Solicitante ${id}`, companyName: `Empresa ${id}`, taxId: `90012${id}`, checkDigit: '7',
  status: 'PENDING', reviewReason: null, submittedAt: '2026-10-20T12:00:00Z', reviewedAt: null, reviewedBy: null,
});
const failure = (code: string) => ({ data: null, code, msg: 'x', details: [], timestamp: '2026-10-20T12:00:00Z', path: '/' });

describe('AdminCompanyVerificationsPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminCompanyVerificationsPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function open(items: CompanyVerificationResponse[]) {
    const fixture = TestBed.createComponent(AdminCompanyVerificationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${BASE}/pending`).flush(apiPage(items));
    fixture.detectChanges();
    return fixture;
  }

  it('lists the pending requests with company, tax id and requester, and no phone', () => {
    const fixture = open([request(1), request(2)]);
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';

    expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([1, 2]);
    expect(text).toContain('Empresa 1');
    expect(text).toContain('NIT o RUT 900121-7');
    expect(text).toContain('Solicitante: Solicitante 1');
    expect(text).not.toContain('+57');
  });

  it('shows the empty state when nothing is pending', () => {
    const fixture = open([]);

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('No hay solicitudes de verificación pendientes.');
  });

  it('approves without a reason and removes the request using the returned one', () => {
    const page = open([request(1), request(2)]).componentInstance;

    page.review(request(1), true);
    const call = controller.expectOne(`${BASE}/1`);
    expect(call.request.method).toBe('PATCH');
    expect(call.request.body).toEqual({ approved: true });
    call.flush(apiOk({ ...request(1), status: 'VERIFIED' }));

    expect(page.requests().map((item) => item.id)).toEqual([2]);
    expect(page.message()).toBe('Empresa aprobada.');
    expect(page.reviewingId()).toBeNull();
  });

  it('approves with a trimmed reason', () => {
    const page = open([request(1)]).componentInstance;

    page.setReason(1, '  NIT consultado en el RUES ');
    page.review(request(1), true);
    const call = controller.expectOne(`${BASE}/1`);
    expect(call.request.body).toEqual({ approved: true, reason: 'NIT consultado en el RUES' });
    call.flush(apiOk({ ...request(1), status: 'VERIFIED' }));
  });

  it('rejects with the reason of that request only', () => {
    const page = open([request(1), request(2)]).componentInstance;

    page.setReason(1, 'Otra solicitud');
    page.setReason(2, 'NIT no coincide');
    page.review(request(2), false);
    const call = controller.expectOne(`${BASE}/2`);
    expect(call.request.body).toEqual({ approved: false, reason: 'NIT no coincide' });
    call.flush(apiOk({ ...request(2), status: 'REJECTED', reviewReason: 'NIT no coincide' }));

    expect(page.requests().map((item) => item.id)).toEqual([1]);
    expect(page.reasonOf(1)).toBe('Otra solicitud');
    expect(page.message()).toBe('Solicitud rechazada.');
  });

  it('does not send a rejection with an empty or blank reason', () => {
    const page = open([request(1)]).componentInstance;

    page.setReason(1, '   ');
    page.review(request(1), false);

    controller.expectNone(`${BASE}/1`);
    expect(page.reasonMissingId()).toBe(1);
    expect(page.requests().length).toBe(1);
  });

  it('marks the reason field as required with a notice next to it when rejecting without a reason', () => {
    const fixture = open([request(1), request(2)]);
    const page = fixture.componentInstance;
    const root = fixture.nativeElement as HTMLElement;

    page.review(request(2), false);
    fixture.detectChanges();

    const fields = root.querySelectorAll<HTMLTextAreaElement>('textarea');
    expect(fields[1].classList).toContain('invalid');
    expect(fields[1].getAttribute('aria-invalid')).toBe('true');
    expect(fields[0].classList).not.toContain('invalid');
    const notice = root.querySelector('.field-error');
    expect(notice?.textContent).toContain('Escribe el motivo del rechazo.');
    expect(notice?.closest('article')?.textContent).toContain('Solicitante 2');
    expect(root.querySelectorAll('.field-error').length).toBe(1);

    page.setReason(2, 'NIT no coincide');
    fixture.detectChanges();
    expect(root.querySelector('.field-error')).toBeNull();
    expect(fields[1].classList).not.toContain('invalid');
  });

  it('does not require a reason to approve', () => {
    const fixture = open([request(1)]);

    fixture.componentInstance.review(request(1), true);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('.field-error')).toBeNull();
    controller.expectOne(`${BASE}/1`).flush(apiOk({ ...request(1), status: 'VERIFIED' }));
  });

  it('does not send a second decision while one is in progress', () => {
    const page = open([request(1), request(2)]).componentInstance;

    page.review(request(1), true);
    page.review(request(2), true);

    controller.expectOne(`${BASE}/1`);
    controller.expectNone(`${BASE}/2`);
  });

  for (const [status, code] of [[409, 'VERIFICATION_REQUEST_NOT_PENDING'], [404, 'VERIFICATION_REQUEST_NOT_FOUND']] as const) {
    it(`removes a request that the server answers with ${code}`, () => {
      const page = open([request(1), request(2)]).componentInstance;

      page.review(request(1), true);
      controller.expectOne(`${BASE}/1`).flush(failure(code), { status, statusText: 'Error' });

      expect(page.requests().map((item) => item.id)).toEqual([2]);
      expect(page.message()).toBe('La solicitud ya no está pendiente.');
      expect(page.reviewingId()).toBeNull();
    });
  }

  it('keeps the list and lets the user retry after another error', () => {
    const page = open([request(1)]).componentInstance;

    page.review(request(1), true);
    controller.expectOne(`${BASE}/1`).flush(failure('INTERNAL_ERROR'), { status: 500, statusText: 'Error' });

    expect(page.requests().length).toBe(1);
    expect(page.message()).toBe('No fue posible guardar la decisión.');
    expect(page.reviewingId()).toBeNull();
  });

  it('shows an error when the pending list cannot be loaded', () => {
    const fixture = TestBed.createComponent(AdminCompanyVerificationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${BASE}/pending`).flush(null, { status: 500, statusText: 'Error' });

    expect(fixture.componentInstance.message()).toBe('No fue posible cargar las solicitudes pendientes.');
    expect(fixture.componentInstance.loading()).toBeFalse();
  });

  // ---- empresas verificadas y revocación ----------------------------------------------------------------

  const verified = (id: number): CompanyVerificationResponse => ({
    ...request(id), status: 'VERIFIED', reviewedAt: '2026-10-21T12:00:00Z', reviewedBy: '9',
  });

  function openVerified(items: CompanyVerificationResponse[]) {
    const fixture = open([]);
    fixture.componentInstance.setFilter('VERIFIED');
    const call = controller.expectOne((r) => r.url === BASE);
    expect(call.request.params.get('status')).toBe('VERIFIED');
    call.flush(apiPage(items));
    fixture.detectChanges();
    return fixture;
  }
  const textOf = (fixture: { nativeElement: unknown }) => (fixture.nativeElement as HTMLElement).textContent ?? '';
  const buttonWith = (fixture: { nativeElement: unknown }, label: string) =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'))
      .find((item) => item.textContent?.includes(label));

  it('offers the pending and verified filters and starts on the pending ones', () => {
    const fixture = open([request(1)]);

    expect(fixture.componentInstance.filter()).toBe('PENDING');
    expect(buttonWith(fixture, 'Pendientes')?.getAttribute('aria-pressed')).toBe('true');
    expect(buttonWith(fixture, 'Verificadas')?.getAttribute('aria-pressed')).toBe('false');
  });

  it('lists the verified companies without the approve and reject actions', () => {
    const fixture = openVerified([verified(1), verified(2)]);

    expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([1, 2]);
    expect(textOf(fixture)).toContain('Empresa 1');
    expect(textOf(fixture)).toContain('Verificada el');
    expect(textOf(fixture)).not.toContain('+57');
    expect(buttonWith(fixture, 'Aprobar')).toBeUndefined();
    expect(buttonWith(fixture, 'Rechazar')).toBeUndefined();
    expect(buttonWith(fixture, 'Revocar verificación')).toBeDefined();
    expect(buttonWith(fixture, 'Verificadas')?.getAttribute('aria-pressed')).toBe('true');
  });

  it('shows its own empty state when no company is verified', () => {
    const fixture = openVerified([]);

    expect(textOf(fixture)).toContain('No hay empresas verificadas.');
  });

  it('shows an error when the verified companies cannot be loaded', () => {
    const fixture = open([]);
    fixture.componentInstance.setFilter('VERIFIED');
    controller.expectOne((r) => r.url === BASE).flush(null, { status: 500, statusText: 'Error' });

    expect(fixture.componentInstance.message()).toBe('No fue posible cargar las empresas verificadas.');
    expect(fixture.componentInstance.loading()).toBeFalse();
  });

  it('goes back to the pending requests and clears what was typed', () => {
    const fixture = openVerified([verified(1)]);
    fixture.componentInstance.setReason(1, 'texto');

    fixture.componentInstance.setFilter('PENDING');
    controller.expectOne((r) => r.url === `${BASE}/pending`).flush(apiPage([request(2)]));

    expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([2]);
    expect(fixture.componentInstance.reasonOf(1)).toBe('');
  });

  it('does not change the filter while loading', () => {
    const fixture = open([]);
    fixture.componentInstance.setFilter('VERIFIED');
    const pendingLoad = controller.expectOne((r) => r.url === BASE);

    fixture.componentInstance.setFilter('PENDING');

    controller.expectNone((r) => r.url === `${BASE}/pending`);
    expect(fixture.componentInstance.filter()).toBe('VERIFIED');
    pendingLoad.flush(apiPage([]));
  });

  it('asks for the reason, marks the field, focuses it and sends nothing when revoking without one', () => {
    const fixture = openVerified([verified(1)]);
    const page = fixture.componentInstance;

    for (const typed of ['', '   ']) {
      page.setReason(1, typed);
      page.askToRevoke(verified(1));
      fixture.detectChanges();

      expect(page.reasonMissingId()).toBe(1);
      expect(page.confirmingId()).toBeNull();
      expect((fixture.nativeElement as HTMLElement).querySelector('.field-error')?.textContent)
        .toContain('Escribe el motivo de la revocación.');
      expect((fixture.nativeElement as HTMLElement).querySelector('textarea')?.getAttribute('aria-invalid')).toBe('true');
    }
    controller.expectNone(`${BASE}/1/revocation`);
  });

  it('asks for confirmation explaining the effect before sending anything', () => {
    const fixture = openVerified([verified(1)]);
    const page = fixture.componentInstance;
    page.setReason(1, 'NIT falso');

    page.askToRevoke(verified(1));
    fixture.detectChanges();

    expect(page.confirmingId()).toBe(1);
    expect(textOf(fixture)).toContain('perderá el rol de empresa');
    expect(textOf(fixture)).toContain('ofertas de empleo activas quedarán');
    expect(buttonWith(fixture, 'Confirmar revocación')).toBeDefined();
    controller.expectNone(`${BASE}/1/revocation`);
  });

  it('cancels the confirmation without sending anything', () => {
    const fixture = openVerified([verified(1)]);
    const page = fixture.componentInstance;
    page.setReason(1, 'NIT falso');
    page.askToRevoke(verified(1));

    page.cancelRevoke();

    expect(page.confirmingId()).toBeNull();
    controller.expectNone(`${BASE}/1/revocation`);
  });

  it('revokes with the trimmed reason and removes the company from the list', () => {
    const fixture = openVerified([verified(1), verified(2)]);
    const page = fixture.componentInstance;
    page.setReason(1, '  NIT falso  ');
    page.askToRevoke(verified(1));

    page.confirmRevoke(verified(1));
    const call = controller.expectOne(`${BASE}/1/revocation`);
    expect(call.request.method).toBe('PATCH');
    expect(call.request.body).toEqual({ reason: 'NIT falso' });
    expect(page.revokingId()).toBe(1);
    call.flush(apiOk({ ...verified(1), status: 'REVOKED', reviewReason: 'NIT falso' }));

    expect(page.requests().map((item) => item.id)).toEqual([2]);
    expect(page.message()).toBe('Verificación revocada.');
    expect(page.revokingId()).toBeNull();
    expect(page.confirmingId()).toBeNull();
  });

  it('does not send a second revocation while one is in progress', () => {
    const page = openVerified([verified(1), verified(2)]).componentInstance;
    page.setReason(1, 'NIT falso');
    page.setReason(2, 'NIT falso');
    page.confirmRevoke(verified(1));

    page.confirmRevoke(verified(2));
    page.askToRevoke(verified(2));

    const first = controller.expectOne(`${BASE}/1/revocation`);
    controller.expectNone(`${BASE}/2/revocation`);
    first.flush(apiOk({ ...verified(1), status: 'REVOKED' }));
  });

  for (const [status, code] of [[409, 'VERIFICATION_NOT_REVOCABLE'], [404, 'VERIFICATION_REQUEST_NOT_FOUND']] as const) {
    it(`explains and removes a company that the server answers with ${code}`, () => {
      const page = openVerified([verified(1), verified(2)]).componentInstance;
      page.setReason(1, 'NIT falso');

      page.confirmRevoke(verified(1));
      controller.expectOne(`${BASE}/1/revocation`).flush(failure(code), { status, statusText: 'Error' });

      expect(page.requests().map((item) => item.id)).toEqual([2]);
      expect(page.message()).toBe('La verificación ya no estaba vigente.');
      expect(page.revokingId()).toBeNull();
    });
  }

  it('keeps the list, shows the error next to the action and lets the user retry after another error', () => {
    const fixture = openVerified([verified(1)]);
    const page = fixture.componentInstance;
    page.setReason(1, 'NIT falso');
    page.askToRevoke(verified(1));

    page.confirmRevoke(verified(1));
    controller.expectOne(`${BASE}/1/revocation`).flush(failure('INTERNAL_ERROR'), { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(page.requests().length).toBe(1);
    expect(page.revokingId()).toBeNull();
    expect(page.revokeError()?.id).toBe(1);
    expect((fixture.nativeElement as HTMLElement).querySelector('.decision .field-error')).not.toBeNull();
    expect(buttonWith(fixture, 'Revocar verificación')?.disabled).toBeFalse();

    page.askToRevoke(verified(1));
    page.confirmRevoke(verified(1));
    controller.expectOne(`${BASE}/1/revocation`).flush(apiOk({ ...verified(1), status: 'REVOKED' }));
    expect(page.requests().length).toBe(0);
  });

  it('turns the actions off while a revocation is in progress', () => {
    const fixture = openVerified([verified(1)]);
    const page = fixture.componentInstance;
    page.setReason(1, 'NIT falso');
    page.askToRevoke(verified(1));
    page.confirmRevoke(verified(1));
    fixture.detectChanges();

    expect(buttonWith(fixture, 'Revocando')?.disabled).toBeTrue();
    expect(buttonWith(fixture, 'Cancelar')?.disabled).toBeTrue();
    expect((fixture.nativeElement as HTMLElement).querySelector('textarea')?.disabled).toBeTrue();
    controller.expectOne(`${BASE}/1/revocation`).flush(apiOk({ ...verified(1), status: 'REVOKED' }));
  });
});
