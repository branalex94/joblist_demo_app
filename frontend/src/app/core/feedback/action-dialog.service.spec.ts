import { ApplicationRef, Component, TemplateRef, ViewChild, computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, Subject, Subscription, of, throwError } from 'rxjs';
import { ApiFailure } from '../http/api-failure';
import { ActionDialogBodyContext, ActionDialogConfig } from './action-dialog.model';
import { ActionDialogService } from './action-dialog.service';
import { ToastService } from './toast.service';

/**
 * Una pantalla de prueba con lo que tiene la de reportes: un control que abre el diálogo, un encabezado y campos propios
 * (la acción y la fecha de fin) declarados en su propia plantilla y enlazados a sus propias señales.
 */
@Component({
  standalone: true,
  template: `
    <main>
      <h1>Cuentas de usuario</h1>
      <button id="opener" type="button">Advertir</button>
      <button id="row-button" type="button">Primera acción de la fila</button>
    </main>
    <ng-template #fields let-busy="busy">
      <label>
        Acción
        <select id="own-action" [disabled]="busy()" (change)="action.set($any($event.target).value)">
          <option value="">Elige una acción</option>
          <option value="HIDE">Ocultar</option>
        </select>
      </label>
      <label>
        Fin de la suspensión
        <input id="own-until" type="datetime-local" [disabled]="busy()" (input)="until.set($any($event.target).value)" />
      </label>
    </ng-template>
  `,
})
class ScreenComponent {
  readonly action = signal('');
  readonly until = signal('');
  readonly valid = computed(() => this.action() !== '');
  @ViewChild('fields', { static: true }) fields!: TemplateRef<ActionDialogBodyContext>;
}

const REASON = { label: 'Motivo de la advertencia', required: true, maxLength: 1000, missingMessage: 'Escribe el motivo de la advertencia.' };

