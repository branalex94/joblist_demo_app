import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, Subject, of, throwError } from 'rxjs';
import { ActionDialogConfig, GENERIC_ACTION_ERROR } from '../../../core/feedback/action-dialog.model';
import { ApiFailure } from '../../../core/http/api-failure';
import { ActionDialogComponent } from './action-dialog.component';

const BASE: ActionDialogConfig<string> = {
  title: 'Advertir a Ana Torres',
  description: 'La persona recibirá un aviso con este motivo.',
  confirmLabel: 'Advertir',
  reason: { label: 'Motivo de la advertencia', required: true, maxLength: 1000, missingMessage: 'Escribe el motivo de la advertencia.' },
  run: () => of('ok'),
  successMessage: () => 'Listo.',
};

describe('ActionDialogComponent', () => {
  let fixture: ComponentFixture<ActionDialogComponent>;
  let succeeded: unknown[];
  let cancelled: number;

  function create(config: Partial<ActionDialogConfig<string>> = {}) {
    fixture = TestBed.createComponent(ActionDialogComponent);
    const component = fixture.componentInstance;
    component.config = { ...BASE, ...config } as ActionDialogConfig<unknown>;
    succeeded = [];
    cancelled = 0;
    component.succeeded.subscribe((result) => succeeded.push(result));
    component.cancelled.subscribe(() => cancelled++);
    fixture.detectChanges();
    component.open();
    fixture.detectChanges();
    return component;
  }

  beforeEach(() => TestBed.configureTestingModule({ imports: [ActionDialogComponent] }));

  const element = () => fixture.nativeElement as HTMLElement;
  const dialog = () => element().querySelector('dialog') as HTMLDialogElement;
  const textarea = () => element().querySelector('textarea') as HTMLTextAreaElement | null;
  const buttons = () => Array.from(element().querySelectorAll('.buttons button')) as HTMLButtonElement[];
  const cancelButton = () => buttons()[0];
  const confirmButton = () => buttons()[1];
  const fieldError = () => element().querySelector('.field-error')?.textContent?.trim() ?? null;
  const operationError = () => element().querySelector('.operation-error')?.textContent?.trim() ?? null;
  const update = () => fixture.detectChanges();

  function type(text: string) {
    const field = textarea()!;
    field.value = text;
    field.dispatchEvent(new Event('input'));
    update();
  }

  function confirm() {
    confirmButton().click();
    update();
  }

  /** Cierra el diálogo como lo haría el navegador y espera su evento `close`, que Chrome dispara en una tarea aparte. */
  async function closeLikeTheBrowser(): Promise<void> {
    const closed = new Promise<void>((resolve) => dialog().addEventListener('close', () => resolve(), { once: true }));
    dialog().close();
    await closed;
  }

  /** Imita la tecla Escape: el navegador dispara `cancel` sobre el diálogo. */
  function pressEscape(): Event {
    const event = new Event('cancel', { cancelable: true });
    dialog().dispatchEvent(event);
    update();
    return event;
  }

  describe('content and accessibility', () => {
    it('opens as a modal with the title, the consequence and both buttons', () => {
      create();

      expect(dialog().open).toBeTrue();
      expect(element().querySelector('h2')!.textContent).toBe('Advertir a Ana Torres');
      expect(element().querySelector('.description')!.textContent!.trim()).toBe('La persona recibirá un aviso con este motivo.');
      expect(buttons().map((button) => button.textContent!.trim())).toEqual(['Cancelar', 'Advertir']);
      expect(dialog().matches(':modal')).toBeTrue();
    });

    it('is named by its title and described by the consequence', () => {
      create();

      const titleId = dialog().getAttribute('aria-labelledby')!;
      const descriptionId = dialog().getAttribute('aria-describedby')!;
      expect(element().querySelector('#' + titleId)!.textContent).toBe('Advertir a Ana Torres');
      expect(element().querySelector('#' + descriptionId)!.textContent).toContain('recibirá un aviso');
    });

    it('has no description reference when the action has no consequence text', () => {
      create({ description: undefined });

      expect(dialog().hasAttribute('aria-describedby')).toBeFalse();
      expect(element().querySelector('.description')).toBeNull();
    });

    it('gives the initial focus to the reason field', () => {
      create();

      expect(document.activeElement).toBe(textarea()!);
    });

    it('gives the initial focus to «Cancelar» when there is no field, so Enter does not confirm', () => {
      create({ reason: undefined, confirmLabel: 'Cerrar oferta' });

      expect(textarea()).toBeNull();
      expect(document.activeElement).toBe(cancelButton());
    });

    it('uses the destructive style only for a destructive action', () => {
      create({ tone: 'danger' });
      expect(element().querySelectorAll('app-button')[1].querySelector('button')!.getAttribute('data-variant')).toBe('danger');

      TestBed.resetTestingModule();
      TestBed.configureTestingModule({ imports: [ActionDialogComponent] });
      create();
      expect(element().querySelectorAll('app-button')[1].querySelector('button')!.getAttribute('data-variant')).toBe('primary');
    });
  });

  describe('reason', () => {
    it('does not send an empty reason and shows the error under the field, marks it invalid and focuses it', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      create({ run });
      cancelButton().focus();

      confirm();

      expect(run).not.toHaveBeenCalled();
      expect(fieldError()).toBe('Escribe el motivo de la advertencia.');
      expect(textarea()!.getAttribute('aria-invalid')).toBe('true');
      expect(textarea()!.getAttribute('aria-describedby')).toBe(element().querySelector('.field-error')!.id);
      expect(document.activeElement).toBe(textarea()!);
    });

    it('does not send a reason made only of spaces', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      create({ run });
      type('    ');

      confirm();

      expect(run).not.toHaveBeenCalled();
      expect(fieldError()).toBe('Escribe el motivo de la advertencia.');
    });

    it('clears the field error as soon as a reason is written', () => {
      create();
      confirm();
      expect(fieldError()).not.toBeNull();

      type('M');

      expect(fieldError()).toBeNull();
      expect(textarea()!.hasAttribute('aria-invalid')).toBeFalse();
    });

    it('sends the reason trimmed', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      create({ run });
      type('  Lenguaje ofensivo  ');

      confirm();

      expect(run).toHaveBeenCalledOnceWith({ reason: 'Lenguaje ofensivo' });
    });

    it('runs without a reason when it is optional and was not written', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      create({ run, reason: { label: 'Motivo', required: false, maxLength: 500, missingMessage: '' } });
      expect(element().querySelector('.hint')!.textContent).toContain('opcional');

      confirm();

      expect(run).toHaveBeenCalledOnceWith({ reason: '' });
      expect(fieldError()).toBeNull();
    });

    it('takes the obligation from a signal: optional while it is false, required once it is true', () => {
      const required = signal(false);
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      create({ run, reason: { label: 'Explicación', required, maxLength: 1000, missingMessage: 'Indica de qué se trata' } });
      expect(element().querySelector('.hint')!.textContent).toContain('opcional');

      required.set(true);
      update();
      expect(element().querySelector('.hint')).toBeNull();
      confirm();
      expect(run).not.toHaveBeenCalled();
      expect(fieldError()).toBe('Indica de qué se trata');
      expect(textarea()!.getAttribute('aria-invalid')).toBe('true');

      required.set(false);
      update();
      expect(element().querySelector('.hint')!.textContent).toContain('opcional');
      confirm();
      expect(run).toHaveBeenCalledOnceWith({ reason: '' });
    });

    it('still accepts a plain boolean, as every screen did before the signal was allowed', () => {
      create({ reason: { label: 'Motivo', required: true, maxLength: 50, missingMessage: 'Falta.' } });
      expect(element().querySelector('.hint')).toBeNull();

      confirm();

      expect(fieldError()).toBe('Falta.');
    });

    it('limits the field to the maximum of the action and counts what is left', () => {
      create({ reason: { label: 'Motivo', required: true, maxLength: 50, missingMessage: 'Falta.' } });
      expect(textarea()!.getAttribute('maxlength')).toBe('50');
      expect(element().querySelector('.counter')!.textContent).toContain('Quedan 50 caracteres');

      type('Cinco');

      expect(element().querySelector('.counter')!.textContent).toContain('Quedan 45 caracteres');
    });
  });

  describe('own fields', () => {
    it('disables the confirmation while the screen says its fields are not valid', () => {
      const valid = signal(false);
      create({ canConfirm: valid });
      type('Motivo');

      expect(confirmButton().disabled).toBeTrue();

      valid.set(true);
      update();
      expect(confirmButton().disabled).toBeFalse();
    });

    it('does not run the operation while the own fields are invalid', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      create({ run, canConfirm: signal(false) });
      type('Motivo');

      confirmButton().form!.requestSubmit();
      update();

      expect(run).not.toHaveBeenCalled();
    });
  });

  describe('sending', () => {
    let pending: Subject<string>;

    beforeEach(() => {
      pending = new Subject<string>();
    });

    const run = (): Observable<string> => pending.asObservable();

    it('shows «Enviando…», disables both buttons and the field, and does not send a second request', () => {
      const spy = jasmine.createSpy('run').and.callFake(run);
      create({ run: spy });
      type('Motivo');

      confirm();
      confirmButton().form!.requestSubmit();
      update();

      expect(spy).toHaveBeenCalledTimes(1);
      expect(confirmButton().textContent!.trim()).toBe('Enviando…');
      expect(confirmButton().disabled).toBeTrue();
      expect(cancelButton().disabled).toBeTrue();
      expect(textarea()!.disabled).toBeTrue();
    });

    it('ignores Escape and «Cancelar» while sending', () => {
      create({ run });
      type('Motivo');
      confirm();

      const escape = pressEscape();
      cancelButton().click();
      update();

      expect(escape.defaultPrevented).toBeTrue();
      expect(cancelled).toBe(0);
      expect(dialog().open).toBeTrue();
    });

    it('opens the dialog again when the browser closes it by itself during a send', async () => {
      create({ run });
      type('Motivo');
      confirm();

      await closeLikeTheBrowser();

      expect(dialog().open).toBeTrue();
      expect(cancelled).toBe(0);
    });

    it('delivers the result when the operation succeeds', () => {
      create({ run });
      type('Motivo');
      confirm();

      pending.next('resultado');
      pending.complete();
      update();

      expect(succeeded).toEqual(['resultado']);
      expect(confirmButton().textContent!.trim()).toBe('Advertir');
    });

    it('shows the server message next to the buttons, keeps the text, turns «Enviando…» off and allows retrying', () => {
      create({ run: () => throwError(() => new ApiFailure('No se puede suspender a la última cuenta administradora activa.', 409, '/x', 'LAST_ACTIVE_ADMIN')) });
      type('Cuenta comprometida');

      confirm();

      expect(operationError()).toBe('No se puede suspender a la última cuenta administradora activa.');
      expect(element().querySelector('.operation-error')!.getAttribute('role')).toBe('alert');
      expect(element().querySelector('.footer')!.contains(element().querySelector('.operation-error'))).toBeTrue();
      expect(textarea()!.value).toBe('Cuenta comprometida');
      expect(confirmButton().textContent!.trim()).toBe('Advertir');
      expect(confirmButton().disabled).toBeFalse();
      expect(cancelButton().disabled).toBeFalse();
      expect(dialog().open).toBeTrue();
      expect(succeeded).toEqual([]);
    });

    it('shows a general message when the failure has no server answer', () => {
      create({ run: () => throwError(() => new Error('network')) });
      type('Motivo');

      confirm();

      expect(operationError()).toBe(GENERIC_ACTION_ERROR);
    });

    it('clears the previous operation error when it is retried', () => {
      let fails = true;
      create({ run: () => (fails ? throwError(() => new ApiFailure('Falló.', 500, '/x', 'INTERNAL_ERROR')) : of('ok')) });
      type('Motivo');
      confirm();
      expect(operationError()).toBe('Falló.');

      fails = false;
      confirm();

      expect(operationError()).toBeNull();
      expect(succeeded).toEqual(['ok']);
    });
  });

  describe('closing', () => {
    it('«Cancelar» asks to cancel without sending anything', () => {
      const run = jasmine.createSpy('run').and.returnValue(of('ok'));
      create({ run });
      type('Motivo');

      cancelButton().click();

      expect(cancelled).toBe(1);
      expect(run).not.toHaveBeenCalled();
    });

    it('Escape asks to cancel when nothing is being sent', () => {
      create();

      const escape = pressEscape();

      expect(escape.defaultPrevented).toBeTrue();
      expect(cancelled).toBe(1);
    });

    it('a click outside the dialog does not close it nor lose the reason', () => {
      create();
      type('Motivo escrito');

      dialog().dispatchEvent(new MouseEvent('click', { bubbles: true }));
      update();

      expect(dialog().open).toBeTrue();
      expect(cancelled).toBe(0);
      expect(textarea()!.value).toBe('Motivo escrito');
    });

    it('treats a close by the browser while idle as a cancellation', async () => {
      create();

      await closeLikeTheBrowser();

      expect(cancelled).toBe(1);
    });

    it('does not report a cancellation when the code closes it', async () => {
      const component = create();

      const closed = new Promise<void>((resolve) => dialog().addEventListener('close', () => resolve(), { once: true }));
      component.close();
      await closed;

      expect(dialog().open).toBeFalse();
      expect(cancelled).toBe(0);
    });
  });
});
