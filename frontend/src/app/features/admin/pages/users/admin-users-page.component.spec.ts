import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { AdminAccount } from '../../../../core/admin/admin-api.service';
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

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminUsersPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function open(accounts: AdminAccount[]) {
    const fixture = TestBed.createComponent(AdminUsersPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === BASE).flush(apiPage(accounts));
    fixture.detectChanges();
    return fixture;
  }

  const buttons = (fixture: { nativeElement: unknown }, index: number): string[] =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('article')[index].querySelectorAll('button'))
      .map((button) => button.textContent?.trim() ?? '');
  const text = (fixture: { nativeElement: unknown }) => (fixture.nativeElement as HTMLElement).textContent ?? '';
  const click = (fixture: { nativeElement: unknown; detectChanges(): void }, index: number, label: string) => {
    const button = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('article')[index].querySelectorAll('button'))
      .find((item) => item.textContent?.trim() === label) as HTMLButtonElement;
    button.click();
    fixture.detectChanges();
  };
  const fieldError = (fixture: { nativeElement: unknown }) =>
    (fixture.nativeElement as HTMLElement).querySelector('.field-error')?.textContent?.trim() ?? null;
  const actionError = (fixture: { nativeElement: unknown }, index: number) =>
    (fixture.nativeElement as HTMLElement).querySelectorAll('article')[index].querySelector('.action-error')?.textContent?.trim() ?? null;

  it('replaces the account with the one returned by the action, without reloading the list', () => {
    const fixture = open([account(1), account(2)]);
    const page = fixture.componentInstance;

    page.reason.set('Reportes acumulados');
    page.action(account(2), true);
    const suspension = controller.expectOne(`${BASE}/2/suspension`);
    suspension.flush(apiOk({ ...account(2, 'SUSPENDED'), suspensionReason: 'Reportes acumulados' }));

    expect(page.accounts().map((item) => [item.id, item.status])).toEqual([[1, 'ACTIVE'], [2, 'SUSPENDED']]);
    expect(page.message()).toBe('Cuenta actualizada.');
  });

  describe('warnings', () => {
    it('shows the warning count of each account', () => {
      const fixture = open([account(1, 'ACTIVE', 0), account(2, 'ACTIVE', 3)]);

      const counts = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('.warnings')).map((item) => item.textContent?.trim());
      expect(counts).toEqual(['Advertencias: 0', 'Advertencias: 3']);
    });

    it('offers «Advertir» and «Suspender» to an active account and only «Restaurar» to a suspended one', () => {
      const fixture = open([account(1), account(2, 'SUSPENDED')]);

      expect(buttons(fixture, 0)).toEqual(['Advertir', 'Suspender']);
      expect(buttons(fixture, 1)).toEqual(['Restaurar']);
    });

    it('warns with the trimmed reason, adds one to that account only, clears the reason and confirms', () => {
      const fixture = open([account(1, 'ACTIVE', 1), account(2, 'ACTIVE', 4)]);
      fixture.componentInstance.setReason('  Lenguaje ofensivo  ');

      click(fixture, 0, 'Advertir');
      const request = controller.expectOne(`${BASE}/1/warnings`);
      expect(request.request.method).toBe('POST');
      expect(request.request.body).toEqual({ reason: 'Lenguaje ofensivo' });
      request.flush(warning(1), { status: 201, statusText: 'Created' });
      fixture.detectChanges();

      expect(fixture.componentInstance.accounts().map((item) => item.warningCount)).toEqual([2, 4]);
      expect(fixture.componentInstance.reason()).toBe('');
      expect(text(fixture)).toContain('Advertencia registrada.');
      expect(fieldError(fixture)).toBeNull();
    });

    it('does not reload the list after warning', () => {
      const fixture = open([account(1)]);
      fixture.componentInstance.setReason('Motivo');

      click(fixture, 0, 'Advertir');
      controller.expectOne(`${BASE}/1/warnings`).flush(warning(1), { status: 201, statusText: 'Created' });

      controller.expectNone((r) => r.url === BASE);
    });

    it('does not send anything and shows the error under the field when the reason is empty or blank', () => {
      const fixture = open([account(1)]);

      click(fixture, 0, 'Advertir');
      expect(fieldError(fixture)).toBe('Escribe el motivo de la advertencia.');
      fixture.componentInstance.setReason('   ');
      click(fixture, 0, 'Advertir');
      expect(fieldError(fixture)).toBe('Escribe el motivo de la advertencia.');

      const textarea = (fixture.nativeElement as HTMLElement).querySelector('textarea')!;
      expect(textarea.getAttribute('aria-invalid')).toBe('true');
      controller.expectNone(`${BASE}/1/warnings`);
    });

    it('clears the field error as soon as a reason is written', () => {
      const fixture = open([account(1)]);
      click(fixture, 0, 'Advertir');
      expect(fieldError(fixture)).not.toBeNull();

      fixture.componentInstance.setReason('Motivo');
      fixture.detectChanges();

      expect(fieldError(fixture)).toBeNull();
    });

    it('shows the server message next to the buttons of that account, keeps the count and allows retrying', () => {
      const fixture = open([account(1, 'ACTIVE', 1), account(2)]);
      fixture.componentInstance.setReason('Motivo');

      click(fixture, 0, 'Advertir');
      controller.expectOne(`${BASE}/1/warnings`).flush(
        apiError('ADMIN_WARNING_FORBIDDEN', 'Solo un administrador puede advertir a otro administrador.'),
        { status: 403, statusText: 'Forbidden' });
      fixture.detectChanges();

      expect(actionError(fixture, 0)).toBe('Solo un administrador puede advertir a otro administrador.');
      expect(actionError(fixture, 1)).toBeNull();
      expect(fixture.componentInstance.accounts()[0].warningCount).toBe(1);
      expect(fixture.componentInstance.reason()).toBe('Motivo');
      expect(buttons(fixture, 0)).toEqual(['Advertir', 'Suspender']);
      const disabled = (fixture.nativeElement as HTMLElement).querySelector('article button') as HTMLButtonElement;
      expect(disabled.disabled).toBeFalse();
    });

    it('shows a generic message when the failure has no server message, and turns the indicator off', () => {
      const fixture = open([account(1)]);
      fixture.componentInstance.setReason('Motivo');

      click(fixture, 0, 'Advertir');
      expect(fixture.componentInstance.updatingAccountId()).toBe(1);
      controller.expectOne(`${BASE}/1/warnings`).error(new ProgressEvent('error'));
      fixture.detectChanges();

      expect(fixture.componentInstance.updatingAccountId()).toBeNull();
      expect(actionError(fixture, 0)).not.toBeNull();
    });

    it('disables the actions while one is running and does not send a second request', () => {
      const fixture = open([account(1), account(2)]);
      fixture.componentInstance.setReason('Motivo');

      click(fixture, 0, 'Advertir');
      const all = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('article button')) as HTMLButtonElement[];
      expect(all.every((button) => button.disabled)).toBeTrue();
      fixture.componentInstance.warn(account(2));

      controller.expectNone(`${BASE}/2/warnings`);
      controller.expectOne(`${BASE}/1/warnings`).flush(warning(1), { status: 201, statusText: 'Created' });
    });
  });

  describe('suspending and restoring', () => {
    it('shows the missing reason under the field, with the text for the action', () => {
      const fixture = open([account(1), account(2, 'SUSPENDED')]);

      click(fixture, 0, 'Suspender');
      expect(fieldError(fixture)).toBe('Escribe el motivo de la acción.');
      controller.expectNone(`${BASE}/1/suspension`);

      click(fixture, 1, 'Restaurar');
      expect(fieldError(fixture)).toBe('Escribe el motivo de la acción.');
      controller.expectNone(`${BASE}/2/restore`);
    });

    it('restores a suspended account with the reason and replaces it in the list', () => {
      const fixture = open([account(2, 'SUSPENDED', 2)]);
      fixture.componentInstance.setReason('Apelación aceptada');

      click(fixture, 0, 'Restaurar');
      const request = controller.expectOne(`${BASE}/2/restore`);
      expect(request.request.body).toEqual({ reason: 'Apelación aceptada' });
      request.flush(apiOk(account(2, 'ACTIVE', 2)));
      fixture.detectChanges();

      expect(buttons(fixture, 0)).toEqual(['Advertir', 'Suspender']);
      expect(text(fixture)).toContain('Cuenta actualizada.');
    });

    it('shows a failed suspension next to the buttons and turns the indicator off', () => {
      const fixture = open([account(1)]);
      fixture.componentInstance.setReason('Motivo');

      click(fixture, 0, 'Suspender');
      controller.expectOne(`${BASE}/1/suspension`).flush(
        apiError('LAST_ACTIVE_ADMIN', 'No se puede suspender a la última cuenta administradora activa.'),
        { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();

      expect(actionError(fixture, 0)).toBe('No se puede suspender a la última cuenta administradora activa.');
      expect(fixture.componentInstance.updatingAccountId()).toBeNull();
      expect(fixture.componentInstance.accounts()[0].status).toBe('ACTIVE');
    });
  });

  it('turns the loading indicator off when the list fails and says so', () => {
    const fixture = TestBed.createComponent(AdminUsersPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === BASE).flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(fixture.componentInstance.loading()).toBeFalse();
    expect(text(fixture)).toContain('No fue posible cargar las cuentas.');
  });
});
