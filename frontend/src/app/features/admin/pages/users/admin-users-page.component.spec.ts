import { ApplicationRef } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { AdminAccount } from '../../../../core/admin/admin-api.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { AdminUsersPageComponent } from './admin-users-page.component';

const BASE = 'http://localhost:8080/api/admin/accounts';
const account = (id: number, status = 'ACTIVE', warningCount = 0): AdminAccount => ({
  id, fullName: `Cuenta ${id}`, phone: `+57300000000${id}`, phoneVerified: true, status, roles: ['USER'],
  suspendedUntil: null, suspensionReason: null, warningCount,
});
const warning = (id: number) => apiOk({
  id: 901, actorId: '7', targetType: 'USER', targetId: id, action: 'WARN', reason: 'Motivo', createdAt: '2026-11-27T12:00:00Z',
});

describe('AdminUsersPageComponent', () => {
  let controller: HttpTestingController;
  let fixture: ComponentFixture<AdminUsersPageComponent>;
  let toasts: ToastService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminUsersPageComponent],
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
  });

  function open(accounts: AdminAccount[]) {
    fixture = TestBed.createComponent(AdminUsersPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === BASE).flush(apiPage(accounts));
    fixture.detectChanges();
  }

  /**
   * El diálogo se crea fuera de la pantalla: hay que revisar la aplicación y la pantalla. En la aplicación real la
   * pantalla está conectada a `ApplicationRef` y el foco de retorno corre después de pintarla; aquí se reproduce ese
   * orden: primero la pantalla, luego la aplicación (que ejecuta lo que espera «el siguiente render») y otra vez la pantalla.
   */
  function settle() {
    fixture?.detectChanges();
    TestBed.inject(ApplicationRef).tick();
    fixture?.detectChanges();
  }

  const page = () => fixture.nativeElement as HTMLElement;
  const row = (id: number) => page().querySelector(`article[data-account-id="${id}"]`) as HTMLElement;
  const rowButtons = (id: number) => Array.from(row(id).querySelectorAll('button')) as HTMLButtonElement[];
  const rowButton = (id: number, label: string) => rowButtons(id).find((button) => button.textContent!.trim() === label)!;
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

  describe('each action opens its dialog', () => {
    it('«Advertir» asks for the reason of the warning and says what will happen', () => {
      open([account(1)]);

      press(rowButton(1, 'Advertir'));

      expect(dialog()!.open).toBeTrue();
      expect(dialog()!.querySelector('h2')!.textContent).toBe('Advertir a Cuenta 1');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('La persona recibirá un aviso con este motivo.');
      expect(dialog()!.querySelector('label')!.textContent).toContain('Motivo de la advertencia');
      expect(dialogButtons().map((button) => button.textContent!.trim())).toEqual(['Cancelar', 'Advertir']);
      expect(dialogButtons()[1].getAttribute('data-variant')).toBe('primary');
    });

    it('«Suspender» opens a destructive dialog that explains the loss of access', () => {
      open([account(1)]);

      press(rowButton(1, 'Suspender'));

      expect(dialog()!.querySelector('h2')!.textContent).toBe('Suspender a Cuenta 1');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('perderá el acceso y se cerrarán sus sesiones');
      expect(dialogButtons()[1].getAttribute('data-variant')).toBe('danger');
    });

    it('«Restaurar» opens its dialog for a suspended account', () => {
      open([account(2, 'SUSPENDED')]);

      press(rowButton(2, 'Restaurar'));

      expect(dialog()!.querySelector('h2')!.textContent).toBe('Restaurar a Cuenta 2');
      expect(dialogButtons()[1].textContent!.trim()).toBe('Restaurar');
    });

    it('offers «Advertir» and «Suspender» to an active account and only «Restaurar» to a suspended one', () => {
      open([account(1), account(2, 'SUSPENDED')]);

      expect(rowButtons(1).map((button) => button.textContent!.trim())).toEqual(['Advertir', 'Suspender']);
      expect(rowButtons(2).map((button) => button.textContent!.trim())).toEqual(['Restaurar']);
    });

    it('shows the warning count of each account', () => {
      open([account(1, 'ACTIVE', 0), account(2, 'ACTIVE', 3)]);

      const counts = Array.from(page().querySelectorAll('.warnings')).map((item) => item.textContent!.trim());
      expect(counts).toEqual(['Advertencias: 0', 'Advertencias: 3']);
    });
  });

  describe('the reason is required in the dialog', () => {
    it('shows the message of each action under the field and sends nothing', () => {
      open([account(1), account(2, 'SUSPENDED')]);
      const expectations: [HTMLButtonElement, string][] = [
        [rowButton(1, 'Advertir'), 'Escribe el motivo de la advertencia.'],
        [rowButton(1, 'Suspender'), 'Escribe el motivo de la suspensión.'],
        [rowButton(2, 'Restaurar'), 'Escribe el motivo de la restauración.'],
      ];

      for (const [button, message] of expectations) {
        press(button);
        confirm();
        expect(fieldError()).toBe(message);
        expect(reasonField().getAttribute('aria-invalid')).toBe('true');
        dialogButtons()[0].click();
        settle();
      }

      controller.expectNone((r) => r.method !== 'GET');
    });

    it('does not accept a reason made only of spaces', () => {
      open([account(1)]);
      press(rowButton(1, 'Advertir'));
      type('     ');

      confirm();

      expect(fieldError()).toBe('Escribe el motivo de la advertencia.');
      controller.expectNone(`${BASE}/1/warnings`);
    });
  });

  describe('warning', () => {
    it('sends the trimmed reason, closes, adds one to that account only and tells it with a toast', () => {
      open([account(1, 'ACTIVE', 1), account(2, 'ACTIVE', 4)]);
      press(rowButton(1, 'Advertir'));
      type('  Lenguaje ofensivo  ');

      confirm();
      const request = controller.expectOne(`${BASE}/1/warnings`);
      expect(request.request.method).toBe('POST');
      expect(request.request.body).toEqual({ reason: 'Lenguaje ofensivo' });
      request.flush(warning(1), { status: 201, statusText: 'Created' });
      settle();

      expect(dialog()).toBeNull();
      expect(Array.from(page().querySelectorAll('.warnings')).map((item) => item.textContent!.trim())).toEqual(['Advertencias: 2', 'Advertencias: 4']);
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Se advirtió a Cuenta 1.']]);
    });

    it('does not reload the list after warning', () => {
      open([account(1)]);
      press(rowButton(1, 'Advertir'));
      type('Motivo');

      confirm();
      controller.expectOne(`${BASE}/1/warnings`).flush(warning(1), { status: 201, statusText: 'Created' });
      settle();

      controller.expectNone((r) => r.url === BASE);
    });

    it('gives the focus back to the «Advertir» button the person pressed', () => {
      open([account(1)]);
      const advertir = rowButton(1, 'Advertir');
      press(advertir);
      type('Motivo');

      confirm();
      controller.expectOne(`${BASE}/1/warnings`).flush(warning(1), { status: 201, statusText: 'Created' });
      settle();

      expect(document.activeElement).toBe(advertir);
    });
  });

  describe('suspending and restoring', () => {
    it('suspends with the trimmed reason, replaces the account, tells it with a toast and moves the focus to the row', () => {
      open([account(1), account(2)]);
      press(rowButton(1, 'Suspender'));
      type('  Reportes acumulados  ');

      confirm();
      const request = controller.expectOne(`${BASE}/1/suspension`);
      expect(request.request.method).toBe('PATCH');
      expect(request.request.body).toEqual({ suspendedUntil: null, reason: 'Reportes acumulados' });
      request.flush(apiOk({ ...account(1, 'SUSPENDED'), suspensionReason: 'Reportes acumulados' }));
      settle();

      expect(dialog()).toBeNull();
      expect(rowButtons(1).map((button) => button.textContent!.trim())).toEqual(['Restaurar']);
      expect(rowButtons(2).map((button) => button.textContent!.trim())).toEqual(['Advertir', 'Suspender']);
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Se suspendió a Cuenta 1.']);
      // El botón que abrió el diálogo ya no existe: el foco va al primer botón de la fila.
      expect(document.activeElement).toBe(rowButtons(1)[0]);
    });

    it('restores with the trimmed reason, replaces the account and moves the focus to the row', () => {
      open([account(2, 'SUSPENDED', 2)]);
      press(rowButton(2, 'Restaurar'));
      type('Apelación aceptada');

      confirm();
      const request = controller.expectOne(`${BASE}/2/restore`);
      expect(request.request.method).toBe('PATCH');
      expect(request.request.body).toEqual({ reason: 'Apelación aceptada' });
      request.flush(apiOk(account(2, 'ACTIVE', 2)));
      settle();

      expect(rowButtons(2).map((button) => button.textContent!.trim())).toEqual(['Advertir', 'Suspender']);
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Se restauró a Cuenta 2.']);
      expect(document.activeElement).toBe(rowButtons(2)[0]);
    });
  });

  describe('when the server rejects the action', () => {
    it('keeps the dialog open with the server message and the reason, leaves the account as it was and shows no toast', () => {
      open([account(1)]);
      press(rowButton(1, 'Suspender'));
      type('Cuenta comprometida');

      confirm();
      controller.expectOne(`${BASE}/1/suspension`).flush(
        apiError('LAST_ACTIVE_ADMIN', 'No se puede suspender a la última cuenta administradora activa.'),
        { status: 409, statusText: 'Conflict' });
      settle();

      expect(dialog()!.open).toBeTrue();
      expect(operationError()).toBe('No se puede suspender a la última cuenta administradora activa.');
      expect(reasonField().value).toBe('Cuenta comprometida');
      expect(dialogButtons()[1].disabled).toBeFalse();
      expect(rowButtons(1).map((button) => button.textContent!.trim())).toEqual(['Advertir', 'Suspender']);
      expect(toasts.toasts()).toEqual([]);
    });

    it('lets the person retry from the same dialog', () => {
      open([account(1, 'ACTIVE', 0)]);
      press(rowButton(1, 'Advertir'));
      type('Motivo');
      confirm();
      controller.expectOne(`${BASE}/1/warnings`).flush(
        apiError('INTERNAL_ERROR', 'No fue posible completar la acción.'), { status: 500, statusText: 'Server Error' });
      settle();

      confirm();
      controller.expectOne(`${BASE}/1/warnings`).flush(warning(1), { status: 201, statusText: 'Created' });
      settle();

      expect(dialog()).toBeNull();
      expect(toasts.toasts().length).toBe(1);
    });
  });

  describe('cancelling', () => {
    it('sends nothing, shows no toast and gives the focus back', () => {
      open([account(1)]);
      const advertir = rowButton(1, 'Advertir');
      press(advertir);
      type('Un motivo que se descarta');

      dialogButtons()[0].click();
      settle();

      controller.expectNone((r) => r.method !== 'GET');
      expect(toasts.toasts()).toEqual([]);
      expect(dialog()).toBeNull();
      expect(document.activeElement).toBe(advertir);
    });

    it('does not carry a reason from one account to the next', () => {
      open([account(1), account(2)]);
      press(rowButton(1, 'Advertir'));
      type('Motivo de la primera cuenta');
      dialogButtons()[0].click();
      settle();

      press(rowButton(2, 'Advertir'));

      expect(reasonField().value).toBe('');
    });
  });

  describe('the page itself', () => {
    it('has no reason field of its own, not even while a dialog is open', () => {
      open([account(1)]);
      expect(page().querySelector('textarea')).toBeNull();

      press(rowButton(1, 'Advertir'));

      expect(page().querySelector('textarea')).toBeNull();
      expect(reasonField()).not.toBeNull();
    });

    it('leaves no fixed result message after an action', () => {
      open([account(1)]);
      press(rowButton(1, 'Advertir'));
      type('Motivo');
      confirm();
      controller.expectOne(`${BASE}/1/warnings`).flush(warning(1), { status: 201, statusText: 'Created' });
      settle();

      expect(page().querySelector('.message')).toBeNull();
      expect(page().textContent).not.toContain('Cuenta actualizada');
      expect(page().textContent).not.toContain('Advertencia registrada');
    });

    it('shows a load failure on the page, not in a toast, and turns the loading off', () => {
      fixture = TestBed.createComponent(AdminUsersPageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === BASE).flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      fixture.detectChanges();

      expect(fixture.componentInstance.loading()).toBeFalse();
      expect(page().querySelector('app-error-state')!.textContent).toContain('No fue posible cargar las cuentas.');
      expect(toasts.toasts()).toEqual([]);
      expect(page().textContent).not.toContain('No hay cuentas.');
    });
  });
});
