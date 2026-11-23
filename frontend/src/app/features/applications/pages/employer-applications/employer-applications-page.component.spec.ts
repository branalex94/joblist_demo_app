import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { EmployerApplication } from '../../../../core/applications/applications-api.service';
import { EmployerApplicationsPageComponent } from './employer-applications-page.component';

const API = 'http://localhost:8080/api';
const WHATSAPP = 'https://wa.me/573001234567?text=Hola%20%22Auxiliar%22';
const APPLICATION: EmployerApplication = {
  id: 3, offerId: 5, offerTitle: 'Auxiliar', applicantId: 31, applicantName: 'Ana', status: 'SUBMITTED',
  appliedAt: '2026-11-19T12:00:00Z', contactAvailable: true,
};

describe('EmployerApplicationsPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [EmployerApplicationsPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ offerId: '5' }) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('shows the revealed phone with a WhatsApp link that opens in a new tab', () => {
    const fixture = TestBed.createComponent(EmployerApplicationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/offers/5/applications`).flush(apiPage([APPLICATION]));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('a.whatsapp-link')).toBeNull();

    fixture.componentInstance.revealContact(APPLICATION);
    controller.expectOne(`${API}/applications/3/contact`).flush(apiOk({ phone: '+573001234567', whatsappUrl: WHATSAPP }));
    fixture.detectChanges();

    const link: HTMLAnchorElement = fixture.nativeElement.querySelector('a.whatsapp-link');
    expect(link.getAttribute('href')).toBe(WHATSAPP);
    expect(link.target).toBe('_blank');
    expect(link.rel).toContain('noopener');
    expect(fixture.nativeElement.textContent).toContain('+573001234567');
  });

  it('shows a closed application as "Oferta cerrada" and offers no status action on it', () => {
    const fixture = TestBed.createComponent(EmployerApplicationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/offers/5/applications`)
      .flush(apiPage([{ ...APPLICATION, status: 'CLOSED', contactAvailable: false }]));
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Oferta cerrada');
    expect(fixture.nativeElement.querySelectorAll('app-button').length).toBe(0);
  });

  it('keeps the review actions for an open application', () => {
    const fixture = TestBed.createComponent(EmployerApplicationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/offers/5/applications`)
      .flush(apiPage([{ ...APPLICATION, contactAvailable: false }]));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelectorAll('app-button').length).toBeGreaterThan(0);
  });
});
