import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { apiError, apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { OwnOffer } from '../../../../core/offers/offers-api.service';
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

  /** Crea la pantalla en modo edición (`/offers/edit/:id`), reconfigurando el módulo con esa ruta. */
  function createEditing(id: number) {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [PublishOfferPageComponent],
      providers: [
        provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: String(id) }) } } },
      ],
    });
    controller = TestBed.inject(HttpTestingController);
    return TestBed.createComponent(PublishOfferPageComponent);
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

    expect(page.formError()).toBe('Para publicar ofertas de empleo verifica tu empresa con NIT o RUT.');
    expect(fixture.nativeElement.querySelector('a.company-link')).not.toBeNull();
  });

  describe('error placement', () => {
    const VALID = {
      type: 'JOB' as const, categoryId: '7', title: 'Auxiliar', description: 'Descripción', responsibilities: 'Atender',
      municipality: 'Puerto Asís',
    };
    /** Elementos que aparecen inmediatamente antes del botón de envío (la zona de respuesta del envío). */
    const feedback = (fixture: ReturnType<typeof open>) => {
      const zone = fixture.nativeElement.querySelector('form app-button')?.previousElementSibling as HTMLElement;
      expect(zone.classList).toContain('submit-feedback');
      return zone;
    };
    const topOfPage = (fixture: ReturnType<typeof open>) => {
      const main = fixture.nativeElement.querySelector('main') as HTMLElement;
      return Array.from(main.children).filter((child) => child.tagName !== 'APP-CARD').map((child) => child.textContent).join(' ');
    };
    const fieldError = (fixture: ReturnType<typeof open>, control: string) =>
      fixture.nativeElement.querySelector(`[formControlName="${control}"]`)?.closest('label')?.querySelector('.field-error') as HTMLElement | null;

    function sendFailing(fixture: ReturnType<typeof open>, body: object, status: number) {
      fixture.componentInstance.form.patchValue(VALID);
      fixture.componentInstance.save();
      controller.expectOne(`${API}/offers`).flush(body, { status, statusText: 'Error' });
      fixture.detectChanges();
    }

    it('shows a validation detail of the server below its field and not as a general error', () => {
      const fixture = open(['USER', 'EMPLOYER']);
      sendFailing(fixture, apiError('VALIDATION_FAILED', 'Revisa los datos enviados.', [
        { field: 'contactEmail', code: 'Email', msg: 'Debe ser un correo válido.' },
      ]), 400);

      expect(fieldError(fixture, 'contactEmail')?.textContent).toContain('Debe ser un correo válido.');
      expect(fieldError(fixture, 'contactEmail')?.getAttribute('role')).toBe('alert');
      expect(fixture.componentInstance.formError()).toBeNull();
      expect(feedback(fixture).textContent?.trim()).toBe('');
    });

    it('shows SALARY_RANGE_INVALID below the salaries and not at the top', () => {
      const fixture = open(['USER', 'EMPLOYER']);
      sendFailing(fixture, apiError('SALARY_RANGE_INVALID', 'El salario mínimo no puede superar al máximo.'), 400);

      expect((fixture.nativeElement.querySelector('.row + .field-error') as HTMLElement).textContent)
        .toContain('El salario mínimo no puede superar al máximo.');
      expect(topOfPage(fixture)).not.toContain('El salario mínimo no puede superar al máximo.');
      expect(feedback(fixture).textContent).not.toContain('El salario mínimo');
    });

    it('shows a conflict and a network failure next to the submit button, not at the top', () => {
      const fixture = open(['USER', 'EMPLOYER']);
      sendFailing(fixture, apiError('OFFER_STATE_INVALID', 'El estado actual de la oferta no permite esta acción.'), 409);

      expect(feedback(fixture).querySelector('app-error-state')?.textContent)
        .toContain('El estado actual de la oferta no permite esta acción.');
      expect(feedback(fixture).querySelector('[role="alert"]')).not.toBeNull();
      expect(topOfPage(fixture)).not.toContain('El estado actual de la oferta');

      fixture.componentInstance.save();
      controller.expectOne(`${API}/offers`).error(new ProgressEvent('error'));
      fixture.detectChanges();
      expect(feedback(fixture).querySelector('app-error-state')).not.toBeNull();
    });

    it('shows the company verification message and link next to the submit button', () => {
      const fixture = open(['USER']);
      sendFailing(fixture, apiError('VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB', 'Para publicar ofertas de empleo verifica tu empresa con NIT o RUT.'), 403);

      expect(feedback(fixture).textContent).toContain('Para publicar ofertas de empleo verifica tu empresa con NIT o RUT.');
      expect(feedback(fixture).querySelector('a.company-link')?.getAttribute('href')).toBe('/company-verification');
    });

    it('shows the success message next to the submit button', () => {
      const fixture = open(['USER', 'EMPLOYER']);
      fixture.componentInstance.form.patchValue(VALID);
      fixture.componentInstance.save();
      controller.expectOne(`${API}/offers`).flush(apiOk({ ...VALID, id: 3, status: 'PENDING_REVIEW' }));
      fixture.detectChanges();

      const success = feedback(fixture).querySelector('.success') as HTMLElement;
      expect(success.textContent).toContain('pendiente de revisión');
      expect(success.getAttribute('role')).toBe('status');
      expect(topOfPage(fixture)).not.toContain('pendiente de revisión');
    });

    it('clears the previous server errors when the form is sent again', () => {
      const fixture = open(['USER', 'EMPLOYER']);
      sendFailing(fixture, apiError('VALIDATION_FAILED', 'Revisa los datos enviados.', [
        { field: 'title', code: 'Size', msg: 'El título es demasiado largo.' },
        { field: 'unknownField', code: 'Size', msg: 'Campo ajeno.' },
      ]), 400);
      expect(fieldError(fixture, 'title')?.textContent).toContain('El título es demasiado largo.');
      expect(fixture.componentInstance.formError()).toBe('Revisa los datos enviados.');

      fixture.componentInstance.save();
      fixture.detectChanges();

      expect(fieldError(fixture, 'title')).toBeNull();
      expect(fixture.componentInstance.formError()).toBeNull();
      controller.expectOne(`${API}/offers`).flush(apiOk({ ...VALID, id: 3, status: 'PENDING_REVIEW' }));
    });

    it('clears the server error of a field when the person changes it', () => {
      const fixture = open(['USER', 'EMPLOYER']);
      sendFailing(fixture, apiError('VALIDATION_FAILED', 'Revisa los datos enviados.', [
        { field: 'title', code: 'Size', msg: 'El título es demasiado largo.' },
      ]), 400);

      const input = fixture.nativeElement.querySelector('input[formControlName="title"]') as HTMLInputElement;
      input.value = 'Auxiliar de bodega';
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();

      expect(fieldError(fixture, 'title')).toBeNull();
    });

    it('shows a message below a required field that was touched and left empty', () => {
      const fixture = open(['USER', 'EMPLOYER']);
      const input = fixture.nativeElement.querySelector('input[formControlName="title"]') as HTMLInputElement;
      input.dispatchEvent(new Event('blur'));
      fixture.detectChanges();

      expect(fieldError(fixture, 'title')?.textContent).toContain('Escribe el cargo o título');
      expect((fixture.nativeElement.querySelector('form app-button button') as HTMLButtonElement).disabled).toBeTrue();
      controller.expectNone(`${API}/offers`);
    });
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
  describe('request indicators', () => {
    const VALID = {
      type: 'SERVICE' as const, categoryId: '7', title: 'Plomería', description: 'Descripción', responsibilities: 'Arreglos',
      municipality: 'Puerto Asís',
    };
    const submitButton = (fixture: ReturnType<typeof open>) =>
      fixture.nativeElement.querySelector('form app-button button') as HTMLButtonElement;

    it('enables the submit button again after a failed save so the offer can be sent again', () => {
      const fixture = open(['USER']);
      const page = fixture.componentInstance;
      page.form.patchValue(VALID);
      fixture.detectChanges();

      page.save();
      fixture.detectChanges();
      expect(submitButton(fixture).textContent).toContain('Guardando…');
      expect(submitButton(fixture).disabled).toBeTrue();

      controller.expectOne(`${API}/offers`).error(new ProgressEvent('error'));
      fixture.detectChanges();

      expect(page.saving()).toBeFalse();
      expect(submitButton(fixture).textContent).toContain('Enviar a revisión');
      expect(submitButton(fixture).disabled).toBeFalse();

      page.save();
      controller.expectOne(`${API}/offers`).flush(apiOk({ ...VALID, id: 3, status: 'PENDING_REVIEW' }));
    });

    it('turns off the categories indicator when the categories fail to load', () => {
      const fixture = TestBed.createComponent(PublishOfferPageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === `${API}/categories`).error(new ProgressEvent('error'));
      controller.expectOne((r) => r.url === `${API}/offers/mine`).flush(apiPage([]));
      controller.expectOne(`${API}/me`).flush(apiOk({
        id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
      }));
      fixture.detectChanges();

      expect(fixture.componentInstance.categoriesLoading()).toBeFalse();
    });

    it('stops showing "Cargando formulario…" when the offer being edited fails to load', () => {
      const fixture = createEditing(5);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === `${API}/categories`).flush(apiPage([]));
      controller.expectOne(`${API}/me`).flush(apiOk({
        id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
      }));
      expect(fixture.nativeElement.textContent).toContain('Cargando formulario…');

      controller.expectOne((r) => r.url === `${API}/offers/mine`).error(new ProgressEvent('error'));
      fixture.detectChanges();

      expect(fixture.componentInstance.loading()).toBeFalse();
      expect(fixture.nativeElement.textContent).not.toContain('Cargando formulario…');
    });
  });

  describe('salary range', () => {
    const VALID = {
      type: 'SERVICE' as const, categoryId: '7', title: 'Plomería', description: 'Descripción', responsibilities: 'Arreglos',
      municipality: 'Puerto Asís',
    };
    const MESSAGE = 'El salario mínimo no puede superar al máximo.';

    function typeSalary(fixture: ReturnType<typeof open>, name: 'salaryMin' | 'salaryMax', value: string) {
      const input = fixture.nativeElement.querySelector(`input[formControlName="${name}"]`) as HTMLInputElement;
      input.value = value;
      input.dispatchEvent(new Event('input'));
      input.dispatchEvent(new Event('blur'));
      fixture.detectChanges();
    }
    const submitButton = (fixture: ReturnType<typeof open>) =>
      fixture.nativeElement.querySelector('form app-button button') as HTMLButtonElement;

    it('shows the message below the salaries, disables the button and sends nothing when the minimum exceeds the maximum', () => {
      const fixture = open(['USER']);
      fixture.componentInstance.form.patchValue(VALID);

      typeSalary(fixture, 'salaryMin', '2000000');
      typeSalary(fixture, 'salaryMax', '1500000');

      const error = fixture.nativeElement.querySelector('.row + .field-error') as HTMLElement;
      expect(error.textContent).toContain(MESSAGE);
      expect(error.getAttribute('role')).toBe('alert');
      expect(submitButton(fixture).disabled).toBeTrue();
      fixture.componentInstance.save();
      controller.expectNone(`${API}/offers`);
    });

    it('removes the message and enables the button once the range is corrected', () => {
      const fixture = open(['USER']);
      fixture.componentInstance.form.patchValue(VALID);
      typeSalary(fixture, 'salaryMin', '2000000');
      typeSalary(fixture, 'salaryMax', '1500000');

      typeSalary(fixture, 'salaryMin', '1200000');

      expect(fixture.nativeElement.textContent).not.toContain(MESSAGE);
      expect(submitButton(fixture).disabled).toBeFalse();
    });

    it('does not validate the range when only one salary is given', () => {
      const fixture = open(['USER']);
      fixture.componentInstance.form.patchValue(VALID);
      typeSalary(fixture, 'salaryMin', '2000000');

      expect(fixture.nativeElement.textContent).not.toContain(MESSAGE);
      fixture.componentInstance.save();
      const request = controller.expectOne(`${API}/offers`);
      expect(request.request.body.salaryMin).toBe(2000000);
      expect(request.request.body.salaryMax).toBeNull();
    });

    it('shows the message right away when an offer with an invalid range is opened for editing', () => {
      const fixture = createEditing(5);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === `${API}/categories`).flush(apiPage([]));
      controller.expectOne(`${API}/me`).flush(apiOk({
        id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER'],
      }));
      controller.expectOne((r) => r.url === `${API}/offers/mine`).flush(apiPage([{
        id: 5, type: 'SERVICE', categoryId: 7, title: 'Plomería', description: 'Descripción', responsibilities: 'Arreglos',
        municipality: 'Puerto Asís', salaryMin: 2000000, salaryMax: 1500000, address: null, contactEmail: null,
        status: 'PENDING_REVIEW', reviewReason: null,
      }]));
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain(MESSAGE);
    });
  });

  describe('closing an own offer', () => {
    const OFFER = {
      id: 7, title: 'Auxiliar de bodega', type: 'JOB', municipality: 'Puerto Asís', status: 'ACTIVE', reviewReason: null,
    } as OwnOffer;

    function openWith(offers: OwnOffer[]) {
      const fixture = TestBed.createComponent(PublishOfferPageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => r.url === `${API}/categories`).flush(apiPage([]));
      controller.expectOne((r) => r.url === `${API}/offers/mine`).flush(apiPage(offers));
      controller.expectOne(`${API}/me`).flush(apiOk({
        id: 42, fullName: 'Ana Torres', phone: '+573001234567', phoneVerified: true, status: 'ACTIVE', roles: ['USER', 'EMPLOYER'],
      }));
      fixture.detectChanges();
      return fixture;
    }

    function button(fixture: ReturnType<typeof openWith>, text: string): HTMLElement | undefined {
      const buttons: HTMLElement[] = Array.from(fixture.nativeElement.querySelectorAll('app-button'));
      return buttons.find((item) => item.textContent?.includes(text));
    }

    function link(fixture: ReturnType<typeof openWith>, text: string): HTMLAnchorElement | undefined {
      const links: HTMLAnchorElement[] = Array.from(fixture.nativeElement.querySelectorAll('.owned a'));
      return links.find((item) => item.textContent?.includes(text));
    }

    it('offers to close an active offer and asks for confirmation before sending anything', () => {
      const fixture = openWith([OFFER]);

      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeDefined();
      expect(fixture.nativeElement.textContent).not.toContain('Confirmar cierre');

      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('Las postulaciones abiertas pasarán a «Oferta cerrada»');
      expect(button(fixture, 'Confirmar cierre')).toBeDefined();
      expect(button(fixture, 'Cancelar')).toBeDefined();
      controller.expectNone(`${API}/offers/7/close`);
    });

    it('sends nothing and keeps the offer active when the confirmation is cancelled', () => {
      const fixture = openWith([OFFER]);
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      button(fixture, 'Cancelar')?.click();
      fixture.detectChanges();

      controller.expectNone(`${API}/offers/7/close`);
      expect(fixture.nativeElement.textContent).not.toContain('Confirmar cierre');
      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeDefined();
      expect(fixture.componentInstance.ownOffers()[0].status).toBe('ACTIVE');
    });

    it('closes the offer on confirmation and shows it as "Vacante cerrada" without edit or close actions', () => {
      const fixture = openWith([OFFER]);
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      button(fixture, 'Confirmar cierre')?.click();
      const request = controller.expectOne(`${API}/offers/7/close`);
      expect(request.request.method).toBe('POST');
      request.flush(apiOk({ ...OFFER, status: 'CLOSED' }));
      fixture.detectChanges();

      expect(fixture.nativeElement.querySelector('.owned').textContent).toContain('Vacante cerrada');
      expect(link(fixture, 'Editar')).toBeUndefined();
      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeUndefined();
      expect(button(fixture, 'Confirmar cierre')).toBeUndefined();
      expect(link(fixture, 'Postulaciones')).toBeDefined();
    });

    it('disables the actions and shows a contextual loading state while the offer is being closed', () => {
      const fixture = openWith([OFFER]);
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      button(fixture, 'Confirmar cierre')?.click();
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('Cerrando la oferta…');
      expect(button(fixture, 'Confirmar cierre')?.querySelector('button')?.disabled).toBeTrue();
      expect(button(fixture, 'Cancelar')?.querySelector('button')?.disabled).toBeTrue();
      button(fixture, 'Confirmar cierre')?.click();
      controller.expectOne(`${API}/offers/7/close`).flush(apiOk({ ...OFFER, status: 'CLOSED' }));
    });

    it('shows the server message and keeps the offer as it was when the close is rejected', () => {
      const fixture = openWith([OFFER]);
      button(fixture, 'Cerrar oferta (vacante cubierta)')?.click();
      fixture.detectChanges();

      button(fixture, 'Confirmar cierre')?.click();
      controller.expectOne(`${API}/offers/7/close`).flush(
        apiError('OFFER_STATE_INVALID', 'El estado actual de la oferta no permite esta acción.'),
        { status: 409, statusText: 'Conflict' });
      fixture.detectChanges();

      expect(fixture.nativeElement.textContent).toContain('El estado actual de la oferta no permite esta acción.');
      expect(fixture.componentInstance.ownOffers()[0].status).toBe('ACTIVE');
      expect(fixture.componentInstance.closingId()).toBeNull();
      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeDefined();
    });

    it('does not offer to close an offer that is not active', () => {
      const statuses = ['PENDING_REVIEW', 'INACTIVE', 'REJECTED', 'HIDDEN', 'CLOSED'] as const;
      const fixture = openWith(statuses.map((status, index) => ({ ...OFFER, id: 20 + index, status })));

      expect(button(fixture, 'Cerrar oferta (vacante cubierta)')).toBeUndefined();
    });

    it('keeps the applications link and hides the edit link on an offer that is already closed', () => {
      const fixture = openWith([{ ...OFFER, status: 'CLOSED' }]);

      expect(fixture.nativeElement.querySelector('.owned').textContent).toContain('Vacante cerrada');
      expect(link(fixture, 'Postulaciones')).toBeDefined();
      expect(link(fixture, 'Editar')).toBeUndefined();
    });

    it('keeps the edit link on the offers that can still be edited', () => {
      const fixture = openWith([OFFER, { ...OFFER, id: 8, status: 'PENDING_REVIEW' }]);

      const edits = Array.from<HTMLAnchorElement>(fixture.nativeElement.querySelectorAll('.owned a'))
        .filter((item) => item.textContent?.includes('Editar'));
      expect(edits.length).toBe(2);
    });
  });

});
