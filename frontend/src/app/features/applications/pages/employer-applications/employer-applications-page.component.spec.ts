import { ApplicationRef, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { EmployerApplication } from '../../../../core/applications/applications-api.service';
import { SessionService } from '../../../../core/auth/session.service';
import { EmployerApplicationsPageComponent } from './employer-applications-page.component';

/** El diálogo de reportar se crea fuera de la pantalla: se revisa la pantalla, la aplicación y otra vez la pantalla. */
function settle(fixture: { detectChanges(): void }) {
  fixture.detectChanges();
  TestBed.inject(ApplicationRef).tick();
  fixture.detectChanges();
}

/** Abre el diálogo de reportar, elige la categoría y confirma, como lo haría una persona. */
function reportThroughDialog(fixture: { detectChanges(): void }, trigger: HTMLButtonElement, category: string) {
  trigger.focus();
  trigger.click();
  settle(fixture);
  const select = document.querySelector('dialog select') as HTMLSelectElement;
  select.value = category;
  select.dispatchEvent(new Event('change'));
  settle(fixture);
  (document.querySelectorAll('dialog .buttons button')[1] as HTMLButtonElement).click();
  settle(fixture);
}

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

describe('EmployerApplicationsPageComponent reporting', () => {
  let controller: HttpTestingController;

  function open(applications: EmployerApplication[]) {
    TestBed.configureTestingModule({
      imports: [EmployerApplicationsPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: signal('token') } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ offerId: '5' }) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(EmployerApplicationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/offers/5/applications`).flush(apiPage(applications));
    fixture.detectChanges();
    // Una sola consulta de la cuenta para todas las filas.
    controller.expectOne(`${API}/me`).flush(apiOk({
      id: 1, fullName: 'Empresa', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER', 'EMPLOYER'],
    }));
    fixture.detectChanges();
    return fixture;
  }

  const rows = [APPLICATION, { ...APPLICATION, id: 4, applicantId: 32, applicantName: 'Luis' }];
  const triggers = (fixture: ReturnType<typeof open>): HTMLButtonElement[] =>
    Array.from(fixture.nativeElement.querySelectorAll('app-report-action .trigger'));

  afterEach(() => controller.verify());

  it('offers to report each applicant, with a single request for the account however many rows there are', () => {
    const fixture = open(rows);

    expect(triggers(fixture).map((button) => button.textContent?.trim())).toEqual(['Reportar', 'Reportar']);
  });

  it('reports the applicant of the row with their applicantId, and each row keeps its own marker', () => {
    const fixture = open(rows);

    reportThroughDialog(fixture, triggers(fixture)[1], 'HARASSMENT');
    expect(document.querySelectorAll('dialog').length).toBe(1);

    const request = controller.expectOne(`${API}/reports`);
    expect(request.request.body).toEqual({ targetType: 'USER', targetId: 32, category: 'HARASSMENT' });
    request.flush(apiOk({ id: 8, targetType: 'USER', targetId: 32, category: 'HARASSMENT', status: 'OPEN', createdAt: '2026-11-23T10:00:00Z' }), { status: 201, statusText: 'Created' });
    settle(fixture);

    expect(document.querySelectorAll('dialog').length).toBe(0);
    const sent = Array.from(fixture.nativeElement.querySelectorAll('app-report-action')) as HTMLElement[];
    expect(sent[1].textContent).toContain('Reporte enviado · en revisión');
    expect(sent[0].querySelector('.trigger')).not.toBeNull();
  });
});
