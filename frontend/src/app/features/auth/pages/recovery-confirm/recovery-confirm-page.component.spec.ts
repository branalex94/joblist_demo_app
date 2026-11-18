import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { RECOVERY_GENERIC_MESSAGE } from '../../recovery.constants';
import { RecoveryConfirmPageComponent } from './recovery-confirm-page.component';

describe('RecoveryConfirmPageComponent', () => {
  const startUrl = 'http://localhost:8080/api/auth/recovery';
  const confirmUrl = 'http://localhost:8080/api/auth/recovery/confirm';
  const filled = { phone: '+573001234567', code: '123456', newPassword: 'nueva-clave-segura', confirmPassword: 'nueva-clave-segura' };
  let controller: HttpTestingController;
  let router: Router;
  let previousState: unknown;

  function arriveWith(state: unknown): void {
    history.replaceState(state, '');
  }

  function create(): ComponentFixture<RecoveryConfirmPageComponent> {
    const fixture = TestBed.createComponent(RecoveryConfirmPageComponent);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    previousState = history.state;
    TestBed.configureTestingModule({
      imports: [RecoveryConfirmPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    spyOn(router, 'navigate').and.resolveTo(true);
  });

  afterEach(() => {
    controller.verify();
    history.replaceState(previousState, '');
  });

  it('shows the phone from the request screen, editable, and keeps it out of the URL', () => {
    arriveWith({ phone: '+573001234567', fromRequest: true });
    const fixture = create();
    const phone = fixture.nativeElement.querySelector('#phone') as HTMLInputElement;

    expect(phone.value).toBe('+573001234567');
    expect(phone.disabled).toBeFalse();
    expect(location.href).not.toContain('573001234567');
    fixture.destroy();
  });

  it('opens directly with an empty editable phone and no resend wait', () => {
    arriveWith(null);
    const fixture = create();
    const page = fixture.componentInstance;

    expect(page.form.controls.phone.value).toBe('');
    expect(page.secondsToResend()).toBe(0);
    const resend = fixture.nativeElement.querySelectorAll('app-button button')[1] as HTMLButtonElement;
    expect(resend.disabled).toBeFalse();
  });

  it('marks every invalid field and does not call the API', () => {
    arriveWith(null);
    const fixture = create();
    const page = fixture.componentInstance;
    page.form.setValue({ phone: '123', code: '12', newPassword: 'corta', confirmPassword: '' });

    page.submit();
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Ingresa un teléfono válido.');
    expect(text).toContain('Ingresa los seis dígitos.');
    expect(text).toContain('Usa entre 12 y 72 caracteres.');
    controller.expectNone(confirmUrl);
  });

  it('rejects a new password longer than 72 characters without calling the API', () => {
    arriveWith(null);
    const fixture = create();
    const long = 'a'.repeat(73);
    fixture.componentInstance.form.setValue({ ...filled, newPassword: long, confirmPassword: long });

    fixture.componentInstance.submit();

    expect(fixture.componentInstance.form.controls.newPassword.hasError('maxlength')).toBeTrue();
    controller.expectNone(confirmUrl);
  });

  it('does not send a confirmation that does not match the new password', () => {
    arriveWith(null);
    const fixture = create();
    const page = fixture.componentInstance;
    page.form.setValue({ ...filled, confirmPassword: 'otra-clave-distinta' });

    page.submit();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Las contraseñas no coinciden.');
    controller.expectNone(confirmUrl);
  });

  it('confirms with only phone, code and new password, then goes to the login with the success state', () => {
    arriveWith(null);
    const fixture = create();
    fixture.componentInstance.form.setValue(filled);

    fixture.componentInstance.submit();
    const request = controller.expectOne(confirmUrl);
    expect(request.request.body).toEqual({ phone: '+573001234567', code: '123456', newPassword: 'nueva-clave-segura' });
    request.flush(apiOk(null));

    expect(router.navigate).toHaveBeenCalledWith(['/login'], { state: { passwordRecovered: true } });
  });

  it('disables every field and shows a contextual loading state while confirming', () => {
    arriveWith(null);
    const fixture = create();
    fixture.componentInstance.form.setValue(filled);

    fixture.componentInstance.submit();
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelector('form')?.getAttribute('aria-busy')).toBe('true');
    element.querySelectorAll('input').forEach((input) => expect(input.disabled).toBeTrue());
    expect(element.querySelector('app-loading-state')?.textContent).toContain('Cambiando tu contraseña');
    controller.expectOne(confirmUrl).flush(apiOk(null));
  });

  it('keeps the phone and the new password and clears only the code on an invalid or expired code', () => {
    arriveWith(null);
    const fixture = create();
    const page = fixture.componentInstance;
    page.form.setValue(filled);

    page.submit();
    controller.expectOne(confirmUrl).flush(
      apiError('VERIFICATION_CODE_INVALID', 'El código de verificación es inválido o venció.'),
      { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('El código de verificación es inválido o venció.');
    expect(fixture.nativeElement.textContent).toContain('Pide otro código');
    expect(page.form.controls.phone.value).toBe('+573001234567');
    expect(page.form.controls.newPassword.value).toBe('nueva-clave-segura');
    expect(page.form.controls.confirmPassword.value).toBe('nueva-clave-segura');
    expect(page.form.controls.code.value).toBe('');
    expect(page.submitting()).toBeFalse();
    expect(router.navigate).not.toHaveBeenCalled();
  });

  it('shows any other service error without blocking the screen', () => {
    arriveWith(null);
    const fixture = create();
    fixture.componentInstance.form.setValue(filled);

    fixture.componentInstance.submit();
    controller.expectOne(confirmUrl).flush(apiError('INTERNAL_ERROR', 'Ocurrió un error inesperado.'),
      { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Ocurrió un error inesperado.');
    expect(fixture.componentInstance.form.enabled).toBeTrue();
    expect(fixture.componentInstance.form.controls.code.value).toBe('123456');
  });

  it('starts the 60 s wait when arriving from the request screen and counts down', fakeAsync(() => {
    arriveWith({ phone: '+573001234567', fromRequest: true });
    const fixture = create();
    const page = fixture.componentInstance;
    const resend = () => fixture.nativeElement.querySelectorAll('app-button button')[1] as HTMLButtonElement;

    expect(page.secondsToResend()).toBe(60);
    expect(resend().disabled).toBeTrue();
    expect(resend().textContent).toContain('60 s');

    tick(1000);
    fixture.detectChanges();
    expect(page.secondsToResend()).toBe(59);
    expect(resend().textContent).toContain('59 s');

    tick(59000);
    fixture.detectChanges();
    expect(page.secondsToResend()).toBe(0);
    expect(resend().disabled).toBeFalse();
    fixture.destroy();
  }));

  it('resends with the phone in the form, shows the same generic message and restarts the wait', fakeAsync(() => {
    arriveWith(null);
    const fixture = create();
    const page = fixture.componentInstance;
    page.form.controls.phone.setValue('+573009998877');

    page.resend();
    const request = controller.expectOne(startUrl);
    expect(request.request.body).toEqual({ phone: '+573009998877' });
    request.flush(apiOk(null));
    fixture.detectChanges();

    expect((fixture.nativeElement.querySelector('.success-message') as HTMLElement).textContent?.trim())
      .toBe(RECOVERY_GENERIC_MESSAGE);
    expect(page.secondsToResend()).toBe(60);

    page.resend();
    controller.expectNone(startUrl);
    fixture.destroy();
  }));

  it('does not resend without a valid phone', () => {
    arriveWith(null);
    const fixture = create();

    fixture.componentInstance.resend();

    expect(fixture.componentInstance.form.controls.phone.touched).toBeTrue();
    controller.expectNone(startUrl);
  });

  it('stops the countdown when the screen is destroyed', fakeAsync(() => {
    arriveWith({ phone: '+573001234567', fromRequest: true });
    const fixture = create();

    fixture.destroy();

    // fakeAsync falla si queda un temporizador periódico vivo.
    tick(1000);
  }));
});
