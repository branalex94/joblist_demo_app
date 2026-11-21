import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { apiErrorInterceptor } from '../../../../core/http/api-error.interceptor';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiError, apiOk } from '../../../../core/http/api-envelope.testing';
import { UserProfileSectionComponent } from './user-profile-section.component';

const URL = 'http://localhost:8080/api/profiles/me';

describe('UserProfileSectionComponent', () => {
  let controller: HttpTestingController;

  function setup() {
    TestBed.configureTestingModule({
      imports: [UserProfileSectionComponent],
      providers: [provideRouter([]), provideHttpClient(withInterceptors([apiErrorInterceptor])), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(UserProfileSectionComponent);
    fixture.detectChanges();
    return fixture;
  }
  const element = (fixture: { nativeElement: unknown }) => fixture.nativeElement as HTMLElement;

  afterEach(() => controller.verify());

  it('shows a contextual loading state with aria-busy while it loads', () => {
    const fixture = setup();

    expect(element(fixture).textContent).toContain('Cargando tu perfil laboral…');
    expect(element(fixture).querySelector('section')?.getAttribute('aria-busy')).toBe('true');
    controller.expectOne(URL).flush(apiOk(null));
  });

  it('says there is no profile and offers to create it when the data is null', () => {
    const fixture = setup();
    controller.expectOne(URL).flush(apiOk(null));
    fixture.detectChanges();

    expect(element(fixture).textContent).toContain('Aún no tienes perfil laboral');
    const link = element(fixture).querySelector('a');
    expect(link?.textContent).toContain('Crear mi perfil laboral');
    expect(link?.getAttribute('href')).toBe('/job-profile');
  });

  it('shows availability and visibility of an existing profile and offers to edit it', () => {
    const fixture = setup();
    controller.expectOne(URL).flush(apiOk({ fullName: 'Ana', available: true, publiclyVisible: false }));
    fixture.detectChanges();

    expect(element(fixture).textContent).toContain('Disponible para trabajar');
    expect(element(fixture).textContent).toContain('No visible para las empresas');
    const link = element(fixture).querySelector('a');
    expect(link?.textContent).toContain('Editar mi perfil laboral');
    expect(link?.getAttribute('href')).toBe('/job-profile');
  });

  it('shows its own error', () => {
    const fixture = setup();
    controller.expectOne(URL).flush(apiError('INTERNAL_ERROR', 'Falla de perfil'), { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(element(fixture).querySelector('[role="alert"]')?.textContent).toContain('Falla de perfil');
  });
});
