import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiOk } from '../../../../core/http/api-envelope.testing';
import { AccountPageComponent } from './account-page.component';

describe('AccountPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AccountPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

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

    expect(page.successMessage()).toBe('Tus cambios se guardaron.');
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
