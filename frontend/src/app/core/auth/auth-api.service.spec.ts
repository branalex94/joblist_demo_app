import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiError, apiOk } from '../http/api-envelope.testing';
import { ApiFailure } from '../http/api-failure';
import { apiErrorInterceptor } from '../http/api-error.interceptor';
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

  it('sends the recovery request and confirmation and treats them as actions without a result', () => {
    const results: unknown[] = [];
    auth.startRecovery('+573001234567').subscribe((value) => results.push(value));
    auth.confirmRecovery({ phone: '+573001234567', code: '123456', newPassword: 'nueva-clave-segura' })
      .subscribe((value) => results.push(value));

    const start = controller.expectOne('http://localhost:8080/api/auth/recovery');
    expect(start.request.body).toEqual({ phone: '+573001234567' });
    start.flush(apiOk(null));
    const confirm = controller.expectOne('http://localhost:8080/api/auth/recovery/confirm');
    expect(confirm.request.body).toEqual({ phone: '+573001234567', code: '123456', newPassword: 'nueva-clave-segura' });
    confirm.flush(apiOk(null));

    expect(results).toEqual([null, null]);
  });

  it('fails the recovery confirmation with the stable code of an invalid or expired code', () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    const service = TestBed.inject(AuthApiService);
    const http = TestBed.inject(HttpTestingController);
    let failure: unknown;

    service.confirmRecovery({ phone: '+573001234567', code: '000000', newPassword: 'nueva-clave-segura' })
      .subscribe({ error: (error: unknown) => failure = error });
    http.expectOne('http://localhost:8080/api/auth/recovery/confirm')
      .flush(apiError('VERIFICATION_CODE_INVALID', 'El código de verificación es inválido o venció.'),
        { status: 400, statusText: 'Bad Request' });

    expect(failure instanceof ApiFailure).toBeTrue();
    expect((failure as ApiFailure).code).toBe('VERIFICATION_CODE_INVALID');
    expect((failure as ApiFailure).message).toBe('El código de verificación es inválido o venció.');
    http.verify();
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
