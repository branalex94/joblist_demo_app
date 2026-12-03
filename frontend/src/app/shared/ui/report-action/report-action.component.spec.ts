import { ApplicationRef, Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { ToastService } from '../../../core/feedback/toast.service';
import { apiError, apiOk } from '../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../core/http/api-error.interceptor';
import { ReporterAccountService, ReporterState } from '../../../core/moderation/reporter-account.service';
import { ReportTargetType } from '../../../core/moderation/report-labels';
import { ReportActionComponent } from './report-action.component';

const REPORTS = 'http://localhost:8080/api/reports';
const CREATED = { id: 5, targetType: 'OFFER', targetId: 7, category: 'SCAM', status: 'OPEN', createdAt: '2026-11-23T10:00:00Z' };

@Component({
  standalone: true,
  imports: [ReportActionComponent],
  template: `
    <h1>Detalle</h1>
    <app-report-action [targetType]="type" [targetId]="targetId" [ownerAccountId]="ownerId" [quiet]="quiet" label="Reportar oferta" />
    @if (second) {
      <app-report-action targetType="USER" [targetId]="21" [ownerAccountId]="null" label="Reportar al autor" />
    }
  `,
})
class HostComponent {
  type: ReportTargetType = 'OFFER';
  targetId = 7;
  ownerId: number | null = 21;
  quiet = false;
  second = false;
}

describe('ReportActionComponent', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;
  let current: ComponentFixture<HostComponent> | undefined;
  const state = signal<ReporterState>('verified');
  const accountId = signal<number | null>(99);

  function setup(options: { state?: ReporterState; accountId?: number | null; type?: ReportTargetType; ownerId?: number | null; quiet?: boolean; second?: boolean } = {}) {
    state.set(options.state ?? 'verified');
    accountId.set(options.accountId === undefined ? 99 : options.accountId);
    TestBed.configureTestingModule({
      imports: [HostComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
        { provide: ReporterAccountService, useValue: { state, accountId } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
    const fixture = TestBed.createComponent(HostComponent);
    current = fixture;
    if (options.type) {
      fixture.componentInstance.type = options.type;
    }
    if (options.ownerId !== undefined) {
      fixture.componentInstance.ownerId = options.ownerId;
    }
    fixture.componentInstance.quiet = options.quiet ?? false;
    fixture.componentInstance.second = options.second ?? false;
    fixture.detectChanges();
    return fixture;
  }

  /** El diálogo se crea fuera de la pantalla: se revisa la pantalla, la aplicación y otra vez la pantalla. */
  function settle() {
    current?.detectChanges();
    TestBed.inject(ApplicationRef).tick();
    current?.detectChanges();
  }

  afterEach(() => {
    // Un diálogo que el caso deja abierto se cierra aquí, y no debe quedar ninguno.
    (document.querySelector('dialog .buttons button') as HTMLButtonElement | null)?.click();
    settle();
    expect(document.querySelectorAll('dialog').length).toBe(0);
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
    controller.verify();
    current = undefined;
  });

  const root = (fixture: ComponentFixture<HostComponent>): HTMLElement => fixture.nativeElement;
  /** Solo lo que dibujan las acciones de reportar, sin el encabezado de la pantalla anfitriona. */
  const text = (fixture: ComponentFixture<HostComponent>) =>
    Array.from(root(fixture).querySelectorAll('app-report-action'))
      .map((action) => action.textContent ?? '')
      .join(' ')
      .replace(/\s+/g, ' ')
      .trim();
  const trigger = (fixture: ComponentFixture<HostComponent>, index = 0) =>
    root(fixture).querySelectorAll('.trigger')[index] as HTMLButtonElement;
  const dialog = () => document.querySelector('dialog') as HTMLDialogElement | null;
  const dialogButtons = () => Array.from(document.querySelectorAll('dialog .buttons button')) as HTMLButtonElement[];
  const reasonField = () => document.querySelector('dialog textarea') as HTMLTextAreaElement;
  const categorySelect = () => document.querySelector('dialog select') as HTMLSelectElement;
  const fieldError = () => document.querySelector('dialog .field-error')?.textContent?.trim() ?? null;
  const operationError = () => document.querySelector('dialog .operation-error')?.textContent?.trim() ?? null;

  /** Una persona enfoca el botón y lo pulsa; `click()` solo no mueve el foco. */
  function openDialog(fixture: ComponentFixture<HostComponent>, index = 0) {
    const button = trigger(fixture, index);
    button.focus();
    button.click();
    settle();
  }

  function choose(category: string) {
    categorySelect().value = category;
    categorySelect().dispatchEvent(new Event('change'));
    settle();
  }

  function write(value: string) {
    reasonField().value = value;
    reasonField().dispatchEvent(new Event('input'));
    settle();
  }

  function confirm() {
    dialogButtons()[1].click();
    settle();
  }

  describe('who sees it', () => {
    it('offers the action to a verified account that does not own the target', () => {
      const fixture = setup();

      expect(trigger(fixture).textContent?.trim()).toBe('Reportar oferta');
    });

    it('offers nothing to the owner of the target, whatever the account state', () => {
      expect(text(setup({ accountId: 21 }))).toBe('');
      TestBed.resetTestingModule();
      expect(text(setup({ state: 'unverified', accountId: 21 }))).toBe('');
    });

    it('tells an unverified account to verify it, without a form', () => {
      const fixture = setup({ state: 'unverified' });

      expect(text(fixture)).toBe('Verifica tu cuenta para reportar');
      expect(root(fixture).querySelector('form')).toBeNull();
      expect(trigger(fixture)).toBeUndefined();
    });

    it('offers a visitor the way to log in', () => {
      const fixture = setup({ state: 'guest', accountId: null });

      const link = root(fixture).querySelector('a.login') as HTMLAnchorElement;
      expect(link.getAttribute('href')).toBe('/login');
      expect(link.textContent).toContain('Inicia sesión');
    });

    it('offers the action when the screen does not know the owner of the target', () => {
      const fixture = setup({ ownerId: null });

      expect(trigger(fixture).textContent?.trim()).toBe('Reportar oferta');
    });

    it('does not repeat the verification notice or the login link when it is quiet', () => {
      expect(text(setup({ state: 'unverified', quiet: true }))).toBe('');
      TestBed.resetTestingModule();
      expect(text(setup({ state: 'guest', accountId: null, quiet: true }))).toBe('');
      TestBed.resetTestingModule();
      expect(trigger(setup({ quiet: true })).textContent?.trim()).toBe('Reportar oferta');
    });

    it('shows nothing while the account loads or when it could not be read', () => {
      expect(text(setup({ state: 'loading', accountId: null }))).toBe('');
      TestBed.resetTestingModule();
      expect(text(setup({ state: 'unavailable', accountId: null }))).toBe('');
    });
  });

  describe('the dialog', () => {
    it('opens with the name of the action as its title, the consequence, the category and the optional explanation', () => {
      const fixture = setup();

      openDialog(fixture);

      expect(dialog()!.open).toBeTrue();
      expect(dialog()!.querySelector('h2')!.textContent).toBe('Reportar oferta');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('El equipo de moderación lo revisará');
      expect(dialog()!.querySelector('label')!.textContent).toContain('Categoría');
      expect(dialog()!.textContent).toContain('Explicación');
      expect(dialog()!.querySelector('.hint')!.textContent).toContain('opcional');
      expect(dialogButtons().map((button) => button.textContent!.trim())).toEqual(['Cancelar', 'Reportar']);
      expect(root(fixture).querySelector('form')).toBeNull();
      expect(root(fixture).querySelector('textarea')).toBeNull();
    });

    it('offers the categories of an offer, with their Spanish labels', () => {
      const fixture = setup();
      openDialog(fixture);

      const options = Array.from(categorySelect().options).map((option) => option.textContent?.trim());
      expect(options).toEqual([
        'Elige una categoría', 'Oferta sospechosa', 'Información falsa', 'Contenido inapropiado', 'Posible estafa',
        'Spam', 'Contenido prohibido', 'Datos personales', 'Otro (indicar)',
      ]);
    });

    it('offers the categories of an account when the target is a user', () => {
      const fixture = setup({ type: 'USER' });
      fixture.detectChanges();
      openDialog(fixture);

      const options = Array.from(categorySelect().options).map((option) => option.textContent?.trim());
      expect(options).toEqual([
        'Elige una categoría', 'Suplantación', 'Acoso', 'Comportamiento sospechoso', 'Intento de estafa',
        'Datos personales', 'Otro (indicar)',
      ]);
    });

    it('keeps «Reportar» disabled until a category is chosen, and sends nothing without one', () => {
      const fixture = setup();
      openDialog(fixture);

      expect(dialogButtons()[1].disabled).toBeTrue();
      confirm();
      controller.expectNone(REPORTS);

      choose('SPAM');
      expect(dialogButtons()[1].disabled).toBeFalse();
      choose('');
      expect(dialogButtons()[1].disabled).toBeTrue();
    });

    it('asks to explain "Otro" under the explanation and does not call the server', () => {
      const fixture = setup();
      openDialog(fixture);
      choose('OTHER');
      expect(dialog()!.querySelector('.hint')).toBeNull();
      write('   ');

      confirm();

      expect(fieldError()).toBe('Indica de qué se trata');
      expect(reasonField().getAttribute('aria-invalid')).toBe('true');
      controller.expectNone(REPORTS);
    });

    it('does not require the explanation for any other category', () => {
      const fixture = setup();
      openDialog(fixture);
      choose('SPAM');

      confirm();

      expect(fieldError()).toBeNull();
      controller.expectOne(REPORTS).flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      settle();
    });

    it('counts the characters of the explanation and caps it at 1000', () => {
      const fixture = setup();
      openDialog(fixture);

      expect(reasonField().getAttribute('maxlength')).toBe('1000');
      write('Piden dinero');
      expect(dialog()!.querySelector('.counter')!.textContent).toContain('Quedan 988 caracteres');
    });

    it('starts empty every time: nothing carries over from a cancelled dialog', () => {
      const fixture = setup();
      openDialog(fixture);
      choose('SCAM');
      write('Texto que se descarta');
      dialogButtons()[0].click();
      settle();

      openDialog(fixture);

      expect(categorySelect().value).toBe('');
      expect(reasonField().value).toBe('');
      controller.expectNone(REPORTS);
      expect(toasts.toasts()).toEqual([]);
    });

    it('disables the fields and says it is sending while the request is in flight', () => {
      const fixture = setup();
      openDialog(fixture);
      choose('SPAM');

      confirm();

      expect(dialogButtons()[1].textContent).toContain('Enviando…');
      expect(dialogButtons().every((button) => button.disabled)).toBeTrue();
      expect(categorySelect().disabled).toBeTrue();
      expect(reasonField().disabled).toBeTrue();
      controller.expectOne(REPORTS).flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      settle();
    });
  });

  describe('sending', () => {
    it('sends the target, the category and the trimmed explanation, closes, tells it with a toast and leaves a marker', () => {
      const fixture = setup();
      openDialog(fixture);
      choose('SCAM');
      write('  Piden dinero por adelantado  ');

      confirm();
      const request = controller.expectOne(REPORTS);
      expect(request.request.body).toEqual({
        targetType: 'OFFER', targetId: 7, category: 'SCAM', explanation: 'Piden dinero por adelantado',
      });
      request.flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      settle();

      expect(dialog()).toBeNull();
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([
        ['success', 'Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva.'],
      ]);
      expect(text(fixture)).toContain('Reporte enviado · en revisión');
      expect(trigger(fixture)).toBeUndefined();
      expect(document.activeElement).toBe(root(fixture).querySelector('.marker'));
    });

    it('sends a report without explanation when the category does not need one', () => {
      const fixture = setup();
      openDialog(fixture);
      choose('SPAM');

      confirm();
      const request = controller.expectOne(REPORTS);
      expect(request.request.body).toEqual({ targetType: 'OFFER', targetId: 7, category: 'SPAM' });
      request.flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      settle();
    });

    it('shows a duplicate as information: closes with a toast and a marker, and no error', () => {
      const fixture = setup();
      openDialog(fixture);
      choose('SPAM');

      confirm();
      controller.expectOne(REPORTS).flush(
        apiError('REPORT_ALREADY_OPEN', 'Ya tienes un reporte activo sobre este objetivo.'), { status: 409, statusText: 'Conflict' });
      settle();

      expect(dialog()).toBeNull();
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Ya reportaste esto y sigue en revisión.']);
      expect(text(fixture)).toContain('Ya reportado · en revisión');
      expect(root(fixture).querySelector('.marker')!.getAttribute('data-kind')).toBe('existing');
      expect(trigger(fixture)).toBeUndefined();
    });

    it('leaves the marker on that action only, not on the other one of the same screen', () => {
      const fixture = setup({ second: true, accountId: 99 });
      openDialog(fixture, 0);
      choose('SPAM');
      confirm();
      controller.expectOne(REPORTS).flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      settle();

      expect(root(fixture).querySelectorAll('.marker').length).toBe(1);
      expect(root(fixture).querySelectorAll('.trigger').length).toBe(1);
      expect((root(fixture).querySelector('.trigger') as HTMLElement).textContent!.trim()).toBe('Reportar al autor');
    });

    it('does not leave a fixed result message in the page', () => {
      const fixture = setup();
      openDialog(fixture);
      choose('SPAM');
      confirm();
      controller.expectOne(REPORTS).flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      settle();

      expect(root(fixture).querySelector('.outcome')).toBeNull();
      expect(text(fixture)).not.toContain('Lo revisaremos');
    });
  });

  describe('the answer of the server', () => {
    function failWith(status: number, code: string, msg: string, details = [] as { field: string; code: string; msg: string }[]) {
      confirm();
      controller.expectOne(REPORTS).flush(apiError(code, msg, details), { status, statusText: 'Error' });
      settle();
    }

    function ready() {
      const fixture = setup();
      openDialog(fixture);
      choose('SPAM');
      return fixture;
    }

    it('shows the field error from the server in the dialog and keeps what was written', () => {
      ready();
      write('Texto que no se pierde');

      failWith(400, 'VALIDATION_FAILED', 'Explica el motivo.', [
        { field: 'explanation', code: 'REPORT_EXPLANATION_REQUIRED', msg: 'Explica el motivo del reporte.' },
      ]);

      expect(dialog()!.open).toBeTrue();
      expect(operationError()).toBe('Explica el motivo.');
      expect(reasonField().value).toBe('Texto que no se pierde');
      expect(categorySelect().value).toBe('SPAM');
      expect(toasts.toasts()).toEqual([]);
    });

    it('explains an account that is not enabled, next to the buttons', () => {
      ready();

      failWith(403, 'VERIFIED_ACCOUNT_REQUIRED', 'Se requiere una cuenta activa y verificada.');

      expect(operationError()).toBe('Verifica tu cuenta para reportar.');
    });

    it('explains a report against the own account', () => {
      ready();

      failWith(400, 'CANNOT_REPORT_OWN_ACCOUNT', 'La cuenta reportada es la propia.');

      expect(operationError()).toBe('No puedes reportar tu propia cuenta.');
    });

    it('shows the message of the server for a target that no longer exists and lets the person retry', () => {
      ready();

      failWith(404, 'REPORTED_OFFER_NOT_FOUND', 'La oferta reportada no existe.');

      expect(operationError()).toBe('La oferta reportada no existe.');
      expect(dialogButtons()[1].disabled).toBeFalse();
      expect(dialogButtons()[1].textContent!.trim()).toBe('Reportar');
    });

    it('turns the sending indicator off after any error, so the dialog is usable again, and a retry can succeed', () => {
      ready();

      failWith(500, 'INTERNAL_ERROR', 'Ocurrió un error inesperado.');

      expect(dialogButtons().every((button) => !button.disabled)).toBeTrue();
      expect(categorySelect().disabled).toBeFalse();
      expect(operationError()).toContain('Ocurrió un error inesperado.');

      confirm();
      controller.expectOne(REPORTS).flush(apiOk(CREATED), { status: 201, statusText: 'Created' });
      settle();
      expect(dialog()).toBeNull();
    });

    it('uses the general message when the answer carries no text at all', () => {
      ready();

      confirm();
      controller.expectOne(REPORTS).error(new ProgressEvent('error'));
      settle();

      expect(operationError()).not.toBe('');
      expect(operationError()).not.toBeNull();
    });
  });
});
