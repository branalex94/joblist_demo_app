import { ApplicationRef } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { CompanyVerificationResponse } from '../../../../core/auth/auth-api.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { AdminCompanyVerificationsPageComponent } from './admin-company-verifications-page.component';

const BASE = 'http://localhost:8080/api/admin/company-verifications';
const request = (id: number): CompanyVerificationResponse => ({
  id, accountId: 40 + id, requesterName: `Solicitante ${id}`, companyName: `Empresa ${id}`, taxId: `90012${id}`, checkDigit: '7',
  status: 'PENDING', reviewReason: null, submittedAt: '2026-10-20T12:00:00Z', reviewedAt: null, reviewedBy: null,
});
const verified = (id: number): CompanyVerificationResponse => ({
  ...request(id), status: 'VERIFIED', reviewedAt: '2026-10-21T12:00:00Z', reviewedBy: '9',
});
const failure = (code: string, msg = 'x') => ({ data: null, code, msg, details: [], timestamp: '2026-10-20T12:00:00Z', path: '/' });

describe('AdminCompanyVerificationsPageComponent', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;
  let fixture: ComponentFixture<AdminCompanyVerificationsPageComponent> | undefined;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminCompanyVerificationsPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
  });

  afterEach(() => {
    // Un diálogo que el caso deja abierto se cierra aquí, y no debe quedar ninguno.
    (document.querySelector('dialog .buttons button') as HTMLButtonElement | null)?.click();
    settle();
    expect(document.querySelectorAll('dialog').length).toBe(0);
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
    controller.verify();
    fixture = undefined;
  });

  /** El diálogo se crea fuera de la pantalla: se revisa la pantalla, la aplicación y otra vez la pantalla. */
  function settle() {
    fixture?.detectChanges();
    TestBed.inject(ApplicationRef).tick();
    fixture?.detectChanges();
  }

  function open(items: CompanyVerificationResponse[]) {
    fixture = TestBed.createComponent(AdminCompanyVerificationsPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${BASE}/pending`).flush(apiPage(items));
    fixture.detectChanges();
    return fixture;
  }

  function openVerified(items: CompanyVerificationResponse[]) {
    open([]);
    fixture!.componentInstance.setFilter('VERIFIED');
    const call = controller.expectOne((r) => r.url === BASE);
    expect(call.request.params.get('status')).toBe('VERIFIED');
    call.flush(apiPage(items));
    fixture!.detectChanges();
    return fixture!;
  }

  const page = () => fixture!.nativeElement as HTMLElement;
  const textOf = () => page().textContent ?? '';
  const row = (id: number) => page().querySelector(`article[data-request-id="${id}"]`) as HTMLElement;
  const rowButton = (id: number, label: string) =>
    (Array.from(row(id).querySelectorAll('button')) as HTMLButtonElement[]).find((item) => item.textContent!.trim() === label)!;
  const buttonWith = (label: string) =>
    Array.from(page().querySelectorAll<HTMLButtonElement>('button')).find((item) => item.textContent?.includes(label));
  const dialog = () => document.querySelector('dialog') as HTMLDialogElement | null;
  const dialogButtons = () => Array.from(document.querySelectorAll('dialog .buttons button')) as HTMLButtonElement[];
  const reasonField = () => document.querySelector('dialog textarea') as HTMLTextAreaElement;
  const fieldError = () => document.querySelector('dialog .field-error')?.textContent?.trim() ?? null;
  const operationError = () => document.querySelector('dialog .operation-error')?.textContent?.trim() ?? null;

  /** Una persona enfoca el botón y lo pulsa; `click()` solo no mueve el foco. */
  function press(button: HTMLButtonElement) {
    button.focus();
    button.click();
    settle();
  }

  function type(text: string) {
    reasonField().value = text;
    reasonField().dispatchEvent(new Event('input'));
    settle();
  }

  function confirm() {
    dialogButtons()[1].click();
    settle();
  }

  describe('the list', () => {
    it('lists the pending requests with company, tax id and requester, no phone and no reason field', () => {
      const fixture = open([request(1), request(2)]);

      expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([1, 2]);
      expect(textOf()).toContain('Empresa 1');
      expect(textOf()).toContain('NIT o RUT 900121-7');
      expect(textOf()).toContain('Solicitante: Solicitante 1');
      expect(textOf()).not.toContain('+57');
      expect(page().querySelector('textarea')).toBeNull();
    });

    it('shows the empty state when nothing is pending', () => {
      open([]);

      expect(textOf()).toContain('No hay solicitudes de verificación pendientes.');
    });

    it('offers the pending and verified filters and starts on the pending ones', () => {
      const fixture = open([request(1)]);

      expect(fixture.componentInstance.filter()).toBe('PENDING');
      expect(buttonWith('Pendientes')?.getAttribute('aria-pressed')).toBe('true');
      expect(buttonWith('Verificadas')?.getAttribute('aria-pressed')).toBe('false');
    });

    it('lists the verified companies without approve and reject, and with «Revocar verificación»', () => {
      const fixture = openVerified([verified(1), verified(2)]);

      expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([1, 2]);
      expect(textOf()).toContain('Empresa 1');
      expect(textOf()).toContain('Verificada el');
      expect(textOf()).not.toContain('+57');
      expect(buttonWith('Aprobar')).toBeUndefined();
      expect(buttonWith('Rechazar')).toBeUndefined();
      expect(buttonWith('Revocar verificación')).toBeDefined();
      expect(page().querySelector('textarea')).toBeNull();
      expect(buttonWith('Verificadas')?.getAttribute('aria-pressed')).toBe('true');
    });

    it('shows its own empty state when no company is verified', () => {
      openVerified([]);

      expect(textOf()).toContain('No hay empresas verificadas.');
    });

    it('goes back to the pending requests', () => {
      const fixture = openVerified([verified(1)]);

      fixture.componentInstance.setFilter('PENDING');
      controller.expectOne((r) => r.url === `${BASE}/pending`).flush(apiPage([request(2)]));

      expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([2]);
    });

    it('does not change the filter while loading', () => {
      const fixture = open([]);
      fixture.componentInstance.setFilter('VERIFIED');
      const pendingLoad = controller.expectOne((r) => r.url === BASE);

      fixture.componentInstance.setFilter('PENDING');

      controller.expectNone((r) => r.url === `${BASE}/pending`);
      expect(fixture.componentInstance.filter()).toBe('VERIFIED');
      pendingLoad.flush(apiPage([]));
    });
  });

  describe('approving', () => {
    it('opens a dialog that names the company and says the reason is optional', () => {
      open([request(1)]);

      press(rowButton(1, 'Aprobar'));

      expect(dialog()!.querySelector('h2')!.textContent).toBe('Aprobar a Empresa 1');
      expect(dialog()!.querySelector('label')!.textContent).toContain('Motivo');
      expect(dialog()!.querySelector('label')!.textContent).toContain('(opcional)');
      expect(dialogButtons().map((item) => item.textContent!.trim())).toEqual(['Cancelar', 'Aprobar']);
    });

    it('approves without a reason, removes the request and tells it with a toast', () => {
      const fixture = open([request(1), request(2)]);
      press(rowButton(1, 'Aprobar'));

      confirm();
      const call = controller.expectOne(`${BASE}/1`);
      expect(call.request.method).toBe('PATCH');
      expect(call.request.body).toEqual({ approved: true });
      call.flush(apiOk({ ...request(1), status: 'VERIFIED' }));
      settle();

      expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([2]);
      expect(dialog()).toBeNull();
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Se aprobó a Empresa 1.']]);
    });

    it('approves with a trimmed reason', () => {
      open([request(1)]);
      press(rowButton(1, 'Aprobar'));
      type('  NIT consultado en el RUES ');

      confirm();
      const call = controller.expectOne(`${BASE}/1`);
      expect(call.request.body).toEqual({ approved: true, reason: 'NIT consultado en el RUES' });
      call.flush(apiOk({ ...request(1), status: 'VERIFIED' }));
      settle();
    });
  });

  describe('rejecting', () => {
    it('opens a destructive dialog that names the request', () => {
      open([request(1)]);

      press(rowButton(1, 'Rechazar'));

      expect(dialog()!.querySelector('h2')!.textContent).toBe('Rechazar la solicitud de Empresa 1');
      expect(dialog()!.querySelector('label')!.textContent).toContain('Motivo del rechazo');
      expect(dialogButtons()[1].getAttribute('data-variant')).toBe('danger');
    });

    it('rejects with the reason of that request only', () => {
      const fixture = open([request(1), request(2)]);
      press(rowButton(2, 'Rechazar'));
      type('NIT no coincide');

      confirm();
      const call = controller.expectOne(`${BASE}/2`);
      expect(call.request.body).toEqual({ approved: false, reason: 'NIT no coincide' });
      call.flush(apiOk({ ...request(2), status: 'REJECTED', reviewReason: 'NIT no coincide' }));
      settle();

      expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([1]);
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Se rechazó la solicitud de Empresa 2.']);
    });

    it('does not send a rejection with an empty or blank reason and marks the field', () => {
      open([request(1)]);
      press(rowButton(1, 'Rechazar'));

      for (const typed of ['', '   ']) {
        type(typed);
        confirm();

        expect(fieldError()).toBe('Escribe el motivo del rechazo.');
        expect(reasonField().getAttribute('aria-invalid')).toBe('true');
      }
      controller.expectNone(`${BASE}/1`);

      type('NIT no coincide');
      expect(fieldError()).toBeNull();
    });

    it('does not carry a reason from one request to another', () => {
      open([request(1), request(2)]);
      press(rowButton(1, 'Rechazar'));
      type('Motivo de la primera');
      dialogButtons()[0].click();
      settle();

      press(rowButton(2, 'Rechazar'));

      expect(reasonField().value).toBe('');
    });

    it('limits the reason to 500 characters', () => {
      open([request(1)]);
      press(rowButton(1, 'Rechazar'));

      expect(reasonField().getAttribute('maxlength')).toBe('500');
    });
  });

  describe('when the decision no longer applies', () => {
    for (const [status, code] of [[409, 'VERIFICATION_REQUEST_NOT_PENDING'], [404, 'VERIFICATION_REQUEST_NOT_FOUND']] as const) {
      it(`closes the dialog, removes the request and says so with a toast when the server answers ${code}`, () => {
        const fixture = open([request(1), request(2)]);
        press(rowButton(1, 'Aprobar'));

        confirm();
        controller.expectOne(`${BASE}/1`).flush(failure(code), { status, statusText: 'Error' });
        settle();

        expect(dialog()).toBeNull();
        expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([2]);
        expect(toasts.toasts().map((toast) => toast.text)).toEqual(['La solicitud ya no está pendiente.']);
      });
    }

    for (const [status, code] of [[409, 'VERIFICATION_NOT_REVOCABLE'], [404, 'VERIFICATION_REQUEST_NOT_FOUND']] as const) {
      it(`closes the dialog, removes the company and says so with a toast when revoking answers ${code}`, () => {
        const fixture = openVerified([verified(1), verified(2)]);
        press(rowButton(1, 'Revocar verificación'));
        type('NIT falso');

        confirm();
        controller.expectOne(`${BASE}/1/revocation`).flush(failure(code), { status, statusText: 'Error' });
        settle();

        expect(dialog()).toBeNull();
        expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([2]);
        expect(toasts.toasts().map((toast) => toast.text)).toEqual(['La verificación ya no estaba vigente.']);
      });
    }
  });

  describe('when the decision fails for another reason', () => {
    it('keeps the dialog open with the message and the reason, and the request in the list', () => {
      const fixture = open([request(1)]);
      press(rowButton(1, 'Rechazar'));
      type('NIT no coincide');

      confirm();
      controller.expectOne(`${BASE}/1`).flush(failure('INTERNAL_ERROR', 'No fue posible guardar la decisión.'), { status: 500, statusText: 'Error' });
      settle();

      expect(dialog()!.open).toBeTrue();
      expect(operationError()).toBe('No fue posible guardar la decisión.');
      expect(reasonField().value).toBe('NIT no coincide');
      expect(dialogButtons()[1].disabled).toBeFalse();
      expect(fixture.componentInstance.requests().length).toBe(1);
      expect(toasts.toasts()).toEqual([]);
    });

    it('blocks the dialog while sending, turns it off after a failure and lets the person retry', () => {
      open([request(1)]);
      press(rowButton(1, 'Aprobar'));

      confirm();
      expect(dialogButtons().every((item) => item.disabled)).toBeTrue();
      confirm();
      controller.expectOne(`${BASE}/1`).error(new ProgressEvent('error'));
      settle();

      expect(operationError()).not.toBeNull();
      expect(dialogButtons()[1].textContent!.trim()).toBe('Aprobar');

      confirm();
      controller.expectOne(`${BASE}/1`).flush(apiOk({ ...request(1), status: 'VERIFIED' }));
      settle();
      expect(dialog()).toBeNull();
    });
  });

  describe('revoking', () => {
    it('opens a dialog that says what happens to the company and its offers, asking for the reason', () => {
      openVerified([verified(1)]);

      press(rowButton(1, 'Revocar verificación'));

      expect(dialog()!.querySelector('h2')!.textContent).toBe('Revocar la verificación de Empresa 1');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('perderá el rol de empresa');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('ofertas de empleo activas quedarán inactivas');
      expect(dialog()!.querySelector('label')!.textContent).toContain('Motivo de la revocación');
      expect(dialogButtons().map((item) => item.textContent!.trim())).toEqual(['Cancelar', 'Revocar']);
      expect(dialogButtons()[1].getAttribute('data-variant')).toBe('danger');
      controller.expectNone(`${BASE}/1/revocation`);
    });

    it('sends nothing without a reason, not even with only spaces', () => {
      openVerified([verified(1)]);
      press(rowButton(1, 'Revocar verificación'));

      for (const typed of ['', '   ']) {
        type(typed);
        confirm();

        expect(fieldError()).toBe('Escribe el motivo de la revocación.');
        expect(reasonField().getAttribute('aria-invalid')).toBe('true');
      }
      controller.expectNone(`${BASE}/1/revocation`);
    });

    it('cancels without sending anything and without a toast', () => {
      openVerified([verified(1)]);
      press(rowButton(1, 'Revocar verificación'));
      type('NIT falso');

      dialogButtons()[0].click();
      settle();

      controller.expectNone(`${BASE}/1/revocation`);
      expect(toasts.toasts()).toEqual([]);
      expect(dialog()).toBeNull();
    });

    it('revokes with the trimmed reason, removes the company and tells it with a toast', () => {
      const fixture = openVerified([verified(1), verified(2)]);
      press(rowButton(1, 'Revocar verificación'));
      type('  NIT falso  ');

      confirm();
      const call = controller.expectOne(`${BASE}/1/revocation`);
      expect(call.request.method).toBe('PATCH');
      expect(call.request.body).toEqual({ reason: 'NIT falso' });
      call.flush(apiOk({ ...verified(1), status: 'REVOKED', reviewReason: 'NIT falso' }));
      settle();

      expect(fixture.componentInstance.requests().map((item) => item.id)).toEqual([2]);
      expect(dialog()).toBeNull();
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Se revocó la verificación de Empresa 1.']);
    });

    it('keeps the dialog open with the error and lets the person retry after another error', () => {
      const fixture = openVerified([verified(1)]);
      press(rowButton(1, 'Revocar verificación'));
      type('NIT falso');

      confirm();
      controller.expectOne(`${BASE}/1/revocation`).flush(failure('INTERNAL_ERROR', 'No fue posible revocar.'), { status: 500, statusText: 'Error' });
      settle();

      expect(operationError()).toBe('No fue posible revocar.');
      expect(reasonField().value).toBe('NIT falso');
      expect(fixture.componentInstance.requests().length).toBe(1);

      confirm();
      controller.expectOne(`${BASE}/1/revocation`).flush(apiOk({ ...verified(1), status: 'REVOKED' }));
      settle();
      expect(fixture.componentInstance.requests().length).toBe(0);
    });

    it('moves the focus to the heading when the last company leaves the list', () => {
      openVerified([verified(1)]);
      press(rowButton(1, 'Revocar verificación'));
      type('NIT falso');

      confirm();
      controller.expectOne(`${BASE}/1/revocation`).flush(apiOk({ ...verified(1), status: 'REVOKED' }));
      settle();

      expect(document.activeElement).toBe(page().querySelector('h1'));
    });
  });

  describe('loading', () => {
    it('shows the error of the pending list on the page, not in a toast, and turns the loading off', () => {
      fixture = TestBed.createComponent(AdminCompanyVerificationsPageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === `${BASE}/pending`).flush(null, { status: 500, statusText: 'Error' });
      fixture.detectChanges();

      expect(page().querySelector('app-error-state')!.textContent).toContain('No fue posible cargar las solicitudes pendientes.');
      expect(textOf()).not.toContain('No hay solicitudes de verificación pendientes.');
      expect(fixture.componentInstance.loading()).toBeFalse();
      expect(toasts.toasts()).toEqual([]);
    });

    it('shows the error of the verified list on the page', () => {
      open([]);
      fixture!.componentInstance.setFilter('VERIFIED');
      controller.expectOne((r) => r.url === BASE).flush(null, { status: 500, statusText: 'Error' });
      fixture!.detectChanges();

      expect(page().querySelector('app-error-state')!.textContent).toContain('No fue posible cargar las empresas verificadas.');
      expect(fixture!.componentInstance.loading()).toBeFalse();
    });

    it('reloads from the retry button', () => {
      fixture = TestBed.createComponent(AdminCompanyVerificationsPageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === `${BASE}/pending`).flush(null, { status: 500, statusText: 'Error' });
      fixture.detectChanges();

      buttonWith('Reintentar')!.click();
      controller.expectOne((r) => r.url === `${BASE}/pending`).flush(apiPage([request(1)]));
      fixture.detectChanges();

      expect(page().querySelector('app-error-state')).toBeNull();
      expect(fixture.componentInstance.requests().length).toBe(1);
    });
  });

  it('leaves no fixed result message on the page after a decision', () => {
    open([request(1), request(2)]);
    press(rowButton(1, 'Aprobar'));
    confirm();
    controller.expectOne(`${BASE}/1`).flush(apiOk({ ...request(1), status: 'VERIFIED' }));
    settle();

    expect(page().querySelector('.message')).toBeNull();
    expect(textOf()).not.toContain('Empresa aprobada.');
  });
});
