import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk } from '../../../../core/http/api-envelope.testing';
import { JobSeekerProfilePageComponent } from './job-seeker-profile-page.component';

const SAVED = {
  fullName: 'Ana Torres', skills: 'Soldadura', experience: 'Cinco años', bio: 'Responsable',
  available: true, publiclyVisible: true, experienceRange: 'OVER_FIVE', skillTypes: ['CONSTRUCTION', 'TECHNICAL_TRADES'],
  updatedAt: '2026-11-01T10:00:00Z',
};

describe('JobSeekerProfilePageComponent', () => {
  let controller: HttpTestingController;
  const url = (r: { url: string }) => r.url === 'http://localhost:8080/api/profiles/me';

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [JobSeekerProfilePageComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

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
    expect(component.success()).toContain('se guardó correctamente');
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
    expect(fixture.componentInstance.success()).toBe('Tu perfil laboral se guardó correctamente.');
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
    expect(root.textContent).toContain('No fue posible cargar el perfil.');
    expect((root.querySelector('textarea') as HTMLTextAreaElement).disabled).toBe(false);
  });

  it('leaves the form empty, enabled and without an error when there is no profile yet', () => {
    const { component, root } = open(null);

    expect(component.loading()).toBe(false);
    expect(component.error()).toBeNull();
    expect((root.querySelector('textarea') as HTMLTextAreaElement).value).toBe('');
    expect((root.querySelector('textarea') as HTMLTextAreaElement).disabled).toBe(false);
  });

  it('shows the error of a failed save without staying blocked', () => {
    const { fixture, component } = open(SAVED);

    component.save();
    controller.expectOne((r) => url(r) && r.method === 'PUT').error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(component.saving()).toBe(false);
    expect(component.error()).toBeTruthy();
  });
});
