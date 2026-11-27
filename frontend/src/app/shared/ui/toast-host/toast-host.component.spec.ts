import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { SUCCESS_TOAST_MS, ToastService } from '../../../core/feedback/toast.service';
import { ToastHostComponent } from './toast-host.component';

describe('ToastHostComponent', () => {
  let fixture: ComponentFixture<ToastHostComponent>;
  let toasts: ToastService;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [ToastHostComponent] });
    toasts = TestBed.inject(ToastService);
    fixture = TestBed.createComponent(ToastHostComponent);
    fixture.detectChanges();
  });

  const element = () => fixture.nativeElement as HTMLElement;
  const statusRegion = () => element().querySelector('[role="status"]') as HTMLElement;
  const alertRegion = () => element().querySelector('[role="alert"]') as HTMLElement;
  const toastsIn = (region: HTMLElement) => Array.from(region.querySelectorAll('.toast')).map((item) => item.querySelector('p')!.textContent);
  const update = () => fixture.detectChanges();

  it('has both live regions in the page from the start, empty', () => {
    expect(statusRegion()).not.toBeNull();
    expect(alertRegion()).not.toBeNull();
    expect(toastsIn(statusRegion())).toEqual([]);
    expect(toastsIn(alertRegion())).toEqual([]);
  });

  it('keeps the regions when the last toast goes away', fakeAsync(() => {
    const id = toasts.success('Listo.');
    update();
    toasts.dismiss(id);
    update();

    expect(statusRegion()).not.toBeNull();
    expect(alertRegion()).not.toBeNull();
    expect(toastsIn(statusRegion())).toEqual([]);
  }));

  it('shows a success in the status region and an error in the alert region', fakeAsync(() => {
    toasts.success('Se advirtió a Ana Torres.');
    toasts.error('No fue posible guardar.');
    update();

    expect(toastsIn(statusRegion())).toEqual(['Se advirtió a Ana Torres.']);
    expect(toastsIn(alertRegion())).toEqual(['No fue posible guardar.']);
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
  }));

  it('closes a toast with its button, which has an accessible name', fakeAsync(() => {
    toasts.success('Listo.');
    update();
    const close = statusRegion().querySelector('button') as HTMLButtonElement;

    expect(close.getAttribute('aria-label')).toBe('Cerrar aviso');
    close.click();
    update();

    expect(toastsIn(statusRegion())).toEqual([]);
    expect(toasts.toasts()).toEqual([]);
  }));

  it('does not close a toast by itself while the cursor is over it, and resumes when it leaves', fakeAsync(() => {
    toasts.success('Listo.');
    update();
    const toast = statusRegion().querySelector('.toast') as HTMLElement;

    tick(2000);
    toast.dispatchEvent(new MouseEvent('mouseenter'));
    tick(60 * 1000);
    update();
    expect(toastsIn(statusRegion())).toEqual(['Listo.']);

    toast.dispatchEvent(new MouseEvent('mouseleave'));
    tick(SUCCESS_TOAST_MS - 2000);
    update();
    expect(toastsIn(statusRegion())).toEqual([]);
  }));

  it('does not close a toast by itself while it has the focus', fakeAsync(() => {
    toasts.success('Listo.');
    update();
    const toast = statusRegion().querySelector('.toast') as HTMLElement;

    toast.dispatchEvent(new FocusEvent('focusin'));
    tick(60 * 1000);
    update();
    expect(toastsIn(statusRegion())).toEqual(['Listo.']);

    toast.dispatchEvent(new FocusEvent('focusout'));
    tick(SUCCESS_TOAST_MS);
    update();
    expect(toastsIn(statusRegion())).toEqual([]);
  }));

  it('keeps the toast paused while either the cursor or the focus is still on it', fakeAsync(() => {
    toasts.success('Listo.');
    update();
    const toast = statusRegion().querySelector('.toast') as HTMLElement;

    toast.dispatchEvent(new MouseEvent('mouseenter'));
    toast.dispatchEvent(new FocusEvent('focusin'));
    toast.dispatchEvent(new MouseEvent('mouseleave'));
    tick(60 * 1000);
    update();
    expect(toastsIn(statusRegion())).toEqual(['Listo.']);

    toast.dispatchEvent(new FocusEvent('focusout'));
    tick(SUCCESS_TOAST_MS);
    update();
    expect(toastsIn(statusRegion())).toEqual([]);
  }));

  it('never takes the focus when a toast appears', fakeAsync(() => {
    const other = document.createElement('button');
    document.body.appendChild(other);
    other.focus();

    toasts.success('Listo.');
    toasts.error('Falló.');
    update();

    expect(document.activeElement).toBe(other);
    other.remove();
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
  }));

  it('shows at most three toasts', fakeAsync(() => {
    ['Uno', 'Dos', 'Tres', 'Cuatro'].forEach((text) => toasts.success(text));
    update();

    expect(toastsIn(statusRegion())).toEqual(['Dos', 'Tres', 'Cuatro']);
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
  }));
});
