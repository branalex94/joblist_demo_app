import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { PublishOfferPageComponent } from './publish-offer-page.component';

const API = 'http://localhost:8080/api';

describe('PublishOfferPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [PublishOfferPageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function open(roles: string[]) {
    const fixture = TestBed.createComponent(PublishOfferPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === `${API}/categories`).flush(apiPage([]));
    controller.expectOne((r) => r.url === `${API}/offers/mine`).flush(apiPage([]));
    controller.expectOne(`${API}/me`).flush(apiOk({
      id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles,
    }));
    fixture.detectChanges();
    return fixture;
  }

  it('offers only the service type and the company verification link to an account without the employer role', () => {
    const fixture = open(['USER']);
    const options = Array.from<HTMLOptionElement>(fixture.nativeElement.querySelectorAll('select[formControlName="type"] option'));

    expect(options.map((option) => option.value)).toEqual(['SERVICE']);
    expect(fixture.componentInstance.form.controls.type.value).toBe('SERVICE');
    expect(fixture.nativeElement.querySelector('a[href="/company-verification"]')).not.toBeNull();
  });

  it('offers job and service to a verified company, with job selected', () => {
    const fixture = open(['USER', 'EMPLOYER']);
    const options = Array.from<HTMLOptionElement>(fixture.nativeElement.querySelectorAll('select[formControlName="type"] option'));

    expect(options.map((option) => option.value)).toEqual(['JOB', 'SERVICE']);
    expect(fixture.componentInstance.form.controls.type.value).toBe('JOB');
    expect(fixture.nativeElement.querySelector('a[href="/company-verification"]')).toBeNull();
  });

  it('shows the backend message and the verification link when the job offer is rejected', () => {
    const fixture = open(['USER']);
    const page = fixture.componentInstance;
    page.form.patchValue({
      type: 'JOB', categoryId: '7', title: 'Auxiliar', description: 'Descripción', responsibilities: 'Atender', municipality: 'Puerto Asís',
    });

    page.save();
    controller.expectOne(`${API}/offers`).flush(
      apiError('VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB', 'Para publicar ofertas de empleo verifica tu empresa con NIT o RUT.'),
      { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(page.error()).toBe('Para publicar ofertas de empleo verifica tu empresa con NIT o RUT.');
    expect(fixture.nativeElement.querySelector('a.company-link')).not.toBeNull();
  });

  it('shows the contact email field only for job offers and sends it', () => {
    const fixture = open(['USER', 'EMPLOYER']);
    const page = fixture.componentInstance;
    const field = () => fixture.nativeElement.querySelector('input[formControlName="contactEmail"]');
    expect(field()).not.toBeNull();

    page.form.patchValue({ type: 'SERVICE' });
    fixture.detectChanges();
    expect(field()).toBeNull();

    page.form.patchValue({
      type: 'JOB', categoryId: '7', title: 'Auxiliar', description: 'Descripción', responsibilities: 'Atender',
      municipality: 'Puerto Asís', contactEmail: 'rrhh@empresa.co',
    });
    page.save();
    const request = controller.expectOne(`${API}/offers`);

    expect(request.request.body.contactEmail).toBe('rrhh@empresa.co');
  });

  it('does not send a contact email for a service offer and rejects an invalid email', () => {
    const fixture = open(['USER']);
    const page = fixture.componentInstance;
    page.form.patchValue({
      type: 'SERVICE', categoryId: '7', title: 'Plomería', description: 'Descripción', responsibilities: 'Arreglos',
      municipality: 'Puerto Asís', contactEmail: 'rrhh@empresa.co',
    });
    page.save();
    expect(controller.expectOne(`${API}/offers`).request.body.contactEmail).toBeNull();

    page.form.patchValue({ type: 'JOB', contactEmail: 'sin-arroba' });
    expect(page.form.controls.contactEmail.invalid).toBeTrue();
  });
});
