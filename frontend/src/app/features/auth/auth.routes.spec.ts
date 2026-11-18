import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { routes } from '../../app.routes';
import { apiOk } from '../../core/http/api-envelope.testing';
import { SessionService } from '../../core/auth/session.service';
import { RecoveryConfirmPageComponent } from './pages/recovery-confirm/recovery-confirm-page.component';
import { RecoveryRequestPageComponent } from './pages/recovery-request/recovery-request-page.component';

describe('password recovery routes', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    window.sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()] });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    controller.verify();
    window.sessionStorage.clear();
  });

  it('lets a visitor without a session open the request and the confirmation screens', async () => {
    const harness = await RouterTestingHarness.create();

    const request = await harness.navigateByUrl('/recovery', RecoveryRequestPageComponent);
    expect(request).toBeTruthy();
    expect(TestBed.inject(Router).url).toBe('/recovery');

    const confirmation = await harness.navigateByUrl('/recovery/confirm', RecoveryConfirmPageComponent);
    expect(confirmation).toBeTruthy();
    expect(TestBed.inject(Router).url).toBe('/recovery/confirm');
    harness.fixture.destroy();
  });

  it('redirects a person who already has a session away from both screens', async () => {
    TestBed.inject(SessionService).login({ phone: '3001234567', password: 'secret' }).subscribe();
    controller.expectOne('http://localhost:8080/api/auth/login').flush(apiOk({ accessToken: 'access', refreshToken: 'refresh' }));
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/recovery');
    expect(TestBed.inject(Router).url).toBe('/');

    await harness.navigateByUrl('/recovery/confirm');
    expect(TestBed.inject(Router).url).toBe('/');
  });
});
