import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiOk } from '../../../../core/http/api-envelope.testing';
import { CompanyVerificationPageComponent } from './company-verification-page.component';

describe('CompanyVerificationPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CompanyVerificationPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('shows API review status and rejection reasons', () => {
    const fixture = TestBed.createComponent(CompanyVerificationPageComponent);
    const page = fixture.componentInstance;
    fixture.detectChanges();
    controller.expectOne('http://localhost:8080/api/me').flush(apiOk({
      id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
    }));
    controller.expectOne('http://localhost:8080/api/me/company-verification').flush(apiOk({
      id: 8, accountId: 42, requesterName: 'Ana Torres', companyName: 'Comercial del Valle', taxId: '900123456-7',
      status: 'REJECTED', reviewReason: 'Adjunta datos legibles', submittedAt: '2026-10-20T12:00:00Z',
      reviewedAt: '2026-10-20T13:00:00Z', reviewedBy: '1',
    }));
    fixture.detectChanges();

    expect(page.loading()).toBeFalse();
    expect(fixture.nativeElement.textContent).toContain('Requiere ajustes');
    expect(fixture.nativeElement.textContent).toContain('Adjunta datos legibles');
    expect(page.form.getRawValue()).toEqual({ companyName: 'Comercial del Valle', taxId: '900123456-7' });
  });
});
