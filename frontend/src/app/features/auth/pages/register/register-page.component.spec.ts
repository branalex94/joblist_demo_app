import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiOk } from '../../../../core/http/api-envelope.testing';
import { RegisterPageComponent } from './register-page.component';

describe('RegisterPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [RegisterPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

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
});
