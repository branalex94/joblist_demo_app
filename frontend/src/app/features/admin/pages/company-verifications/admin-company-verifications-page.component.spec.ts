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
});
