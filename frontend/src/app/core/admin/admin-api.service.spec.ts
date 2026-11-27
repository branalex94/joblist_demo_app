import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk, apiPage } from '../http/api-envelope.testing';
import { AdminAccount, AdminAction, AdminApiService, AdminCategory, AdminOffer, AdminReport, ReportContact } from './admin-api.service';
import { CompanyVerificationResponse } from '../auth/auth-api.service';

const ACCOUNT: AdminAccount = {
  id: 5, fullName: 'Luis Rojas', phone: '+573007654321', phoneVerified: true, status: 'SUSPENDED',
  roles: ['USER'], suspendedUntil: null, suspensionReason: 'Reportes acumulados', warningCount: 2,
};

describe('AdminApiService', () => {
  let service: AdminApiService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(AdminApiService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('lists every account across pages through the paginated endpoint', () => {
    let result: AdminAccount[] | undefined;
    service.accounts().subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/accounts');
    expect(request.request.params.get('size')).toBe('100');
    request.flush(apiPage([ACCOUNT]));

    expect(result).toEqual([ACCOUNT]);
  });

  it('lists the offers of a status across pages, newest first outside the pending queue', () => {
    let result: AdminOffer[] | undefined;
    service.offers('ACTIVE').subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/offers');
    expect(request.request.params.get('status')).toBe('ACTIVE');
    expect(request.request.params.get('sort')).toBe('createdAt,desc');
    expect(request.request.params.get('size')).toBe('100');
    request.flush(apiPage([{ id: 3 } as AdminOffer]));

    expect(result?.map((offer) => offer.id)).toEqual([3]);
  });

  it('asks for the pending queue in the default order, oldest first', () => {
    service.offers('PENDING_REVIEW').subscribe();

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/offers');
    expect(request.request.params.get('status')).toBe('PENDING_REVIEW');
    expect(request.request.params.has('sort')).toBeFalse();
    request.flush(apiPage([]));
  });

  it('applies a moderation action with its reason and returns the updated offer', () => {
    let result: AdminOffer | undefined;
    service.moderateOffer(9, 'HIDE', 'Contenido dudoso').subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/admin/offers/9/moderation?action=HIDE');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ reason: 'Contenido dudoso' });
    request.flush(apiOk({ id: 9, status: 'HIDDEN' } as AdminOffer));

    expect(result?.status).toBe('HIDDEN');
  });

  it('resolves a report without an action using only the decision and the reason', () => {
    let result: AdminReport | undefined;
    service.resolveReport(3, 'DISMISS', 'Sin evidencia').subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/admin/reports/3/resolution');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ decision: 'DISMISS', reason: 'Sin evidencia' });
    request.flush(apiOk({ id: 3, status: 'DISMISSED' } as AdminReport));

    expect(result?.status).toBe('DISMISSED');
  });

  it('resolves a report with an offer action and with a temporary or permanent suspension', () => {
    service.resolveReport(3, 'RESOLVE', 'Información falsa', 'HIDE').subscribe();
    const hide = controller.expectOne('http://localhost:8080/api/admin/reports/3/resolution');
    expect(hide.request.body).toEqual({ decision: 'RESOLVE', reason: 'Información falsa', action: 'HIDE' });
    hide.flush(apiOk({ id: 3, status: 'RESOLVED' } as AdminReport));

    service.resolveReport(4, 'RESOLVE', 'Acoso', 'SUSPEND', '2026-12-01T00:00:00.000Z').subscribe();
    const temporary = controller.expectOne('http://localhost:8080/api/admin/reports/4/resolution');
    expect(temporary.request.body).toEqual({
      decision: 'RESOLVE', reason: 'Acoso', action: 'SUSPEND', suspendedUntil: '2026-12-01T00:00:00.000Z',
    });
    temporary.flush(apiOk({ id: 4, status: 'RESOLVED' } as AdminReport));

    service.resolveReport(5, 'RESOLVE', 'Reincidente', 'SUSPEND').subscribe();
    const permanent = controller.expectOne('http://localhost:8080/api/admin/reports/5/resolution');
    expect(permanent.request.body).toEqual({ decision: 'RESOLVE', reason: 'Reincidente', action: 'SUSPEND', suspendedUntil: null });
    permanent.flush(apiOk({ id: 5, status: 'RESOLVED' } as AdminReport));
  });

  it('opens the contact of a report through its own endpoint', () => {
    let result: ReportContact | undefined;
    service.reportContact(3).subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/admin/reports/3/contact');
    expect(request.request.method).toBe('GET');
    request.flush(apiOk({ accountId: 8, accountName: 'Dev Empresa', phone: '+573100000003', whatsappUrl: 'https://wa.me/573100000003' }));

    expect(result?.phone).toBe('+573100000003');
  });

  it('keeps the warning count of each account when listing', () => {
    let result: AdminAccount[] | undefined;
    service.accounts().subscribe((value) => result = value);

    controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/accounts').flush(apiPage([ACCOUNT]));

    expect(result?.[0].warningCount).toBe(2);
  });

  it('warns an account with a POST that carries the reason and returns the registered action', () => {
    let result: AdminAction | undefined;
    service.warnAccount(5, 'Lenguaje ofensivo').subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/admin/accounts/5/warnings');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ reason: 'Lenguaje ofensivo' });
    request.flush(apiOk({
      id: 901, actorId: '7', targetType: 'USER', targetId: 5, action: 'WARN', reason: 'Lenguaje ofensivo',
      createdAt: '2026-11-27T12:00:00Z',
    }), { status: 201, statusText: 'Created' });

    expect(result).toEqual({
      id: 901, actorId: '7', targetType: 'USER', targetId: 5, action: 'WARN', reason: 'Lenguaje ofensivo',
      createdAt: '2026-11-27T12:00:00Z',
    });
  });

  it('returns the updated account from a state action', () => {
    let result: AdminAccount | undefined;
    service.suspendAccount(5, 'Reportes acumulados').subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/admin/accounts/5/suspension');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ suspendedUntil: null, reason: 'Reportes acumulados' });
    request.flush(apiOk(ACCOUNT));

    expect(result?.status).toBe('SUSPENDED');
  });

  const VERIFICATION: CompanyVerificationResponse = {
    id: 8, accountId: 42, requesterName: 'Ana Torres', companyName: 'Comercial del Valle', taxId: '900123456', checkDigit: '7',
    status: 'PENDING', reviewReason: null, submittedAt: '2026-10-20T12:00:00Z', reviewedAt: null, reviewedBy: null,
  };

  it('lists every pending company verification through the paginated endpoint', () => {
    let result: CompanyVerificationResponse[] | undefined;
    service.pendingCompanyVerifications().subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/company-verifications/pending');
    expect(request.request.params.get('size')).toBe('100');
    request.flush(apiPage([VERIFICATION]));

    expect(result).toEqual([VERIFICATION]);
  });

  it('lists every company verification of a status through the paginated endpoint', () => {
    let result: CompanyVerificationResponse[] | undefined;
    service.companyVerifications('VERIFIED').subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/company-verifications');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('status')).toBe('VERIFIED');
    expect(request.request.params.get('size')).toBe('100');
    request.flush(apiPage([{ ...VERIFICATION, status: 'VERIFIED' }]));

    expect(result).toEqual([{ ...VERIFICATION, status: 'VERIFIED' }]);
  });

  it('revokes a company verification with its reason and returns the revoked request', () => {
    let result: CompanyVerificationResponse | undefined;
    service.revokeCompanyVerification(8, 'El NIT resultó falso').subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/admin/company-verifications/8/revocation');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ reason: 'El NIT resultó falso' });
    request.flush(apiOk({ ...VERIFICATION, status: 'REVOKED', reviewReason: 'El NIT resultó falso' }));

    expect(result?.status).toBe('REVOKED');
    expect(result?.reviewReason).toBe('El NIT resultó falso');
  });

  it('reviews a company verification with a reason and returns the updated request', () => {
    let result: CompanyVerificationResponse | undefined;
    service.reviewCompanyVerification(8, false, 'Adjunta datos legibles').subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/admin/company-verifications/8');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ approved: false, reason: 'Adjunta datos legibles' });
    request.flush(apiOk({ ...VERIFICATION, status: 'REJECTED', reviewReason: 'Adjunta datos legibles' }));

    expect(result?.status).toBe('REJECTED');
  });

  it('omits the reason from an approval that has none', () => {
    service.reviewCompanyVerification(8, true).subscribe();

    const request = controller.expectOne('http://localhost:8080/api/admin/company-verifications/8');
    expect(request.request.body).toEqual({ approved: true });
    request.flush(apiOk({ ...VERIFICATION, status: 'VERIFIED' }));
  });

  it('returns the updated category from deactivate', () => {
    let result: AdminCategory | undefined;
    service.deactivateCategory(3).subscribe((value) => result = value);

    controller.expectOne('http://localhost:8080/api/admin/categories/3/deactivate')
      .flush(apiOk({ id: 3, name: 'Comercio', active: false }));

    expect(result).toEqual({ id: 3, name: 'Comercio', active: false });
  });
});
