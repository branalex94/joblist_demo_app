import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { apiOk } from '../../../../core/http/api-envelope.testing';
import { PublicOffer } from '../../../../core/offers/offers-api.service';
import { OfferDetailPageComponent } from './offer-detail-page.component';

const OFFER: PublicOffer = {
  id: 7, authorName: 'Comercial ABC', categoryId: 1, categoryName: 'Comercio', type: 'JOB', title: 'Auxiliar',
  description: 'Descripción', responsibilities: 'Atender', municipality: 'Puerto Asís', salaryMin: null, salaryMax: null,
  contactEmail: null, createdAt: '2026-11-19T12:00:00Z',
};

describe('OfferDetailPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [OfferDetailPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function open(offer: PublicOffer) {
    const fixture = TestBed.createComponent(OfferDetailPageComponent);
    fixture.detectChanges();
    controller.expectOne(`http://localhost:8080/api/offers/7`).flush(apiOk(offer));
    fixture.detectChanges();
    return fixture;
  }

  it('shows the company contact email as a mailto link when the offer has one', () => {
    const link: HTMLAnchorElement = open({ ...OFFER, contactEmail: 'rrhh@empresa.co' }).nativeElement
      .querySelector('a[href^="mailto:"]');

    expect(link.getAttribute('href')).toBe('mailto:rrhh@empresa.co');
    expect(link.textContent).toContain('rrhh@empresa.co');
  });

  it('shows no contact section when the offer has no email', () => {
    const fixture = open(OFFER);

    expect(fixture.nativeElement.querySelector('a[href^="mailto:"]')).toBeNull();
    expect(fixture.nativeElement.textContent).not.toContain('Correo de contacto');
  });
});
