import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, ActivatedRouteSnapshot, Router, convertToParamMap, provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { SessionService } from '../../../../core/auth/session.service';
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

  it('offers the way to recover the password', () => {
    const fixture = TestBed.createComponent(LoginPageComponent);
    fixture.detectChanges();

    const link = fixture.nativeElement.querySelector('a.forgot-link') as HTMLAnchorElement;

    expect(link.textContent?.trim()).toBe('¿Olvidaste tu contraseña?');
    expect(link.getAttribute('href')).toBe('/recovery');
  });

  it('shows the recovery success message only when arriving from a successful recovery', () => {
    const previous = history.state;
    try {
      history.replaceState(null, '');
      const normal = TestBed.createComponent(LoginPageComponent);
      normal.detectChanges();
      expect(normal.nativeElement.querySelector('.success-message')).toBeNull();

      history.replaceState({ passwordRecovered: true }, '');
      const recovered = TestBed.createComponent(LoginPageComponent);
      recovered.detectChanges();
      const message = recovered.nativeElement.querySelector('.success-message') as HTMLElement;
      expect(message.getAttribute('role')).toBe('status');
      expect(message.textContent).toContain('Tu contraseña cambió');
      expect(message.textContent).toContain('todos los dispositivos');
    } finally {
      history.replaceState(previous, '');
    }
  });

  describe('expired session notice', () => {
    function expireStoredSession(): void {
      window.sessionStorage.setItem('bolsa-trabajo.refresh-token', 'stale-refresh');
      TestBed.inject(SessionService).refreshAccessToken().subscribe({ error: () => undefined });
      controller.expectOne('http://localhost:8080/api/auth/refresh').flush(
        apiError('INVALID_REFRESH_TOKEN', 'La sesión no es válida o ya venció.'),
        { status: 401, statusText: 'Unauthorized' });
    }

    afterEach(() => window.sessionStorage.clear());

    it('is shown, as a status message, when the server expired an existing session', () => {
      expireStoredSession();

      const fixture = TestBed.createComponent(LoginPageComponent);
      fixture.detectChanges();

      const notice = fixture.nativeElement.querySelector('.notice-message') as HTMLElement;
      expect(notice.getAttribute('role')).toBe('status');
      expect(notice.textContent).toContain('Tu sesión venció');
    });

    it('is shown only once', () => {
      expireStoredSession();
      TestBed.createComponent(LoginPageComponent).detectChanges();

      const again = TestBed.createComponent(LoginPageComponent);
      again.detectChanges();

      expect(again.nativeElement.querySelector('.notice-message')).toBeNull();
    });

    it('is not shown on a normal visit to the login', () => {
      const fixture = TestBed.createComponent(LoginPageComponent);
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('.notice-message')).toBeNull();
    });

    it('lets the person sign in again and return to the route they were on', () => {
      expireStoredSession();
      const router = TestBed.inject(Router);
      spyOn(router, 'navigateByUrl').and.resolveTo(true);
      const route = TestBed.inject(ActivatedRoute);
      route.snapshot = { queryParamMap: convertToParamMap({ returnUrl: '/my-applications' }) } as ActivatedRouteSnapshot;
      const fixture = TestBed.createComponent(LoginPageComponent);
      fixture.componentInstance.form.setValue({ phone: '+573001234567', password: 'valid-password' });
      fixture.detectChanges();

      fixture.componentInstance.submit();
      controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({ accessToken: 'access', refreshToken: 'refresh' }));

      expect(router.navigateByUrl).toHaveBeenCalledWith('/my-applications');
    });
  });

  it('goes to the public offers list by default after a successful login', () => {
    const router = TestBed.inject(Router);
    spyOn(router, 'navigateByUrl').and.resolveTo(true);
    const fixture = TestBed.createComponent(LoginPageComponent);
    fixture.componentInstance.form.setValue({ phone: '+573001234567', password: 'valid-password' });
    fixture.detectChanges();

    fixture.componentInstance.submit();
    controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({ accessToken: 'access', refreshToken: 'refresh' }));

    expect(router.navigateByUrl).toHaveBeenCalledWith('/offers');
  });

  it('returns to the route that required the login when there is one', () => {
    const router = TestBed.inject(Router);
    spyOn(router, 'navigateByUrl').and.resolveTo(true);
    const route = TestBed.inject(ActivatedRoute);
    route.snapshot = { queryParamMap: convertToParamMap({ returnUrl: '/my-applications' }) } as ActivatedRouteSnapshot;
    const fixture = TestBed.createComponent(LoginPageComponent);
    fixture.componentInstance.form.setValue({ phone: '+573001234567', password: 'valid-password' });
    fixture.detectChanges();

    fixture.componentInstance.submit();
    controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({ accessToken: 'access', refreshToken: 'refresh' }));

    expect(router.navigateByUrl).toHaveBeenCalledWith('/my-applications');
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
