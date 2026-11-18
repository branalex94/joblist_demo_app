import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../../app.routes';
import { LoginPageComponent } from '../../../features/auth/pages/login/login-page.component';
import { apiOk } from '../../../core/http/api-envelope.testing';
import { SessionService } from '../../../core/auth/session.service';
import { LogoutButtonComponent } from './logout-button.component';

describe('LogoutButtonComponent', () => {
  let controller: HttpTestingController;
  let session: SessionService;

  beforeEach(() => {
    window.sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()] });
    controller = TestBed.inject(HttpTestingController);
    session = TestBed.inject(SessionService);
  });

  afterEach(() => {
    controller.verify();
    window.sessionStorage.clear();
  });

  function signIn(): void {
    session.login({ phone: '+573001234567', password: 'secret123' }).subscribe();
    controller.expectOne((r) => r.url.endsWith('/auth/login')).flush(apiOk({ accessToken: 'a', refreshToken: 'r' }));
  }

  function render() {
    const fixture = TestBed.createComponent(LogoutButtonComponent);
    fixture.detectChanges();
    return fixture;
  }

  const button = (f: { nativeElement: HTMLElement }) => f.nativeElement.querySelector('button') as HTMLButtonElement | null;

  it('is visible with a session and hidden without one', () => {
    expect(button(render())).toBeNull();
    signIn();
    const fixture = render();
    expect(button(fixture)?.textContent).toContain('Cerrar sesión');
  });

  it('clears the session and goes to /offers after a successful logout', async () => {
    signIn();
    const fixture = render();
    const navigate = spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
    button(fixture)!.click();
    controller.expectOne((r) => r.url.endsWith('/auth/logout')).flush(apiOk(null));
    expect(session.getAccessToken()).toBeNull();
    expect(window.sessionStorage.length).toBe(0);
    expect(navigate).toHaveBeenCalledOnceWith('/offers');
  });

  it('clears the session and goes to /offers even if revocation fails', () => {
    signIn();
    const fixture = render();
    const navigate = spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
    button(fixture)!.click();
    controller.expectOne((r) => r.url.endsWith('/auth/logout')).flush('boom', { status: 500, statusText: 'Server Error' });
    expect(session.getAccessToken()).toBeNull();
    expect(navigate).toHaveBeenCalledOnceWith('/offers');
  });

  it('does not send a second request while a logout is in progress', () => {
    signIn();
    const fixture = render();
    spyOn(TestBed.inject(Router), 'navigateByUrl').and.resolveTo(true);
    button(fixture)!.click();
    fixture.componentInstance.logout();
    fixture.detectChanges();
    expect(button(fixture)!.disabled).toBeTrue();
    controller.expectOne((r) => r.url.endsWith('/auth/logout')).flush(apiOk(null));
  });

  it('sends the person to login when a protected route is opened after logout', async () => {
    signIn();
    const harness = await RouterTestingHarness.create();
    session.logout().subscribe();
    controller.expectOne((r) => r.url.endsWith('/auth/logout')).flush(apiOk(null));
    await harness.navigateByUrl('/account', LoginPageComponent);
    expect(TestBed.inject(Router).url).toContain('/login');
  });
});
