import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiPage } from '../../../../core/http/api-envelope.testing';
import { ApplicantApplication } from '../../../../core/applications/applications-api.service';
import { MyApplicationsPageComponent } from './my-applications-page.component';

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
