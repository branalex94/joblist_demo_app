import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { AdminAccount } from '../../../../core/admin/admin-api.service';
import { AdminUsersPageComponent } from './admin-users-page.component';

const account = (id: number, status = 'ACTIVE'): AdminAccount => ({
  id, fullName: `Cuenta ${id}`, phone: `+57300000000${id}`, phoneVerified: true, status, roles: ['USER'],
  suspendedUntil: null, suspensionReason: null,
});

describe('AdminUsersPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminUsersPageComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('replaces the account with the one returned by the action, without reloading the list', () => {
    const fixture = TestBed.createComponent(AdminUsersPageComponent);
    const page = fixture.componentInstance;
    fixture.detectChanges();
    controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/accounts').flush(apiPage([account(1), account(2)]));

    page.reason.set('Reportes acumulados');
    page.action(account(2), true);
    const suspension = controller.expectOne('http://localhost:8080/api/admin/accounts/2/suspension');
    suspension.flush(apiOk({ ...account(2, 'SUSPENDED'), suspensionReason: 'Reportes acumulados' }));

    expect(page.accounts().map((item) => [item.id, item.status])).toEqual([[1, 'ACTIVE'], [2, 'SUSPENDED']]);
    expect(page.message()).toBe('Cuenta actualizada.');
  });
});
