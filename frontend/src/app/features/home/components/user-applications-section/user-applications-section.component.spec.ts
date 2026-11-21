import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { UserApplicationsSectionComponent } from './user-applications-section.component';

const URL = 'http://localhost:8080/api/applications/mine';
const application = (id: number, status: string) =>
  ({ id, offerId: id + 10, offerTitle: `Cocinero ${id}`, status, appliedAt: '2026-11-18T10:00:00Z' });
const page = (content: object[], total = content.length) =>
  apiOk({ content, page: { size: 5, number: 0, totalElements: total, totalPages: 1 } });

describe('UserApplicationsSectionComponent', () => {
  let controller: HttpTestingController;

  function setup() {
    TestBed.configureTestingModule({
      imports: [UserApplicationsSectionComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(UserApplicationsSectionComponent);
    fixture.detectChanges();
    return fixture;
  }
  const element = (fixture: { nativeElement: unknown }) => fixture.nativeElement as HTMLElement;

  afterEach(() => controller.verify());

  it('shows a contextual loading state with aria-busy while it loads, asking for five applications', () => {
    const fixture = setup();
    const request = controller.expectOne((r) => r.url === URL);

    expect(request.request.params.get('size')).toBe('5');
    expect(element(fixture).textContent).toContain('Cargando tus postulaciones…');
    expect(element(fixture).querySelector('section')?.getAttribute('aria-busy')).toBe('true');
    request.flush(page([]));
  });

  it('lists the applications with their status, the total and a link to /my-applications', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(page([application(1, 'IN_REVIEW'), application(2, 'CLOSED')], 8));
    fixture.detectChanges();

    expect(element(fixture).textContent).toContain('Cocinero 1');
    expect(element(fixture).textContent).toContain('En revisión');
    expect(element(fixture).textContent).toContain('Oferta cerrada');
    expect(element(fixture).textContent).toContain('8 postulaciones en total');
    expect(element(fixture).querySelector('a')?.getAttribute('href')).toBe('/my-applications');
  });

  it('shows an empty state that invites to explore opportunities', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(page([]));
    fixture.detectChanges();

    expect(element(fixture).textContent).toContain('Aún no te has postulado');
    expect(element(fixture).querySelector('a')?.getAttribute('href')).toBe('/offers');
  });

  it('shows its own error', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(apiError('INTERNAL_ERROR', 'Falla de postulaciones'), { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(element(fixture).querySelector('[role="alert"]')?.textContent).toContain('Falla de postulaciones');
  });
});
