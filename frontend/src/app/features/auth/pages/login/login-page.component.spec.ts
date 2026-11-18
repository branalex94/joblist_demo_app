import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiError } from '../../../../core/http/api-envelope.testing';
import { LoginPageComponent } from './login-page.component';

describe('LoginPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [LoginPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('marks invalid fields and does not call the API', () => {
    const fixture = TestBed.createComponent(LoginPageComponent);
    fixture.detectChanges();

    fixture.componentInstance.submit();
    fixture.detectChanges();

    expect(fixture.componentInstance.form.controls.phone.touched).toBeTrue();
    expect(fixture.componentInstance.form.controls.password.touched).toBeTrue();
    controller.expectNone('http://localhost:8080/api/auth/login');
  });

  it('shows the API error and loading state while login is pending', () => {
    const fixture = TestBed.createComponent(LoginPageComponent);
    const page = fixture.componentInstance;
    page.form.setValue({ phone: '+573001234567', password: 'valid-password' });
    fixture.detectChanges();

    page.submit();
    expect(page.submitting()).toBeTrue();
    const request = controller.expectOne('http://localhost:8080/api/auth/login');
    expect(request.request.body).toEqual({ phone: '+573001234567', password: 'valid-password' });
    request.flush(apiError('INVALID_CREDENTIALS', 'Teléfono o contraseña incorrectos.'), { status: 401, statusText: 'Unauthorized' });
    fixture.detectChanges();

    expect(page.submitting()).toBeFalse();
    expect(fixture.nativeElement.textContent).toContain('Teléfono o contraseña incorrectos.');
  });
});