describe('ActionDialogService', () => {
  let service: ActionDialogService;
  let toasts: ToastService;
  let appRef: ApplicationRef;
  let screen: ComponentFixture<ScreenComponent>;
  const subscriptions: Subscription[] = [];

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [ScreenComponent] });
    service = TestBed.inject(ActionDialogService);
    toasts = TestBed.inject(ToastService);
    appRef = TestBed.inject(ApplicationRef);
    screen = TestBed.createComponent(ScreenComponent);
    screen.detectChanges();
  });

  afterEach(() => {
    subscriptions.splice(0).forEach((subscription) => subscription.unsubscribe());
    // Ningún caso debe dejar un diálogo en el documento.
    expect(document.querySelectorAll('dialog').length).toBe(0);
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
  });

  const dialog = () => document.querySelector('dialog') as HTMLDialogElement | null;
  const textarea = () => document.querySelector('dialog textarea') as HTMLTextAreaElement | null;
  const buttons = () => Array.from(document.querySelectorAll('dialog .buttons button')) as HTMLButtonElement[];
  const flush = () => appRef.tick();

  function config<T = string>(overrides: Partial<ActionDialogConfig<T>> = {}): ActionDialogConfig<T> {
    return {
      title: 'Advertir a Ana Torres',
      description: 'La persona recibirá un aviso con este motivo.',
      confirmLabel: 'Advertir',
      reason: REASON,
      run: (() => of('ok')) as unknown as ActionDialogConfig<T>['run'],
      successMessage: (() => 'Se advirtió a Ana Torres.') as ActionDialogConfig<T>['successMessage'],
      ...overrides,
    };
  }

  /** Abre el diálogo y recoge lo que emite. */
  function open<T = string>(overrides: Partial<ActionDialogConfig<T>> = {}) {
    const state = { results: [] as T[], completed: false, errors: [] as unknown[] };
    subscriptions.push(
      service.open(config(overrides)).subscribe({
        next: (value) => state.results.push(value),
        complete: () => (state.completed = true),
        error: (error) => state.errors.push(error),
      }),
    );
    flush();
    return state;
  }

  function type(text: string) {
    const field = textarea()!;
    field.value = text;
    field.dispatchEvent(new Event('input'));
    flush();
  }

  function confirm() {
    buttons()[1].click();
    flush();
  }

  it('does not open anything until it is subscribed to', () => {
    service.open(config());
    flush();

    expect(dialog()).toBeNull();
  });

  it('opens a modal dialog with the title, the consequence and the reason field', () => {
    open();

    expect(dialog()!.open).toBeTrue();
    expect(dialog()!.querySelector('h2')!.textContent).toBe('Advertir a Ana Torres');
    expect(textarea()).not.toBeNull();
    expect(buttons().map((button) => button.textContent!.trim())).toEqual(['Cancelar', 'Advertir']);
  });

  describe('success', () => {
    it('delivers the result once, completes, shows the toast and leaves no dialog in the page', () => {
      const state = open({ run: ({ reason }) => of('resultado: ' + reason), successMessage: (result: string) => `Hecho (${result})` });
      type('Lenguaje ofensivo');

      confirm();

      expect(state.results).toEqual(['resultado: Lenguaje ofensivo']);
      expect(state.completed).toBeTrue();
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Hecho (resultado: Lenguaje ofensivo)']]);
      expect(dialog()).toBeNull();
    });

    it('delivers a single result even if the operation emits more than once', () => {
      const state = open({ run: () => of('uno', 'dos') });
      type('Motivo');

      confirm();

      expect(state.results).toEqual(['uno']);
    });

    it('does not send a second request when the confirmation is pressed again while sending', () => {
      const pending = new Subject<string>();
      const run = jasmine.createSpy('run').and.returnValue(pending.asObservable());
      open({ run });
      type('Motivo');

      confirm();
      dialog()!.querySelector('form')!.requestSubmit();
      flush();

      expect(run).toHaveBeenCalledTimes(1);
      pending.next('ok');
      pending.complete();
    });
  });

  describe('cancellation', () => {
    it('completes without emitting, without a toast, and leaves no dialog', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      const state = open({ run });
      type('Motivo');

      buttons()[0].click();
      flush();

      expect(state.results).toEqual([]);
      expect(state.completed).toBeTrue();
      expect(toasts.toasts()).toEqual([]);
      expect(run).not.toHaveBeenCalled();
      expect(dialog()).toBeNull();
    });

    it('closes the dialog when the caller unsubscribes before the result', () => {
      const subscription = service.open(config()).subscribe();
      flush();
      expect(dialog()).not.toBeNull();

      subscription.unsubscribe();

      expect(dialog()).toBeNull();
    });
  });

  describe('errors', () => {
    it('keeps the dialog open with the server message and the text written, and does not show a toast', () => {
      const state = open({ run: () => throwError(() => new ApiFailure('No se puede suspender a la última cuenta administradora activa.', 409, '/x', 'LAST_ACTIVE_ADMIN')) });
      type('Cuenta comprometida');

      confirm();

      expect(dialog()!.open).toBeTrue();
      expect(document.querySelector('dialog .operation-error')!.textContent!.trim()).toBe('No se puede suspender a la última cuenta administradora activa.');
      expect(textarea()!.value).toBe('Cuenta comprometida');
      expect(state.results).toEqual([]);
      expect(state.completed).toBeFalse();
      expect(state.errors).toEqual([]);
      expect(toasts.toasts()).toEqual([]);
    });

    it('turns «Enviando…» off after an error and lets the person retry until it works', () => {
      let fails = true;
      const state = open({ run: () => (fails ? throwError(() => new ApiFailure('Falló.', 500, '/x', 'INTERNAL_ERROR')) : of('listo')) });
      type('Motivo');
      confirm();
      expect(buttons()[1].textContent!.trim()).toBe('Advertir');
      expect(buttons()[1].disabled).toBeFalse();

      fails = false;
      confirm();

      expect(state.results).toEqual(['listo']);
      expect(toasts.toasts().length).toBe(1);
      expect(dialog()).toBeNull();
    });
  });

  describe('a reason whose obligation depends on an own field', () => {
    it('follows the screen: a signal that changes while the dialog is open changes what is demanded', () => {
      const required = signal(false);
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      open({ reason: { ...REASON, required, missingMessage: 'Indica de qué se trata' }, run });
      expect(document.querySelector('dialog .hint')!.textContent).toContain('opcional');

      required.set(true);
      flush();
      confirm();

      expect(run).not.toHaveBeenCalled();
      expect(document.querySelector('dialog .field-error')!.textContent).toContain('Indica de qué se trata');

      required.set(false);
      flush();
      confirm();

      expect(run).toHaveBeenCalledOnceWith({ reason: '' });
    });
  });

  describe('without a reason', () => {
    it('is a plain confirmation: no field, and the operation receives an empty reason', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      const state = open({ reason: undefined, confirmLabel: 'Cerrar oferta', tone: 'danger', run });
      expect(textarea()).toBeNull();

      confirm();

      expect(run).toHaveBeenCalledOnceWith({ reason: '' });
      expect(state.results).toEqual(['ok']);
    });
  });

  describe('own fields declared by the screen', () => {
    it('shows them between the consequence and the reason and binds them to the screen state', () => {
      const run = jasmine.createSpy('run').and.callFake(() => of({ action: screen.componentInstance.action(), until: screen.componentInstance.until() }));
      const state = open<{ action: string; until: string }>({
        body: screen.componentInstance.fields,
        canConfirm: screen.componentInstance.valid,
        run,
      });
      const description = dialog()!.querySelector('.description')!;
      const select = document.querySelector('#own-action') as HTMLSelectElement;
      const field = textarea()!;
      expect(description.compareDocumentPosition(select) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
      expect(select.compareDocumentPosition(field) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();

      select.value = 'HIDE';
      select.dispatchEvent(new Event('change'));
      const until = document.querySelector('#own-until') as HTMLInputElement;
      until.value = '2026-12-01T10:00';
      until.dispatchEvent(new Event('input'));
      flush();
      type('Información falsa');
      confirm();

      expect(state.results).toEqual([{ action: 'HIDE', until: '2026-12-01T10:00' }]);
    });

    it('keeps the confirmation disabled until the screen says the own fields are valid', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      open({ body: screen.componentInstance.fields, canConfirm: screen.componentInstance.valid, run });
      type('Motivo');

      expect(buttons()[1].disabled).toBeTrue();

      const select = document.querySelector('#own-action') as HTMLSelectElement;
      select.value = 'HIDE';
      select.dispatchEvent(new Event('change'));
      flush();
      expect(buttons()[1].disabled).toBeFalse();
    });

    it('disables the own fields while sending', () => {
      const pending = new Subject<string>();
      open({ body: screen.componentInstance.fields, run: () => pending.asObservable() });
      type('Motivo');

      confirm();

      expect((document.querySelector('#own-action') as HTMLSelectElement).disabled).toBeTrue();
      expect((document.querySelector('#own-until') as HTMLInputElement).disabled).toBeTrue();
      pending.next('ok');
      pending.complete();
    });
  });

  describe('focus', () => {
    const opener = () => document.querySelector('#opener') as HTMLButtonElement;

    it('goes back to the control that opened the dialog when it is still in the page', () => {
      opener().focus();
      open();
      type('Motivo');

      confirm();

      expect(document.activeElement).toBe(opener());
    });

    it('goes back to the control that opened the dialog also when the person cancels', () => {
      opener().focus();
      open();

      buttons()[0].click();
      flush();

      expect(document.activeElement).toBe(opener());
    });

    it('goes to the place the screen indicates when the control that opened the dialog no longer exists', () => {
      opener().focus();
      const rowButton = document.querySelector('#row-button') as HTMLButtonElement;
      open({
        run: () => {
          opener().remove();
          return of('ok');
        },
        returnFocus: () => rowButton,
      });
      type('Motivo');

      confirm();

      expect(document.activeElement).toBe(rowButton);
    });

    it('goes to the heading of the page when the control is gone and the screen indicated nothing', () => {
      opener().focus();
      open({
        run: () => {
          opener().remove();
          return of('ok');
        },
      });
      type('Motivo');

      confirm();

      const heading = document.querySelector('h1') as HTMLElement;
      expect(heading.getAttribute('tabindex')).toBe('-1');
      expect(document.activeElement).toBe(heading);
    });

    it('takes the focus away from the page while the dialog is open', () => {
      opener().focus();

      open();

      expect(document.activeElement).toBe(textarea()!);
    });
  });

  it('can be opened again after a dialog was closed, with an empty reason', () => {
    open();
    type('Un motivo que se descarta');
    buttons()[0].click();
    flush();

    open();

    expect(textarea()!.value).toBe('');
  });

  it('types the operation result through to the caller', () => {
    const run = (): Observable<{ id: number }> => of({ id: 7 });
    const state = open<{ id: number }>({ run, successMessage: (result) => `Registro ${result.id}` });
    type('Motivo');

    confirm();

    expect(state.results[0].id).toBe(7);
    expect(toasts.toasts()[0].text).toBe('Registro 7');
  });
});
