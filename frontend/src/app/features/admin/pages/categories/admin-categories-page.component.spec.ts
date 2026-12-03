import { ApplicationRef } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { AdminCategory } from '../../../../core/admin/admin-api.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { AdminCategoriesPageComponent } from './admin-categories-page.component';

const URL = 'http://localhost:8080/api/admin/categories';
const category = (id: number, name: string, active = true): AdminCategory => ({ id, name, active });

describe('AdminCategoriesPageComponent', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;
  let fixture: ComponentFixture<AdminCategoriesPageComponent> | undefined;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminCategoriesPageComponent],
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

  function load() {
    fixture = TestBed.createComponent(AdminCategoriesPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === URL).flush(apiPage([category(1, 'Comercio'), category(2, 'Servicios')]));
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  const page = () => fixture!.nativeElement as HTMLElement;
  const row = (id: number) => page().querySelector(`article[data-category-id="${id}"]`) as HTMLElement;
  const rowButton = (id: number, label: string) =>
    (Array.from(row(id).querySelectorAll('button')) as HTMLButtonElement[]).find((item) => item.textContent!.trim() === label)!;
  const dialog = () => document.querySelector('dialog') as HTMLDialogElement | null;
  const dialogButtons = () => Array.from(document.querySelectorAll('dialog .buttons button')) as HTMLButtonElement[];
  const nameField = () => document.querySelector('dialog input') as HTMLInputElement;
  const operationError = () => document.querySelector('dialog .operation-error')?.textContent?.trim() ?? null;

  /** Una persona enfoca el botón y lo pulsa; `click()` solo no mueve el foco. */
  function press(button: HTMLButtonElement) {
    button.focus();
    button.click();
    settle();
  }

  function typeName(text: string) {
    nameField().value = text;
    nameField().dispatchEvent(new Event('input'));
    settle();
  }

  function confirm() {
    dialogButtons()[1].click();
    settle();
  }

  describe('creating', () => {
    it('adds the category keeping the alphabetical order and tells it with a toast', () => {
      const component = load();

      component.name = 'Construcción';
      component.create();
      const request = controller.expectOne(URL);
      expect(request.request.method).toBe('POST');
      expect(request.request.body).toEqual({ name: 'Construcción' });
      request.flush(apiOk(category(3, 'Construcción')), { status: 201, statusText: 'Created' });
      fixture!.detectChanges();

      expect(component.categories().map((item) => item.name)).toEqual(['Comercio', 'Construcción', 'Servicios']);
      expect(component.name).toBe('');
      expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Se creó la categoría «Construcción».']]);
      expect(component.creating()).toBeFalse();
    });

    it('shows the error next to the button, keeps the name and turns «Creando…» off so the person can retry', () => {
      const component = load();
      component.name = 'Comercio';

      component.create();
      expect(component.creating()).toBeTrue();
      controller.expectOne(URL).flush(apiError('CATEGORY_NAME_ALREADY_EXISTS', 'Ya existe una categoría con ese nombre.'), { status: 409, statusText: 'Conflict' });
      fixture!.detectChanges();

      expect(component.creating()).toBeFalse();
      expect(component.name).toBe('Comercio');
      expect(page().querySelector('.field-error')!.textContent).toContain('Ya existe una categoría con ese nombre.');
      expect(toasts.toasts()).toEqual([]);

      component.create();
      expect(component.createError()).toBeNull();
      controller.expectOne(URL).flush(apiOk(category(3, 'Comercio 2')), { status: 201, statusText: 'Created' });
    });

    it('shows the connection message when the server does not answer', () => {
      const component = load();
      component.name = 'Nueva';

      component.create();
      controller.expectOne(URL).error(new ProgressEvent('error'));

      expect(component.createError()).toBe('No fue posible conectar con el servidor.');
      expect(component.creating()).toBeFalse();
    });
  });

  describe('renaming', () => {
    it('opens a dialog with the name field, no reason and the actual name filled in', () => {
      load();

      press(rowButton(1, 'Renombrar'));

      expect(dialog()!.querySelector('h2')!.textContent).toBe('Renombrar la categoría «Comercio»');
      expect(nameField().value).toBe('Comercio');
      expect(dialog()!.querySelector('textarea')).toBeNull();
      expect(dialogButtons().map((item) => item.textContent!.trim())).toEqual(['Cancelar', 'Renombrar']);
    });

    it('sends the trimmed name, replaces the category, reorders the list and tells it with a toast', () => {
      const component = load();
      press(rowButton(1, 'Renombrar'));
      typeName('  Zapatería  ');

      confirm();
      const request = controller.expectOne(`${URL}/1`);
      expect(request.request.method).toBe('PATCH');
      expect(request.request.body).toEqual({ name: 'Zapatería' });
      request.flush(apiOk(category(1, 'Zapatería')));
      settle();

      expect(component.categories().map((item) => item.name)).toEqual(['Servicios', 'Zapatería']);
      expect(dialog()).toBeNull();
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Se renombró la categoría «Zapatería».']);
    });

    it('disables the button when the name is empty, only spaces or the same as before', () => {
      load();
      press(rowButton(1, 'Renombrar'));

      expect(dialogButtons()[1].disabled).toBeTrue();
      typeName('');
      expect(dialogButtons()[1].disabled).toBeTrue();
      typeName('    ');
      expect(dialogButtons()[1].disabled).toBeTrue();
      typeName('Otro nombre');
      expect(dialogButtons()[1].disabled).toBeFalse();
    });

    it('limits the name to 80 characters', () => {
      load();
      press(rowButton(1, 'Renombrar'));

      expect(nameField().getAttribute('maxlength')).toBe('80');
    });

    it('does not use the browser prompt', () => {
      load();
      const prompt = spyOn(window, 'prompt');

      press(rowButton(1, 'Renombrar'));

      expect(prompt).not.toHaveBeenCalled();
    });

    it('keeps the dialog open with the error and the typed name when the server rejects it', () => {
      const component = load();
      press(rowButton(1, 'Renombrar'));
      typeName('Servicios');

      confirm();
      controller.expectOne(`${URL}/1`).flush(apiError('CATEGORY_NAME_ALREADY_EXISTS', 'Ya existe una categoría con ese nombre.'), { status: 409, statusText: 'Conflict' });
      settle();

      expect(dialog()!.open).toBeTrue();
      expect(operationError()).toBe('Ya existe una categoría con ese nombre.');
      expect(nameField().value).toBe('Servicios');
      expect(dialogButtons()[1].disabled).toBeFalse();
      expect(component.categories().map((item) => item.name)).toEqual(['Comercio', 'Servicios']);
      expect(toasts.toasts()).toEqual([]);
    });

    it('cancels without sending anything', () => {
      load();
      press(rowButton(1, 'Renombrar'));
      typeName('Otro nombre');

      dialogButtons()[0].click();
      settle();

      controller.expectNone((r) => r.method !== 'GET');
      expect(toasts.toasts()).toEqual([]);
    });
  });

  describe('deactivating', () => {
    it('opens a confirmation with no reason that says what happens, with «Cancelar» focused', () => {
      load();

      press(rowButton(2, 'Desactivar'));

      expect(dialog()!.querySelector('h2')!.textContent).toBe('Desactivar la categoría «Servicios»');
      expect(dialog()!.querySelector('.description')!.textContent).toContain('no se puede reactivar desde aquí');
      expect(dialog()!.querySelector('textarea')).toBeNull();
      expect(dialogButtons().map((item) => item.textContent!.trim())).toEqual(['Cancelar', 'Desactivar']);
      expect(dialogButtons()[1].getAttribute('data-variant')).toBe('danger');
      expect(document.activeElement).toBe(dialogButtons()[0]);
      controller.expectNone((r) => r.method !== 'GET');
    });

    it('replaces the category with the one returned, drops its button and tells it with a toast', () => {
      const component = load();
      press(rowButton(2, 'Desactivar'));

      confirm();
      controller.expectOne(`${URL}/2/deactivate`).flush(apiOk(category(2, 'Servicios', false)));
      settle();

      expect(component.categories().find((item) => item.id === 2)?.active).toBeFalse();
      expect(component.categories().length).toBe(2);
      expect(row(2).textContent).toContain('Inactiva');
      expect(Array.from(row(2).querySelectorAll('button')).map((item) => item.textContent!.trim())).toEqual(['Renombrar']);
      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Se desactivó la categoría «Servicios».']);
      expect(document.activeElement).toBe(rowButton(2, 'Renombrar'));
    });

    it('keeps the dialog open with the error and turns «Enviando…» off after a failure', () => {
      const component = load();
      press(rowButton(2, 'Desactivar'));

      confirm();
      expect(dialogButtons()[1].textContent).toContain('Enviando…');
      controller.expectOne(`${URL}/2/deactivate`).flush(apiError('INTERNAL_ERROR', 'No fue posible desactivar.'), { status: 500, statusText: 'Server Error' });
      settle();

      expect(operationError()).toBe('No fue posible desactivar.');
      expect(dialogButtons()[1].textContent!.trim()).toBe('Desactivar');
      expect(component.categories().find((item) => item.id === 2)?.active).toBeTrue();
    });
  });

  describe('loading', () => {
    it('shows a load failure on the page, not in a toast, apart from any action result', () => {
      fixture = TestBed.createComponent(AdminCategoriesPageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === URL).flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      fixture.detectChanges();

      expect(fixture.componentInstance.loading()).toBeFalse();
      expect(page().querySelector('app-error-state')!.textContent).toContain('No fue posible cargar las categorías.');
      expect(page().textContent).not.toContain('No hay categorías registradas.');
      expect(page().querySelector('.field-error')).toBeNull();
      expect(toasts.toasts()).toEqual([]);
    });

    it('reloads from the retry button', () => {
      fixture = TestBed.createComponent(AdminCategoriesPageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === URL).flush(apiError('INTERNAL_ERROR', 'Error'), { status: 500, statusText: 'Server Error' });
      fixture.detectChanges();

      (Array.from(page().querySelectorAll('button')).find((b) => b.textContent!.trim() === 'Reintentar') as HTMLButtonElement).click();
      controller.expectOne((r) => r.url === URL).flush(apiPage([category(1, 'Comercio')]));
      fixture.detectChanges();

      expect(page().querySelector('app-error-state')).toBeNull();
      expect(fixture.componentInstance.categories().length).toBe(1);
    });
  });

  it('has no fixed result message on the page', () => {
    const component = load();
    component.name = 'Construcción';
    component.create();
    controller.expectOne(URL).flush(apiOk(category(3, 'Construcción')), { status: 201, statusText: 'Created' });
    fixture!.detectChanges();

    expect(page().querySelector('[role="status"]')).toBeNull();
  });
});
