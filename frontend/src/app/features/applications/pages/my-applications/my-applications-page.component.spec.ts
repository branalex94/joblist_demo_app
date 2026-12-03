import { ApplicationRef, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { SessionService } from '../../../../core/auth/session.service';
import { ApplicantApplication } from '../../../../core/applications/applications-api.service';
import { MyApplicationsPageComponent } from './my-applications-page.component';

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

function application(id: number, status: ApplicantApplication['status']): ApplicantApplication {
  return { id, offerId: 10 + id, offerTitle: `Oferta ${id}`, status, appliedAt: '2026-11-19T12:00:00Z' };
}

describe('MyApplicationsPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [MyApplicationsPageComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function open(items: ApplicantApplication[]) {
    const fixture = TestBed.createComponent(MyApplicationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/applications/mine`).flush(apiPage(items));
    fixture.detectChanges();
    return fixture;
  }

  function cards(fixture: ReturnType<typeof open>): HTMLElement[] {
    return Array.from(fixture.nativeElement.querySelectorAll('app-card'));
  }

  it('shows a closed application as "Oferta cerrada" without a link to the no longer public offer', () => {
    const [card] = cards(open([application(1, 'CLOSED')]));

    expect(card.textContent).toContain('Oferta cerrada');
    expect(card.querySelector('a[href^="/offers/"]')).toBeNull();
  });

  it('keeps the link to the offer for the applications that are not closed', () => {
    const items = cards(open([application(1, 'SUBMITTED'), application(2, 'ACCEPTED')]));

    expect(items.length).toBe(2);
    items.forEach((card) => expect(card.querySelector('a[href^="/offers/"]')).not.toBeNull());
  });

  it('labels every status, including the one the system assigns when the offer is closed', () => {
    const fixture = open([]);
    const labels = (['SUBMITTED', 'IN_REVIEW', 'ACCEPTED', 'REJECTED', 'WITHDRAWN', 'CLOSED'] as const)
      .map((status) => fixture.componentInstance.statusLabel(status));

    expect(labels).toEqual(['Enviada', 'En revisión', 'Aceptada', 'No seleccionada', 'Retirada', 'Oferta cerrada']);
  });
});

describe('MyApplicationsPageComponent reporting', () => {
  let controller: HttpTestingController;

  function open(items: ApplicantApplication[]) {
    TestBed.configureTestingModule({
      imports: [MyApplicationsPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: signal('token') } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MyApplicationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/applications/mine`).flush(apiPage(items));
    fixture.detectChanges();
    controller.expectOne(`${API}/me`).flush(apiOk({
      id: 1, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
    }));
    fixture.detectChanges();
    return fixture;
  }

  afterEach(() => controller.verify());

  it('offers to report the offer of every application, including a closed one', () => {
    const fixture = open([application(1, 'SUBMITTED'), application(2, 'CLOSED')]);

    const labels = Array.from(fixture.nativeElement.querySelectorAll('app-report-action .trigger') as NodeListOf<HTMLElement>)
      .map((button) => button.textContent?.trim());
    expect(labels).toEqual(['Reportar oferta', 'Reportar oferta']);
  });

  it('reports the offer of the application with its offerId', () => {
    const fixture = open([application(1, 'SUBMITTED'), application(2, 'ACCEPTED')]);

    reportThroughDialog(fixture, fixture.nativeElement.querySelectorAll('app-report-action .trigger')[1] as HTMLButtonElement, 'FALSE_INFORMATION');

    const request = controller.expectOne(`${API}/reports`);
    expect(request.request.body).toEqual({ targetType: 'OFFER', targetId: 12, category: 'FALSE_INFORMATION' });
    request.flush(apiOk({ id: 8, targetType: 'OFFER', targetId: 12, category: 'FALSE_INFORMATION', status: 'OPEN', createdAt: '2026-11-23T10:00:00Z' }), { status: 201, statusText: 'Created' });
    settle(fixture);
  });
});
