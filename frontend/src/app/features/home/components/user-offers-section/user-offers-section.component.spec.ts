import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { UserOffersSectionComponent } from './user-offers-section.component';

const URL = 'http://localhost:8080/api/offers/mine';
const offer = (id: number, status: string) => ({ id, title: `Oferta ${id}`, status });
const page = (content: object[], total = content.length) =>
  apiOk({ content, page: { size: 5, number: 0, totalElements: total, totalPages: 1 } });

describe('UserOffersSectionComponent', () => {
  let controller: HttpTestingController;

  function setup() {
    TestBed.configureTestingModule({
      imports: [UserOffersSectionComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(UserOffersSectionComponent);
    fixture.detectChanges();
    return fixture;
  }
  const text = (fixture: { nativeElement: unknown }) => (fixture.nativeElement as HTMLElement).textContent ?? '';

  afterEach(() => controller.verify());

  it('shows a contextual loading state with aria-busy while it loads, asking for five offers', () => {
    const fixture = setup();
    const request = controller.expectOne((r) => r.url === URL);

    expect(request.request.params.get('size')).toBe('5');
    expect(text(fixture)).toContain('Cargando tus ofertas…');
    expect((fixture.nativeElement as HTMLElement).querySelector('section')?.getAttribute('aria-busy')).toBe('true');
    request.flush(page([]));
  });

  it('lists the offers with their status, the total and a link to all of them', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(page([offer(1, 'ACTIVE'), offer(2, 'CLOSED')], 9));
    fixture.detectChanges();

    expect(text(fixture)).toContain('Oferta 1');
    expect(text(fixture)).toContain('ACTIVE');
    expect(text(fixture)).toContain('Vacante cerrada');
    expect(text(fixture)).toContain('9 ofertas en total');
    expect((fixture.nativeElement as HTMLElement).querySelector('a')?.getAttribute('href')).toBe('/my-offers');
  });

  it('shows an empty state that invites to publish', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(page([]));
    fixture.detectChanges();

    expect(text(fixture)).toContain('Aún no has publicado ofertas.');
    expect((fixture.nativeElement as HTMLElement).querySelector('a')?.textContent).toContain('Publicar oferta');
    expect((fixture.nativeElement as HTMLElement).querySelector('a')?.getAttribute('href')).toBe('/publish-offer');
  });

  it('shows its own error without hiding the card', () => {
    const fixture = setup();
    controller.expectOne((r) => r.url === URL).flush(apiError('INTERNAL_ERROR', 'Falla de ofertas'), { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')?.textContent).toContain('Falla de ofertas');
    expect(text(fixture)).toContain('Mis ofertas');
  });
});
