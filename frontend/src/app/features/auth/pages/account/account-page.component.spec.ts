import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { ToastService } from '../../../../core/feedback/toast.service';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { AccountPageComponent } from './account-page.component';

describe('AccountPageComponent', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AccountPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
  });

  afterEach(() => {
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
    controller.verify();
  });

  const ACCOUNT = { id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'] };

  function loaded() {
    const fixture = TestBed.createComponent(AccountPageComponent);
    fixture.detectChanges();
    controller.expectOne('http://localhost:8080/api/me').flush(apiOk(ACCOUNT));
    fixture.detectChanges();
    return fixture;
  }

  it('loads the profile and updates only the editable name', () => {
    const fixture = TestBed.createComponent(AccountPageComponent);
    const page = fixture.componentInstance;
    fixture.detectChanges();

    expect(page.loading()).toBeTrue();
    controller.expectOne('http://localhost:8080/api/me').flush(apiOk({
      id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
    }));
    fixture.detectChanges();
    expect(page.loading()).toBeFalse();
    expect(page.form.controls.fullName.value).toBe('Ana Torres');

    page.form.setValue({ fullName: 'Ana María Torres' });
    page.save();
    const update = controller.expectOne('http://localhost:8080/api/me');
    expect(update.request.method).toBe('PATCH');
    expect(update.request.body).toEqual({ fullName: 'Ana María Torres' });
    update.flush(apiOk({ id: 42, fullName: 'Ana María Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'] }));
    fixture.detectChanges();

    expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Tus cambios se guardaron.']]);
    expect((fixture.nativeElement as HTMLElement).querySelector('.success-message')).toBeNull();
    expect(page.saving()).toBeFalse();
  });

  it('shows a failed save next to the button, keeps what was written, turns the indicator off and shows no toast', () => {
    const fixture = loaded();
    const page = fixture.componentInstance;
    page.form.setValue({ fullName: 'Ana María' });

    page.save();
    expect(page.saving()).toBeTrue();
    controller.expectOne('http://localhost:8080/api/me').flush(
      apiError('INTERNAL_ERROR', 'No fue posible guardar.'), { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    const error = (fixture.nativeElement as HTMLElement).querySelector('form .field-error');
    expect(error?.textContent).toContain('No fue posible guardar.');
    expect(error?.getAttribute('role')).toBe('alert');
    expect(page.form.controls.fullName.value).toBe('Ana María');
    expect(page.saving()).toBeFalse();
    expect(toasts.toasts()).toEqual([]);

    page.save();
    expect(page.saveError()).toBeNull();
    controller.expectOne('http://localhost:8080/api/me').flush(apiOk({ ...ACCOUNT, fullName: 'Ana María' }));
  });

  it('shows a load failure on the page, not in a toast, and stops the loading', () => {
    const fixture = TestBed.createComponent(AccountPageComponent);
    fixture.detectChanges();
    controller.expectOne('http://localhost:8080/api/me').flush(
      apiError('INTERNAL_ERROR', 'No fue posible cargar.'), { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(fixture.componentInstance.loading()).toBeFalse();
    expect((fixture.nativeElement as HTMLElement).querySelector('app-error-state')?.textContent).toContain('No fue posible cargar.');
    expect(toasts.toasts()).toEqual([]);
  });

  it('relies on the global layout for navigation: no header of its own, no logout or moderation links', () => {
    const fixture = TestBed.createComponent(AccountPageComponent);
    fixture.detectChanges();
    controller.expectOne('http://localhost:8080/api/me').flush(apiOk({
      id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['ADMIN'],
    }));
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('header')).toBeNull();
    expect(element.querySelector('app-logout-button')).toBeNull();
    expect(element.querySelector('a[href="/admin/offers"]')).toBeNull();
  });
});
