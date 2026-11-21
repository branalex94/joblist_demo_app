import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { UserDashboardComponent } from './user-dashboard.component';

const BASE = 'http://localhost:8080/api';
const page = (content: object[]) => apiOk({ content, page: { size: 5, number: 0, totalElements: content.length, totalPages: 1 } });

describe('UserDashboardComponent', () => {
  let controller: HttpTestingController;

  function setup() {
    TestBed.configureTestingModule({
      imports: [UserDashboardComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(UserDashboardComponent);
    fixture.detectChanges();
    return fixture;
  }
  const element = (fixture: { nativeElement: unknown }) => fixture.nativeElement as HTMLElement;
  const pending = (url: string) => controller.expectOne((r) => r.url === `${BASE}/${url}`);

  afterEach(() => controller.verify());

  it('requests every section on its own as soon as it opens', () => {
    const fixture = setup();

    expect(element(fixture).querySelectorAll('section[aria-busy="true"]').length).toBe(4);
    pending('offers/mine').flush(page([]));
    pending('applications/mine').flush(page([]));
    pending('profiles/me').flush(apiOk(null));
    pending('notifications/mine').flush(page([]));
  });

  it('fills each section when its own data arrives, without waiting for the others', () => {
    const fixture = setup();
    pending('notifications/mine').flush(page([{ id: 1, targetType: 'OFFER', targetId: 7, action: 'HIDE', reason: 'Spam', createdAt: '2026-11-20T10:00:00Z', readAt: null }]));
    fixture.detectChanges();

    expect(element(fixture).textContent).toContain('Spam');
    expect(element(fixture).textContent).toContain('Cargando tus ofertas…');
    pending('offers/mine').flush(page([]));
    pending('applications/mine').flush(page([]));
    pending('profiles/me').flush(apiOk(null));
  });

  it('keeps the other sections when one fails', () => {
    const fixture = setup();
    pending('notifications/mine').flush(apiError('INTERNAL_ERROR', 'Falla de avisos'), { status: 500, statusText: 'Error' });
    pending('offers/mine').flush(page([{ id: 1, title: 'Mi oferta', status: 'ACTIVE' }]));
    pending('applications/mine').flush(page([]));
    pending('profiles/me').flush(apiOk({ fullName: 'Ana', available: true, publiclyVisible: true }));
    fixture.detectChanges();

    expect(element(fixture).querySelectorAll('[role="alert"]').length).toBe(1);
    expect(element(fixture).textContent).toContain('Falla de avisos');
    expect(element(fixture).textContent).toContain('Mi oferta');
    expect(element(fixture).textContent).toContain('Disponible para trabajar');
  });

  it('offers the quick accesses', () => {
    const fixture = setup();
    pending('offers/mine').flush(page([]));
    pending('applications/mine').flush(page([]));
    pending('profiles/me').flush(apiOk(null));
    pending('notifications/mine').flush(page([]));
    fixture.detectChanges();

    const hrefs = Array.from(element(fixture).querySelectorAll('.quick a')).map((a) => a.getAttribute('href'));
    expect(hrefs).toEqual(['/publish-offer', '/company-verification', '/workers']);
  });
});
