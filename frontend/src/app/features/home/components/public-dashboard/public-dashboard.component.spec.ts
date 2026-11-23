import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { PublicDashboardComponent } from './public-dashboard.component';

const OFFERS = 'http://localhost:8080/api/offers';
const CATEGORIES = 'http://localhost:8080/api/categories';
const offer = (id: number, extra: object = {}) => ({
  id, authorId: 8, authorName: 'Ana T.', categoryId: 1, categoryName: 'Comercio', type: 'JOB', title: `Oferta ${id}`,
  description: 'd', responsibilities: 'r', municipality: 'Puerto Asís', salaryMin: null, salaryMax: null,
  contactEmail: null, createdAt: '2026-11-20T10:00:00Z', ...extra,
});
const page = (content: object[]) => apiOk({ content, page: { size: 6, number: 0, totalElements: content.length, totalPages: 1 } });

describe('PublicDashboardComponent', () => {
  let controller: HttpTestingController;

  function setup() {
    TestBed.configureTestingModule({
      imports: [PublicDashboardComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PublicDashboardComponent);
    fixture.detectChanges();
    return fixture;
  }
  const element = (fixture: { nativeElement: unknown }) => fixture.nativeElement as HTMLElement;
  const answer = (offers: object | null, categories: object | null) => {
    const o = controller.expectOne((r) => r.url === OFFERS);
    const c = controller.expectOne((r) => r.url === CATEGORIES);
    if (offers) o.flush(offers); else o.flush(apiError('INTERNAL_ERROR', 'Falla de ofertas'), { status: 500, statusText: 'Error' });
    if (categories) c.flush(categories); else c.flush(apiError('INTERNAL_ERROR', 'Falla de categorías'), { status: 500, statusText: 'Error' });
  };

  afterEach(() => controller.verify());

  it('shows the busy state while the sections load, with aria-busy', () => {
    const fixture = setup();

    expect(element(fixture).querySelectorAll('[role="status"]').length).toBe(2);
    expect(element(fixture).querySelector('section.recent')?.getAttribute('aria-busy')).toBe('true');
    expect(element(fixture).querySelector('section.categories')?.getAttribute('aria-busy')).toBe('true');
    const offersRequest = controller.expectOne((r) => r.url === OFFERS);
    expect(offersRequest.request.params.get('size')).toBe('6');
    offersRequest.flush(page([]));
    controller.expectOne((r) => r.url === CATEGORIES).flush(apiPage([]));
  });

  it('lists the recent offers with a link to each detail and to the full list', () => {
    const fixture = setup();
    answer(page([offer(1), offer(2, { salaryMin: 1000000, salaryMax: 1500000 })]), apiPage([{ id: 1, name: 'Comercio' }]));
    fixture.detectChanges();

    const hrefs = Array.from(element(fixture).querySelectorAll('a')).map((a) => a.getAttribute('href'));
    expect(hrefs).toContain('/offers/1');
    expect(hrefs).toContain('/offers/2');
    expect(hrefs).toContain('/offers');
    expect(element(fixture).textContent).toContain('Ver todas las oportunidades');
    expect(element(fixture).textContent).toContain('Oferta 2');
    expect(element(fixture).textContent).toContain('1000000 – 1500000');
  });

  it('shows an empty state that invites to publish when there are no offers', () => {
    const fixture = setup();
    answer(page([]), apiPage([]));
    fixture.detectChanges();

    expect(element(fixture).textContent).toContain('Aún no hay ofertas activas');
  });

  it('keeps the categories and the search working when the offers fail', () => {
    const fixture = setup();
    answer(null, apiPage([{ id: 4, name: 'Servicios' }]));
    fixture.detectChanges();

    expect(element(fixture).querySelector('section.recent [role="alert"]')?.textContent).toContain('Falla de ofertas');
    expect(element(fixture).querySelector('section.categories li a')?.textContent).toContain('Servicios');
    expect(element(fixture).querySelector('form.search')).not.toBeNull();
  });

  it('keeps the offers when the categories fail', () => {
    const fixture = setup();
    answer(page([offer(1)]), null);
    fixture.detectChanges();

    expect(element(fixture).querySelector('section.categories [role="alert"]')?.textContent).toContain('Falla de categorías');
    expect(element(fixture).textContent).toContain('Oferta 1');
  });

  it('opens /offers with the search text as q', () => {
    const fixture = setup();
    answer(page([]), apiPage([]));
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    fixture.componentInstance.q = '  cocinero ';
    fixture.componentInstance.search();

    expect(navigate).toHaveBeenCalledWith(['/offers'], { queryParams: { q: 'cocinero' } });
  });

  it('opens /offers without q when the search text is blank', () => {
    const fixture = setup();
    answer(page([]), apiPage([]));
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    fixture.componentInstance.q = '   ';
    fixture.componentInstance.search();

    expect(navigate).toHaveBeenCalledWith(['/offers'], { queryParams: {} });
  });

  it('links each category to /offers filtered by that category', () => {
    const fixture = setup();
    answer(page([]), apiPage([{ id: 4, name: 'Servicios' }]));
    fixture.detectChanges();

    expect(element(fixture).querySelector('section.categories li a')?.getAttribute('href')).toBe('/offers?categoryId=4');
  });

  it('offers the sign-up, sign-in and publish calls to action', () => {
    const fixture = setup();
    answer(page([]), apiPage([]));
    fixture.detectChanges();

    const actions = Array.from(element(fixture).querySelectorAll('.actions a')).map((a) => [a.textContent?.trim(), a.getAttribute('href')]);
    expect(actions).toEqual([['Crear cuenta', '/register'], ['Iniciar sesión', '/login'], ['Publicar oferta', '/publish-offer']]);
  });
});
