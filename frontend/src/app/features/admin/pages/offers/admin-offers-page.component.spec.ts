import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { AdminOffer } from '../../../../core/admin/admin-api.service';
import { AdminOffersPageComponent } from './admin-offers-page.component';

const offer = (id: number): AdminOffer => ({
  id, title: `Oferta ${id}`, authorName: 'Ana', categoryName: 'Comercio', status: 'PENDING_REVIEW', municipality: 'Puerto Asís',
});

describe('AdminOffersPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminOffersPageComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('lists the pending offers and removes a reviewed one using the returned offer, without reloading', () => {
    const fixture = TestBed.createComponent(AdminOffersPageComponent);
    const page = fixture.componentInstance;
    fixture.detectChanges();
    controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/offers/pending').flush(apiPage([offer(1), offer(2)]));
    expect(page.offers().map((item) => item.id)).toEqual([1, 2]);

    page.reason.set('Cumple las reglas');
    page.review(offer(1), true);
    const review = controller.expectOne('http://localhost:8080/api/admin/offers/1/review');
    expect(review.request.body).toEqual({ approved: true, reason: 'Cumple las reglas' });
    review.flush(apiOk({ ...offer(1), status: 'ACTIVE' }));

    expect(page.offers().map((item) => item.id)).toEqual([2]);
    expect(page.message()).toBe('Decisión registrada.');
  });

  it('asks for a reason before calling the API', () => {
    const fixture = TestBed.createComponent(AdminOffersPageComponent);
    const page = fixture.componentInstance;
    fixture.detectChanges();
    controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/offers/pending').flush(apiPage([offer(1)]));

    page.review(offer(1), false);

    expect(page.message()).toBe('Escribe el motivo de la decisión.');
    controller.expectNone('http://localhost:8080/api/admin/offers/1/review');
  });
});
