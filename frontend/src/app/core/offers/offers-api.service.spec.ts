import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk, apiPage } from '../http/api-envelope.testing';
import { Page } from '../models/page.model';
import { OfferCategory, OfferContact, OffersApiService, OwnOffer, PublicOffer } from './offers-api.service';

describe('OffersApiService', () => {
  let service: OffersApiService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(OffersApiService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('returns the nested page for the public search, keeping the filters and the page size', () => {
    let result: Page<PublicOffer> | undefined;
    service.search({ q: ' soldador ', page: 2 }).subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/offers');
    expect(request.request.params.get('q')).toBe('soldador');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('12');
    request.flush(apiOk({
      content: [{ id: 1 } as PublicOffer],
      page: { size: 12, number: 2, totalElements: 25, totalPages: 3 },
    }));

    expect(result?.content.length).toBe(1);
    expect(result?.page.totalPages).toBe(3);
  });

  it('loads every category through the paginated catalog', () => {
    let result: OfferCategory[] | undefined;
    service.categories().subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/categories');
    expect(request.request.params.get('size')).toBe('100');
    request.flush(apiPage([{ id: 1, name: 'Comercio' }, { id: 2, name: 'Servicios' }]));

    expect(result).toEqual([{ id: 1, name: 'Comercio' }, { id: 2, name: 'Servicios' }]);
  });

  it('uses a custom page size for search and keeps 12 by default', () => {
    service.search({ size: 6 }).subscribe();
    const custom = controller.expectOne((r) => r.url === 'http://localhost:8080/api/offers');
    expect(custom.request.params.get('size')).toBe('6');
    custom.flush(apiOk({ content: [], page: { size: 6, number: 0, totalElements: 0, totalPages: 0 } }));

    service.search({}).subscribe();
    const standard = controller.expectOne((r) => r.url === 'http://localhost:8080/api/offers');
    expect(standard.request.params.get('size')).toBe('12');
    standard.flush(apiOk({ content: [], page: { size: 12, number: 0, totalElements: 0, totalPages: 0 } }));
  });

  it('loads only the most recent own offers with their total', () => {
    let result: Page<OwnOffer> | undefined;
    service.mineRecent(5).subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/offers/mine');
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('5');
    request.flush(apiOk({ content: [{ id: 1 } as OwnOffer], page: { size: 5, number: 0, totalElements: 9, totalPages: 2 } }));

    expect(result?.page.totalElements).toBe(9);
  });

  it('loads every own offer across pages', () => {
    let result: OwnOffer[] | undefined;
    service.mine().subscribe((value) => result = value);

    controller.expectOne((r) => r.url === 'http://localhost:8080/api/offers/mine')
      .flush(apiPage([{ id: 7 } as OwnOffer]));

    expect(result?.map((offer) => offer.id)).toEqual([7]);
  });

  it('unwraps the author contact of a service offer from its own endpoint', () => {
    let result: OfferContact | undefined;
    service.contact(7).subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/offers/7/contact');
    expect(request.request.method).toBe('GET');
    request.flush(apiOk({ phone: '+573001234567', whatsappUrl: 'https://wa.me/573001234567?text=Hola' }));

    expect(result).toEqual({ phone: '+573001234567', whatsappUrl: 'https://wa.me/573001234567?text=Hola' });
  });

  it('closes an own offer with a POST to its close endpoint and returns the closed offer', () => {
    let result: OwnOffer | undefined;
    service.close(7).subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/offers/7/close');
    expect(request.request.method).toBe('POST');
    request.flush(apiOk({ id: 7, status: 'CLOSED' } as OwnOffer));

    expect(result?.status).toBe('CLOSED');
  });

  it('returns the created offer from create', () => {
    let result: OwnOffer | undefined;
    service.create({
      type: 'JOB', categoryId: 1, title: 'Cocinero', description: 'd', responsibilities: 'r',
      municipality: 'Puerto Asís', salaryMin: null, salaryMax: null, address: null, contactEmail: null,
    }).subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/offers');
    expect(request.request.method).toBe('POST');
    request.flush(apiOk({ id: 9, title: 'Cocinero' } as OwnOffer), { status: 201, statusText: 'Created' });

    expect(result?.id).toBe(9);
  });
});
