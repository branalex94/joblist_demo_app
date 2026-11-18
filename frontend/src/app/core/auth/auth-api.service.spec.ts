import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk } from '../http/api-envelope.testing';
import { AccountApiService } from './account-api.service';
import { AuthApiService } from './auth-api.service';

describe('AuthApiService and AccountApiService', () => {
  let auth: AuthApiService;
  let account: AccountApiService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    auth = TestBed.inject(AuthApiService);
    account = TestBed.inject(AccountApiService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('registers and reads only the account status from data', () => {
    let status: string | undefined;
    auth.register({ fullName: 'Ana Torres', phone: '+573001234567', password: 'very-strong-password', termsAccepted: true })
      .subscribe((value) => status = value.status);

    controller.expectOne('http://localhost:8080/api/auth/register')
      .flush(apiOk({ status: 'PENDING_VERIFICATION' }), { status: 201, statusText: 'Created' });

    expect(status).toBe('PENDING_VERIFICATION');
  });

  it('treats verification, resend and logout as actions without a result', () => {
    const results: unknown[] = [];
    auth.verifyPhone({ phone: '+573001234567', code: '123456' }).subscribe((value) => results.push(value));
    auth.resendVerification('+573001234567').subscribe((value) => results.push(value));
    auth.logout('refresh').subscribe((value) => results.push(value));

    controller.expectOne('http://localhost:8080/api/auth/verify-phone').flush(apiOk(null));
    controller.expectOne('http://localhost:8080/api/auth/resend-verification').flush(apiOk(null));
    controller.expectOne('http://localhost:8080/api/auth/logout').flush(apiOk(null));

    expect(results).toEqual([null, null, null]);
  });

  it('exposes the id and roles of the account from GET /me', () => {
    let roles: string[] | undefined;
    let id: number | undefined;
    account.getProfile().subscribe((value) => { roles = value.roles; id = value.id; });

    controller.expectOne('http://localhost:8080/api/me').flush(apiOk({
      id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER', 'ADMIN'],
    }));

    expect(id).toBe(42);
    expect(roles).toEqual(['USER', 'ADMIN']);
  });
});
