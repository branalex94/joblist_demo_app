import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { OffersPageComponent } from './offers-page.component';

const OFFERS = 'http://localhost:8080/api/offers';
const CATEGORIES = 'http://localhost:8080/api/categories';
const EMPTY_PAGE = apiOk({ content: [], page: { size: 12, number: 0, totalElements: 0, totalPages: 0 } });

describe('OffersPageComponent query parameters', () => {
  let controller: HttpTestingController;

  function open(query: Record<string, string>, categories: { id: number; name: string }[] = [{ id: 3, name: 'Comercio' }]) {
    TestBed.configureTestingModule({
      imports: [OffersPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(query) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(OffersPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === CATEGORIES).flush(apiPage(categories));
    const search = controller.expectOne((r) => r.url === OFFERS);
    search.flush(EMPTY_PAGE);
    fixture.detectChanges();
    return { fixture, search: search.request };
  }

  afterEach(() => controller.verify());

  it('applies q from the address, shows it in the form and searches with it', async () => {
    const { fixture, search } = open({ q: 'cocina' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(search.params.get('q')).toBe('cocina');
    expect(fixture.componentInstance.q).toBe('cocina');
    expect((fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>('input[name="q"]')?.value).toBe('cocina');
  });

  it('applies a valid categoryId from the address after the categories load', async () => {
    const { fixture, search } = open({ categoryId: '3' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect(search.params.get('categoryId')).toBe('3');
    expect(fixture.componentInstance.categoryId).toBe(3);
    expect((fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>('select[name="categoryId"]')?.selectedOptions[0].textContent?.trim()).toBe('Comercio');
  });

  for (const value of ['abc', '-2', '0', '3.5', '99']) {
    it(`ignores categoryId=${value} without an error and searches without it`, () => {
      const { fixture, search } = open({ categoryId: value });

      expect(search.params.has('categoryId')).toBe(false);
      expect(fixture.componentInstance.categoryId).toBeNull();
      expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')).toBeNull();
    });
  }

  it('searches without filters when the address has no parameters', () => {
    const { search } = open({});

    expect(search.params.has('q')).toBe(false);
    expect(search.params.has('categoryId')).toBe(false);
    expect(search.params.get('page')).toBe('0');
  });
});
