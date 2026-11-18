import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk, apiPage } from '../http/api-envelope.testing';
import { AdminAccount, AdminApiService, AdminCategory } from './admin-api.service';

const ACCOUNT: AdminAccount = {
  id: 5, fullName: 'Luis Rojas', phone: '+573007654321', phoneVerified: true, status: 'SUSPENDED',
  roles: ['USER'], suspendedUntil: null, suspensionReason: 'Reportes acumulados',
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

  it('returns the updated account from a state action', () => {
    let result: AdminAccount | undefined;
    service.suspendAccount(5, 'Reportes acumulados').subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/admin/accounts/5/suspension');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ suspendedUntil: null, reason: 'Reportes acumulados' });
    request.flush(apiOk(ACCOUNT));

    expect(result?.status).toBe('SUSPENDED');
  });

  it('returns the updated category from deactivate', () => {
    let result: AdminCategory | undefined;
    service.deactivateCategory(3).subscribe((value) => result = value);

    controller.expectOne('http://localhost:8080/api/admin/categories/3/deactivate')
      .flush(apiOk({ id: 3, name: 'Comercio', active: false }));

    expect(result).toEqual({ id: 3, name: 'Comercio', active: false });
  });
});
