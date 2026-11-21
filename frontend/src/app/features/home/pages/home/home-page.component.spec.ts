import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { SessionService } from '../../../../core/auth/session.service';
import { HomePageComponent } from './home-page.component';

const BASE = 'http://localhost:8080/api';
const PRIVATE = ['offers/mine', 'applications/mine', 'profiles/me', 'notifications/mine'];
const emptyPage = apiOk({ content: [], page: { size: 5, number: 0, totalElements: 0, totalPages: 0 } });

describe('HomePageComponent', () => {
  let controller: HttpTestingController;
  const token = signal<string | null>(null);

  function setup(value: string | null) {
    token.set(value);
    TestBed.configureTestingModule({
      imports: [HomePageComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: token.asReadonly() } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(HomePageComponent);
    fixture.detectChanges();
    return fixture;
  }
  const answerPublic = () => {
    controller.expectOne((r) => r.url === `${BASE}/offers`).flush(emptyPage);
    controller.expectOne((r) => r.url === `${BASE}/categories`).flush(apiPage([]));
  };
  const answerPrivate = () => {
    for (const path of PRIVATE) {
      const call = controller.expectOne((r) => r.url === `${BASE}/${path}`);
      call.flush(path === 'profiles/me' ? apiOk(null) : emptyPage);
    }
  };

  afterEach(() => controller.verify());

  it('shows the public dashboard without a session and never asks for private data', () => {
    const fixture = setup(null);
    for (const path of PRIVATE) controller.expectNone((r) => r.url === `${BASE}/${path}`);
    answerPublic();

    expect((fixture.nativeElement as HTMLElement).querySelector('app-public-dashboard')).not.toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('app-user-dashboard')).toBeNull();
  });

  it('shows the user dashboard with a session instead of the public one', () => {
    const fixture = setup('token');
    controller.expectNone((r) => r.url === `${BASE}/categories`);
    answerPrivate();

    expect((fixture.nativeElement as HTMLElement).querySelector('app-user-dashboard')).not.toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('app-public-dashboard')).toBeNull();
  });

  it('switches to the public dashboard when the session ends while it is open', () => {
    const fixture = setup('token');
    answerPrivate();

    token.set(null);
    fixture.detectChanges();
    answerPublic();

    expect((fixture.nativeElement as HTMLElement).querySelector('app-public-dashboard')).not.toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('app-user-dashboard')).toBeNull();
  });
});
