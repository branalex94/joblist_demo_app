import { TestBed, fakeAsync, tick } from '@angular/core/testing';
import { MAX_VISIBLE_TOASTS, SUCCESS_TOAST_MS, ToastService } from './toast.service';

describe('ToastService', () => {
  let service: ToastService;

  beforeEach(() => {
    service = TestBed.inject(ToastService);
  });

  const texts = () => service.toasts().map((toast) => toast.text);

  it('starts without toasts', () => {
    expect(service.toasts()).toEqual([]);
  });

  it('shows a success toast and closes it by itself after five seconds, not before', fakeAsync(() => {
    service.success('Se advirtió a Ana Torres.');
    expect(service.toasts().map((toast) => toast.kind)).toEqual(['success']);

    tick(SUCCESS_TOAST_MS - 1);
    expect(texts()).toEqual(['Se advirtió a Ana Torres.']);

    tick(1);
    expect(texts()).toEqual([]);
  }));

  it('keeps an error until the person closes it', fakeAsync(() => {
    const id = service.error('No fue posible guardar.');

    tick(10 * 60 * 1000);
    expect(service.toasts().map((toast) => toast.kind)).toEqual(['error']);

    service.dismiss(id);
    expect(service.toasts()).toEqual([]);
  }));

  it('pausing stops the automatic close and resuming continues with the time that was left', fakeAsync(() => {
    const id = service.success('Listo.');
    tick(3000);

    service.pause(id);
    tick(60 * 1000);
    expect(texts()).toEqual(['Listo.']);

    service.resume(id);
    tick(SUCCESS_TOAST_MS - 3000 - 1);
    expect(texts()).toEqual(['Listo.']);
    tick(1);
    expect(texts()).toEqual([]);
  }));

  it('pausing and resuming several times never extends the total time', fakeAsync(() => {
    const id = service.success('Listo.');

    tick(1000);
    service.pause(id);
    service.pause(id);
    tick(500);
    service.resume(id);
    service.resume(id);
    tick(1000);
    service.pause(id);
    service.resume(id);
    tick(SUCCESS_TOAST_MS - 2000 - 1);
    expect(texts()).toEqual(['Listo.']);
    tick(1);
    expect(texts()).toEqual([]);
  }));

  it('pausing or resuming an error or an unknown toast does nothing', () => {
    const id = service.error('Falló.');

    expect(() => {
      service.pause(id);
      service.resume(id);
      service.pause(999);
      service.resume(999);
    }).not.toThrow();
    expect(texts()).toEqual(['Falló.']);
  });

  it('dismissing a success toast removes it and leaves no timer running', fakeAsync(() => {
    const id = service.success('Listo.');

    service.dismiss(id);

    expect(service.toasts()).toEqual([]);
    // fakeAsync falla al terminar si queda un temporizador pendiente: aquí no debe quedar ninguno.
  }));

  it('dismissing an unknown toast does nothing', () => {
    service.error('Falló.');

    service.dismiss(999);

    expect(texts()).toEqual(['Falló.']);
  });

  it('gives every toast its own id, also when the message repeats', fakeAsync(() => {
    const first = service.success('Listo.');
    const second = service.success('Listo.');

    expect(first).not.toBe(second);
    expect(texts()).toEqual(['Listo.', 'Listo.']);
    service.dismiss(first);
    service.dismiss(second);
  }));

  it('shows at most three toasts and a fourth one removes the oldest success', fakeAsync(() => {
    service.success('Uno');
    service.success('Dos');
    service.success('Tres');
    expect(texts()).toEqual(['Uno', 'Dos', 'Tres']);
    expect(MAX_VISIBLE_TOASTS).toBe(3);

    service.success('Cuatro');

    expect(texts()).toEqual(['Dos', 'Tres', 'Cuatro']);
    tick(SUCCESS_TOAST_MS);
    expect(texts()).toEqual([]);
  }));

  it('removes the oldest success before an older error', fakeAsync(() => {
    service.error('Error antiguo');
    service.success('Éxito antiguo');
    service.error('Error nuevo');

    service.success('Éxito nuevo');

    expect(texts()).toEqual(['Error antiguo', 'Error nuevo', 'Éxito nuevo']);
    tick(SUCCESS_TOAST_MS);
    expect(texts()).toEqual(['Error antiguo', 'Error nuevo']);
  }));

  it('removes the oldest toast when all three are errors, so a new message is never discarded', () => {
    service.error('Uno');
    service.error('Dos');
    service.error('Tres');

    service.error('Cuatro');

    expect(texts()).toEqual(['Dos', 'Tres', 'Cuatro']);
  });

  it('a toast removed by the limit does not fire its timer later', fakeAsync(() => {
    service.success('Uno');
    service.success('Dos');
    service.success('Tres');
    service.success('Cuatro');
    tick(SUCCESS_TOAST_MS - 1);

    service.success('Cinco');
    tick(1);

    // «Uno» ya había salido; al cumplirse sus 5 s no debe tocar a los demás.
    expect(texts()).toEqual(['Cinco']);
    tick(SUCCESS_TOAST_MS);
    expect(texts()).toEqual([]);
  }));
});
