import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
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
    controller.expectOne('http://localhost:8080/api/me').flush({
      fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE',
    });
    fixture.detectChanges();
    expect(page.loading()).toBeFalse();
    expect(page.form.controls.fullName.value).toBe('Ana Torres');

    page.form.setValue({ fullName: 'Ana María Torres' });
    page.save();
    const update = controller.expectOne('http://localhost:8080/api/me');
    expect(update.request.method).toBe('PATCH');
    expect(update.request.body).toEqual({ fullName: 'Ana María Torres' });
    update.flush({ fullName: 'Ana María Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE' });
    fixture.detectChanges();

    expect(page.successMessage()).toBe('Tus cambios se guardaron.');
  });
});
