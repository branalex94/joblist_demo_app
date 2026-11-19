import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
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
      id: 8, accountId: 42, requesterName: 'Ana Torres', companyName: 'Comercial del Valle', taxId: '900123456', checkDigit: '7',
      status: 'REJECTED', reviewReason: 'Adjunta datos legibles', submittedAt: '2026-10-20T12:00:00Z',
      reviewedAt: '2026-10-20T13:00:00Z', reviewedBy: '1',
    }));
    fixture.detectChanges();

    expect(page.loading()).toBeFalse();
    expect(fixture.nativeElement.textContent).toContain('Requiere ajustes');
    expect(fixture.nativeElement.textContent).toContain('Adjunta datos legibles');
    expect(page.form.getRawValue()).toEqual({ companyName: 'Comercial del Valle', taxId: '900123456', checkDigit: '7' });
  });

  function openEmptyForm() {
    const fixture = TestBed.createComponent(CompanyVerificationPageComponent);
    fixture.detectChanges();
    controller.expectOne('http://localhost:8080/api/me').flush(apiOk({
      id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
    }));
    controller.expectOne('http://localhost:8080/api/me/company-verification')
      .flush(apiError('VERIFICATION_REQUEST_NOT_FOUND', 'No hay solicitud.'), { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();
    return fixture;
  }

  it('splits a pasted NIT or RUT into number and check digit', () => {
    const fixture = openEmptyForm();
    const page = fixture.componentInstance;

    page.onTaxIdInput('900.123.456-7');

    expect(page.form.controls.taxId.value).toBe('900123456');
    expect(page.form.controls.checkDigit.value).toBe('7');
  });

  it('sends the number and the check digit typed separately', () => {
    const fixture = openEmptyForm();
    const page = fixture.componentInstance;
    page.form.setValue({ companyName: 'Comercial del Valle', taxId: '900123456', checkDigit: '7' });

    page.submit();

    const call = controller.expectOne('http://localhost:8080/api/me/company-verification');
    expect(call.request.method).toBe('POST');
    expect(call.request.body).toEqual({ companyName: 'Comercial del Valle', taxId: '900123456', checkDigit: '7' });
    call.flush(apiOk({
      id: 8, accountId: 42, requesterName: 'Ana Torres', companyName: 'Comercial del Valle', taxId: '900123456',
      checkDigit: '7', status: 'PENDING', reviewReason: null, submittedAt: '2026-10-20T12:00:00Z',
      reviewedAt: null, reviewedBy: null,
    }));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('NIT o RUT: 900123456-7');
  });

  it('does not send an invalid number or check digit and marks each field', () => {
    const fixture = openEmptyForm();
    const page = fixture.componentInstance;
    const cases: [string, string, string][] = [
      ['ABC123', '7', 'Ingresa el número de 5 a 15 dígitos'],
      ['1234', '7', 'Ingresa el número de 5 a 15 dígitos'],
      ['900123456', '', 'Ingresa el dígito de verificación'],
      ['900123456', 'x', 'Ingresa el dígito de verificación'],
    ];

    for (const [taxId, checkDigit, warning] of cases) {
      page.form.setValue({ companyName: 'Comercial del Valle', taxId, checkDigit });
      page.submit();
      fixture.detectChanges();
      expect(fixture.nativeElement.textContent).toContain(warning);
    }

    controller.expectNone('http://localhost:8080/api/me/company-verification');
  });
});
