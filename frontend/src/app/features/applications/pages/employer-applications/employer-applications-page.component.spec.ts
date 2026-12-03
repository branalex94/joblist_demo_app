import { ApplicationRef, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { ToastService } from '../../../../core/feedback/toast.service';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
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

describe('EmployerApplicationsPageComponent deciding', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;
  let current: { detectChanges(): void } | undefined;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [EmployerApplicationsPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ offerId: '5' }) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
  });

  afterEach(() => {
    // Un diálogo que el caso deja abierto se cierra aquí, y no debe quedar ninguno.
    (document.querySelector('dialog .buttons button') as HTMLButtonElement | null)?.click();
    if (current) settle(current);
    expect(document.querySelectorAll('dialog').length).toBe(0);
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
    controller.verify();
    current = undefined;
  });

  function open(applications: EmployerApplication[]) {
    const fixture = TestBed.createComponent(EmployerApplicationsPageComponent);
    current = fixture;
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/offers/5/applications`).flush(apiPage(applications));
    fixture.detectChanges();
    return fixture;
  }
  type Fixture = ReturnType<typeof open>;

  const dialog = () => document.querySelector('dialog') as HTMLDialogElement | null;
  const dialogButtons = () => Array.from(document.querySelectorAll('dialog .buttons button')) as HTMLButtonElement[];
  const rowButton = (fixture: Fixture, label: string) =>
    (Array.from(fixture.nativeElement.querySelectorAll('.actions app-button')) as HTMLElement[])
      .find((host) => host.textContent?.trim() === label)?.querySelector('button') as HTMLButtonElement;

  /** Una persona enfoca el botón y lo pulsa; `click()` solo no mueve el foco. */
  function press(fixture: Fixture, button: HTMLButtonElement) {
    button.focus();
    button.click();
    settle(fixture);
  }

  function confirm(fixture: Fixture) {
    dialogButtons()[1].click();
    settle(fixture);
  }

  const answer = (updated: Partial<EmployerApplication>) => apiOk({ ...APPLICATION, ...updated });

  describe('accepting and not selecting', () => {
    it('asks to confirm accepting, says it cannot be undone and focuses «Cancelar», sending nothing', () => {
      const fixture = open([APPLICATION]);

      press(fixture, rowButton(fixture, 'Aceptar'));

      expect(dialog()!.querySelector('h2')!.textContent).toBe('Aceptar a Ana');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('pasará a «Aceptada»');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('no se podrá cambiar');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('Mis postulaciones');
      expect(dialog()!.querySelector('textarea')).toBeNull();
      expect(dialogButtons().map((button) => button.textContent!.trim())).toEqual(['Cancelar', 'Aceptar']);
      expect(document.activeElement).toBe(dialogButtons()[0]);
      controller.expectNone((r) => r.url.includes('/status'));
    });

    it('accepts on confirmation, shows the application as accepted and tells it with a toast', () => {
      const fixture = open([APPLICATION]);
      press(fixture, rowButton(fixture, 'Aceptar'));

      confirm(fixture);
      const request = controller.expectOne((r) => r.url.includes('/applications/3'));
      expect(request.request.body).toEqual({ status: 'ACCEPTED' });
      request.flush(answer({ status: 'ACCEPTED' }));
      settle(fixture);

      expect(dialog()).toBeNull();
      expect(fixture.nativeElement.querySelector('.status').textContent).toContain('Aceptada');
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Se aceptó a Ana.']]);
      expect(rowButton(fixture, 'Aceptar')).toBeUndefined();
    });

    it('does not select on confirmation with a destructive dialog and its own toast', () => {
      const fixture = open([APPLICATION]);
      press(fixture, rowButton(fixture, 'No seleccionar'));
      expect(dialog()!.querySelector('h2')!.textContent).toBe('No seleccionar a Ana');
      expect(dialogButtons()[1].getAttribute('data-variant')).toBe('danger');

      confirm(fixture);
      const request = controller.expectOne((r) => r.url.includes('/applications/3'));
      expect(request.request.body).toEqual({ status: 'REJECTED' });
      request.flush(answer({ status: 'REJECTED' }));
      settle(fixture);

      expect(fixture.nativeElement.querySelector('.status').textContent).toContain('No seleccionada');
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Ana quedó como «No seleccionada».']);
    });

    it('sends nothing, shows no toast and keeps the status when the confirmation is cancelled', () => {
      const fixture = open([APPLICATION]);
      press(fixture, rowButton(fixture, 'Aceptar'));

      dialogButtons()[0].click();
      settle(fixture);

      controller.expectNone((r) => r.url.includes('/applications/3'));
      expect(toasts.toasts()).toEqual([]);
      expect(fixture.componentInstance.applications()[0].status).toBe('SUBMITTED');
    });

    it('keeps the dialog open with the server message when the change is rejected', () => {
      const fixture = open([APPLICATION]);
      press(fixture, rowButton(fixture, 'Aceptar'));

      confirm(fixture);
      controller.expectOne((r) => r.url.includes('/applications/3')).flush(
        apiError('APPLICATION_STATUS_INVALID', 'La postulación ya no admite ese cambio.'), { status: 409, statusText: 'Conflict' });
      settle(fixture);

      expect(dialog()!.open).toBeTrue();
      expect(dialog()!.querySelector('.operation-error')!.textContent).toContain('La postulación ya no admite ese cambio.');
      expect(fixture.componentInstance.applications()[0].status).toBe('SUBMITTED');
      expect(dialogButtons().every((button) => !button.disabled)).toBeTrue();
      expect(toasts.toasts()).toEqual([]);
    });

    it('moves the focus into the card when the buttons that opened the dialog are gone', () => {
      const fixture = open([APPLICATION]);
      press(fixture, rowButton(fixture, 'Aceptar'));

      confirm(fixture);
      controller.expectOne((r) => r.url.includes('/applications/3')).flush(answer({ status: 'ACCEPTED' }));
      settle(fixture);

      const card = fixture.nativeElement.querySelector('[data-application-id="3"]') as HTMLElement;
      expect(card.contains(document.activeElement)).toBeTrue();
    });
  });

  describe('marking in review', () => {
    it('is a direct click: no dialog, the status changes and a toast says so', () => {
      const fixture = open([APPLICATION]);

      press(fixture, rowButton(fixture, 'Marcar en revisión'));
      expect(dialog()).toBeNull();
      const request = controller.expectOne((r) => r.url.includes('/applications/3'));
      expect(request.request.body).toEqual({ status: 'IN_REVIEW' });
      request.flush(answer({ status: 'IN_REVIEW' }));
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('.status').textContent).toContain('En revisión');
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'La postulación de Ana quedó en revisión.']]);
      expect(fixture.componentInstance.updatingApplicationId()).toBeNull();
    });

    it('shows an error toast that stays and makes the action available again when it fails', () => {
      const fixture = open([APPLICATION]);

      press(fixture, rowButton(fixture, 'Marcar en revisión'));
      controller.expectOne((r) => r.url.includes('/applications/3')).flush(
        apiError('INTERNAL_ERROR', 'No se pudo guardar.'), { status: 500, statusText: 'Server Error' });
      fixture.detectChanges();

      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['error', 'No se pudo guardar.']]);
      expect(fixture.componentInstance.updatingApplicationId()).toBeNull();
      expect(rowButton(fixture, 'Marcar en revisión').disabled).toBeFalse();
      expect(fixture.nativeElement.querySelector('app-error-state')).toBeNull();
    });
  });

  describe('contact and loading', () => {
    it('shows an error toast, not a fixed error, when the phone cannot be consulted', () => {
      const fixture = open([APPLICATION]);

      fixture.componentInstance.revealContact(APPLICATION);
      controller.expectOne(`${API}/applications/3/contact`).flush(
        apiError('CONTACT_NOT_AVAILABLE', 'El contacto no está disponible.'), { status: 403, statusText: 'Forbidden' });
      fixture.detectChanges();

      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['error', 'El contacto no está disponible.']]);
      expect(fixture.componentInstance.revealingApplicationId()).toBeNull();
      expect(fixture.nativeElement.querySelector('app-error-state')).toBeNull();
    });

    it('shows a load failure on the page, not in a toast, without the empty message', () => {
      const fixture = TestBed.createComponent(EmployerApplicationsPageComponent);
      current = fixture;
      fixture.detectChanges();
      controller.expectOne((r) => r.url === `${API}/offers/5/applications`).flush(
        apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      fixture.detectChanges();

      expect(fixture.componentInstance.loading()).toBeFalse();
      expect(fixture.nativeElement.querySelector('app-error-state').textContent).toContain('Error');
      expect(fixture.nativeElement.textContent).not.toContain('Aún no se han recibido postulaciones.');
      expect(toasts.toasts()).toEqual([]);
    });
  });
});
