import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { RECOVERY_GENERIC_MESSAGE } from '../../recovery.constants';
import { RecoveryRequestPageComponent } from './recovery-request-page.component';

describe('RecoveryRequestPageComponent', () => {
  const url = 'http://localhost:8080/api/auth/recovery';
  let controller: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [RecoveryRequestPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    spyOn(router, 'navigate').and.resolveTo(true);
  });

  afterEach(() => controller.verify());

  it('marks an invalid phone and does not call the API', () => {
    const fixture = TestBed.createComponent(RecoveryRequestPageComponent);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({ phone: '123' });

    fixture.componentInstance.submit();
    fixture.detectChanges();

    expect(fixture.componentInstance.form.controls.phone.touched).toBeTrue();
    expect(fixture.nativeElement.textContent).toContain('Ingresa un teléfono válido.');
    controller.expectNone(url);
    expect(fixture.componentInstance.requested()).toBeFalse();
  });

  it('shows the same generic message whatever the 200 response is, without claiming a code was sent', () => {
    const fixture = TestBed.createComponent(RecoveryRequestPageComponent);
    const page = fixture.componentInstance;
    page.form.setValue({ phone: '+573001234567' });
    fixture.detectChanges();

    page.submit();
    controller.expectOne(url).flush(apiOk(null));
    fixture.detectChanges();

    const status = fixture.nativeElement.querySelector('p.success-message[role="status"]') as HTMLElement;
    expect(status.textContent?.trim()).toBe(RECOVERY_GENERIC_MESSAGE);
    expect(status.textContent).not.toMatch(/enviamos|enviado/i);

    page.form.setValue({ phone: '+573009999999' });
    page.submit();
    controller.expectOne(url).flush(apiOk(null));
    fixture.detectChanges();

    expect((fixture.nativeElement.querySelector('p.success-message') as HTMLElement).textContent?.trim())
      .toBe(RECOVERY_GENERIC_MESSAGE);
  });

  it('disables the form with a contextual loading state while the request is pending', () => {
    const fixture = TestBed.createComponent(RecoveryRequestPageComponent);
    const page = fixture.componentInstance;
    page.form.setValue({ phone: '+573001234567' });
    fixture.detectChanges();

    page.submit();
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(page.submitting()).toBeTrue();
    expect(element.querySelector('form')?.getAttribute('aria-busy')).toBe('true');
    expect(element.querySelector('input')?.disabled).toBeTrue();
    expect(element.querySelector('app-loading-state')?.textContent).toContain('Enviando tu solicitud');
    controller.expectOne(url).flush(apiOk(null));
    fixture.detectChanges();
    expect(page.submitting()).toBeFalse();
  });

  it('shows the service error without blocking the screen', () => {
    const fixture = TestBed.createComponent(RecoveryRequestPageComponent);
    const page = fixture.componentInstance;
    page.form.setValue({ phone: '+573001234567' });
    fixture.detectChanges();

    page.submit();
    controller.expectOne(url).flush(apiError('INTERNAL_ERROR', 'Ocurrió un error inesperado.'),
      { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Ocurrió un error inesperado.');
    expect(page.submitting()).toBeFalse();
    expect(page.requested()).toBeFalse();
    expect((fixture.nativeElement.querySelector('input') as HTMLInputElement).disabled).toBeFalse();
  });

  it('continues to the confirmation carrying the phone in the navigation state, never in the URL', () => {
    const fixture = TestBed.createComponent(RecoveryRequestPageComponent);
    const page = fixture.componentInstance;
    page.form.setValue({ phone: '+573001234567' });
    fixture.detectChanges();
    page.submit();
    controller.expectOne(url).flush(apiOk(null));
    fixture.detectChanges();

    page.continueToConfirmation();

    expect(router.navigate).toHaveBeenCalledWith(['/recovery/confirm'], { state: { phone: '+573001234567', fromRequest: true } });
  });

  it('goes to the confirmation from "Ya tengo un código" without sending any request', () => {
    const fixture = TestBed.createComponent(RecoveryRequestPageComponent);
    fixture.detectChanges();

    (fixture.nativeElement.querySelector('.link-button') as HTMLButtonElement).click();

    controller.expectNone(url);
    expect(router.navigate).toHaveBeenCalledWith(['/recovery/confirm'], { state: {} });
  });

  it('hands over a valid phone typed before choosing "Ya tengo un código"', () => {
    const fixture = TestBed.createComponent(RecoveryRequestPageComponent);
    fixture.componentInstance.form.setValue({ phone: '+573001234567' });
    fixture.detectChanges();

    fixture.componentInstance.alreadyHaveCode();

    controller.expectNone(url);
    expect(router.navigate).toHaveBeenCalledWith(['/recovery/confirm'], { state: { phone: '+573001234567' } });
  });
});
