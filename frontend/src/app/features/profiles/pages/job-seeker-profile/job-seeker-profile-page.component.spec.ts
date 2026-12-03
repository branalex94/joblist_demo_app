import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { ToastService } from '../../../../core/feedback/toast.service';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { JobSeekerProfilePageComponent } from './job-seeker-profile-page.component';

const SAVED = {
  fullName: 'Ana Torres', skills: 'Soldadura', experience: 'Cinco años', bio: 'Responsable',
  available: true, publiclyVisible: true, experienceRange: 'OVER_FIVE', skillTypes: ['CONSTRUCTION', 'TECHNICAL_TRADES'],
  updatedAt: '2026-11-01T10:00:00Z',
};

describe('JobSeekerProfilePageComponent', () => {
  let controller: HttpTestingController;
  let toasts: ToastService;
  const url = (r: { url: string }) => r.url === 'http://localhost:8080/api/profiles/me';

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [JobSeekerProfilePageComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    toasts = TestBed.inject(ToastService);
  });

  afterEach(() => {
    toasts.toasts().forEach((toast) => toasts.dismiss(toast.id));
    controller.verify();
  });

  function open(profile: unknown) {
    const fixture = TestBed.createComponent(JobSeekerProfilePageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => url(r) && r.method === 'GET').flush(apiOk(profile));
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const trigger = () => root.querySelector('app-multi-select button.trigger') as HTMLButtonElement;
    const boxes = () => Array.from(root.querySelectorAll<HTMLInputElement>('app-multi-select input[type="checkbox"]'));
    const box = (value: string) => boxes().find((item) => item.value === value)!;
    const pick = (value: string) => { box(value).click(); fixture.detectChanges(); };
    const submit = () => root.querySelector('app-button[type="submit"] button, form app-button button[type="submit"]') as HTMLButtonElement;
    return { fixture, component: fixture.componentInstance, root, trigger, boxes, box, pick, submit };
  }

  const fill = (component: JobSeekerProfilePageComponent) =>
    component.form.patchValue({ skills: 'Soldadura', experience: 'Cinco años', bio: 'Responsable' });

  it('loads the saved labels into the selectors', () => {
    const { fixture, component, root, trigger } = open(SAVED);

    expect(component.form.controls.experienceRange.value).toBe('OVER_FIVE');
    expect((root.querySelector('select') as HTMLSelectElement).value).toBe('OVER_FIVE');
    expect(trigger().textContent).toContain('2 seleccionados');
    trigger().click(); fixture.detectChanges();
    const checked = Array.from(root.querySelectorAll<HTMLInputElement>('app-multi-select input:checked')).map((i) => i.value);
    expect(checked).toEqual(['CONSTRUCTION', 'TECHNICAL_TRADES']);
    expect(root.querySelector('.notice')).toBeNull();
  });

  it('offers the optional experience range with an empty option', () => {
    const { root } = open(null);

    const options = Array.from(root.querySelectorAll('select option')).map((o) => o.textContent?.trim());
    expect(options).toEqual(['Prefiero no indicarlo', 'Menos de 1 año', '1 a 3 años', '3 a 5 años', 'Más de 5 años']);
  });

  it('disables the other types once three are checked', () => {
    const { fixture, trigger, box, pick } = open(null);
    trigger().click(); fixture.detectChanges();

    pick('FOOD_KITCHEN'); pick('BEAUTY'); pick('SECURITY');

    expect(box('EDUCATION').disabled).toBe(true);
    expect(box('FOOD_KITCHEN').disabled).toBe(false);
    pick('BEAUTY');
    expect(box('EDUCATION').disabled).toBe(false);
  });

  it('"Sin habilidades destacadas" is exclusive in both directions', () => {
    const { fixture, component, trigger, pick } = open(null);
    trigger().click(); fixture.detectChanges();
    pick('FOOD_KITCHEN'); pick('BEAUTY');

    pick('NONE');
    expect(component.form.controls.skillTypes.value).toEqual(['NONE']);

    pick('SECURITY');
    expect(component.form.controls.skillTypes.value).toEqual(['SECURITY']);
  });

  it('blocks saving without a skill type, sends nothing and explains why', () => {
    const { fixture, component, root, submit } = open(null);
    fill(component);
    fixture.detectChanges();

    component.save();
    fixture.detectChanges();

    controller.expectNone((r) => url(r) && r.method === 'PUT');
    expect(component.form.controls.skillTypes.invalid).toBe(true);
    expect(root.textContent).toContain('Elige al menos un tipo de habilidad');
    expect(root.querySelector('.hint.invalid')?.getAttribute('role')).toBe('alert');
    expect(submit().disabled).toBe(true);
    expect((root.querySelector('textarea') as HTMLTextAreaElement).value).toBe('Soldadura');
  });

  it('saves with a type and without a range, sending the range as null', () => {
    const { fixture, component, trigger, pick } = open(null);
    fill(component);
    trigger().click(); fixture.detectChanges();
    pick('CONSTRUCTION');

    component.save();

    const put = controller.expectOne((r) => url(r) && r.method === 'PUT');
    expect(put.request.body.experienceRange).toBeNull();
    expect(put.request.body.skillTypes).toEqual(['CONSTRUCTION']);
    put.flush(apiOk({ ...SAVED, experienceRange: null, skillTypes: ['CONSTRUCTION'] }));
    fixture.detectChanges();
    expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Tu perfil laboral se guardó correctamente.']);
  });

  it('sends the chosen range and types in the PUT and shows the confirmation', () => {
    const { fixture, component } = open(SAVED);

    component.form.controls.experienceRange.setValue('ONE_TO_THREE');
    component.setSkillTypes(['BEAUTY', 'SECURITY']);
    component.save();

    const put = controller.expectOne((r) => url(r) && r.method === 'PUT');
    expect(put.request.body).toEqual(jasmine.objectContaining({
      experienceRange: 'ONE_TO_THREE', skillTypes: ['BEAUTY', 'SECURITY'], skills: 'Soldadura',
    }));
    put.flush(apiOk({ ...SAVED, experienceRange: 'ONE_TO_THREE', skillTypes: ['BEAUTY', 'SECURITY'] }));
    fixture.detectChanges();
    expect(toasts.toasts().map((toast) => [toast.kind, toast.text])).toEqual([['success', 'Tu perfil laboral se guardó correctamente.']]);
    expect(fixture.componentInstance.saving()).toBe(false);
  });

  it('warns a legacy profile without types, shows an empty selector and keeps saving blocked', () => {
    const { component, root, trigger } = open({ ...SAVED, experienceRange: null, skillTypes: [] });

    expect(root.querySelector('.notice')?.textContent).toContain('Elige un tipo de habilidad');
    expect(trigger().textContent).toContain('Elige al menos uno');
    expect(component.form.controls.skillTypes.invalid).toBe(true);
  });

  it('stops loading and enables the form when the profile fails to load', () => {
    const fixture = TestBed.createComponent(JobSeekerProfilePageComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.textContent).toContain('Cargando perfil laboral…');

    controller.expectOne((r) => url(r) && r.method === 'GET').error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(fixture.componentInstance.loading()).toBe(false);
    expect(root.textContent).not.toContain('Cargando perfil laboral…');
    expect(fixture.componentInstance.loadError()).toBeTruthy();
    expect(root.querySelector('app-error-state')).not.toBeNull();
    expect((root.querySelector('textarea') as HTMLTextAreaElement).disabled).toBe(false);
  });

  it('leaves the form empty, enabled and without an error when there is no profile yet', () => {
    const { component, root } = open(null);

    expect(component.loading()).toBe(false);
    expect(component.loadError()).toBeNull();
    expect((root.querySelector('textarea') as HTMLTextAreaElement).value).toBe('');
    expect((root.querySelector('textarea') as HTMLTextAreaElement).disabled).toBe(false);
  });

  it('shows the error of a failed save without staying blocked', () => {
    const { fixture, component } = open(SAVED);

    component.save();
    controller.expectOne((r) => url(r) && r.method === 'PUT').error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(component.saving()).toBe(false);
    expect(component.formError()).toBeTruthy();
  });

  describe('error placement', () => {
    /** Zona inmediatamente antes del botón de guardado. */
    const feedback = (root: HTMLElement) => {
      const zone = root.querySelector('form app-button')?.previousElementSibling as HTMLElement;
      expect(zone.classList).toContain('submit-feedback');
      return zone;
    };
    const fieldError = (root: HTMLElement, control: string) =>
      root.querySelector(`[formControlName="${control}"]`)?.closest('label')?.querySelector('.field-error') as HTMLElement | null;
    const topOfPage = (root: HTMLElement) =>
      Array.from(root.querySelector('main')!.children).filter((child) => child.tagName !== 'APP-CARD').map((child) => child.textContent).join(' ');

    function failSave(body: object, status: number) {
      const opened = open(SAVED);
      opened.component.save();
      controller.expectOne((r) => url(r) && r.method === 'PUT').flush(body, { status, statusText: 'Error' });
      opened.fixture.detectChanges();
      return opened;
    }

    it('shows the load error at the top of the page', () => {
      const fixture = TestBed.createComponent(JobSeekerProfilePageComponent);
      fixture.detectChanges();
      controller.expectOne((r) => url(r) && r.method === 'GET')
        .flush(apiError('INTERNAL_ERROR', 'Ocurrió un error inesperado.'), { status: 500, statusText: 'Error' });
      fixture.detectChanges();

      expect(topOfPage(fixture.nativeElement)).toContain('Ocurrió un error inesperado.');
    });

    it('shows a validation detail of the server below its field', () => {
      const { root, component } = failSave(apiError('VALIDATION_FAILED', 'Revisa los datos enviados.', [
        { field: 'skills', code: 'Size', msg: 'Las habilidades son demasiado largas.' },
      ]), 400);

      expect(fieldError(root, 'skills')?.textContent).toContain('Las habilidades son demasiado largas.');
      expect(fieldError(root, 'skills')?.getAttribute('role')).toBe('alert');
      expect(component.formError()).toBeNull();
    });

    it('shows a general error next to the save button, enabled again', () => {
      const { root, submit } = failSave(apiError('INTERNAL_ERROR', 'Ocurrió un error inesperado.'), 500);

      expect(feedback(root).querySelector('app-error-state')?.textContent).toContain('Ocurrió un error inesperado.');
      expect(topOfPage(root)).not.toContain('Ocurrió un error inesperado.');
      expect(submit().disabled).toBe(false);
    });

    it('tells the success with a toast and leaves no fixed message in the form', () => {
      const { fixture, component, root } = open(SAVED);
      component.save();
      controller.expectOne((r) => url(r) && r.method === 'PUT').flush(apiOk(SAVED));
      fixture.detectChanges();

      expect(toasts.toasts().map((toast) => toast.text)).toEqual(['Tu perfil laboral se guardó correctamente.']);
      expect(feedback(root).querySelector('.success')).toBeNull();
      expect(root.textContent).not.toContain('se guardó correctamente');
    });

    it('shows a message below a text field that was touched and left empty', () => {
      const { fixture, component, root, submit } = open(SAVED);
      component.form.controls.skills.setValue('');
      component.form.controls.skills.markAsTouched();
      fixture.detectChanges();

      expect(fieldError(root, 'skills')?.textContent).toContain('Escribe tus habilidades');
      expect(submit().disabled).toBe(true);
      controller.expectNone((r) => url(r) && r.method === 'PUT');
    });

    it('clears the server error of a field when the person changes it', () => {
      const { fixture, root } = failSave(apiError('VALIDATION_FAILED', 'Revisa los datos enviados.', [
        { field: 'skills', code: 'Size', msg: 'Las habilidades son demasiado largas.' },
      ]), 400);

      const textarea = root.querySelector('textarea[formControlName="skills"]') as HTMLTextAreaElement;
      textarea.value = 'Soldadura y pintura';
      textarea.dispatchEvent(new Event('input'));
      fixture.detectChanges();

      expect(fieldError(root, 'skills')).toBeNull();
    });
  });
});
