import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { apiOk, apiPage } from '../http/api-envelope.testing';
import { ApplicantApplication, ApplicationsApiService, EmployerApplication } from './applications-api.service';

const APPLICATION: ApplicantApplication = {
  id: 3, offerId: 9, offerTitle: 'Cocinero', status: 'SUBMITTED', appliedAt: '2026-11-18T10:00:00Z',
};

describe('ApplicationsApiService', () => {
  let service: ApplicationsApiService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(ApplicationsApiService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('loads only the most recent own applications with their total', () => {
    let total: number | undefined;
    service.mineRecent(5).subscribe((value) => total = value.page.totalElements);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/applications/mine');
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('5');
    request.flush(apiOk({ content: [APPLICATION], page: { size: 5, number: 0, totalElements: 8, totalPages: 2 } }));

    expect(total).toBe(8);
  });

  it('returns the created application from apply', () => {
    let result: ApplicantApplication | undefined;
    service.apply(9).subscribe((value) => result = value);

    const request = controller.expectOne('http://localhost:8080/api/applications');
    expect(request.request.body).toEqual({ offerId: 9 });
    request.flush(apiOk(APPLICATION), { status: 201, statusText: 'Created' });

    expect(result).toEqual(APPLICATION);
  });

  it('loads every own application across pages', () => {
    let result: ApplicantApplication[] | undefined;
    service.mine().subscribe((value) => result = value);

    controller.expectOne((r) => r.url === 'http://localhost:8080/api/applications/mine').flush(apiPage([APPLICATION]));

    expect(result).toEqual([APPLICATION]);
  });

  it('loads the applicants of an offer across pages', () => {
    let result: EmployerApplication[] | undefined;
    service.forOffer(9).subscribe((value) => result = value);

    const request = controller.expectOne((r) => r.url === 'http://localhost:8080/api/offers/9/applications');
    expect(request.request.params.get('size')).toBe('100');
    request.flush(apiPage([{ ...APPLICATION, applicantName: 'Ana', contactAvailable: false }]));

    expect(result?.[0].applicantName).toBe('Ana');
  });

  it('reads the revealed contact from data', () => {
    let phone: string | undefined;
    service.contact(3).subscribe((value) => phone = value.phone);

    controller.expectOne('http://localhost:8080/api/applications/3/contact').flush(apiOk({ phone: '+573001234567', whatsappUrl: 'https://wa.me/573001234567?text=Hola' }));

    expect(phone).toBe('+573001234567');
  });
});
