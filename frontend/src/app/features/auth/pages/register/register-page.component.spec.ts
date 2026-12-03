import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { ToastService } from '../../../../core/feedback/toast.service';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { RegisterPageComponent } from './register-page.component';

describe('RegisterPageComponent', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [RegisterPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
  });

  afterEach(() => {
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
    controller.verify();
  });

  const VERIFY = 'http://localhost:8080/api/auth/verify-phone';
  const RESEND = 'http://localhost:8080/api/auth/resend-verification';

  it('prevents invalid registration and reports field validation', () => {
    const fixture = TestBed.createComponent(RegisterPageComponent);
    const page = fixture.componentInstance;
    fixture.detectChanges();

    page.register();
    fixture.detectChanges();

    expect(page.form.invalid).toBeTrue();
    expect(page.form.controls.fullName.touched).toBeTrue();
    expect(page.form.controls.phone.touched).toBeTrue();
    controller.expectNone('http://localhost:8080/api/auth/register');
  });

  it('moves to phone verification after the API accepts registration', () => {
    const fixture = TestBed.createComponent(RegisterPageComponent);
    const page = fixture.componentInstance;
    page.form.setValue({ fullName: 'Ana Torres', phone: '+573001234567', password: 'very-strong-password', termsAccepted: true });
    fixture.detectChanges();

    page.register();
    expect(page.submitting()).toBeTrue();
    const request = controller.expectOne('http://localhost:8080/api/auth/register');
    request.flush(apiOk({ status: 'PENDING_VERIFICATION' }), { status: 201, statusText: 'Created' });
    fixture.detectChanges();

    expect(page.awaitingCode()).toBeTrue();
    expect(page.pendingPhone()).toBe('+573001234567');
    expect(page.submitting()).toBeFalse();
  });

  function awaitingCode() {
    const fixture = TestBed.createComponent(RegisterPageComponent);
    const page = fixture.componentInstance;
    page.awaitingCode.set(true);
    page.pendingPhone.set('+573001234567');
    page.codeForm.setValue({ code: '123456' });
    fixture.detectChanges();
    return { fixture, page };
  }

  it('tells the verified phone with a toast and goes to the login, where the toast is still there', () => {
    const { fixture, page } = awaitingCode();
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    page.verify();
    expect(page.submitting()).toBeTrue();
    controller.expectOne(VERIFY).flush(apiOk(null));
    fixture.detectChanges();

    expect(navigate).toHaveBeenCalledOnceWith(['/login']);
    expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Teléfono verificado. Ya puedes iniciar sesión.']]);
    expect(page.submitting()).toBeFalse();
    expect((fixture.nativeElement as HTMLElement).querySelector('.success-message')).toBeNull();
  });

  it('keeps the resend notice on the page as a status, without a toast, and clears it on the next send', () => {
    const { fixture, page } = awaitingCode();

    page.resend();
    controller.expectOne(RESEND).flush(apiOk(null));
    fixture.detectChanges();

    const notice = (fixture.nativeElement as HTMLElement).querySelector('.resend-notice');
    expect(notice?.textContent).toContain('Si puedes recibir otro código, te lo enviaremos en breve.');
    expect(notice?.getAttribute('role')).toBe('status');
    expect(toasts.toasts()).toEqual([]);

    page.verify();
    expect(page.resendNotice()).toBeNull();
    controller.expectOne(VERIFY).flush(apiError('VERIFICATION_CODE_INVALID', 'El código no es válido.'), { status: 400, statusText: 'Bad Request' });
  });

  it('shows an invalid code on the page, turns the indicator off and sends no toast and no navigation', () => {
    const { fixture, page } = awaitingCode();
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    page.verify();
    controller.expectOne(VERIFY).flush(apiError('VERIFICATION_CODE_INVALID', 'El código no es válido.'), { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('app-error-state')?.textContent).toContain('El código no es válido.');
    expect(page.submitting()).toBeFalse();
    expect(navigate).not.toHaveBeenCalled();
    expect(toasts.toasts()).toEqual([]);
  });

  it('turns the indicator off when the resend fails so the person can try again', () => {
    const { fixture, page } = awaitingCode();

    page.resend();
    controller.expectOne(RESEND).flush(apiError('RATE_LIMITED', 'Espera antes de pedir otro código.'), { status: 429, statusText: 'Too Many Requests' });
    fixture.detectChanges();

    expect(page.submitting()).toBeFalse();
    expect(page.errorMessage()).toBe('Espera antes de pedir otro código.');
    expect(page.resendNotice()).toBeNull();
  });
});
