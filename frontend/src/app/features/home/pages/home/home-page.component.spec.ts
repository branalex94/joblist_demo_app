import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { SessionService } from '../../../../core/auth/session.service';
import { HomePageComponent } from './home-page.component';

const BASE = 'http://localhost:8080/api';
const PRIVATE = ['offers/mine', 'applications/mine', 'profiles/me', 'notifications/mine'];
const ME = `${BASE}/me`;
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
  /** El dashboard espera a conocer la cuenta: `GET /me` se responde antes que las secciones. */
  const answerAccount = (fixture: { detectChanges(): void }, roles: string[] = ['USER']) => {
    controller.match(ME).forEach((request) => request.flush(apiOk({
      id: 1, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
    })));
    fixture.detectChanges();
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
    answerAccount(fixture);
    answerPrivate();

    expect((fixture.nativeElement as HTMLElement).querySelector('app-user-dashboard')).not.toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('app-public-dashboard')).toBeNull();
  });

  describe('applications section', () => {
    const sections = (fixture: { nativeElement: unknown }) =>
      (fixture.nativeElement as HTMLElement).querySelectorAll('app-user-applications-section').length;
    const applicationRequests = () => controller.match((r) => r.url === `${BASE}/applications/mine`);

    it('does not show the section, nor ask for the applications, to a company account', () => {
      const fixture = setup('token');
      answerAccount(fixture, ['USER', 'EMPLOYER']);

      expect(sections(fixture)).toBe(0);
      expect(applicationRequests()).toEqual([]);
      for (const path of PRIVATE.filter((item) => item !== 'applications/mine')) {
        controller.expectOne((r) => r.url === `${BASE}/${path}`).flush(path === 'profiles/me' ? apiOk(null) : emptyPage);
      }
      expect((fixture.nativeElement as HTMLElement).querySelector('app-user-offers-section')).not.toBeNull();
    });

    it('shows the section to an ordinary account and to administrative roles without EMPLOYER', () => {
      const ordinary = setup('token');
      answerAccount(ordinary, ['USER']);
      expect(sections(ordinary)).toBe(1);
      answerPrivate();
      TestBed.resetTestingModule();

      const staff = setup('token');
      answerAccount(staff, ['USER', 'ADMIN']);
      expect(sections(staff)).toBe(1);
      answerPrivate();
    });

    it('does not ask for the applications while the account is loading', () => {
      const fixture = setup('token');

      expect(sections(fixture)).toBe(0);
      expect(applicationRequests()).toEqual([]);
      answerAccount(fixture);
      answerPrivate();
    });

    it('shows the section when the account cannot be read, and the other sections do not change', () => {
      const fixture = setup('token');
      controller.match(ME).forEach((request) =>
        request.flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' }));
      fixture.detectChanges();

      expect(sections(fixture)).toBe(1);
      answerPrivate();
    });
  });

  it('switches to the public dashboard when the session ends while it is open', () => {
    const fixture = setup('token');
    answerAccount(fixture);
    answerPrivate();

    token.set(null);
    fixture.detectChanges();
    answerPublic();

    expect((fixture.nativeElement as HTMLElement).querySelector('app-public-dashboard')).not.toBeNull();
    expect((fixture.nativeElement as HTMLElement).querySelector('app-user-dashboard')).toBeNull();
  });
});
